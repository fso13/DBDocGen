package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.core.cache.MetadataCache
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
    private val indexAnalyzer = IndexAnalyzer(connection)
    private val viewAnalyzer = ViewAnalyzer(connection)
    private val functionAnalyzer = FunctionAnalyzer(connection)
    private val triggerAnalyzer = TriggerAnalyzer(connection)
    private val sequenceAnalyzer = SequenceAnalyzer(connection)
    private val roleAnalyzer = RoleAnalyzer(connection)
    private val cache = MetadataCache.getInstance()
    
    /**
     * Analyze complete database structure with caching support
     */
    fun analyzeDatabase(schemaFilter: List<String> = emptyList(), useCache: Boolean = true): DatabaseMetadata {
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
        
        return try {
            val conn = connection.getConnection()
            val config = connection.getConfig()
            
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
            
            // Analyze roles (database-level, not schema-specific)
            val roles = try {
                roleAnalyzer.analyzeRoles()
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to analyze roles, continuing without roles", e)
                emptyList()
            }
            
            // For each schema, analyze all objects
            val schemasWithObjects = schemas.map { schema ->
                DBDocGenLogger.debug("Analyzing schema: ${schema.name}")
                
                // Analyze tables
                val tables = try {
                    tableAnalyzer.analyzeTables(schema.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze tables in schema ${schema.name}, continuing", e)
                    emptyList()
                }
                
                // Analyze columns, constraints, indexes, and triggers for each table
                val tablesWithDetails = tables.map { table ->
                    val columns = try {
                        columnAnalyzer.analyzeColumns(schema.name, table.name)
                    } catch (e: Exception) {
                        DBDocGenLogger.warn("Failed to analyze columns for table ${schema.name}.${table.name}", e)
                        emptyList()
                    }
                    
                    val constraints = try {
                        constraintAnalyzer.analyzeConstraints(schema.name, table.name)
                    } catch (e: Exception) {
                        DBDocGenLogger.warn("Failed to analyze constraints for table ${schema.name}.${table.name}", e)
                        emptyList()
                    }
                    
                    val indexes = try {
                        indexAnalyzer.analyzeIndexes(schema.name, table.name)
                    } catch (e: Exception) {
                        DBDocGenLogger.warn("Failed to analyze indexes for table ${schema.name}.${table.name}", e)
                        emptyList()
                    }
                    
                    val triggers = try {
                        triggerAnalyzer.analyzeTriggers(schema.name, table.name)
                    } catch (e: Exception) {
                        DBDocGenLogger.warn("Failed to analyze triggers for table ${schema.name}.${table.name}", e)
                        emptyList()
                    }
                    
                    table.copy(
                        columns = columns,
                        constraints = constraints,
                        indexes = indexes,
                        triggers = triggers
                    )
                }
                
                // Analyze views
                val views = try {
                    viewAnalyzer.analyzeViews(schema.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze views in schema ${schema.name}, continuing", e)
                    emptyList()
                }
                
                // Analyze functions
                val functions = try {
                    functionAnalyzer.analyzeFunctions(schema.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze functions in schema ${schema.name}, continuing", e)
                    emptyList()
                }
                
                // Analyze sequences
                val sequences = try {
                    sequenceAnalyzer.analyzeSequences(schema.name)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to analyze sequences in schema ${schema.name}, continuing", e)
                    emptyList()
                }
                
                schema.copy(
                    tables = tablesWithDetails,
                    views = views,
                    functions = functions,
                    sequences = sequences
                )
            }
            
            DBDocGenLogger.info("Database analysis completed successfully")
            
            val metadata = DatabaseMetadata(
                databaseName = databaseName,
                serverVersion = serverVersion,
                schemas = schemasWithObjects,
                roles = roles
            )
            
            // Store in cache
            if (useCache) {
                cache.put(config, metadata)
            }
            
            metadata
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze database: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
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

