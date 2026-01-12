package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Schema
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database schemas
 */
class SchemaAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all schemas in the database
     */
    fun analyzeSchemas(schemaFilter: List<String> = emptyList()): List<Schema> {
        DBDocGenLogger.debug("Analyzing schemas...")
        
        return try {
            connection.getConnection().use { conn ->
                val schemas = mutableListOf<Schema>()
                
                val query = """
                    SELECT 
                        schema_name,
                        schema_owner
                    FROM information_schema.schemata
                    WHERE schema_name NOT IN ('pg_catalog', 'information_schema', 'pg_toast', 'pg_temp_1', 'pg_toast_temp_1')
                    ${if (schemaFilter.isNotEmpty()) "AND schema_name IN (${schemaFilter.joinToString(", ") { "?" }})" else ""}
                    ORDER BY schema_name
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    schemaFilter.forEachIndexed { index, schema ->
                        stmt.setString(index + 1, schema)
                    }
                    
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val schemaName = rs.getString("schema_name")
                            val owner = rs.getString("schema_owner")
                            
                            // Get schema comment
                            val comment = getSchemaComment(conn, schemaName)
                            
                            schemas.add(
                                Schema(
                                    name = schemaName,
                                    owner = owner,
                                    comment = comment
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.info("Found ${schemas.size} schemas")
                schemas
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze schemas: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Get comment for schema
     */
    private fun getSchemaComment(conn: java.sql.Connection, schemaName: String): String? {
        return try {
            val query = """
                SELECT obj_description(n.oid, 'pg_namespace') as comment
                FROM pg_namespace n
                WHERE n.nspname = ?
            """.trimIndent()
            
            conn.prepareStatement(query).use { stmt ->
                stmt.setString(1, schemaName)
                stmt.executeQuery().use { rs ->
                    if (rs.next()) {
                        rs.getString("comment")
                    } else {
                        null
                    }
                }
            }
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get comment for schema $schemaName", e)
            null
        }
    }
}

