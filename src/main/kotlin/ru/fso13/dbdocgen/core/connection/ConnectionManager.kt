package ru.fso13.dbdocgen.core.connection

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import ru.fso13.dbdocgen.utils.exceptions.DatabaseConnectionException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.sql.Connection
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages database connections using HikariCP connection pool
 */
class ConnectionManager {
    private val dataSources = ConcurrentHashMap<String, HikariDataSource>()
    private val connections = ConcurrentHashMap<String, DatabaseConnection>()
    
    /**
     * Create HikariCP DataSource from connection configuration
     */
    private fun createDataSource(config: ConnectionConfig): HikariDataSource {
        val hikariConfig = HikariConfig().apply {
            jdbcUrl = config.toJdbcUrl()
            username = config.username
            password = config.password ?: ""
            driverClassName = "org.postgresql.Driver"
            
            // Pool configuration
            // Increased pool size for parallel analysis
            minimumIdle = 2
            maximumPoolSize = 20 // Increased for parallel analysis
            connectionTimeout = (config.connectionTimeout * 1000).toLong() // milliseconds
            idleTimeout = 300000 // 5 minutes
            maxLifetime = 1800000 // 30 minutes
            leakDetectionThreshold = 60000 // 1 minute
            
            // Connection test
            connectionTestQuery = "SELECT 1"
            
            // Pool name for logging
            poolName = "DBDocGen-${config.name}"
            
            // Additional PostgreSQL-specific settings
            addDataSourceProperty("socketTimeout", config.socketTimeout.toString())
            
            // SSL configuration
            if (config.useSsl) {
                addDataSourceProperty("ssl", "true")
                addDataSourceProperty("sslmode", config.sslMode.value)
            }
        }
        
        return HikariDataSource(hikariConfig)
    }
    
    /**
     * Create and register a new connection pool
     * Closes existing pool with the same ID if present
     */
    fun createConnection(config: ConnectionConfig): DatabaseConnection {
        // Close existing pool with the same ID if present
        dataSources[config.id]?.let { existingDataSource ->
            DBDocGenLogger.info("Closing existing connection pool with ID: ${config.id} before creating new one")
            try {
                existingDataSource.close()
            } catch (e: Exception) {
                DBDocGenLogger.warn("Error closing existing connection pool", e)
            }
        }
        
        // Create new DataSource
        val dataSource = createDataSource(config)
        dataSources[config.id] = dataSource
        
        // Create DatabaseConnection wrapper
        val connection = DatabaseConnection(config, dataSource)
        connections[config.id] = connection
        
        DBDocGenLogger.info("Connection pool created and registered: ${config.id} (${config.name})")
        return connection
    }
    
    /**
     * Get existing connection by ID
     */
    fun getConnection(id: String): DatabaseConnection? {
        return connections[id]
    }
    
    /**
     * Test connection configuration without creating persistent connection pool
     */
    @Throws(DatabaseConnectionException::class)
    fun testConnection(config: ConnectionConfig): Boolean {
        val tempDataSource = createDataSource(config)
        return try {
            tempDataSource.connection.use { conn ->
                conn.isValid(5) // 5 seconds timeout
            }
        } catch (e: Exception) {
            throw DatabaseConnectionException("Connection test failed: ${e.message}", e)
        } finally {
            tempDataSource.close()
        }
    }
    
    /**
     * Close and remove connection pool
     */
    fun closeConnection(id: String) {
        connections.remove(id)
        dataSources.remove(id)?.let { dataSource ->
            try {
                dataSource.close()
                DBDocGenLogger.info("Connection pool closed and removed: $id")
            } catch (e: Exception) {
                DBDocGenLogger.warn("Error closing connection pool", e)
            }
        }
    }
    
    /**
     * Close all connection pools
     */
    fun closeAllConnections() {
        connections.clear()
        dataSources.values.forEach { dataSource ->
            try {
                dataSource.close()
            } catch (e: Exception) {
                DBDocGenLogger.warn("Error closing connection pool", e)
            }
        }
        dataSources.clear()
        DBDocGenLogger.info("All connection pools closed")
    }
    
    /**
     * Get all active connections
     */
    fun getAllConnections(): Map<String, DatabaseConnection> {
        return connections.toMap()
    }
    
    /**
     * Check if connection exists and is active
     */
    fun isConnectionActive(id: String): Boolean {
        val dataSource = dataSources[id]
        return dataSource != null && !dataSource.isClosed
    }
}

