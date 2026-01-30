package ru.fso13.dbdocgen.core.connection

import com.zaxxer.hikari.HikariDataSource
import ru.fso13.dbdocgen.utils.exceptions.DatabaseConnectionException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.sql.Connection
import java.sql.SQLException

/**
 * Wrapper for database connection using HikariCP connection pool
 */
class DatabaseConnection(
    private val config: ConnectionConfig,
    private val dataSource: HikariDataSource
) {
    private var isClosed = false
    
    companion object {
        init {
            try {
                Class.forName("org.postgresql.Driver")
                DBDocGenLogger.debug("PostgreSQL driver loaded successfully")
            } catch (e: ClassNotFoundException) {
                DBDocGenLogger.error("Failed to load PostgreSQL driver. Make sure PostgreSQL JDBC driver is in classpath.", e)
            } catch (e: Exception) {
                DBDocGenLogger.error("Unexpected error loading PostgreSQL driver", e)
            }
        }
    }
    
    @Throws(DatabaseConnectionException::class)
    fun getConnection(): Connection {
        if (isClosed) throw DatabaseConnectionException("Connection pool is closed")
        if (dataSource.isClosed) throw DatabaseConnectionException("Connection pool is closed")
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
    
    @Throws(DatabaseConnectionException::class)
    fun testConnection(): Boolean {
        if (isClosed || dataSource.isClosed) throw DatabaseConnectionException("Connection pool is closed")
        return try {
            dataSource.connection.use { conn -> conn.isValid(5) }
        } catch (e: Exception) {
            throw DatabaseConnectionException("Connection test failed: ${e.message}", e)
        }
    }
    
    fun close() {
        if (!isClosed) {
            isClosed = true
            DBDocGenLogger.debug("DatabaseConnection wrapper marked as closed: ${config.database}")
        }
    }
    
    fun isClosed(): Boolean = isClosed || dataSource.isClosed
    fun getConfig(): ConnectionConfig = config
    
    fun getPoolStats(): String {
        if (dataSource.isClosed) return "Pool is closed"
        val pool = dataSource.hikariPoolMXBean
        return "Active: ${pool?.activeConnections ?: 0}, Idle: ${pool?.idleConnections ?: 0}, Total: ${pool?.totalConnections ?: 0}, ThreadsAwaiting: ${pool?.threadsAwaitingConnection ?: 0}"
    }
}
