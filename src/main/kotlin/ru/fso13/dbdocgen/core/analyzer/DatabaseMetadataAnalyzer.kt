package ru.fso13.dbdocgen.core.analyzer

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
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
 * Main analyzer that coordinates all other analyzers
 * Performs incremental sequential analysis with UI updates via callbacks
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
    
    
    /**
     * Analyze complete database structure with caching support
     * @param schemaFilter List of schema names to analyze (empty = all)
     * @param useCache Whether to use cache
     * @param progressIndicator Optional progress indicator for progress tracking
     * @param callback Optional callback for incremental progress updates
     */
    fun analyzeDatabase(
        schemaFilter: List<String> = emptyList(),
        useCache: Boolean = true,
        progressIndicator: ProgressIndicator? = null,
        callback: AnalysisProgressCallback? = null
    ): DatabaseMetadata {
        DBDocGenLogger.info("Starting database analysis...")
        
        // Try to get from cache first
        if (useCache) {
            val config = connection.getConfig()
            val cached = cache.get(config, schemaFilter)
            if (cached != null) {
                DBDocGenLogger.info("Using cached metadata for database: ${config.database}")
                return cached
            }
        }
        
        progressIndicator?.text = "Checking cache..."
        
        return try {
            val config = connection.getConfig()
            
            // Get database name and version
            progressIndicator?.text = "Getting database information..."
            val (databaseName, serverVersion) = connection.getConnection().use { conn ->
                val dbName = conn.catalog ?: "unknown"
                val version = try {
                    conn.metaData.databaseProductVersion
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to get server version", e)
                    null
                }
                Pair(dbName, version)
            }
            
            // Notify callback about database info
            callback?.onDatabaseInfo(databaseName, serverVersion)
            
            // Analyze schemas
            progressIndicator?.text = "Analyzing schemas..."
            val schemas = schemaAnalyzer.analyzeSchemas(schemaFilter)
            progressIndicator?.fraction = 0.1
            
            // Notify callback about schemas
            callback?.onSchemasAnalyzed(schemas)
            
            // For each schema, analyze objects incrementally
            progressIndicator?.text = "Analyzing database objects..."
            val totalSchemas = schemas.size
            val completedSchemas = AtomicInteger(0)
            
            val schemasWithObjects = schemas.mapIndexed { index, schema ->
                progressIndicator?.checkCanceled()
                DBDocGenLogger.debug("Analyzing schema: ${schema.name}")
                progressIndicator?.text2 = "Schema ${index + 1}/$totalSchemas: ${schema.name}"
                
                val schemaResult = analyzeSchemaIncremental(schema, progressIndicator, completedSchemas, totalSchemas, callback)
                
                schemaResult
            }
            
            // Analyze roles - sequential
            progressIndicator?.text = "Analyzing roles..."
            val roles = try {
                roleAnalyzer.analyzeRoles()
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze roles, continuing without roles", e)
                emptyList()
            }
            callback?.onRolesAnalyzed(roles)
            
            progressIndicator?.fraction = 1.0
            progressIndicator?.text = "Analysis completed"
            
            DBDocGenLogger.info("Database analysis completed successfully")
            
            val metadata = DatabaseMetadata(
                databaseName = databaseName,
                serverVersion = serverVersion,
                schemas = schemasWithObjects,
                roles = roles
            )
            
            // Store in cache
            if (useCache) {
                progressIndicator?.text = "Storing in cache..."
                cache.put(config, metadata)
            }
            
            // Notify callback about completion
            callback?.onAnalysisCompleted(metadata)
            
            metadata
        } catch (e: ProcessCanceledException) {
            // Don't log ProcessCanceledException - it's a control-flow exception
            progressIndicator?.text = "Analysis cancelled"
            callback?.onAnalysisFailed(e)
            throw e
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze database: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            progressIndicator?.text = "Analysis failed: ${e.message}"
            callback?.onAnalysisFailed(e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Analyze a single schema incrementally
     */
    private fun analyzeSchemaIncremental(
        schema: Schema,
        progressIndicator: ProgressIndicator?,
        completedSchemas: AtomicInteger,
        totalSchemas: Int,
        callback: AnalysisProgressCallback?
    ): Schema {
        return try {
            progressIndicator?.checkCanceled()
            
            // Step 1: Analyze tables (without details) - sequential
            progressIndicator?.text2 = "Analyzing tables in schema ${schema.name}..."
            val tables = try {
                tableAnalyzer.analyzeTables(schema.name)
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze tables in schema ${schema.name}, continuing", e)
                emptyList()
            }
            
            // Notify callback about tables (without details)
            callback?.onTablesAnalyzed(schema.name, tables)
            
            // Step 2: Analyze table details sequentially for each table
            val tablesWithDetails = analyzeTablesSequential(schema.name, tables, progressIndicator, callback)
            
            // Step 3: Analyze views - sequential
            progressIndicator?.text2 = "Analyzing views in schema ${schema.name}..."
            val views = try {
                viewAnalyzer.analyzeViews(schema.name)
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze views in schema ${schema.name}, continuing", e)
                emptyList()
            }
            callback?.onViewsAnalyzed(schema.name, views)
            
            // Step 4: Analyze functions - sequential
            progressIndicator?.text2 = "Analyzing functions in schema ${schema.name}..."
            val functions = try {
                functionAnalyzer.analyzeFunctions(schema.name)
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze functions in schema ${schema.name}, continuing", e)
                emptyList()
            }
            callback?.onFunctionsAnalyzed(schema.name, functions)
            
            // Step 5: Analyze sequences - sequential
            progressIndicator?.text2 = "Analyzing sequences in schema ${schema.name}..."
            val sequences = try {
                sequenceAnalyzer.analyzeSequences(schema.name)
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze sequences in schema ${schema.name}, continuing", e)
                emptyList()
            }
            callback?.onSequencesAnalyzed(schema.name, sequences)
            
            // Step 6: Analyze enum types - sequential
            progressIndicator?.text2 = "Analyzing enum types in schema ${schema.name}..."
            val enums = try {
                enumAnalyzer.analyzeEnums(schema.name)
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze enum types in schema ${schema.name}, continuing", e)
                emptyList()
            }
            
            // Update progress
            val completed = completedSchemas.incrementAndGet()
            progressIndicator?.fraction = 0.1 + (0.8 * completed / totalSchemas)
            
                schema.copy(
                    tables = tablesWithDetails,
                    views = views,
                    functions = functions,
                    sequences = sequences,
                    enums = enums
                )
        } catch (e: ProcessCanceledException) {
            throw e
        } catch (e: Exception) {
            DBDocGenLogger.error("Failed to analyze schema ${schema.name}", e)
            schema.copy(tables = emptyList(), views = emptyList(), functions = emptyList(), sequences = emptyList())
        }
    }
    
    /**
     * Analyze table details (columns, constraints, indexes, triggers) sequentially
     */
    private fun analyzeTablesSequential(
        schemaName: String,
        tables: List<Table>,
        progressIndicator: ProgressIndicator?,
        callback: AnalysisProgressCallback?
    ): List<Table> {
        if (tables.isEmpty()) {
            return emptyList()
        }
        
        val totalTables = tables.size
        
        return tables.mapIndexed { index, table ->
            try {
                progressIndicator?.checkCanceled()
                progressIndicator?.text2 = "Analyzing table ${index + 1}/$totalTables: ${table.name} in schema $schemaName"
                
                // Analyze columns, constraints, indexes, and triggers sequentially
                val columns = try {
                    progressIndicator?.checkCanceled()
                    columnAnalyzer.analyzeColumns(schemaName, table.name)
                } catch (e: ProcessCanceledException) {
                    throw e
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze columns for table $schemaName.${table.name}", e)
                    emptyList()
                }
                
                val constraints = try {
                    progressIndicator?.checkCanceled()
                    constraintAnalyzer.analyzeConstraints(schemaName, table.name)
                } catch (e: ProcessCanceledException) {
                    throw e
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze constraints for table $schemaName.${table.name}", e)
                    emptyList()
                }
                
                val indexes = try {
                    progressIndicator?.checkCanceled()
                    indexAnalyzer.analyzeIndexes(schemaName, table.name)
                } catch (e: ProcessCanceledException) {
                    throw e
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze indexes for table $schemaName.${table.name}", e)
                    emptyList()
                }
                
                val triggers = try {
                    progressIndicator?.checkCanceled()
                    triggerAnalyzer.analyzeTriggers(schemaName, table.name)
                } catch (e: ProcessCanceledException) {
                    throw e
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
                
                // Notify callback about table details
                callback?.onTableDetailsAnalyzed(schemaName, tableWithDetails)
                
                tableWithDetails
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: Exception) {
                DBDocGenLogger.error("Failed to analyze table $schemaName.${table.name}", e)
                table.copy(columns = emptyList(), constraints = emptyList(), indexes = emptyList(), triggers = emptyList())
            }
        }
    }
    
    /**
     * Invalidate cache for current connection
     */
    fun invalidateCache() {
        val config = connection.getConfig()
        cache.invalidate(config)
    }
    
}

