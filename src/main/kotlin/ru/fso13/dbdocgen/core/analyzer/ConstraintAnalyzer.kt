package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Constraint
import ru.fso13.dbdocgen.core.metadata.ForeignKeyAction
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for table constraints (primary keys, foreign keys, unique, check)
 */
class ConstraintAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all constraints for a table
     */
    fun analyzeConstraints(schemaName: String, tableName: String): List<Constraint> {
        DBDocGenLogger.debug("Analyzing constraints for table: $schemaName.$tableName")
        
        return try {
            connection.getConnection().use { conn ->
                val constraints = mutableListOf<Constraint>()
                
                // Analyze primary keys
                constraints.addAll(analyzePrimaryKeys(conn, schemaName, tableName))
                
                // Analyze foreign keys
                constraints.addAll(analyzeForeignKeys(conn, schemaName, tableName))
                
                // Analyze unique constraints
                constraints.addAll(analyzeUniqueConstraints(conn, schemaName, tableName))
                
                // Analyze check constraints
                constraints.addAll(analyzeCheckConstraints(conn, schemaName, tableName))
                
                DBDocGenLogger.debug("Found ${constraints.size} constraints for table $schemaName.$tableName")
                constraints
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze constraints for table $schemaName.$tableName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    private fun analyzePrimaryKeys(conn: java.sql.Connection, schemaName: String, tableName: String): List<Constraint.PrimaryKey> {
        val query = """
            SELECT
                tc.constraint_name,
                string_agg(kcu.column_name, ',' ORDER BY kcu.ordinal_position) as columns,
                obj_description(c.oid, 'pg_constraint') as comment
            FROM information_schema.table_constraints tc
            JOIN pg_constraint c ON c.conname = tc.constraint_name
            JOIN pg_class t ON t.relname = tc.table_name
            JOIN pg_namespace n ON n.oid = t.relnamespace AND n.nspname = tc.table_schema
            JOIN information_schema.key_column_usage kcu 
                ON kcu.constraint_name = tc.constraint_name
                AND kcu.table_schema = tc.table_schema
                AND kcu.table_name = tc.table_name
            WHERE tc.table_schema = ?
              AND tc.table_name = ?
              AND tc.constraint_type = 'PRIMARY KEY'
            GROUP BY tc.constraint_name, c.oid
        """.trimIndent()
        
        val stmt = conn.prepareStatement(query)
        stmt.setString(1, schemaName)
        stmt.setString(2, tableName)
        val rs = stmt.executeQuery()
        
        val primaryKeys = mutableListOf<Constraint.PrimaryKey>()
        while (rs.next()) {
            val columns = rs.getString("columns").split(",").map { it.trim() }
            primaryKeys.add(
                Constraint.PrimaryKey(
                    name = rs.getString("constraint_name"),
                    tableName = tableName,
                    schema = schemaName,
                    columns = columns,
                    comment = rs.getString("comment")
                )
            )
        }
        
        rs.close()
        stmt.close()
        return primaryKeys
    }
    
    private fun analyzeForeignKeys(conn: java.sql.Connection, schemaName: String, tableName: String): List<Constraint.ForeignKey> {
        // Use pg_constraint directly for more reliable foreign key information
        val query = """
            SELECT
                c.conname as constraint_name,
                string_agg(a.attname, ',' ORDER BY k.ordinality) as local_columns,
                string_agg(af.attname, ',' ORDER BY k.ordinality) as foreign_columns,
                nf.nspname as foreign_schema,
                tf.relname as foreign_table,
                CASE c.confdeltype
                    WHEN 'a' THEN 'NO_ACTION'
                    WHEN 'r' THEN 'RESTRICT'
                    WHEN 'c' THEN 'CASCADE'
                    WHEN 'n' THEN 'SET_NULL'
                    WHEN 'd' THEN 'SET_DEFAULT'
                    ELSE NULL
                END as delete_rule,
                CASE c.confupdtype
                    WHEN 'a' THEN 'NO_ACTION'
                    WHEN 'r' THEN 'RESTRICT'
                    WHEN 'c' THEN 'CASCADE'
                    WHEN 'n' THEN 'SET_NULL'
                    WHEN 'd' THEN 'SET_DEFAULT'
                    ELSE NULL
                END as update_rule,
                obj_description(c.oid, 'pg_constraint') as comment
            FROM pg_constraint c
            JOIN pg_class t ON t.oid = c.conrelid
            JOIN pg_namespace n ON n.oid = t.relnamespace
            JOIN pg_class tf ON tf.oid = c.confrelid
            JOIN pg_namespace nf ON nf.oid = tf.relnamespace
            JOIN LATERAL unnest(c.conkey) WITH ORDINALITY AS k(attnum, ordinality) ON true
            JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = k.attnum AND NOT a.attisdropped
            JOIN LATERAL unnest(c.confkey) WITH ORDINALITY AS fk(attnum, ordinality) ON fk.ordinality = k.ordinality
            JOIN pg_attribute af ON af.attrelid = c.confrelid AND af.attnum = fk.attnum AND NOT af.attisdropped
            WHERE n.nspname = ?
              AND t.relname = ?
              AND c.contype = 'f'
            GROUP BY c.oid, c.conname, nf.nspname, tf.relname, c.confdeltype, c.confupdtype
            ORDER BY c.conname
        """.trimIndent()
        
        val stmt = conn.prepareStatement(query)
        stmt.setString(1, schemaName)
        stmt.setString(2, tableName)
        val rs = stmt.executeQuery()
        
        val foreignKeys = mutableListOf<Constraint.ForeignKey>()
        while (rs.next()) {
            val constraintName = rs.getString("constraint_name")
            val localColumnsStr = rs.getString("local_columns")
            val foreignColumnsStr = rs.getString("foreign_columns")
            val localColumns = localColumnsStr?.split(",")?.map { it.trim() } ?: emptyList()
            val foreignColumns = foreignColumnsStr?.split(",")?.map { it.trim() } ?: emptyList()
            val foreignSchema = rs.getString("foreign_schema")
            val foreignTable = rs.getString("foreign_table")
            val deleteRuleStr = rs.getString("delete_rule")
            val updateRuleStr = rs.getString("update_rule")
            val comment = rs.getString("comment")
            
            foreignKeys.add(
                Constraint.ForeignKey(
                    name = constraintName,
                    tableName = tableName,
                    schema = schemaName,
                    columns = localColumns,
                    referencedTable = foreignTable,
                    referencedSchema = foreignSchema,
                    referencedColumns = foreignColumns,
                    onDelete = deleteRuleStr?.let { ForeignKeyAction.valueOf(it) },
                    onUpdate = updateRuleStr?.let { ForeignKeyAction.valueOf(it) },
                    comment = comment
                )
            )
        }
        
        rs.close()
        stmt.close()
        return foreignKeys
    }
    
    private fun analyzeUniqueConstraints(conn: java.sql.Connection, schemaName: String, tableName: String): List<Constraint.Unique> {
        val query = """
            SELECT
                tc.constraint_name,
                string_agg(kcu.column_name, ',' ORDER BY kcu.ordinal_position) as columns,
                obj_description(c.oid, 'pg_constraint') as comment
            FROM information_schema.table_constraints tc
            JOIN pg_constraint c ON c.conname = tc.constraint_name
            JOIN pg_class t ON t.relname = tc.table_name
            JOIN pg_namespace n ON n.oid = t.relnamespace AND n.nspname = tc.table_schema
            JOIN information_schema.key_column_usage kcu 
                ON kcu.constraint_name = tc.constraint_name
                AND kcu.table_schema = tc.table_schema
                AND kcu.table_name = tc.table_name
            WHERE tc.table_schema = ?
              AND tc.table_name = ?
              AND tc.constraint_type = 'UNIQUE'
            GROUP BY tc.constraint_name, c.oid
        """.trimIndent()
        
        val stmt = conn.prepareStatement(query)
        stmt.setString(1, schemaName)
        stmt.setString(2, tableName)
        val rs = stmt.executeQuery()
        
        val uniqueConstraints = mutableListOf<Constraint.Unique>()
        while (rs.next()) {
            val columns = rs.getString("columns").split(",").map { it.trim() }
            uniqueConstraints.add(
                Constraint.Unique(
                    name = rs.getString("constraint_name"),
                    tableName = tableName,
                    schema = schemaName,
                    columns = columns,
                    comment = rs.getString("comment")
                )
            )
        }
        
        rs.close()
        stmt.close()
        return uniqueConstraints
    }
    
    private fun analyzeCheckConstraints(conn: java.sql.Connection, schemaName: String, tableName: String): List<Constraint.Check> {
        val query = """
            SELECT
                tc.constraint_name,
                cc.check_clause as condition,
                obj_description(c.oid, 'pg_constraint') as comment
            FROM information_schema.table_constraints tc
            JOIN pg_constraint c ON c.conname = tc.constraint_name
            JOIN pg_class t ON t.relname = tc.table_name
            JOIN pg_namespace n ON n.oid = t.relnamespace AND n.nspname = tc.table_schema
            JOIN information_schema.check_constraints cc
                ON cc.constraint_name = tc.constraint_name
                AND cc.constraint_schema = tc.table_schema
            WHERE tc.table_schema = ?
              AND tc.table_name = ?
              AND tc.constraint_type = 'CHECK'
        """.trimIndent()
        
        val stmt = conn.prepareStatement(query)
        stmt.setString(1, schemaName)
        stmt.setString(2, tableName)
        val rs = stmt.executeQuery()
        
        val checkConstraints = mutableListOf<Constraint.Check>()
        while (rs.next()) {
            checkConstraints.add(
                Constraint.Check(
                    name = rs.getString("constraint_name"),
                    tableName = tableName,
                    schema = schemaName,
                    condition = rs.getString("condition"),
                    comment = rs.getString("comment")
                )
            )
        }
        
        rs.close()
        stmt.close()
        return checkConstraints
    }
}

