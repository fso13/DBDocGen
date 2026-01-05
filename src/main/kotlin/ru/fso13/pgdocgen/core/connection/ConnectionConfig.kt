package ru.fso13.pgdocgen.core.connection

import java.util.*

/**
 * Configuration for database connection
 */
data class ConnectionConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int = 5432,
    val database: String,
    val username: String,
    val password: String? = null,
    val useSsl: Boolean = false,
    val sslMode: SslMode = SslMode.PREFER,
    val connectionTimeout: Int = 5, // seconds
    val socketTimeout: Int = 0, // 0 means no timeout
    val schemaFilter: List<String> = emptyList(), // empty means all schemas
    val savePassword: Boolean = false
) {
    /**
     * Build JDBC URL from configuration
     */
    fun toJdbcUrl(): String {
        val url = StringBuilder("jdbc:postgresql://$host:$port/$database")
        val params = mutableListOf<String>()
        
        if (useSsl) {
            params.add("ssl=true")
            params.add("sslmode=${sslMode.value}")
        }
        
        if (connectionTimeout > 0) {
            params.add("connectTimeout=$connectionTimeout")
        }
        
        if (socketTimeout > 0) {
            params.add("socketTimeout=$socketTimeout")
        }
        
        if (params.isNotEmpty()) {
            url.append("?").append(params.joinToString("&"))
        }
        
        return url.toString()
    }
}

enum class SslMode(val value: String) {
    DISABLE("disable"),
    ALLOW("allow"),
    PREFER("prefer"),
    REQUIRE("require"),
    VERIFY_CA("verify-ca"),
    VERIFY_FULL("verify-full")
}

