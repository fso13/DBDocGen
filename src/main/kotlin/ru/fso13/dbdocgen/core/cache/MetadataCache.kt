package ru.fso13.dbdocgen.core.cache

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

/**
 * Cache entry for metadata
 */
data class CacheEntry(
    val metadata: DatabaseMetadata,
    val cachedAt: LocalDateTime,
    val connectionHash: String
)

/**
 * Service for caching database metadata
 * Provides in-memory caching with optional persistence
 */
class MetadataCache {
    
    companion object {
        private val _instance: MetadataCache by lazy { MetadataCache() }
        
        @JvmStatic
        fun getInstance(): MetadataCache = _instance
    }
    
    // In-memory cache: connection hash -> cache entry
    private val cache: MutableMap<String, CacheEntry> = ConcurrentHashMap()
    
    // Cache expiration time in minutes (default: 30 minutes)
    private var cacheExpirationMinutes: Long = 30
    
    /**
     * Generate hash for connection config to use as cache key
     */
    private fun generateConnectionHash(config: ConnectionConfig): String {
        return "${config.host}:${config.port}/${config.database}/${config.username}".hashCode().toString()
    }
    
    /**
     * Get cached metadata for connection config
     */
    fun get(config: ConnectionConfig, schemaFilter: List<String> = emptyList()): DatabaseMetadata? {
        val hash = generateConnectionHash(config)
        val entry = cache[hash]
        
        if (entry == null) {
            DBDocGenLogger.debug("Cache miss for connection: ${config.database}")
            return null
        }
        
        // Check if cache entry is expired
        val now = LocalDateTime.now()
        val expirationTime = entry.cachedAt.plusMinutes(cacheExpirationMinutes)
        
        if (now.isAfter(expirationTime)) {
            DBDocGenLogger.debug("Cache entry expired for connection: ${config.database}")
            cache.remove(hash)
            return null
        }
        
        // Check if schema filter matches (simplified check)
        // In a more sophisticated implementation, we could cache per schema filter
        if (schemaFilter.isNotEmpty()) {
            val cachedSchemas = entry.metadata.schemas.map { it.name }.toSet()
            val requestedSchemas = schemaFilter.toSet()
            
            // If requested schemas are not all in cache, invalidate
            if (!requestedSchemas.all { it in cachedSchemas }) {
                DBDocGenLogger.debug("Schema filter mismatch, cache invalidated")
                return null
            }
        }
        
        DBDocGenLogger.debug("Cache hit for connection: ${config.database}")
        return entry.metadata
    }
    
    /**
     * Store metadata in cache
     */
    fun put(config: ConnectionConfig, metadata: DatabaseMetadata) {
        val hash = generateConnectionHash(config)
        val entry = CacheEntry(
            metadata = metadata,
            cachedAt = LocalDateTime.now(),
            connectionHash = hash
        )
        
        cache[hash] = entry
        DBDocGenLogger.debug("Cached metadata for connection: ${config.database}")
    }
    
    /**
     * Invalidate cache for connection config
     */
    fun invalidate(config: ConnectionConfig) {
        val hash = generateConnectionHash(config)
        cache.remove(hash)
        DBDocGenLogger.debug("Invalidated cache for connection: ${config.database}")
    }
    
    /**
     * Invalidate all cache entries
     */
    fun invalidateAll() {
        val size = cache.size
        cache.clear()
        DBDocGenLogger.info("Invalidated all cache entries ($size entries)")
    }
    
    /**
     * Remove expired entries from cache
     */
    fun cleanupExpired() {
        val now = LocalDateTime.now()
        val expiredKeys = cache.entries
            .filter { now.isAfter(it.value.cachedAt.plusMinutes(cacheExpirationMinutes)) }
            .map { it.key }
        
        expiredKeys.forEach { cache.remove(it) }
        
        if (expiredKeys.isNotEmpty()) {
            DBDocGenLogger.debug("Cleaned up ${expiredKeys.size} expired cache entries")
        }
    }
    
    /**
     * Get cache statistics
     */
    fun getStats(): CacheStats {
        val now = LocalDateTime.now()
        val entries = cache.values
        val expiredCount = entries.count { now.isAfter(it.cachedAt.plusMinutes(cacheExpirationMinutes)) }
        
        return CacheStats(
            totalEntries = cache.size,
            expiredEntries = expiredCount,
            validEntries = cache.size - expiredCount
        )
    }
    
    /**
     * Set cache expiration time in minutes
     */
    fun setCacheExpirationMinutes(minutes: Long) {
        cacheExpirationMinutes = minutes
        DBDocGenLogger.debug("Cache expiration set to $minutes minutes")
    }
    
    /**
     * Get cache expiration time in minutes
     */
    fun getCacheExpirationMinutes(): Long = cacheExpirationMinutes
}

/**
 * Cache statistics
 */
data class CacheStats(
    val totalEntries: Int,
    val expiredEntries: Int,
    val validEntries: Int
)

