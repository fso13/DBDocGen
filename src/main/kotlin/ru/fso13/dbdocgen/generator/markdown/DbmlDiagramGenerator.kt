package ru.fso13.dbdocgen.generator.markdown

import ru.fso13.dbdocgen.core.metadata.*
import ru.fso13.dbdocgen.generator.GenerationOptions

/**
 * Utility class for generating DBML (Database Markup Language) diagrams
 */
object DbmlDiagramGenerator {
    
    /**
     * Generate DBML diagram for a schema
     */
    fun generateDbml(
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
        val generatedTables = mutableSetOf<Pair<String, String>>() // Track generated tables (schema, table)
        
        // Generate all enum types from all schemas first
        metadata.schemas.forEach { s ->
            s.enums.forEach { enumType ->
                generateEnum(builder, enumType, s)
                builder.append("\n")
            }
        }
        
        // Add schema comment if exists
        if (!schema.comment.isNullOrBlank()) {
            builder.append("// Schema: ${schema.name}\n")
            builder.append("// ${schema.comment}\n\n")
        }
        
        // Generate tables
        tables.forEach { table ->
            generateTable(builder, table, schema, metadata)
            generatedTables.add(Pair(schema.name, table.name))
            builder.append("\n")
        }
        
        // Generate relationships (foreign keys) - this may add missing tables
        tables.forEach { table ->
            generateRelationships(builder, table, schema, metadata, options, generatedTables)
        }
        
        return builder.toString().trim()
    }
    
    /**
     * Generate DBML diagram for all schemas
     */
    fun generateDbmlForDatabase(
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
        
        // Generate all enum types from all schemas first
        schemas.forEach { schema ->
            schema.enums.forEach { enumType ->
                generateEnum(builder, enumType, schema)
                builder.append("\n")
            }
        }
        
        // Generate tables from all schemas
        schemas.forEach { schema ->
            if (!schema.comment.isNullOrBlank()) {
                builder.append("// Schema: ${schema.name}\n")
                builder.append("// ${schema.comment}\n\n")
            }
            
            schema.tables
                .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
                .forEach { table ->
                    generateTable(builder, table, schema, metadata)
                    builder.append("\n")
                }
        }
        
        val generatedTables = mutableSetOf<Pair<String, String>>() // Track generated tables (schema, table)
        
        // Mark all generated tables
        schemas.forEach { schema ->
            schema.tables
                .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
                .forEach { table ->
                    generatedTables.add(Pair(schema.name, table.name))
                }
        }
        
        // Generate relationships from all schemas
        schemas.forEach { schema ->
            schema.tables
                .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
                .forEach { table ->
                    generateRelationships(builder, table, schema, metadata, options, generatedTables)
                }
        }
        
        return builder.toString().trim()
    }
    
    /**
     * Generate DBML diagram for a single table and its relationships
     */
    fun generateDbmlForTable(
        table: Table,
        schema: Schema,
        metadata: DatabaseMetadata,
        options: GenerationOptions
    ): String {
        val builder = StringBuilder()
        val generatedTables = mutableSetOf<Pair<String, String>>() // Track generated tables (schema, table)
        
        // Generate all enum types from all schemas first
        metadata.schemas.forEach { s ->
            s.enums.forEach { enumType ->
                generateEnum(builder, enumType, s)
                builder.append("\n")
            }
        }
        
        // Add the table itself
        generateTable(builder, table, schema, metadata)
        generatedTables.add(Pair(schema.name, table.name))
        builder.append("\n")
        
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
            generateTable(builder, t, s, metadata)
            generatedTables.add(Pair(s.name, t.name))
            builder.append("\n")
        }
        
        // Generate relationships
        generateRelationships(builder, table, schema, metadata, options, generatedTables)
        
        // Generate relationships from related tables
        relatedTables.forEach { (s, t) ->
            generateRelationships(builder, t, s, metadata, options, generatedTables)
        }
        
