package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Role
import ru.fso13.dbdocgen.core.metadata.Privilege
import ru.fso13.dbdocgen.core.metadata.ObjectType
import ru.fso13.dbdocgen.core.metadata.PrivilegeType
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database roles
 */
class RoleAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all roles in the database
     */
    fun analyzeRoles(): List<Role> {
        DBDocGenLogger.debug("Analyzing roles...")
        
        return try {
            connection.getConnection().use { conn ->
                val roles = mutableListOf<Role>()
                
                val query = """
                    SELECT
                        r.rolname as role_name,
                        r.rolsuper as is_superuser,
                        r.rolcreatedb as can_create_db,
                        r.rolcreaterole as can_create_role,
                        r.rolcanlogin as can_login
                    FROM pg_roles r
                    WHERE r.rolname NOT LIKE 'pg_%'
                    ORDER BY r.rolname
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val roleName = rs.getString("role_name")
                            val isSuperuser = rs.getBoolean("is_superuser")
                            val canCreateDb = rs.getBoolean("can_create_db")
                            val canCreateRole = rs.getBoolean("can_create_role")
                            val canLogin = rs.getBoolean("can_login")
                            
                            // Get role memberships
                            val memberOf = getRoleMemberships(conn, roleName)
                            
                            // Get privileges (simplified - can be expanded)
                            val privileges = getRolePrivileges(conn, roleName)
                            
                            roles.add(
                                Role(
                                    name = roleName,
                                    isSuperuser = isSuperuser,
                                    canCreateDb = canCreateDb,
                                    canCreateRole = canCreateRole,
                                    canLogin = canLogin,
                                    memberOf = memberOf,
                                    privileges = privileges
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.info("Found ${roles.size} roles")
                roles
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze roles: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Get roles that this role is a member of
     */
    private fun getRoleMemberships(conn: java.sql.Connection, roleName: String): List<String> {
        return try {
            val query = """
                SELECT r.rolname as parent_role
                FROM pg_roles r
                JOIN pg_auth_members m ON m.roleid = r.oid
                JOIN pg_roles member ON member.oid = m.member
                WHERE member.rolname = ?
            """.trimIndent()
            
            val stmt = conn.prepareStatement(query)
            stmt.setString(1, roleName)
            val rs = stmt.executeQuery()
            
            val memberships = mutableListOf<String>()
            while (rs.next()) {
                memberships.add(rs.getString("parent_role"))
            }
            
            rs.close()
            stmt.close()
            memberships
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get memberships for role $roleName", e)
            emptyList()
        }
    }
    
    /**
     * Get privileges granted to this role
     * This is a simplified version - full privilege analysis is complex
     */
    private fun getRolePrivileges(conn: java.sql.Connection, roleName: String): List<Privilege> {
        return try {
            val privileges = mutableListOf<Privilege>()
            
            // Get table privileges
            val tablePrivilegesQuery = """
                SELECT
                    n.nspname as schema_name,
                    c.relname as table_name,
                    acl.privilege_type,
                    acl.grantee
                FROM pg_class c
                JOIN pg_namespace n ON n.oid = c.relnamespace
                JOIN LATERAL aclexplode(c.relacl) AS acl ON true
                WHERE c.relkind = 'r'
                  AND acl.grantee::regrole::text = ?
                  AND n.nspname NOT IN ('pg_catalog', 'information_schema')
            """.trimIndent()
            
            val stmt = conn.prepareStatement(tablePrivilegesQuery)
            stmt.setString(1, roleName)
            val rs = stmt.executeQuery()
            
            while (rs.next()) {
                val schemaName = rs.getString("schema_name")
                val objectName = rs.getString("table_name")
                val privilegeTypeStr = rs.getString("privilege_type")
                val grantee = rs.getString("grantee")
                
                val privilegeType = parsePrivilegeType(privilegeTypeStr)
                if (privilegeType != null) {
                    privileges.add(
                        Privilege(
                            objectType = ObjectType.TABLE,
                            objectName = objectName,
                            objectSchema = schemaName,
                            privilegeType = privilegeType,
                            grantee = grantee
                        )
                    )
                }
            }
            
            rs.close()
            stmt.close()
            
            // Get schema privileges
            val schemaPrivilegesQuery = """
                SELECT
                    n.nspname as schema_name,
                    acl.privilege_type,
                    acl.grantee
                FROM pg_namespace n
                JOIN LATERAL aclexplode(n.nspacl) AS acl ON true
                WHERE acl.grantee::regrole::text = ?
                  AND n.nspname NOT IN ('pg_catalog', 'information_schema', 'pg_toast')
            """.trimIndent()
            
            val stmt2 = conn.prepareStatement(schemaPrivilegesQuery)
            stmt2.setString(1, roleName)
            val rs2 = stmt2.executeQuery()
            
            while (rs2.next()) {
                val schemaName = rs2.getString("schema_name")
                val privilegeTypeStr = rs2.getString("privilege_type")
                val grantee = rs2.getString("grantee")
                
                val privilegeType = parsePrivilegeType(privilegeTypeStr)
                if (privilegeType != null) {
                    privileges.add(
                        Privilege(
                            objectType = ObjectType.SCHEMA,
                            objectName = schemaName,
                            objectSchema = null,
                            privilegeType = privilegeType,
                            grantee = grantee
                        )
                    )
                }
            }
            
            rs2.close()
            stmt2.close()
            
            privileges
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get privileges for role $roleName", e)
            emptyList()
        }
    }
    
    /**
     * Parse privilege type from PostgreSQL privilege string
     */
    private fun parsePrivilegeType(privilegeTypeStr: String?): PrivilegeType? {
        if (privilegeTypeStr == null) return null
        
        return when (privilegeTypeStr.uppercase()) {
            "SELECT" -> PrivilegeType.SELECT
            "INSERT" -> PrivilegeType.INSERT
            "UPDATE" -> PrivilegeType.UPDATE
            "DELETE" -> PrivilegeType.DELETE
            "TRUNCATE" -> PrivilegeType.TRUNCATE
            "REFERENCES" -> PrivilegeType.REFERENCES
            "TRIGGER" -> PrivilegeType.TRIGGER
            "EXECUTE" -> PrivilegeType.EXECUTE
            "USAGE" -> PrivilegeType.USAGE
            "CREATE" -> PrivilegeType.CREATE
            "ALL" -> PrivilegeType.ALL
            else -> null
        }
    }
}

