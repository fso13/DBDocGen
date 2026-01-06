package ru.fso13.dbdocgen.ui.details

import ru.fso13.dbdocgen.core.metadata.*

/**
 * Utility class for formatting SQL DDL statements
 */
object SqlFormatter {
    
    /**
     * Format CREATE TABLE statement
     */
    fun formatCreateTable(table: Table, schema: Schema): String {
        val sb = StringBuilder()
        
        // CREATE TABLE statement
        sb.append("CREATE TABLE ${quoteIdentifier(schema.name)}.${quoteIdentifier(table.name)} (\n")
        
        // Columns
        val columnDefs = table.columns.map { column ->
            formatColumn(column)
        }
        sb.append(columnDefs.joinToString(",\n") { "    $it" })
        
        // Primary key constraints (inline)
        val pkConstraints = table.constraints.filterIsInstance<Constraint.PrimaryKey>()
        if (pkConstraints.isNotEmpty()) {
            sb.append(",\n")
            pkConstraints.forEach { pk ->
                sb.append("    CONSTRAINT ${quoteIdentifier(pk.name)} PRIMARY KEY (${pk.columns.joinToString(", ") { quoteIdentifier(it) }})\n")
            }
        }
        
        sb.append("\n);\n")
        
        // Table comment
        if (table.comment != null) {
            sb.append("\nCOMMENT ON TABLE ${quoteIdentifier(schema.name)}.${quoteIdentifier(table.name)} IS ${quoteString(table.comment)};\n")
        }
        
        // Column comments
        table.columns.filter { it.comment != null }.forEach { column ->
            sb.append("\nCOMMENT ON COLUMN ${quoteIdentifier(schema.name)}.${quoteIdentifier(table.name)}.${quoteIdentifier(column.name)} IS ${quoteString(column.comment!!)};\n")
        }
        
        // Indexes
        if (table.indexes.isNotEmpty()) {
            sb.append("\n-- Indexes\n")
            table.indexes.forEach { index ->
                sb.append(formatIndex(index, schema.name))
                sb.append("\n")
            }
        }
        
        // Constraints (excluding primary keys which are already in CREATE TABLE)
        val otherConstraints = table.constraints.filter { it !is Constraint.PrimaryKey }
        if (otherConstraints.isNotEmpty()) {
            sb.append("\n-- Constraints\n")
            otherConstraints.forEach { constraint ->
                sb.append(formatConstraint(constraint, schema.name, table.name))
                sb.append("\n")
            }
        }
        
        return sb.toString()
    }
    
    private fun formatColumn(column: Column): String {
        val sb = StringBuilder()
        sb.append(quoteIdentifier(column.name))
        sb.append(" ")
        sb.append(formatDataType(column))
        
        if (!column.isNullable) {
            sb.append(" NOT NULL")
        }
        
        if (column.defaultValue != null) {
            sb.append(" DEFAULT ${column.defaultValue}")
        }
        
        return sb.toString()
    }
    
    private fun formatDataType(column: Column): String {
        val sb = StringBuilder(column.dataType)
        
        when {
            column.characterMaximumLength != null -> {
                sb.append("(${column.characterMaximumLength})")
            }
            column.numericPrecision != null -> {
                sb.append("(${column.numericPrecision}")
                if (column.numericScale != null) {
                    sb.append(",${column.numericScale}")
                }
                sb.append(")")
            }
        }
        
        return sb.toString()
    }
    
    private fun formatIndex(index: Index, schemaName: String): String {
        val sb = StringBuilder()
        
        if (index.isUnique) {
            sb.append("CREATE UNIQUE INDEX ")
        } else {
            sb.append("CREATE INDEX ")
        }
        
        sb.append(quoteIdentifier(index.name))
        sb.append(" ON ${quoteIdentifier(schemaName)}.${quoteIdentifier(index.tableName)} ")
        sb.append("USING ${index.indexType.name} (")
        
        val columnDefs = index.columns.map { col ->
            val colDef = StringBuilder(quoteIdentifier(col.columnName))
            if (col.sortOrder == SortOrder.DESC) {
                colDef.append(" DESC")
            }
            if (col.nullsOrder != null) {
                colDef.append(" NULLS ${col.nullsOrder.name}")
            }
            colDef.toString()
        }
        
        sb.append(columnDefs.joinToString(", "))
        sb.append(")")
        
        if (index.condition != null) {
            sb.append(" WHERE ${index.condition}")
        }
        
        sb.append(";")
        
        if (index.comment != null) {
            sb.append("\nCOMMENT ON INDEX ${quoteIdentifier(schemaName)}.${quoteIdentifier(index.name)} IS ${quoteString(index.comment)};")
        }
        
        return sb.toString()
    }
    
    private fun formatConstraint(constraint: Constraint, schemaName: String, tableName: String): String {
        val sb = StringBuilder()
        sb.append("ALTER TABLE ${quoteIdentifier(schemaName)}.${quoteIdentifier(tableName)} ")
        
        when (constraint) {
            is Constraint.ForeignKey -> {
                sb.append("ADD CONSTRAINT ${quoteIdentifier(constraint.name)} ")
                sb.append("FOREIGN KEY (${constraint.columns.joinToString(", ") { quoteIdentifier(it) }}) ")
                sb.append("REFERENCES ${quoteIdentifier(constraint.referencedSchema)}.${quoteIdentifier(constraint.referencedTable)} ")
                sb.append("(${constraint.referencedColumns.joinToString(", ") { quoteIdentifier(it) }})")
                
                if (constraint.onDelete != null) {
                    sb.append(" ON DELETE ${constraint.onDelete.name}")
                }
                if (constraint.onUpdate != null) {
                    sb.append(" ON UPDATE ${constraint.onUpdate.name}")
                }
            }
            is Constraint.Unique -> {
                sb.append("ADD CONSTRAINT ${quoteIdentifier(constraint.name)} ")
                sb.append("UNIQUE (${constraint.columns.joinToString(", ") { quoteIdentifier(it) }})")
            }
            is Constraint.Check -> {
                sb.append("ADD CONSTRAINT ${quoteIdentifier(constraint.name)} ")
                sb.append("CHECK (${constraint.condition})")
            }
            is Constraint.PrimaryKey -> {
                // Already handled in CREATE TABLE
                return ""
            }
        }
        
        sb.append(";")
        
        if (constraint.comment != null) {
            sb.append("\nCOMMENT ON CONSTRAINT ${quoteIdentifier(constraint.name)} ON ${quoteIdentifier(schemaName)}.${quoteIdentifier(tableName)} IS ${quoteString(
                constraint.comment!!
            )};")
        }
        
        return sb.toString()
    }
    
    private fun quoteIdentifier(identifier: String): String {
        // PostgreSQL identifiers are case-sensitive when quoted
        // Quote if contains special characters or is a reserved word
        if (identifier.matches(Regex("^[a-z_][a-z0-9_]*$", RegexOption.IGNORE_CASE))) {
            return identifier
        }
        return "\"${identifier.replace("\"", "\"\"")}\""
    }
    
    private fun quoteString(str: String): String {
        return "'${str.replace("'", "''")}'"
    }
}