        return builder.toString().trim()
    }
    
    private fun generateEnum(
        builder: StringBuilder,
        enumType: EnumType,
        schema: Schema
    ) {
        // Enum name with schema if not public
        val enumName = if (schema.name == "public") {
            enumType.name
        } else {
            "${schema.name}.${enumType.name}"
        }
        
        builder.append("enum ${enumName} {\n")
        
        // Add enum values (each value in quotes)
        enumType.values.forEach { value ->
            val escapedValue = escapeDbml(value)
            builder.append("    \"${escapedValue}\"\n")
        }
        
        builder.append("}\n")
    }
    
    private fun generateTable(
        builder: StringBuilder,
        table: Table,
        schema: Schema,
        metadata: DatabaseMetadata
    ) {
        // Table name with schema if not public
        val tableName = if (schema.name == "public") {
            "\"${escapeDbml(table.name)}\""
        } else {
            "\"${escapeDbml(schema.name)}.${escapeDbml(table.name)}\""
        }
        
        builder.append("Table ${tableName} {\n")
        
        // Add table comment if exists
        if (!table.comment.isNullOrBlank()) {
            val comment = escapeDbml(table.comment).replace("\n", " ")
            builder.append("    Note: '${comment}'\n")
        }
        
        // Find primary key constraints
        val pkConstraints = table.constraints.filterIsInstance<Constraint.PrimaryKey>()
        val pkColumns = pkConstraints.flatMap { it.columns }.toSet()
        
        // Find unique constraints
        val uniqueConstraints = table.constraints.filterIsInstance<Constraint.Unique>()
        
        // Get all UNIQUE columns as a set (only single-column unique constraints)
        val uniqueColumns = uniqueConstraints
            .filter { it.columns.size == 1 }
            .flatMap { it.columns }
            .toSet()
        
        // Write columns
        table.columns.forEach { column ->
            val isPk = pkColumns.contains(column.name)
            val isUnique = uniqueColumns.contains(column.name)
            
            // DBML column syntax: column_name type [pk, not null, unique, default: value, note: 'comment']
            builder.append("    \"${escapeDbml(column.name)}\" ${formatColumnType(column, schema, metadata)}")
            
            // Collect all constraints into a single block
            val constraints = mutableListOf<String>()
            
            if (isPk) {
                constraints.add("pk")
            }
            if (!column.isNullable) {
                constraints.add("not null")
            }
            if (isUnique && !isPk) {
                constraints.add("unique")
            }
            if (!column.defaultValue.isNullOrBlank()) {
                val defaultValue = escapeDbml(column.defaultValue)
                constraints.add("default: `${defaultValue}`")
            }
            if (!column.comment.isNullOrBlank()) {
                val comment = escapeDbml(column.comment).replace("\n", " ")
                constraints.add("note: '${comment}'")
            }
            
            // Add constraints block if there are any
            if (constraints.isNotEmpty()) {
                builder.append(" [${constraints.joinToString(", ")}]")
            }
            
            builder.append("\n")
        }
        
        builder.append("}")
    }
    
    /**
     * Generate minimal table definition with only columns required for foreign key relationship
     * If table exists in metadata, generate it fully; otherwise generate minimal version
     */
    private fun generateMinimalTable(
        builder: StringBuilder,
        fk: Constraint.ForeignKey,
        metadata: DatabaseMetadata,
        generatedTables: MutableSet<Pair<String, String>>
    ) {
        val refTableKey = Pair(fk.referencedSchema, fk.referencedTable)
        
        // Skip if already generated
        if (generatedTables.contains(refTableKey)) {
            return
        }
        
        // Try to find the table in metadata
        val refSchema = metadata.schemas.find { it.name == fk.referencedSchema }
        val refTable = refSchema?.tables?.find { it.name == fk.referencedTable }
        
        // If table exists in metadata, generate it fully
        if (refTable != null && refSchema != null) {
            generateTable(builder, refTable, refSchema, metadata)
            builder.append("\n")
            generatedTables.add(refTableKey)
            return
        }
        
        // Otherwise, generate minimal table with only required columns
        val tableName = if (fk.referencedSchema == "public") {
            "\"${escapeDbml(fk.referencedTable)}\""
        } else {
            "\"${escapeDbml(fk.referencedSchema)}.${escapeDbml(fk.referencedTable)}\""
        }
        
        builder.append("Table ${tableName} {\n")
        builder.append("    Note: 'Referenced table (minimal definition for foreign key relationship)'\n")
        
        // Generate only the columns that are referenced in the foreign key
        fk.referencedColumns.forEachIndexed { index, columnName ->
            // Default to bigint if column info is not available (most common for PK/FK)
            val columnType = "bigint"
            
            // Assume first column is primary key (common pattern)
            val isPk = index == 0
            
            builder.append("    \"${escapeDbml(columnName)}\" $columnType")
            
            val constraints = mutableListOf<String>()
            if (isPk) {
                constraints.add("pk")
            }
            constraints.add("not null")
            
            if (constraints.isNotEmpty()) {
                builder.append(" [${constraints.joinToString(", ")}]")
            }
            
            builder.append("\n")
        }
        
        builder.append("}\n\n")
        
        // Mark as generated
        generatedTables.add(refTableKey)
    }
    
    private fun generateRelationships(
        builder: StringBuilder,
        table: Table,
        schema: Schema,
        metadata: DatabaseMetadata,
        options: GenerationOptions,
        generatedTables: MutableSet<Pair<String, String>>
    ) {
        val fkConstraints = table.constraints
            .filterIsInstance<Constraint.ForeignKey>()
        
        fkConstraints.forEach { fk ->
            // Find referenced table
            val refSchema = metadata.schemas.find { it.name == fk.referencedSchema }
            val refTable = refSchema?.tables?.find { it.name == fk.referencedTable }
            
            // Check if table should be included based on options
            val shouldInclude = options.includeTables.isEmpty() || 
                               (options.includeTables.contains(table.name) && 
                                (refTable == null || options.includeTables.contains(refTable.name)))
            
            if (shouldInclude) {
                val refTableKey = Pair(fk.referencedSchema, fk.referencedTable)
                
                // If referenced table doesn't exist or hasn't been generated, create minimal table
                if (refTable == null || !generatedTables.contains(refTableKey)) {
                    // Generate minimal table with only required columns for the foreign key
                    generateMinimalTable(builder, fk, metadata, generatedTables)
                }
                
                // Table names with schema
                val fromTableName = if (schema.name == "public") {
                    "\"${escapeDbml(table.name)}\""
                } else {
                    "\"${escapeDbml(schema.name)}.${escapeDbml(table.name)}\""
                }
                
                val toTableName = if (fk.referencedSchema == "public") {
                    "\"${escapeDbml(fk.referencedTable)}\""
                } else {
                    "\"${escapeDbml(fk.referencedSchema)}.${escapeDbml(fk.referencedTable)}\""
                }
                
                // DBML relationship syntax: Ref: table1.column > table2.column [delete: cascade]
                builder.append("Ref: ${fromTableName}.")
                
                // Handle composite foreign keys
                if (fk.columns.size == 1) {
                    builder.append("\"${escapeDbml(fk.columns[0])}\" > ${toTableName}.\"${escapeDbml(fk.referencedColumns[0])}\"")
                } else {
                    // For composite keys, generate multiple references
                    fk.columns.zip(fk.referencedColumns).forEachIndexed { index, (col, refCol) ->
                        if (index > 0) {
                            builder.append("\nRef: ${fromTableName}.")
                        }
                        builder.append("\"${escapeDbml(col)}\" > ${toTableName}.\"${escapeDbml(refCol)}\"")
                    }
                }
                
                // Collect all relationship attributes into a single block
                val refAttributes = mutableListOf<String>()
                
                // Add delete action
                if (fk.onDelete != null) {
                    val action = when (fk.onDelete) {
                        ForeignKeyAction.CASCADE -> "cascade"
                        ForeignKeyAction.SET_NULL -> "set null"
                        ForeignKeyAction.SET_DEFAULT -> "set default"
                        ForeignKeyAction.RESTRICT -> "restrict"
                        ForeignKeyAction.NO_ACTION -> "no action"
                    }
                    refAttributes.add("delete: $action")
                }
                
                // Add update action
                if (fk.onUpdate != null) {
                    val action = when (fk.onUpdate) {
                        ForeignKeyAction.CASCADE -> "cascade"
                        ForeignKeyAction.SET_NULL -> "set null"
                        ForeignKeyAction.SET_DEFAULT -> "set default"
                        ForeignKeyAction.RESTRICT -> "restrict"
                        ForeignKeyAction.NO_ACTION -> "no action"
                    }
                    refAttributes.add("update: $action")
                }
                
                // Add attributes block if there are any
                if (refAttributes.isNotEmpty()) {
                    builder.append(" [${refAttributes.joinToString(", ")}]")
                }
                
                // Add relationship name if exists
                if (!fk.name.isNullOrBlank()) {
                    builder.append(" // ${escapeDbml(fk.name)}")
                }
                
                builder.append("\n")
            }
        }
    }
    
    private fun formatColumnType(column: Column, schema: Schema, metadata: DatabaseMetadata): String {
        // Check if this is an enum type by checking if it matches any enum in all schemas
        // First check if dataType contains schema prefix (format: schema.enum_name)
        val parts = column.dataType.split('.')
        if (parts.size == 2) {
            // This is likely an enum from another schema (e.g., jgproj.e_template_type)
            val enumSchema = metadata.schemas.find { it.name == parts[0] }
            val enumType = enumSchema?.enums?.find { it.name == parts[1] }
            if (enumType != null) {
                // Return just the enum name (without schema prefix)
                // as DBML typically uses enum names without schema prefix in column definitions
                return enumType.name
            }
        }
        
        // If no schema prefix or not found, check in current schema first
        var enumType = schema.enums.find { it.name == column.dataType }
        if (enumType != null) {
            // Return just the enum name (without schema prefix)
            return enumType.name
        }
        
        // If not found in current schema, search in all schemas
        for (s in metadata.schemas) {
            enumType = s.enums.find { it.name == column.dataType }
            if (enumType != null) {
                return enumType.name
            }
        }
        
        return formatColumnTypeRecursive(column.dataType, column, 0)
    }
    
    private fun formatColumnTypeRecursive(dataType: String, column: Column, depth: Int): String {
        // Prevent infinite recursion
        if (depth > 10) {
            return dataType.lowercase()
        }
        
        // Format data type for DBML
        var type = when {
            dataType.equals("character varying", ignoreCase = true) -> "varchar"
            dataType.equals("character", ignoreCase = true) -> "char"
            dataType.equals("double precision", ignoreCase = true) -> "double"
            dataType.equals("integer", ignoreCase = true) -> "int"
            dataType.equals("bigint", ignoreCase = true) -> "bigint"
            dataType.equals("smallint", ignoreCase = true) -> "smallint"
            dataType.equals("numeric", ignoreCase = true) -> "numeric"
            dataType.equals("decimal", ignoreCase = true) -> "decimal"
            dataType.equals("real", ignoreCase = true) -> "real"
            dataType.equals("boolean", ignoreCase = true) -> "bool"
            dataType.equals("timestamp without time zone", ignoreCase = true) -> "timestamp"
            dataType.equals("timestamp with time zone", ignoreCase = true) -> "timestamptz"
            dataType.equals("date", ignoreCase = true) -> "date"
            dataType.equals("time", ignoreCase = true) -> "time"
            dataType.equals("text", ignoreCase = true) -> "text"
            dataType.equals("uuid", ignoreCase = true) -> "uuid"
            dataType.equals("jsonb", ignoreCase = true) -> "jsonb"
            dataType.equals("json", ignoreCase = true) -> "json"
            dataType.startsWith("ARRAY", ignoreCase = true) -> {
                // Handle array types: ARRAY[type] -> type[]
                // Try to extract base type by removing ARRAY[ and ]
                var baseType = dataType
                    .replaceFirst(Regex("ARRAY\\s*\\[", RegexOption.IGNORE_CASE), "")
                    .trim()
                
                // Remove trailing ] if present
                if (baseType.endsWith("]")) {
                    baseType = baseType.dropLast(1).trim()
                }
                
                // If baseType is still empty or starts with ARRAY again, prevent recursion
                if (baseType.isEmpty() || baseType.startsWith("ARRAY", ignoreCase = true)) {
                    return dataType.lowercase()
                }
                
                val formattedBase = formatColumnTypeRecursive(baseType, column, depth + 1)
                "$formattedBase[]"
            }
            dataType.endsWith("[]") -> {
                // Handle PostgreSQL array notation: type[] -> type[]
                val baseType = dataType.dropLast(2).trim()
                if (baseType.isEmpty()) {
                    return dataType.lowercase()
                }
                val formattedBase = formatColumnTypeRecursive(baseType, column, depth + 1)
                "$formattedBase[]"
            }
            else -> dataType.lowercase()
        }
        
        // Add length/precision if applicable (only for base types, not arrays)
        if (!type.endsWith("[]")) {
            if (type in listOf("varchar", "char")) {
                if (column.characterMaximumLength != null) {
                    type += "(${column.characterMaximumLength})"
                } else if (type == "varchar") {
                    // PostgreSQL varchar without length is effectively text
                    type = "text"
                }
            } else if (type in listOf("numeric", "decimal")) {
                if (column.numericPrecision != null) {
                    if (column.numericScale != null) {
                        type += "(${column.numericPrecision},${column.numericScale})"
                    } else {
                        type += "(${column.numericPrecision})"
                    }
                }
            }
        }
        
        return type
    }
    
    private fun escapeDbml(text: String): String {
        // Escape special characters for DBML
        return text
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("'", "\\'")
            .replace("\n", " ")
            .replace("\r", " ")
            .trim()
    }
}