package ru.fso13.dbdocgen.generator.markdown

import ru.fso13.dbdocgen.core.metadata.*
import ru.fso13.dbdocgen.generator.GenerationOptions

/**
 * Utility class for generating Mermaid diagrams in Markdown format
 */
object MermaidDiagramGenerator {
    
    /**
     * Generate ER diagram in Mermaid format for a schema
     */
    fun generateErDiagram(
        schema: Schema,
        metadata: DatabaseMetadata,
        options: GenerationOptions
    ): String {
        val tables = schema.tables.filter {
            options.includeTables.isEmpty() || options.includeTables.contains(it.name)
        }
        
        if (tables.isEmpty()) {
            return ""
        }
        
        val builder = StringBuilder()
        builder.append("```mermaid\n")
        builder.append("erDiagram\n")
        
        // Generate entities (tables)
        tables.forEach { table ->
            generateTableEntity(builder, table, schema)
        }
        
        // Generate relationships (foreign keys)
        tables.forEach { table ->
            generateRelationships(builder, table, schema, metadata, options)
        }
        
        builder.append("```\n")
        return builder.toString()
    }
    
    /**
     * Generate ER diagram in Mermaid format for all schemas
     */
    fun generateErDiagramForDatabase(
        metadata: DatabaseMetadata,
        options: GenerationOptions
    ): String {
        val schemas = metadata.schemas.filter {
            options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name)
        }
        
        if (schemas.isEmpty()) {
            return ""
        }
        
        val builder = StringBuilder()
        builder.append("```mermaid\n")
        builder.append("erDiagram\n")
        
        // Generate entities (tables) from all schemas
        schemas.forEach { schema ->
            schema.tables
                .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
                .forEach { table ->
                    generateTableEntity(builder, table, schema)
                }
        }
        
        // Generate relationships (foreign keys) from all schemas
        schemas.forEach { schema ->
            schema.tables
                .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
                .forEach { table ->
                    generateRelationships(builder, table, schema, metadata, options)
                }
        }
        
