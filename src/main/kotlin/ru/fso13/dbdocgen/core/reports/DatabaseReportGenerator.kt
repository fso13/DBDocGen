package ru.fso13.dbdocgen.core.reports

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.metadata.Schema
import ru.fso13.dbdocgen.core.metadata.Table
import ru.fso13.dbdocgen.core.metadata.Column
import ru.fso13.dbdocgen.core.metadata.Index
import ru.fso13.dbdocgen.core.metadata.Constraint
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.util.regex.Pattern

/**
 * Generator for database reports including statistics, issues, and naming convention analysis
 */
class DatabaseReportGenerator(private val metadata: DatabaseMetadata) {
    
    /**
     * Generate comprehensive database statistics
     */
    fun generateStatistics(): DatabaseStatistics {
        DBDocGenLogger.info("Generating database statistics...")
        
        val allTables = metadata.schemas.flatMap { it.tables }
        val allViews = metadata.schemas.flatMap { it.views }
        val allFunctions = metadata.schemas.flatMap { it.functions }
        val allSequences = metadata.schemas.flatMap { it.sequences }
        val allTriggers = allTables.flatMap { it.triggers }
        val allIndexes = allTables.flatMap { it.indexes }
        val allColumns = allTables.flatMap { it.columns }
        val allConstraints = allTables.flatMap { it.constraints }
        
        val foreignKeys = allConstraints.filterIsInstance<Constraint.ForeignKey>()
        val primaryKeys = allConstraints.filterIsInstance<Constraint.PrimaryKey>()
        
        // Size statistics
        val tableSizes = allTables.mapNotNull { it.totalSize }
        val totalDatabaseSize = tableSizes.sumOrNull()
        val averageTableSize = if (tableSizes.isNotEmpty()) tableSizes.average().toLong() else null
        val largestTableEntry = allTables.maxByOrNull { it.totalSize ?: 0L }
        val largestTableSize = largestTableEntry?.totalSize
        val largestTableName = largestTableEntry?.let { "${it.schema}.${it.name}" }
        
        // Table statistics
        val tablesWithComments = allTables.count { it.comment != null && it.comment.isNotBlank() }
        val tablesWithoutComments = allTables.size - tablesWithComments
        val tablesWithRowCount = allTables.count { it.rowCount != null }
        val columnsPerTable = allTables.map { it.columns.size }
        val averageColumnsPerTable = if (columnsPerTable.isNotEmpty()) columnsPerTable.average() else 0.0
        val maxColumnsPerTable = columnsPerTable.maxOrNull() ?: 0
        val maxColumnsTable = allTables.maxByOrNull { it.columns.size }
        val maxColumnsTableName = maxColumnsTable?.let { "${it.schema}.${it.name}" }
        
        // Column statistics
        val totalColumns = allColumns.size
        val nullableColumns = allColumns.count { it.isNullable }
        val notNullColumns = totalColumns - nullableColumns
        val columnsWithDefaults = allColumns.count { it.defaultValue != null }
        val columnsWithComments = allColumns.count { it.comment != null && it.comment.isNotBlank() }
        
        // Index statistics
        val uniqueIndexes = allIndexes.count { it.isUnique }
        val btreeIndexes = allIndexes.count { it.indexType == ru.fso13.dbdocgen.core.metadata.IndexType.BTREE }
        val ginIndexes = allIndexes.count { it.indexType == ru.fso13.dbdocgen.core.metadata.IndexType.GIN }
        val gistIndexes = allIndexes.count { it.indexType == ru.fso13.dbdocgen.core.metadata.IndexType.GIST }
        val tablesWithoutIndexes = allTables.count { it.indexes.isEmpty() }
        val tablesWithoutPrimaryKeys = allTables.count { 
            it.constraints.none { c -> c is Constraint.PrimaryKey } 
        }
        
        // Naming consistency (basic check)
        val tablesWithInconsistentNaming = allTables.count { 
            !isSnakeCase(it.name) && !isCamelCase(it.name) 
        }
        val columnsWithInconsistentNaming = allColumns.count { 
            !isSnakeCase(it.name) && !isCamelCase(it.name) 
        }
        
        // Schema statistics
        val schemaStatistics = metadata.schemas.map { schema ->
            val schemaTables = schema.tables
            val schemaTableSizes = schemaTables.mapNotNull { it.totalSize }
            SchemaStatistics(
                schemaName = schema.name,
                tablesCount = schemaTables.size,
                viewsCount = schema.views.size,
                functionsCount = schema.functions.size,
                sequencesCount = schema.sequences.size,
                totalSize = schemaTableSizes.sumOrNull(),
                tablesWithComments = schemaTables.count { it.comment != null && it.comment.isNotBlank() },
                tablesWithoutPrimaryKeys = schemaTables.count { 
                    it.constraints.none { c -> c is Constraint.PrimaryKey } 
                }
            )
        }
        
        return DatabaseStatistics(
            totalSchemas = metadata.schemas.size,
            totalTables = allTables.size,
            totalViews = allViews.size,
            totalFunctions = allFunctions.size,
            totalSequences = allSequences.size,
            totalTriggers = allTriggers.size,
            totalIndexes = allIndexes.size,
            totalConstraints = allConstraints.size,
            totalForeignKeys = foreignKeys.size,
            totalPrimaryKeys = primaryKeys.size,
            totalDatabaseSize = totalDatabaseSize,
            averageTableSize = averageTableSize,
            largestTableSize = largestTableSize,
            largestTableName = largestTableName,
            tablesWithComments = tablesWithComments,
            tablesWithoutComments = tablesWithoutComments,
            tablesWithRowCount = tablesWithRowCount,
            averageColumnsPerTable = averageColumnsPerTable,
            maxColumnsPerTable = maxColumnsPerTable,
            maxColumnsTableName = maxColumnsTableName,
            totalColumns = totalColumns,
            nullableColumns = nullableColumns,
            notNullColumns = notNullColumns,
            columnsWithDefaults = columnsWithDefaults,
            columnsWithComments = columnsWithComments,
            uniqueIndexes = uniqueIndexes,
            btreeIndexes = btreeIndexes,
            ginIndexes = ginIndexes,
            gistIndexes = gistIndexes,
            tablesWithoutIndexes = tablesWithoutIndexes,
            tablesWithoutPrimaryKeys = tablesWithoutPrimaryKeys,
            tablesWithInconsistentNaming = tablesWithInconsistentNaming,
            columnsWithInconsistentNaming = columnsWithInconsistentNaming,
            schemaStatistics = schemaStatistics
        )
    }
    
