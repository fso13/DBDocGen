package ru.fso13.pgdocgen.core.connection

import ru.fso13.pgdocgen.utils.exceptions.DatabaseConnectionException
import ru.fso13.pgdocgen.utils.logging.PGDocGenLogger
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException

/**
 * Wrapper for database connection with connection management
 */
class DatabaseConnection(private val config: ConnectionConfig) {
    private var connection: Connection? = null
    private var isClosed = false
    
    companion object {
        init {
            // Explicitly load PostgreSQL driver at class initialization
            // This is necessary because DriverManager may not auto-load drivers in plugin environment
            try {
                Class.forName("org.postgresql.Driver")
                PGDocGenLogger.debug("PostgreSQL driver loaded successfully")
            } catch (e: ClassNotFoundException) {
                PGDocGenLogger.error("Failed to load PostgreSQL driver. Make sure PostgreSQL JDBC driver is in classpath.", e)
                // Don't throw here - let it fail at connection time with a better error message
            } catch (e: Exception) {
                PGDocGenLogger.error("Unexpected error loading PostgreSQL driver", e)
            }
        }
    }
    
    /**
     * Get or create connection
     */
    @Throws(DatabaseConnectionException::class)
    fun getConnection(): Connection {
        if (isClosed) {
            throw DatabaseConnectionException("Connection is closed")
        }
        
        if (connection == null || connection!!.isClosed) {
            try {
                // Ensure driver is loaded before attempting connection
                try {
                    Class.forName("org.postgresql.Driver")
                } catch (e: ClassNotFoundException) {
                    val errorMsg = "PostgreSQL JDBC driver not found in classpath. Please ensure the driver is included in plugin dependencies."
                    PGDocGenLogger.error(errorMsg, e)
                    throw DatabaseConnectionException(errorMsg, e)
                }
                
                PGDocGenLogger.debug("Connecting to database: ${config.host}:${config.port}/${config.database}")
                connection = DriverManager.getConnection(
                    config.toJdbcUrl(),
                    config.username,
                    config.password
                )
                PGDocGenLogger.info("Successfully connected to database: ${config.database}")
            } catch (e: SQLException) {
                val errorMsg = "Failed to connect to database: ${e.message}"
                PGDocGenLogger.error(errorMsg, e)
                throw DatabaseConnectionException(errorMsg, e)
            } catch (e: DatabaseConnectionException) {
                // Re-throw our custom exceptions
                throw e
            }
        }
        
        return connection!!
    }
    
    /**
     * Test connection
     */
    @Throws(DatabaseConnectionException::class)
    fun testConnection(): Boolean {
        return try {
            val conn = getConnection()
            conn.isValid(5) // 5 seconds timeout
        } catch (e: Exception) {
            throw DatabaseConnectionException("Connection test failed: ${e.message}", e)
        }
    }
    
    /**
     * Close connection
     */
    fun close() {
        connection?.let {
            try {
                if (!it.isClosed) {
                    it.close()
                    PGDocGenLogger.debug("Connection closed: ${config.database}")
                }
            } catch (e: SQLException) {
                PGDocGenLogger.warn("Error closing connection", e)
            }
        }
        connection = null
        isClosed = true
    }
    
    /**
     * Check if connection is closed
     */
    fun isClosed(): Boolean = isClosed || connection?.isClosed ?: true
    
    /**
     * Get connection configuration
     */
    fun getConfig(): ConnectionConfig = config
}

