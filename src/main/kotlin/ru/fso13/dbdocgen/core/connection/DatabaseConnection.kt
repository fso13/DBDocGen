package ru.fso13.dbdocgen.core.connection

import com.zaxxer.hikari.HikariDataSource
import ru.fso13.dbdocgen.utils.exceptions.DatabaseConnectionException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.sql.Connection
import java.sql.SQLException

/**
 * Wrapper for database connection using HikariCP connection pool
 * 
 * Important: Connections obtained from getConnection() should be closed after use
 * to return them to the pool. Use try-with-resources or explicit close().
 */
class DatabaseConnection(
    private val config: ConnectionConfig,
    private val dataSource: HikariDataSource
) {
    private var isClosed = false
    
    companion object {
        init {
            // Explicitly load PostgreSQL driver at class initialization
            // This is necessary because DriverManager may not auto-load drivers in plugin environment
            try {
                Class.forName("org.postgresql.Driver")
                DBDocGenLogger.debug("PostgreSQL driver loaded successfully")
            } catch (e: ClassNotFoundException) {
                DBDocGenLogger.error("Failed to load PostgreSQL driver. Make sure PostgreSQL JDBC driver is in classpath.", e)
                // Don't throw here - let it fail at connection time with a better error message
            } catch (e: Exception) {
                DBDocGenLogger.error("Unexpected error loading PostgreSQL driver", e)
            }
        }
    }
    
    /**
     * Get connection from the pool
     * 
     * IMPORTANT: The returned connection must be closed after use to return it to the pool.
     * Use try-with-resources pattern:
     * ```
     * connection.getConnection().use { conn ->
     *     // use connection
     * }
     * ```
     * Or explicitly close:
     * ```
     * val conn = connection.getConnection()
     * try {
     *     // use connection
     * } finally {
     *     conn.close()
     * }
     * ```
     */
    @Throws(DatabaseConnectionException::class)
    fun getConnection(): Connection {
        if (isClosed) {
            throw DatabaseConnectionException("Connection pool is closed")
        }
        
        if (dataSource.isClosed) {
            throw DatabaseConnectionException("Connection pool is closed")
        }
        
        return try {
            val conn = dataSource.connection
            DBDocGenLogger.debug("Connection obtained from pool: ${config.database}")
            conn
        } catch (e: SQLException) {
            val errorMsg = "Failed to get connection from pool: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseConnectionException(errorMsg, e)
        }
    }
    
    /**
     * Test connection by getting one from pool and validating it
     */
    @Throws(DatabaseConnectionException::class)
    fun testConnection(): Boolean {
        if (isClosed || dataSource.isClosed) {
            throw DatabaseConnectionException("Connection pool is closed")
        }
        
        return try {
            dataSource.connection.use { conn ->
                conn.isValid(5) // 5 seconds timeout
            }
        } catch (e: Exception) {
            throw DatabaseConnectionException("Connection test failed: ${e.message}", e)
        }
    }
    
    /**
     * Close the connection pool
     * Note: This closes the entire pool, not individual connections
     */
    fun close() {
        if (!isClosed) {
            isClosed = true
            // Note: We don't close the DataSource here as it's managed by ConnectionManager
            // This method is kept for backward compatibility
            DBDocGenLogger.debug("DatabaseConnection wrapper marked as closed: ${config.database}")
        }
    }
    
    /**
     * Check if connection pool is closed
     */
    fun isClosed(): Boolean = isClosed || dataSource.isClosed
    
    /**
     * Get connection configuration
     */
    fun getConfig(): ConnectionConfig = config
    
    /**
     * Get pool statistics (for debugging/monitoring)
     */
    fun getPoolStats(): String {
        if (dataSource.isClosed) {
            return "Pool is closed"
        }
        val pool = dataSource.hikariPoolMXBean
        return "Active: ${pool?.activeConnections ?: 0}, " +
               "Idle: ${pool?.idleConnections ?: 0}, " +
               "Total: ${pool?.totalConnections ?: 0}, " +
               "ThreadsAwaiting: ${pool?.threadsAwaitingConnection ?: 0}"
    }
}

