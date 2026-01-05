package ru.fso13.pgdocgen.core.analyzer

import ru.fso13.pgdocgen.core.metadata.Schema
import ru.fso13.pgdocgen.core.connection.DatabaseConnection
import ru.fso13.pgdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.pgdocgen.utils.logging.PGDocGenLogger
import java.sql.ResultSet

/**
 * Analyzer for database schemas
 */
class SchemaAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all schemas in the database
     */
    fun analyzeSchemas(schemaFilter: List<String> = emptyList()): List<Schema> {
        PGDocGenLogger.debug("Analyzing schemas...")
        
        return try {
            val conn = connection.getConnection()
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
            
            val stmt = conn.prepareStatement(query)
            schemaFilter.forEachIndexed { index, schema ->
                stmt.setString(index + 1, schema)
            }
            
            val rs = stmt.executeQuery()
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
            
            rs.close()
            stmt.close()
            
            PGDocGenLogger.info("Found ${schemas.size} schemas")
            schemas
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze schemas: ${e.message}"
            PGDocGenLogger.error(errorMsg, e)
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
            
            val stmt = conn.prepareStatement(query)
            stmt.setString(1, schemaName)
            val rs = stmt.executeQuery()
            
            val comment = if (rs.next()) {
                rs.getString("comment")
            } else {
                null
            }
            
            rs.close()
            stmt.close()
            comment
        } catch (e: Exception) {
            PGDocGenLogger.warn("Failed to get comment for schema $schemaName", e)
            null
        }
    }
}

