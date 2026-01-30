package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Column
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for table columns
 */
class ColumnAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze columns for a table
     */
    fun analyzeColumns(schemaName: String, tableName: String): List<Column> {
        DBDocGenLogger.debug("Analyzing columns for table: $schemaName.$tableName")
        
        return try {
            connection.getConnection().use { conn ->
                val columns = mutableListOf<Column>()
                
                val query = """
                    SELECT 
                        c.column_name,
                        c.data_type,
                        c.udt_name,
                        c.udt_schema,
                        c.is_nullable,
                        c.column_default,
                        c.character_maximum_length,
                        c.numeric_precision,
                        c.numeric_scale,
                        col_description(a.attrelid, a.attnum) as comment
                    FROM information_schema.columns c
                    JOIN pg_class t ON t.relname = c.table_name
                    JOIN pg_namespace n ON n.oid = t.relnamespace AND n.nspname = c.table_schema
                    JOIN pg_attribute a ON a.attrelid = t.oid AND a.attname = c.column_name
                    WHERE c.table_schema = ?
                      AND c.table_name = ?
                      AND a.attnum > 0
                      AND NOT a.attisdropped
                    ORDER BY c.ordinal_position
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.setString(2, tableName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val columnName = rs.getString("column_name")
                            var dataType = rs.getString("data_type")
                            val udtName = rs.getString("udt_name")
                            val udtSchema = rs.getString("udt_schema")
                            val isNullable = rs.getString("is_nullable") == "YES"
                            val defaultValue = rs.getString("column_default")
                            val charMaxLength = rs.getObject("character_maximum_length") as? Int
                            val numericPrecision = rs.getObject("numeric_precision") as? Int
                            val numericScale = rs.getObject("numeric_scale") as? Int
                            val comment = rs.getString("comment")
                            
                            // Check if this is an enum type (can be from any schema)
                            val isEnum = isEnumType(conn, udtSchema, udtName)
                            if (isEnum) {
                                // Use schema.enum_name format for enum types
                                dataType = if (udtSchema != null && udtSchema != "public") {
                                    "$udtSchema.$udtName"
                                } else {
                                    udtName
                                }
                            }
                            
                            // Check if column is unique (simplified - check for unique constraint)
                            val isUnique = isColumnUnique(conn, schemaName, tableName, columnName)
                            
                            columns.add(
                                Column(
                                    name = columnName,
                                    tableName = tableName,
                                    schema = schemaName,
                                    dataType = dataType,
                                    isNullable = isNullable,
                                    defaultValue = defaultValue,
                                    isUnique = isUnique,
                                    comment = comment,
                                    characterMaximumLength = charMaxLength,
                                    numericPrecision = numericPrecision,
                                    numericScale = numericScale
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.debug("Found ${columns.size} columns in table $schemaName.$tableName")
                columns
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze columns for table $schemaName.$tableName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Check if a type is an enum type
     * @param conn Database connection
     * @param schemaName Schema name where the type is defined (can be different from table schema)
     * @param udtName Type name
     */
    private fun isEnumType(conn: java.sql.Connection, schemaName: String?, udtName: String?): Boolean {
        if (udtName == null || schemaName == null) {
            return false
        }
        
        return try {
            val query = """
                SELECT COUNT(*) as count
                FROM pg_type t
                JOIN pg_namespace n ON n.oid = t.typnamespace
                WHERE n.nspname = ?
                  AND t.typname = ?
                  AND t.typtype = 'e'
            """.trimIndent()
            
            conn.prepareStatement(query).use { stmt ->
                stmt.setString(1, schemaName)
                stmt.setString(2, udtName)
                stmt.executeQuery().use { rs ->
                    rs.next() && rs.getInt("count") > 0
                }
            }
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to check if type $schemaName.$udtName is enum", e)
            false
        }
    }
    
    /**
     * Check if column is unique (has unique constraint)
     */
    private fun isColumnUnique(conn: java.sql.Connection, schemaName: String, tableName: String, columnName: String): Boolean {
        return try {
            val query = """
                SELECT COUNT(*) as count
                FROM information_schema.table_constraints tc
                JOIN information_schema.constraint_column_usage ccu 
                    ON tc.constraint_name = ccu.constraint_name
                    AND tc.table_schema = ccu.table_schema
                WHERE tc.table_schema = ?
                  AND tc.table_name = ?
                  AND ccu.column_name = ?
                  AND tc.constraint_type = 'UNIQUE'
            """.trimIndent()
            
            conn.prepareStatement(query).use { stmt ->
                stmt.setString(1, schemaName)
                stmt.setString(2, tableName)
                stmt.setString(3, columnName)
                stmt.executeQuery().use { rs ->
                    rs.next() && rs.getInt("count") > 0
                }
            }
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to check uniqueness for column $schemaName.$tableName.$columnName", e)
            false
        }
    }
}

