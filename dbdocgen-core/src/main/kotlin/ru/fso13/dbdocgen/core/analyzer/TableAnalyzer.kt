package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Table
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database tables
 */
class TableAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all tables in a schema
     */
    fun analyzeTables(schemaName: String): List<Table> {
        DBDocGenLogger.debug("Analyzing tables in schema: $schemaName")
        
        return try {
            connection.getConnection().use { conn ->
                val tables = mutableListOf<Table>()
                
                val query = """
                    SELECT 
                        t.table_name,
                        t.table_schema,
                        pg_get_userbyid(c.relowner) as owner,
                        obj_description(c.oid, 'pg_class') as comment,
                        pg_total_relation_size(c.oid) as total_size
                    FROM information_schema.tables t
                    JOIN pg_class c ON c.relname = t.table_name
                    JOIN pg_namespace n ON n.oid = c.relnamespace AND n.nspname = t.table_schema
                    WHERE t.table_schema = ?
                      AND t.table_type = 'BASE TABLE'
                    ORDER BY t.table_name
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val tableName = rs.getString("table_name")
                            val owner = rs.getString("owner")
                            val comment = rs.getString("comment")
                            val totalSize = rs.getLong("total_size")
                            
                            // Get row count (optional, can be slow for large tables)
                            val rowCount = getRowCount(conn, schemaName, tableName)
                            
                            // Get inherited tables (PostgreSQL table inheritance)
                            val inheritedTables = getInheritedTables(conn, schemaName, tableName)
                            
                            tables.add(
                                Table(
                                    name = tableName,
                                    schema = schemaName,
                                    owner = owner,
                                    comment = comment,
                                    rowCount = rowCount,
                                    totalSize = totalSize,
                                    inheritedTables = inheritedTables
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.info("Found ${tables.size} tables in schema $schemaName")
                tables
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze tables in schema $schemaName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Get row count for table (can be slow for large tables)
     */
    private fun getRowCount(conn: java.sql.Connection, schemaName: String, tableName: String): Long? {
        return try {
            // Use approximate count from pg_class for better performance
            val query = """
                SELECT reltuples::bigint as row_count
                FROM pg_class c
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = ? AND c.relname = ?
            """.trimIndent()
            
            conn.prepareStatement(query).use { stmt ->
                stmt.setString(1, schemaName)
                stmt.setString(2, tableName)
                stmt.executeQuery().use { rs ->
                    if (rs.next()) {
                        rs.getLong("row_count")
                    } else {
                        null
                    }
                }
            }
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get row count for table $schemaName.$tableName", e)
            null
        }
    }
    
    /**
     * Get inherited tables (PostgreSQL table inheritance)
     */
    private fun getInheritedTables(conn: java.sql.Connection, schemaName: String, tableName: String): List<String> {
        return try {
            val query = """
                SELECT c.relname as inherited_table
                FROM pg_inherits i
                JOIN pg_class c ON c.oid = i.inhparent
                JOIN pg_class child ON child.oid = i.inhrelid
                JOIN pg_namespace n ON n.oid = child.relnamespace
                WHERE n.nspname = ? AND child.relname = ?
            """.trimIndent()
            
            conn.prepareStatement(query).use { stmt ->
                stmt.setString(1, schemaName)
                stmt.setString(2, tableName)
                stmt.executeQuery().use { rs ->
                    val inherited = mutableListOf<String>()
                    while (rs.next()) {
                        inherited.add(rs.getString("inherited_table"))
                    }
                    inherited
                }
            }
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get inherited tables for $schemaName.$tableName", e)
            emptyList()
        }
    }
}

