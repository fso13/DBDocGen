package ru.fso13.dbdocgen.core.cache

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

data class CacheEntry(
    val metadata: DatabaseMetadata,
    val cachedAt: LocalDateTime,
    val connectionHash: String
)

class MetadataCache {
    companion object {
        private val _instance: MetadataCache by lazy { MetadataCache() }
        @JvmStatic
        fun getInstance(): MetadataCache = _instance
    }
    
    private val cache: MutableMap<String, CacheEntry> = ConcurrentHashMap()
    private var cacheExpirationMinutes: Long = 30
    
    private fun generateConnectionHash(config: ConnectionConfig): String {
        return "${config.host}:${config.port}/${config.database}/${config.username}".hashCode().toString()
    }
    
    fun get(config: ConnectionConfig, schemaFilter: List<String> = emptyList()): DatabaseMetadata? {
        val hash = generateConnectionHash(config)
        val entry = cache[hash] ?: return null.also { DBDocGenLogger.debug("Cache miss for connection: ${config.database}") }
        val now = LocalDateTime.now()
        if (now.isAfter(entry.cachedAt.plusMinutes(cacheExpirationMinutes))) {
            cache.remove(hash)
            DBDocGenLogger.debug("Cache entry expired for connection: ${config.database}")
            return null
        }
        if (schemaFilter.isNotEmpty()) {
            val cachedSchemas = entry.metadata.schemas.map { it.name }.toSet()
            val requestedSchemas = schemaFilter.toSet()
            if (!requestedSchemas.all { it in cachedSchemas }) {
                DBDocGenLogger.debug("Schema filter mismatch, cache invalidated")
                return null
            }
        }
        DBDocGenLogger.debug("Cache hit for connection: ${config.database}")
        return entry.metadata
    }
    
    fun put(config: ConnectionConfig, metadata: DatabaseMetadata) {
        val hash = generateConnectionHash(config)
        cache[hash] = CacheEntry(metadata = metadata, cachedAt = LocalDateTime.now(), connectionHash = hash)
        DBDocGenLogger.debug("Cached metadata for connection: ${config.database}")
    }
    
    fun invalidate(config: ConnectionConfig) {
        cache.remove(generateConnectionHash(config))
        DBDocGenLogger.debug("Invalidated cache for connection: ${config.database}")
    }
    
    fun invalidateAll() {
        val size = cache.size
        cache.clear()
        DBDocGenLogger.info("Invalidated all cache entries ($size entries)")
    }
    
    fun getStats(): CacheStats {
        val now = LocalDateTime.now()
        val expiredCount = cache.values.count { now.isAfter(it.cachedAt.plusMinutes(cacheExpirationMinutes)) }
        return CacheStats(totalEntries = cache.size, expiredEntries = expiredCount, validEntries = cache.size - expiredCount)
    }
}

data class CacheStats(val totalEntries: Int, val expiredEntries: Int, val validEntries: Int)
