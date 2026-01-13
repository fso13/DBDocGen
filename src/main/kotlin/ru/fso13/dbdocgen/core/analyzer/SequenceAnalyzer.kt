package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Sequence
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database sequences
 */
class SequenceAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all sequences in a schema
     */
    fun analyzeSequences(schemaName: String): List<Sequence> {
        DBDocGenLogger.debug("Analyzing sequences in schema: $schemaName")
        
        return try {
            connection.getConnection().use { conn ->
                val sequences = mutableListOf<Sequence>()
                
                val query = """
                    SELECT
                        c.relname as sequence_name,
                        pg_get_userbyid(c.relowner) as owner,
                        s.seqstart as start_value,
                        s.seqmin as min_value,
                        s.seqmax as max_value,
                        s.seqincrement as increment,
                        last_value as current_value,
                        obj_description(c.oid, 'pg_class') as comment
                    FROM pg_class c
                    JOIN pg_namespace n ON n.oid = c.relnamespace
                    JOIN pg_sequence s ON s.seqrelid = c.oid
                    LEFT JOIN pg_sequences ps ON ps.schemaname = n.nspname AND ps.sequencename = c.relname
                    WHERE n.nspname = ?
                      AND c.relkind = 'S'
                    ORDER BY c.relname
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val sequenceName = rs.getString("sequence_name")
                            val owner = rs.getString("owner")
                            val startValue = rs.getObject("start_value") as? Long
                            val minValue = rs.getObject("min_value") as? Long
                            val maxValue = rs.getObject("max_value") as? Long
                            val increment = rs.getLong("increment")
                            val currentValue = rs.getObject("current_value") as? Long
                            val comment = rs.getString("comment")
                            
                            sequences.add(
                                Sequence(
                                    name = sequenceName,
                                    schema = schemaName,
                                    owner = owner,
                                    currentValue = currentValue,
                                    increment = increment,
                                    minValue = minValue,
                                    maxValue = maxValue,
                                    startValue = startValue,
                                    comment = comment
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.info("Found ${sequences.size} sequences in schema $schemaName")
                sequences
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze sequences in schema $schemaName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
}

