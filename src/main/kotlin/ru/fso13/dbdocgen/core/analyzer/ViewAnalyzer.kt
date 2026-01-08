package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.View
import ru.fso13.dbdocgen.core.metadata.ViewDependency
import ru.fso13.dbdocgen.core.metadata.DependencyType
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database views
 */
class ViewAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all views in a schema
     */
    fun analyzeViews(schemaName: String): List<View> {
        DBDocGenLogger.debug("Analyzing views in schema: $schemaName")
        
        return try {
            val conn = connection.getConnection()
            val views = mutableListOf<View>()
            
            // Query for regular views
            val regularViewsQuery = """
                SELECT
                    v.table_name as view_name,
                    pg_get_userbyid(c.relowner) as owner,
                    pg_get_viewdef(c.oid, true) as definition,
                    obj_description(c.oid, 'pg_class') as comment
                FROM information_schema.views v
                JOIN pg_class c ON c.relname = v.table_name
                JOIN pg_namespace n ON n.oid = c.relnamespace AND n.nspname = v.table_schema
                WHERE v.table_schema = ?
                ORDER BY v.table_name
            """.trimIndent()
            
            val stmt = conn.prepareStatement(regularViewsQuery)
            stmt.setString(1, schemaName)
            val rs = stmt.executeQuery()
            
            while (rs.next()) {
                val viewName = rs.getString("view_name")
                val owner = rs.getString("owner")
                val definition = rs.getString("definition")
                val comment = rs.getString("comment")
                
                // Get dependencies
                val dependencies = getViewDependencies(conn, schemaName, viewName)
                
                views.add(
                    View(
                        name = viewName,
                        schema = schemaName,
                        owner = owner,
                        definition = definition,
                        isMaterialized = false,
                        comment = comment,
                        dependencies = dependencies
                    )
                )
            }
            
            rs.close()
            stmt.close()
            
            // Query for materialized views
            val materializedViewsQuery = """
                SELECT
                    c.relname as view_name,
                    pg_get_userbyid(c.relowner) as owner,
                    pg_get_viewdef(c.oid, true) as definition,
                    obj_description(c.oid, 'pg_class') as comment
                FROM pg_class c
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = ?
                  AND c.relkind = 'm'
                ORDER BY c.relname
            """.trimIndent()
            
            val stmt2 = conn.prepareStatement(materializedViewsQuery)
            stmt2.setString(1, schemaName)
            val rs2 = stmt2.executeQuery()
            
            while (rs2.next()) {
                val viewName = rs2.getString("view_name")
                val owner = rs2.getString("owner")
                val definition = rs2.getString("definition")
                val comment = rs2.getString("comment")
                
                // Get dependencies
                val dependencies = getViewDependencies(conn, schemaName, viewName)
                
                views.add(
                    View(
                        name = viewName,
                        schema = schemaName,
                        owner = owner,
                        definition = definition,
                        isMaterialized = true,
                        comment = comment,
                        dependencies = dependencies
                    )
                )
            }
            
            rs2.close()
            stmt2.close()
            
            DBDocGenLogger.info("Found ${views.size} views in schema $schemaName")
            views
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze views in schema $schemaName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Get dependencies for a view (tables and other views used in the view definition)
     */
    private fun getViewDependencies(conn: java.sql.Connection, schemaName: String, viewName: String): List<ViewDependency> {
        return try {
            val query = """
                SELECT DISTINCT
                    n.nspname as dep_schema,
                    c.relname as dep_name,
                    CASE 
                        WHEN c.relkind = 'r' THEN 'TABLE'
                        WHEN c.relkind = 'v' THEN 'VIEW'
                        WHEN c.relkind = 'm' THEN 'VIEW'
                        ELSE NULL
                    END as dep_type
                FROM pg_depend d
                JOIN pg_rewrite r ON r.oid = d.objid
                JOIN pg_class v ON v.oid = r.ev_class
                JOIN pg_namespace vn ON vn.oid = v.relnamespace
                JOIN pg_depend d2 ON d2.refobjid = d.refobjid
                JOIN pg_class c ON c.oid = d2.objid
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE vn.nspname = ?
                  AND v.relname = ?
                  AND d.deptype = 'n'
                  AND d2.deptype = 'n'
                  AND c.relkind IN ('r', 'v', 'm')
                  AND n.nspname NOT IN ('pg_catalog', 'information_schema')
            """.trimIndent()
            
            val stmt = conn.prepareStatement(query)
            stmt.setString(1, schemaName)
            stmt.setString(2, viewName)
            val rs = stmt.executeQuery()
            
            val dependencies = mutableListOf<ViewDependency>()
            while (rs.next()) {
                val depSchema = rs.getString("dep_schema")
                val depName = rs.getString("dep_name")
                val depTypeStr = rs.getString("dep_type")
                
                val depType = when (depTypeStr) {
                    "TABLE" -> DependencyType.TABLE
                    "VIEW" -> DependencyType.VIEW
                    else -> null
                }
                
                if (depType != null) {
                    dependencies.add(
                        ViewDependency(
                            name = depName,
                            schema = depSchema,
                            type = depType
                        )
                    )
                }
            }
            
            rs.close()
            stmt.close()
            dependencies
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get dependencies for view $schemaName.$viewName", e)
            emptyList()
        }
    }
}

