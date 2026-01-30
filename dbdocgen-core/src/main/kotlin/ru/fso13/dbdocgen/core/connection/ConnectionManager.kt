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
    
    private fun createDataSource(config: ConnectionConfig): HikariDataSource {
        val hikariConfig = HikariConfig().apply {
            jdbcUrl = config.toJdbcUrl()
            username = config.username
            password = config.password ?: ""
            driverClassName = "org.postgresql.Driver"
            minimumIdle = 2
            maximumPoolSize = 20
            connectionTimeout = (config.connectionTimeout * 1000).toLong()
            idleTimeout = 300000
            maxLifetime = 1800000
            leakDetectionThreshold = 60000
            connectionTestQuery = "SELECT 1"
            poolName = "DBDocGen-${config.name}"
            addDataSourceProperty("socketTimeout", config.socketTimeout.toString())
            if (config.useSsl) {
                addDataSourceProperty("ssl", "true")
                addDataSourceProperty("sslmode", config.sslMode.value)
            }
        }
        return HikariDataSource(hikariConfig)
    }
    
    fun createConnection(config: ConnectionConfig): DatabaseConnection {
        dataSources[config.id]?.let { existingDataSource ->
            DBDocGenLogger.info("Closing existing connection pool with ID: ${config.id} before creating new one")
            try {
                existingDataSource.close()
            } catch (e: Exception) {
                DBDocGenLogger.warn("Error closing existing connection pool", e)
            }
        }
        
        val dataSource = createDataSource(config)
        dataSources[config.id] = dataSource
        val connection = DatabaseConnection(config, dataSource)
        connections[config.id] = connection
        DBDocGenLogger.info("Connection pool created and registered: ${config.id} (${config.name})")
        return connection
    }
    
    fun getConnection(id: String): DatabaseConnection? = connections[id]
    
    @Throws(DatabaseConnectionException::class)
    fun testConnection(config: ConnectionConfig): Boolean {
        val tempDataSource = createDataSource(config)
        return try {
            tempDataSource.connection.use { conn -> conn.isValid(5) }
        } catch (e: Exception) {
            throw DatabaseConnectionException("Connection test failed: ${e.message}", e)
        } finally {
            tempDataSource.close()
        }
    }
    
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
    
    fun closeAllConnections() {
        connections.clear()
        dataSources.values.forEach { dataSource ->
            try { dataSource.close() } catch (e: Exception) { DBDocGenLogger.warn("Error closing connection pool", e) }
        }
        dataSources.clear()
        DBDocGenLogger.info("All connection pools closed")
    }
    
    fun getAllConnections(): Map<String, DatabaseConnection> = connections.toMap()
    fun isConnectionActive(id: String): Boolean = dataSources[id]?.let { !it.isClosed } ?: false
}
