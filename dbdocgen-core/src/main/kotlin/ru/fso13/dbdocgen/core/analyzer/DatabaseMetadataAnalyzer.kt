package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.metadata.Schema
import ru.fso13.dbdocgen.core.metadata.Table
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.core.cache.MetadataCache
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.util.concurrent.atomic.AtomicInteger

/**
 * Main analyzer that coordinates all other analyzers.
 * Headless version: uses ProgressReporter (optional) instead of IntelliJ ProgressIndicator.
 */
class DatabaseMetadataAnalyzer(private val connection: DatabaseConnection) {
    
    private val schemaAnalyzer = SchemaAnalyzer(connection)
    private val tableAnalyzer = TableAnalyzer(connection)
    private val columnAnalyzer = ColumnAnalyzer(connection)
    private val constraintAnalyzer = ConstraintAnalyzer(connection)
    private val indexAnalyzer = IndexAnalyzer(connection)
    private val viewAnalyzer = ViewAnalyzer(connection)
    private val functionAnalyzer = FunctionAnalyzer(connection)
    private val triggerAnalyzer = TriggerAnalyzer(connection)
    private val sequenceAnalyzer = SequenceAnalyzer(connection)
    private val enumAnalyzer = EnumAnalyzer(connection)
    private val roleAnalyzer = RoleAnalyzer(connection)
    private val cache = MetadataCache.getInstance()
    