    /**
     * Identify database issues and problems
     */
    fun identifyIssues(): List<DatabaseIssue> {
        DBDocGenLogger.info("Identifying database issues...")
        val issues = mutableListOf<DatabaseIssue>()
        
        val allTables = metadata.schemas.flatMap { it.tables }
        val allColumns = allTables.flatMap { it.columns }
        
        // Tables without primary keys
        allTables.forEach { table ->
            val hasPrimaryKey = table.constraints.any { it is Constraint.PrimaryKey }
            if (!hasPrimaryKey) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.WARNING,
                    category = IssueCategory.DATA_INTEGRITY,
                    title = "Table without Primary Key",
                    description = "Table '${table.name}' in schema '${table.schema}' does not have a primary key.",
                    affectedObject = "${table.schema}.${table.name}",
                    recommendation = "Consider adding a primary key to ensure data integrity and enable efficient joins.",
                    objectType = "TABLE"
                ))
            }
        }
        
        // Tables without indexes
        allTables.forEach { table ->
            if (table.indexes.isEmpty() && table.constraints.none { it is Constraint.PrimaryKey }) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.WARNING,
                    category = IssueCategory.PERFORMANCE,
                    title = "Table without Indexes",
                    description = "Table '${table.name}' in schema '${table.schema}' has no indexes or primary key.",
                    affectedObject = "${table.schema}.${table.name}",
                    recommendation = "Consider adding indexes on frequently queried columns to improve query performance.",
                    objectType = "TABLE"
                ))
            }
        }
        
        // Tables without comments
        allTables.forEach { table ->
            if (table.comment == null || table.comment.isBlank()) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.INFO,
                    category = IssueCategory.DOCUMENTATION,
                    title = "Table without Comment",
                    description = "Table '${table.name}' in schema '${table.schema}' does not have a comment.",
                    affectedObject = "${table.schema}.${table.name}",
                    recommendation = "Add a comment to describe the purpose and content of the table.",
                    objectType = "TABLE"
                ))
            }
        }
        
        // Large tables without indexes
        allTables.forEach { table ->
            val size = table.totalSize ?: 0L
            if (size > 100_000_000L && table.indexes.isEmpty() && table.constraints.none { it is Constraint.PrimaryKey }) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.ERROR,
                    category = IssueCategory.PERFORMANCE,
                    title = "Large Table without Indexes",
                    description = "Table '${table.name}' in schema '${table.schema}' is large (>100MB) but has no indexes.",
                    affectedObject = "${table.schema}.${table.name}",
                    recommendation = "Add indexes to improve query performance on this large table.",
                    objectType = "TABLE"
                ))
            }
        }
        
        // Columns without NOT NULL constraints that should have them
        allColumns.forEach { column ->
            if (column.isNullable && column.defaultValue == null && 
                (column.name.lowercase().contains("id") || column.name.lowercase().contains("key"))) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.INFO,
                    category = IssueCategory.DATA_INTEGRITY,
                    title = "Potentially Nullable Key Column",
                    description = "Column '${column.name}' in table '${column.schema}.${column.tableName}' appears to be a key column but is nullable.",
                    affectedObject = "${column.schema}.${column.tableName}.${column.name}",
                    recommendation = "Consider making this column NOT NULL if it should always have a value.",
                    objectType = "COLUMN"
                ))
            }
        }
        
        // Foreign keys without indexes
        allTables.forEach { table ->
            table.constraints.filterIsInstance<Constraint.ForeignKey>().forEach { fk ->
                val hasIndexOnFk = table.indexes.any { index ->
                    index.columns.any { it.columnName in fk.columns }
                }
                if (!hasIndexOnFk) {
                    issues.add(DatabaseIssue(
                        severity = IssueSeverity.WARNING,
                        category = IssueCategory.PERFORMANCE,
                        title = "Foreign Key without Index",
                        description = "Foreign key '${fk.name}' in table '${table.schema}.${table.name}' does not have an index on the foreign key columns.",
                        affectedObject = "${table.schema}.${table.name}",
                        recommendation = "Consider adding an index on foreign key columns to improve join performance.",
                        objectType = "CONSTRAINT"
                    ))
                }
            }
        }
        
        // Tables with many columns
        allTables.forEach { table ->
            if (table.columns.size > 30) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.INFO,
                    category = IssueCategory.DESIGN,
                    title = "Table with Many Columns",
                    description = "Table '${table.name}' in schema '${table.schema}' has ${table.columns.size} columns, which may indicate design issues.",
                    affectedObject = "${table.schema}.${table.name}",
                    recommendation = "Consider normalizing the table or splitting it into related tables.",
                    objectType = "TABLE"
                ))
            }
        }
        
        // Naming convention issues
        allTables.forEach { table ->
            if (!isSnakeCase(table.name) && !isCamelCase(table.name)) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.INFO,
                    category = IssueCategory.NAMING_CONVENTIONS,
                    title = "Inconsistent Table Naming",
                    description = "Table '${table.name}' in schema '${table.schema}' does not follow standard naming conventions (snake_case or camelCase).",
                    affectedObject = "${table.schema}.${table.name}",
                    recommendation = "Consider renaming to follow consistent naming conventions (preferably snake_case for PostgreSQL).",
                    objectType = "TABLE"
                ))
            }
        }
        
        allColumns.forEach { column ->
            if (!isSnakeCase(column.name) && !isCamelCase(column.name)) {
                issues.add(DatabaseIssue(
                    severity = IssueSeverity.INFO,
                    category = IssueCategory.NAMING_CONVENTIONS,
                    title = "Inconsistent Column Naming",
                    description = "Column '${column.name}' in table '${column.schema}.${column.tableName}' does not follow standard naming conventions.",
                    affectedObject = "${column.schema}.${column.tableName}.${column.name}",
                    recommendation = "Consider renaming to follow consistent naming conventions (preferably snake_case for PostgreSQL).",
                    objectType = "COLUMN"
                ))
            }
        }
        
        return issues
    }
    
    /**
     * Analyze naming conventions
     */
    fun analyzeNamingConventions(): NamingConventionAnalysis {
        DBDocGenLogger.info("Analyzing naming conventions...")
        
        val allTables = metadata.schemas.flatMap { it.tables }
        val allColumns = allTables.flatMap { it.columns }
        val allIndexes = allTables.flatMap { it.indexes }
        val allConstraints = allTables.flatMap { it.constraints }
        
        // Analyze table naming
        val tableIssues = mutableListOf<NamingIssue>()
        allTables.forEach { table ->
            val isConsistent = isSnakeCase(table.name) || isCamelCase(table.name)
            if (!isConsistent) {
                val suggestion = toSnakeCase(table.name)
                tableIssues.add(NamingIssue(
                    objectType = "TABLE",
                    objectName = table.name,
                    fullPath = "${table.schema}.${table.name}",
                    issue = "Does not follow standard naming conventions (snake_case or camelCase)",
                    suggestion = if (suggestion != table.name) suggestion else null
                ))
            }
        }
        val tableNamingScore = if (allTables.isNotEmpty()) {
            (allTables.size - tableIssues.size).toDouble() / allTables.size
        } else {
            1.0
        }
        
        // Analyze column naming
        val columnIssues = mutableListOf<NamingIssue>()
        allColumns.forEach { column ->
            val isConsistent = isSnakeCase(column.name) || isCamelCase(column.name)
            if (!isConsistent) {
                val suggestion = toSnakeCase(column.name)
                columnIssues.add(NamingIssue(
                    objectType = "COLUMN",
                    objectName = column.name,
                    fullPath = "${column.schema}.${column.tableName}.${column.name}",
                    issue = "Does not follow standard naming conventions",
                    suggestion = if (suggestion != column.name) suggestion else null
                ))
            }
        }
        val columnNamingScore = if (allColumns.isNotEmpty()) {
            (allColumns.size - columnIssues.size).toDouble() / allColumns.size
        } else {
            1.0
        }
        
        // Analyze index naming
        val indexIssues = mutableListOf<NamingIssue>()
        allIndexes.forEach { index ->
            val isConsistent = isSnakeCase(index.name) || isCamelCase(index.name)
            if (!isConsistent && !index.name.startsWith("pg_")) {
                val suggestion = toSnakeCase(index.name)
                indexIssues.add(NamingIssue(
                    objectType = "INDEX",
                    objectName = index.name,
                    fullPath = "${index.schema}.${index.tableName}.${index.name}",
                    issue = "Does not follow standard naming conventions",
                    suggestion = if (suggestion != index.name) suggestion else null
                ))
            }
        }
        val indexNamingScore = if (allIndexes.isNotEmpty()) {
            (allIndexes.count { !it.name.startsWith("pg_") } - indexIssues.size).toDouble() / 
                    allIndexes.count { !it.name.startsWith("pg_") }.coerceAtLeast(1)
        } else {
            1.0
        }
        
        // Analyze constraint naming
        val constraintIssues = mutableListOf<NamingIssue>()
        allConstraints.forEach { constraint ->
            val isConsistent = isSnakeCase(constraint.name) || isCamelCase(constraint.name)
            if (!isConsistent && !constraint.name.startsWith("pg_")) {
                val suggestion = toSnakeCase(constraint.name)
                constraintIssues.add(NamingIssue(
                    objectType = "CONSTRAINT",
                    objectName = constraint.name,
                    fullPath = "${constraint.schema}.${constraint.tableName}.${constraint.name}",
                    issue = "Does not follow standard naming conventions",
                    suggestion = if (suggestion != constraint.name) suggestion else null
                ))
            }
        }
        val constraintNamingScore = if (allConstraints.isNotEmpty()) {
            (allConstraints.count { !it.name.startsWith("pg_") } - constraintIssues.size).toDouble() / 
                    allConstraints.count { !it.name.startsWith("pg_") }.coerceAtLeast(1)
        } else {
            1.0
        }
        
        // Detect common patterns
        val detectedPatterns = mutableListOf<String>()
        val tableNamingPatterns = allTables.groupingBy { detectPattern(it.name) }.eachCount()
        val commonTablePattern = tableNamingPatterns.maxByOrNull { it.value }?.key
        if (commonTablePattern != null && commonTablePattern != "unknown") {
            detectedPatterns.add("Table naming: $commonTablePattern")
        }
        
        val columnNamingPatterns = allColumns.groupingBy { detectPattern(it.name) }.eachCount()
        val commonColumnPattern = columnNamingPatterns.maxByOrNull { it.value }?.key
        if (commonColumnPattern != null && commonColumnPattern != "unknown") {
            detectedPatterns.add("Column naming: $commonColumnPattern")
        }
        
        // Calculate overall score
        val totalObjects = allTables.size + allColumns.size + allIndexes.size + allConstraints.size
        val consistentObjects = (allTables.size - tableIssues.size) + 
                (allColumns.size - columnIssues.size) + 
                (allIndexes.size - indexIssues.size) + 
                (allConstraints.size - constraintIssues.size)
        val overallScore = if (totalObjects > 0) {
            consistentObjects.toDouble() / totalObjects
        } else {
            1.0
        }
        
        // Generate recommendations
        val recommendations = mutableListOf<String>()
        if (tableNamingScore < 0.8) {
            recommendations.add("Consider standardizing table names to snake_case convention (recommended for PostgreSQL)")
        }
        if (columnNamingScore < 0.8) {
            recommendations.add("Consider standardizing column names to snake_case convention")
        }
        if (overallScore < 0.7) {
            recommendations.add("Overall naming consistency is low. Establish and enforce a naming convention across the database")
        }
        if (detectedPatterns.isEmpty()) {
            recommendations.add("No consistent naming pattern detected. Consider establishing a naming standard")
        }
        
        return NamingConventionAnalysis(
            overallScore = overallScore,
            totalObjectsAnalyzed = totalObjects,
            consistentObjects = consistentObjects,
            inconsistentObjects = totalObjects - consistentObjects,
            tableNamingIssues = tableIssues,
            tableNamingScore = tableNamingScore,
            columnNamingIssues = columnIssues,
            columnNamingScore = columnNamingScore,
            indexNamingIssues = indexIssues,
            indexNamingScore = indexNamingScore,
            constraintNamingIssues = constraintIssues,
            constraintNamingScore = constraintNamingScore,
            detectedPatterns = detectedPatterns,
            recommendations = recommendations
        )
    }
    
    // Helper functions for naming convention checks
    
    private fun isSnakeCase(name: String): Boolean {
        if (name.isEmpty()) return false
        return Pattern.matches("^[a-z][a-z0-9_]*$", name.lowercase())
    }
    
    private fun isCamelCase(name: String): Boolean {
        if (name.isEmpty()) return false
        // Must start with lowercase, contain only letters and numbers
        return Pattern.matches("^[a-z][a-zA-Z0-9]*$", name) && name.any { it.isUpperCase() }
    }
    
    private fun toSnakeCase(name: String): String {
        // Convert camelCase or PascalCase to snake_case
        return name.replace(Regex("([a-z])([A-Z])"), "$1_$2")
                .replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1_$2")
                .lowercase()
    }
    
    private fun detectPattern(name: String): String {
        return when {
            isSnakeCase(name) -> "snake_case"
            isCamelCase(name) -> "camelCase"
            name.matches(Regex("^[A-Z][a-zA-Z0-9]*$")) -> "PascalCase"
            name.matches(Regex("^[a-z][a-zA-Z0-9]*$")) -> "camelCase"
            else -> "unknown"
        }
    }
    
    private fun List<Long>.sumOrNull(): Long? {
        return if (isEmpty()) null else sum()
    }
}
