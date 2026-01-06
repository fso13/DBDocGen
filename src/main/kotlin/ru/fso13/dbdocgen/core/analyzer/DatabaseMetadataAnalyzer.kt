package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Main analyzer that coordinates all other analyzers
 */
class DatabaseMetadataAnalyzer(private val connection: DatabaseConnection) {
    
    private val schemaAnalyzer = SchemaAnalyzer(connection)
    private val tableAnalyzer = TableAnalyzer(connection)
    private val columnAnalyzer = ColumnAnalyzer(connection)
    private val constraintAnalyzer = ConstraintAnalyzer(connection)
    
    /**
     * Analyze complete database structure
     */
    fun analyzeDatabase(schemaFilter: List<String> = emptyList()): DatabaseMetadata {
        DBDocGenLogger.info("Starting database analysis...")
        
        return try {
            val conn = connection.getConnection()
            
            // Get database name and version
            val databaseName = conn.catalog ?: "unknown"
            val serverVersion = try {
                val meta = conn.metaData
                meta.databaseProductVersion
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to get server version", e)
                null
            }
            
            // Analyze schemas
            val schemas = schemaAnalyzer.analyzeSchemas(schemaFilter)
            
            // For each schema, analyze tables and columns
            val schemasWithTables = schemas.map { schema ->
                val tables = tableAnalyzer.analyzeTables(schema.name)
                
                // Analyze columns and constraints for each table
                val tablesWithColumns = tables.map { table ->
                    val columns = columnAnalyzer.analyzeColumns(schema.name, table.name)
                    val constraints = constraintAnalyzer.analyzeConstraints(schema.name, table.name)
                    table.copy(columns = columns, constraints = constraints)
                }
                
                schema.copy(tables = tablesWithColumns)
            }
            
            DBDocGenLogger.info("Database analysis completed successfully")
            
            DatabaseMetadata(
                databaseName = databaseName,
                serverVersion = serverVersion,
                schemas = schemasWithTables
            )
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze database: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
}

