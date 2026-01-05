package ru.fso13.pgdocgen.generator.markdown

import ru.fso13.pgdocgen.core.metadata.*
import ru.fso13.pgdocgen.generator.GenerationOptions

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
        
        // Find primary key columns
        val pkColumns = table.constraints
            .filterIsInstance<Constraint.PrimaryKey>()
            .flatMap { it.columns }
            .toSet()
        
        builder.append("    ${tableName} {\n")
        
        // Write columns
        // Mermaid ER diagram syntax: type columnName "label"
        table.columns.forEach { column ->
            val isPk = pkColumns.contains(column.name)
            val columnType = formatColumnType(column)
            val pkMarker = if (isPk) " PK" else ""
            val nullable = if (!column.isNullable) " NOT NULL" else ""
            
            // Escape special characters in column name
            val columnName = column.name.replace("\"", "\\\"")
            builder.append("        ${columnType} ${columnName}${pkMarker}${nullable}\n")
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
                
                // Mermaid ER diagram relationship syntax: Table1 ||--o{ Table2 : "relationship label"
                // ||--o{ means one-to-many (one on left, many on right)
                builder.append("    ${fromTable} ||--o{ ${toTable} : \"${fk.name}\"\n")
            }
        }
    }
    
    private fun formatColumnType(column: Column): String {
        var type = column.dataType
        if (column.characterMaximumLength != null) {
            type += "(${column.characterMaximumLength})"
        } else if (column.numericPrecision != null) {
            if (column.numericScale != null) {
                type += "(${column.numericPrecision},${column.numericScale})"
            } else {
                type += "(${column.numericPrecision})"
            }
        }
        return type
    }
}

