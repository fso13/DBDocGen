package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.EnumType
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database enum types
 */
class EnumAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all enum types in a schema
     */
    fun analyzeEnums(schemaName: String): List<EnumType> {
        DBDocGenLogger.debug("Analyzing enum types in schema: $schemaName")
        
        return try {
            connection.getConnection().use { conn ->
                val enums = mutableListOf<EnumType>()
                
                val query = """
                    SELECT
                        t.typname as enum_name,
                        pg_get_userbyid(t.typowner) as owner,
                        obj_description(t.oid, 'pg_type') as comment,
                        array_agg(e.enumlabel ORDER BY e.enumsortorder) as enum_values
                    FROM pg_type t
                    JOIN pg_namespace n ON n.oid = t.typnamespace
                    JOIN pg_enum e ON e.enumtypid = t.oid
                    WHERE n.nspname = ?
                      AND t.typtype = 'e'
                    GROUP BY t.oid, t.typname, t.typowner
                    ORDER BY t.typname
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val enumName = rs.getString("enum_name")
                            val owner = rs.getString("owner")
                            val comment = rs.getString("comment")
                            
                            // Get enum values from array
                            val enumArray = rs.getArray("enum_values")
                            val enumValues = if (enumArray != null) {
                                (enumArray.array as? Array<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                            } else {
                                emptyList()
                            }
                            
                            enums.add(
                                EnumType(
                                    name = enumName,
                                    schema = schemaName,
                                    owner = owner,
                                    values = enumValues,
                                    comment = comment
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.info("Found ${enums.size} enum types in schema $schemaName")
                enums
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze enum types in schema $schemaName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
}
