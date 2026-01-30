package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Trigger
import ru.fso13.dbdocgen.core.metadata.TriggerEvent
import ru.fso13.dbdocgen.core.metadata.TriggerTiming
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database triggers
 */
class TriggerAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all triggers for a table
     */
    fun analyzeTriggers(schemaName: String, tableName: String): List<Trigger> {
        DBDocGenLogger.debug("Analyzing triggers for table: $schemaName.$tableName")
        
        return try {
            connection.getConnection().use { conn ->
                val triggers = mutableListOf<Trigger>()
                
                val query = """
                    SELECT
                        t.tgname as trigger_name,
                        t.tgtype as trigger_type,
                        pg_get_triggerdef(t.oid) as trigger_definition,
                        pg_get_expr(t.tgqual, t.tgrelid) as condition,
                        p.proname as function_name,
                        n.nspname as function_schema,
                        obj_description(t.oid, 'pg_trigger') as comment
                    FROM pg_trigger t
                    JOIN pg_class c ON c.oid = t.tgrelid
                    JOIN pg_namespace n_table ON n_table.oid = c.relnamespace
                    JOIN pg_proc p ON p.oid = t.tgfoid
                    JOIN pg_namespace n ON n.oid = p.pronamespace
                    WHERE n_table.nspname = ?
                      AND c.relname = ?
                      AND NOT t.tgisinternal
                    ORDER BY t.tgname
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.setString(2, tableName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val triggerName = rs.getString("trigger_name")
                            val triggerType = rs.getInt("trigger_type")
                            val condition = rs.getString("condition")
                            val functionName = rs.getString("function_name")
                            val functionSchema = rs.getString("function_schema")
                            val comment = rs.getString("comment")
                            val triggerDef = rs.getString("trigger_definition") ?: ""
                            
                            // Parse timing from trigger type
                            val timingStr = if ((triggerType and 2) == 2) "BEFORE" else "AFTER"
                            val isInsteadOf = (triggerType and 64) == 64
                            
                            // Parse events from trigger type (can have multiple events)
                            val events = mutableListOf<TriggerEvent>()
                            if ((triggerType and 4) == 4) events.add(TriggerEvent.INSERT)
                            if ((triggerType and 8) == 8) events.add(TriggerEvent.UPDATE)
                            if ((triggerType and 16) == 16) events.add(TriggerEvent.DELETE)
                            if ((triggerType and 32) == 32) events.add(TriggerEvent.TRUNCATE)
                            
                            // If no events found, try to parse from trigger definition
                            if (events.isEmpty()) {
                                if (triggerDef.contains("INSERT", ignoreCase = true)) events.add(TriggerEvent.INSERT)
                                if (triggerDef.contains("UPDATE", ignoreCase = true)) events.add(TriggerEvent.UPDATE)
                                if (triggerDef.contains("DELETE", ignoreCase = true)) events.add(TriggerEvent.DELETE)
                                if (triggerDef.contains("TRUNCATE", ignoreCase = true)) events.add(TriggerEvent.TRUNCATE)
                            }
                            
                            // Determine timing
                            val timing = when {
                                isInsteadOf -> TriggerTiming.INSTEAD_OF
                                timingStr == "BEFORE" -> TriggerTiming.BEFORE
                                else -> TriggerTiming.AFTER
                            }
                            
                            triggers.add(
                                Trigger(
                                    name = triggerName,
                                    tableName = tableName,
                                    schema = schemaName,
                                    events = events.ifEmpty { listOf(TriggerEvent.INSERT) }, // Default to INSERT if empty
                                    timing = timing,
                                    functionName = functionName,
                                    functionSchema = functionSchema,
                                    condition = condition,
                                    comment = comment
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.debug("Found ${triggers.size} triggers for table $schemaName.$tableName")
                triggers
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze triggers for table $schemaName.$tableName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
}

