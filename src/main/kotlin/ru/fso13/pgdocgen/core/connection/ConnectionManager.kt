package ru.fso13.pgdocgen.core.connection

import ru.fso13.pgdocgen.utils.exceptions.DatabaseConnectionException
import ru.fso13.pgdocgen.utils.logging.PGDocGenLogger
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages database connections
 */
class ConnectionManager {
    private val connections = ConcurrentHashMap<String, DatabaseConnection>()
    
    /**
     * Create and register a new connection
     */
    fun createConnection(config: ConnectionConfig): DatabaseConnection {
        val connection = DatabaseConnection(config)
        connections[config.id] = connection
        PGDocGenLogger.debug("Connection registered: ${config.id} (${config.name})")
        return connection
    }
    
    /**
     * Get existing connection by ID
     */
    fun getConnection(id: String): DatabaseConnection? {
        return connections[id]
    }
    
    /**
     * Test connection configuration without creating persistent connection
     */
    @Throws(DatabaseConnectionException::class)
    fun testConnection(config: ConnectionConfig): Boolean {
        val tempConnection = DatabaseConnection(config)
        return try {
            tempConnection.testConnection()
        } finally {
            tempConnection.close()
        }
    }
    
    /**
     * Close and remove connection
     */
    fun closeConnection(id: String) {
        connections.remove(id)?.close()
        PGDocGenLogger.debug("Connection closed and removed: $id")
    }
    
    /**
     * Close all connections
     */
    fun closeAllConnections() {
        connections.values.forEach { it.close() }
        connections.clear()
        PGDocGenLogger.info("All connections closed")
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
        val connection = connections[id]
        return connection != null && !connection.isClosed()
    }
}