    fun analyzeDatabase(
        schemaFilter: List<String> = emptyList(),
        useCache: Boolean = true,
        progressReporter: ProgressReporter? = null,
        callback: AnalysisProgressCallback? = null
    ): DatabaseMetadata {
        DBDocGenLogger.info("Starting database analysis...")
        
        if (useCache) {
            val config = connection.getConfig()
            val cached = cache.get(config, schemaFilter)
            if (cached != null) {
                DBDocGenLogger.info("Using cached metadata for database: ${config.database}")
                return cached
            }
        }
        
        progressReporter?.text = "Checking cache..."
        
        return try {
            val config = connection.getConfig()
            progressReporter?.text = "Getting database information..."
            val (databaseName, serverVersion) = connection.getConnection().use { conn ->
                val dbName = conn.catalog ?: "unknown"
                val version = try { conn.metaData.databaseProductVersion } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to get server version", e)
                    null
                }
                Pair(dbName, version)
            }
            callback?.onDatabaseInfo(databaseName, serverVersion)
            
            progressReporter?.text = "Analyzing schemas..."
            val schemas = schemaAnalyzer.analyzeSchemas(schemaFilter)
            progressReporter?.fraction = 0.1
            callback?.onSchemasAnalyzed(schemas)
            
            progressReporter?.text = "Analyzing database objects..."
            val totalSchemas = schemas.size
            val completedSchemas = AtomicInteger(0)
            
            val schemasWithObjects = schemas.mapIndexed { index, schema ->
                progressReporter?.checkCanceled()
                DBDocGenLogger.debug("Analyzing schema: ${schema.name}")
                progressReporter?.text2 = "Schema ${index + 1}/$totalSchemas: ${schema.name}"
                analyzeSchemaIncremental(schema, progressReporter, completedSchemas, totalSchemas, callback)
            }
            
            progressReporter?.text = "Analyzing roles..."
            val roles = try {
                roleAnalyzer.analyzeRoles()
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze roles, continuing without roles", e)
                emptyList()
            }
            callback?.onRolesAnalyzed(roles)
            
            progressReporter?.fraction = 1.0
            progressReporter?.text = "Analysis completed"
            DBDocGenLogger.info("Database analysis completed successfully")
            
            val metadata = DatabaseMetadata(
                databaseName = databaseName,
                serverVersion = serverVersion,
                schemas = schemasWithObjects,
                roles = roles
            )
            if (useCache) {
                progressReporter?.text = "Storing in cache..."
                cache.put(config, metadata)
            }
            callback?.onAnalysisCompleted(metadata)
            metadata
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze database: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            progressReporter?.text = "Analysis failed: ${e.message}"
            callback?.onAnalysisFailed(e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    private fun analyzeSchemaIncremental(
        schema: Schema,
        progressReporter: ProgressReporter?,
        completedSchemas: AtomicInteger,
        totalSchemas: Int,
        callback: AnalysisProgressCallback?
    ): Schema {
        return try {
            progressReporter?.checkCanceled()
            progressReporter?.text2 = "Analyzing tables in schema ${schema.name}..."
            val tables = try {
                tableAnalyzer.analyzeTables(schema.name)
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze tables in schema ${schema.name}, continuing", e)
                emptyList()
            }
            callback?.onTablesAnalyzed(schema.name, tables)
            val tablesWithDetails = analyzeTablesSequential(schema.name, tables, progressReporter, callback)
            
            progressReporter?.text2 = "Analyzing views in schema ${schema.name}..."
            val views = try {
                viewAnalyzer.analyzeViews(schema.name)
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze views in schema ${schema.name}, continuing", e)
                emptyList()
            }
            callback?.onViewsAnalyzed(schema.name, views)
            
            progressReporter?.text2 = "Analyzing functions in schema ${schema.name}..."
            val functions = try {
                functionAnalyzer.analyzeFunctions(schema.name)
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze functions in schema ${schema.name}, continuing", e)
                emptyList()
            }
            callback?.onFunctionsAnalyzed(schema.name, functions)
            
            progressReporter?.text2 = "Analyzing sequences in schema ${schema.name}..."
            val sequences = try {
                sequenceAnalyzer.analyzeSequences(schema.name)
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze sequences in schema ${schema.name}, continuing", e)
                emptyList()
            }
            callback?.onSequencesAnalyzed(schema.name, sequences)
            
            progressReporter?.text2 = "Analyzing enum types in schema ${schema.name}..."
            val enums = try {
                enumAnalyzer.analyzeEnums(schema.name)
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze enum types in schema ${schema.name}, continuing", e)
                emptyList()
            }
            
            val completed = completedSchemas.incrementAndGet()
            progressReporter?.fraction = 0.1 + (0.8 * completed / totalSchemas)
            schema.copy(
                tables = tablesWithDetails,
                views = views,
                functions = functions,
                sequences = sequences,
                enums = enums
            )
        } catch (e: Exception) {
            DBDocGenLogger.error("Failed to analyze schema ${schema.name}", e)
            schema.copy(tables = emptyList(), views = emptyList(), functions = emptyList(), sequences = emptyList())
        }
    }
    
    private fun analyzeTablesSequential(
        schemaName: String,
        tables: List<Table>,
        progressReporter: ProgressReporter?,
        callback: AnalysisProgressCallback?
    ): List<Table> {
        if (tables.isEmpty()) return emptyList()
        val totalTables = tables.size
        return tables.mapIndexed { index, table ->
            try {
                progressReporter?.checkCanceled()
                progressReporter?.text2 = "Analyzing table ${index + 1}/$totalTables: ${table.name} in schema $schemaName"
                val columns = try {
                    progressReporter?.checkCanceled()
                    columnAnalyzer.analyzeColumns(schemaName, table.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze columns for table $schemaName.${table.name}", e)
                    emptyList()
                }
                val constraints = try {
                    progressReporter?.checkCanceled()
                    constraintAnalyzer.analyzeConstraints(schemaName, table.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze constraints for table $schemaName.${table.name}", e)
                    emptyList()
                }
                val indexes = try {
                    progressReporter?.checkCanceled()
                    indexAnalyzer.analyzeIndexes(schemaName, table.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze indexes for table $schemaName.${table.name}", e)
                    emptyList()
                }
                val triggers = try {
                    progressReporter?.checkCanceled()
                    triggerAnalyzer.analyzeTriggers(schemaName, table.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze triggers for table $schemaName.${table.name}", e)
                    emptyList()
                }
                val tableWithDetails = table.copy(
                    columns = columns,
                    constraints = constraints,
                    indexes = indexes,
                    triggers = triggers
                )
                callback?.onTableDetailsAnalyzed(schemaName, tableWithDetails)
                tableWithDetails
            } catch (e: Exception) {
                DBDocGenLogger.error("Failed to analyze table $schemaName.${table.name}", e)
                table.copy(columns = emptyList(), constraints = emptyList(), indexes = emptyList(), triggers = emptyList())
            }
        }
    }
    
    fun invalidateCache() {
        cache.invalidate(connection.getConfig())
    }
}