        builder.append("```\n")
        return builder.toString()
    }
    
    /**
     * Generate ER diagram in Mermaid format for a single table and its relationships
     */
    fun generateErDiagramForTable(
        table: Table,
        schema: Schema,
        metadata: DatabaseMetadata,
        options: GenerationOptions
    ): String {
        val builder = StringBuilder()
        builder.append("```mermaid\n")
        builder.append("erDiagram\n")
        
        // Add the table itself
        generateTableEntity(builder, table, schema)
        
        // Find and add related tables (tables referenced by foreign keys, and tables that reference this table)
        val relatedTables = mutableSetOf<Pair<Schema, Table>>()
        
        // Tables referenced by this table's foreign keys
        table.constraints
            .filterIsInstance<Constraint.ForeignKey>()
            .forEach { fk ->
                val refSchema = metadata.schemas.find { it.name == fk.referencedSchema }
                val refTable = refSchema?.tables?.find { it.name == fk.referencedTable }
                if (refTable != null && refSchema != null) {
                    relatedTables.add(Pair(refSchema, refTable))
                }
            }
        
        // Tables that reference this table
        metadata.schemas.forEach { s ->
            s.tables.forEach { t ->
                t.constraints
                    .filterIsInstance<Constraint.ForeignKey>()
                    .forEach { fk ->
                        if (fk.referencedSchema == schema.name && fk.referencedTable == table.name) {
                            relatedTables.add(Pair(s, t))
                        }
                    }
            }
        }
        
        // Add related tables
        relatedTables.forEach { (s, t) ->
            generateTableEntity(builder, t, s)
        }
        
        // Generate relationships
        generateRelationships(builder, table, schema, metadata, options)
        
        // Generate relationships from related tables
        relatedTables.forEach { (s, t) ->
            generateRelationships(builder, t, s, metadata, options)
        }
        
        builder.append("```\n")
        return builder.toString()
    }
    
    private fun generateTableEntity(
        builder: StringBuilder,
        table: Table,
        schema: Schema
    ) {
        // Sanitize table name for Mermaid (replace spaces and special chars with underscore)
        val sanitizedTableName = table.name.replace(" ", "_").replace("-", "_")
        val sanitizedSchemaName = schema.name.replace(" ", "_").replace("-", "_")
        
        val tableName = if (sanitizedSchemaName == "public") {
            sanitizedTableName
        } else {
            "${sanitizedSchemaName}_${sanitizedTableName}"
        }
        
        // Find primary key constraints
        val pkConstraints = table.constraints.filterIsInstance<Constraint.PrimaryKey>()
        
        // Determine if PK is composite (more than one column)
        val isCompositePk = pkConstraints.any { it.columns.size > 1 }
        
        // Get all PK columns as a set
        val pkColumns = pkConstraints.flatMap { it.columns }.toSet()
        
        // Find unique constraints
        val uniqueConstraints = table.constraints.filterIsInstance<Constraint.Unique>()
        
        // Get all UNIQUE columns as a set (only single-column unique constraints)
        val uniqueColumns = uniqueConstraints
            .filter { it.columns.size == 1 }
            .flatMap { it.columns }
            .toSet()
        
        // Find foreign key constraints to identify FK columns
        val fkConstraints = table.constraints.filterIsInstance<Constraint.ForeignKey>()
        val fkColumns = fkConstraints.flatMap { it.columns }.toSet()
        
        // Add table comment if exists
        if (!table.comment.isNullOrBlank()) {
            builder.append("    %% ${table.comment}\n")
        }
        
        builder.append("    ${tableName} {\n")
        
        // Write columns
        // Mermaid ER diagram syntax: type columnName "label"
        // Mermaid supports: PK (Primary Key), FK (Foreign Key), UK (Unique Key)
        table.columns.forEach { column ->
            val isPk = pkColumns.contains(column.name)
            val isUnique = uniqueColumns.contains(column.name)
            val isFk = fkColumns.contains(column.name)
            val columnType = formatColumnType(column)
            
            // Mermaid only supports PK, FK, and UK as markers
            // Only add PK marker if PK is NOT composite (single column PK)
            val constraint = when {
                isPk && !isCompositePk -> " PK"
                isUnique -> " UK"
                isFk -> " FK"
                else -> ""
            }
            
            // Build comment with additional attributes (NOT NULL, default value, etc.)
            val commentParts = mutableListOf<String>()
            
            // Add original column comment if exists
            if (!column.comment.isNullOrBlank()) {
                val cleanComment = column.comment
                    .replace("\"", "\\\"")
                    .replace("\n", " ")
                    .replace("\r", " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                commentParts.add(cleanComment)
            }
            
            // Add NOT NULL to comment if applicable
            if (!column.isNullable && !isPk) { // PK is always NOT NULL, don't duplicate
                commentParts.add("NOT NULL")
            }
            
            // Add default value to comment if exists
            if (!column.defaultValue.isNullOrBlank()) {
                val defaultValue = column.defaultValue
                    .replace("\"", "\\\"")
                    .replace("\n", " ")
                    .replace("\r", " ")
                    .trim()
                commentParts.add("DEFAULT: $defaultValue")
            }
            
            // Combine comment parts
            val fullComment = if (commentParts.isNotEmpty()) {
                val combinedComment = commentParts.joinToString("; ")
                    .take(150) // Limit total comment length
                " \"$combinedComment\""
            } else {
                ""
            }
            
            // Escape special characters in column name and ensure no line breaks
            val columnName = column.name
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", " ")
                .trim()
            
            // Ensure column type doesn't have line breaks
            val cleanColumnType = columnType
                .replace("\n", " ")
                .replace("\r", " ")
                .trim()
            
            builder.append("        ${cleanColumnType} ${columnName}${constraint}${fullComment}\n")
        }
        
        builder.append("    }\n")
    }
    
    private fun generateRelationships(
        builder: StringBuilder,
        table: Table,
        schema: Schema,
        metadata: DatabaseMetadata,
        options: GenerationOptions
    ) {
        val fkConstraints = table.constraints
            .filterIsInstance<Constraint.ForeignKey>()
        
        fkConstraints.forEach { fk ->
            // Find referenced table
            val refSchema = metadata.schemas.find { it.name == fk.referencedSchema }
            val refTable = refSchema?.tables?.find { it.name == fk.referencedTable }
            
            if (refTable != null && 
                (options.includeTables.isEmpty() || 
                 (options.includeTables.contains(table.name) && options.includeTables.contains(refTable.name)))) {
                
                // Sanitize table names for Mermaid
                val fromTableName = table.name.replace(" ", "_").replace("-", "_")
                val fromSchemaName = schema.name.replace(" ", "_").replace("-", "_")
                val fromTable = if (fromSchemaName == "public") {
                    fromTableName
                } else {
                    "${fromSchemaName}_${fromTableName}"
                }
                
                val toTableName = fk.referencedTable.replace(" ", "_").replace("-", "_")
                val toSchemaName = fk.referencedSchema.replace(" ", "_").replace("-", "_")
                val toTable = if (toSchemaName == "public") {
                    toTableName
                } else {
                    "${toSchemaName}_${toTableName}"
                }
                
                // Mermaid ER diagram relationship syntax: Table1 ||--|| Table2 : "relationship label"
                // Using simplified format ||--|| for all relationships
                val relationshipLabel = fk.name ?: "references"
                builder.append("    ${fromTable} ||--|| ${toTable} : \"${relationshipLabel}\"\n")
            }
        }
    }
    
    private fun formatColumnType(column: Column): String {
        // Simplify data types for Mermaid
        var type = when {
            column.dataType.equals("character varying", ignoreCase = true) -> "varchar"
            column.dataType.equals("character", ignoreCase = true) -> "char"
            column.dataType.equals("double precision", ignoreCase = true) -> "float"
            column.dataType.equals("integer", ignoreCase = true) -> "int"
            column.dataType.equals("bigint", ignoreCase = true) -> "bigint"
            column.dataType.equals("smallint", ignoreCase = true) -> "smallint"
            column.dataType.equals("numeric", ignoreCase = true) -> "numeric"
            column.dataType.equals("decimal", ignoreCase = true) -> "decimal"
            column.dataType.equals("real", ignoreCase = true) -> "real"
            column.dataType.equals("boolean", ignoreCase = true) -> "boolean"
            column.dataType.equals("timestamp without time zone", ignoreCase = true) -> "timestamp"
            column.dataType.equals("timestamp with time zone", ignoreCase = true) -> "timestamptz"
            column.dataType.equals("date", ignoreCase = true) -> "date"
            column.dataType.equals("time", ignoreCase = true) -> "time"
            column.dataType.equals("text", ignoreCase = true) -> "text"
            column.dataType.equals("uuid", ignoreCase = true) -> "uuid"
            column.dataType.equals("jsonb", ignoreCase = true) -> "jsonb"
            column.dataType.equals("json", ignoreCase = true) -> "json"
            else -> column.dataType.lowercase()
        }
        
        // Add length/precision if applicable (but not for simplified types - varchar/char/int/bigint/smallint)
        if (type !in listOf("varchar", "char", "int", "bigint", "smallint")) {
            if (column.characterMaximumLength != null) {
                type += "(${column.characterMaximumLength})"
            } else if (column.numericPrecision != null) {
                if (column.numericScale != null) {
                    type += "(${column.numericPrecision},${column.numericScale})"
                } else {
                    type += "(${column.numericPrecision})"
                }
            }
        }
        
        return type
    }
}

