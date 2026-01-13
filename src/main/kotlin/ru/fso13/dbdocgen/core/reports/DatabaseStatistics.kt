package ru.fso13.dbdocgen.core.reports

/**
 * Database statistics report
 */
data class DatabaseStatistics(
    // General statistics
    val totalSchemas: Int,
    val totalTables: Int,
    val totalViews: Int,
    val totalFunctions: Int,
    val totalSequences: Int,
    val totalTriggers: Int,
    val totalIndexes: Int,
    val totalConstraints: Int,
    val totalForeignKeys: Int,
    val totalPrimaryKeys: Int,
    
    // Size statistics
    val totalDatabaseSize: Long? = null, // in bytes
    val averageTableSize: Long? = null,
    val largestTableSize: Long? = null,
    val largestTableName: String? = null,
    
    // Table statistics
    val tablesWithComments: Int,
    val tablesWithoutComments: Int,
    val tablesWithRowCount: Int,
    val averageColumnsPerTable: Double,
    val maxColumnsPerTable: Int,
    val maxColumnsTableName: String? = null,
    
    // Column statistics
    val totalColumns: Int,
    val nullableColumns: Int,
    val notNullColumns: Int,
    val columnsWithDefaults: Int,
    val columnsWithComments: Int,
    
    // Index statistics
    val uniqueIndexes: Int,
    val btreeIndexes: Int,
    val ginIndexes: Int,
    val gistIndexes: Int,
    val tablesWithoutIndexes: Int,
    val tablesWithoutPrimaryKeys: Int,
    
    // Naming statistics
    val tablesWithInconsistentNaming: Int,
    val columnsWithInconsistentNaming: Int,
    
    // Schema statistics
    val schemaStatistics: List<SchemaStatistics>
)

/**
 * Statistics for a specific schema
 */
data class SchemaStatistics(
    val schemaName: String,
    val tablesCount: Int,
    val viewsCount: Int,
    val functionsCount: Int,
    val sequencesCount: Int,
    val totalSize: Long? = null,
    val tablesWithComments: Int,
    val tablesWithoutPrimaryKeys: Int
)
