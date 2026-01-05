package ru.fso13.pgdocgen.core.connection

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.*
import com.intellij.util.xmlb.XmlSerializerUtil
import ru.fso13.pgdocgen.utils.logging.PGDocGenLogger

/**
 * Service for managing connection profiles with encrypted password storage
 */
@State(
    name = "PGDocGenConnectionProfiles",
    storages = [Storage("pgdocgen-profiles.xml")]
)
@Service(Service.Level.APP)
class ConnectionProfileService : PersistentStateComponent<ConnectionProfileService.State> {
    
    data class State(
        var profiles: MutableList<ConnectionProfileData> = mutableListOf()
    )
    
    data class ConnectionProfileData(
        var id: String = "",
        var name: String = "",
        var host: String = "",
        var port: Int = 5432,
        var database: String = "",
        var username: String = "",
        var useSsl: Boolean = false,
        var sslMode: String = "prefer",
        var connectionTimeout: Int = 5,
        var socketTimeout: Int = 0,
        var schemaFilter: MutableList<String> = mutableListOf(),
        var savePassword: Boolean = false
    )
    
    private var state = State()
    
    companion object {
        fun getInstance(): ConnectionProfileService {
            return ApplicationManager.getApplication().getService(ConnectionProfileService::class.java)
        }
        
        private fun getPasswordKey(profileId: String): String = "pgdocgen.password.$profileId"
    }
    
    override fun getState(): State = state
    
    override fun loadState(state: State) {
        XmlSerializerUtil.copyBean(state, this.state)
        PGDocGenLogger.debug("Loaded ${state.profiles.size} connection profiles")
    }
    
    /**
     * Save connection profile
     */
    fun saveProfile(config: ConnectionConfig) {
        val profileData = ConnectionProfileData(
            id = config.id,
            name = config.name,
            host = config.host,
            port = config.port,
            database = config.database,
            username = config.username,
            useSsl = config.useSsl,
            sslMode = config.sslMode.value,
            connectionTimeout = config.connectionTimeout,
            socketTimeout = config.socketTimeout,
            schemaFilter = config.schemaFilter.toMutableList(),
            savePassword = config.savePassword
        )
        
        val existingIndex = state.profiles.indexOfFirst { it.id == config.id }
        if (existingIndex >= 0) {
            state.profiles[existingIndex] = profileData
        } else {
            state.profiles.add(profileData)
        }
        
        // Save password securely if requested
        if (config.savePassword && config.password != null) {
            val credentialAttributes = CredentialAttributes(
                getPasswordKey(config.id),
                config.name,
                ConnectionProfileService::class.java
            )
            PasswordSafe.instance.set(credentialAttributes, Credentials(config.username, config.password))
            PGDocGenLogger.debug("Password saved securely for profile: ${config.name}")
        } else {
            // Remove password if not saving
            val credentialAttributes = CredentialAttributes(
                getPasswordKey(config.id),
                config.name,
                ConnectionProfileService::class.java
            )
            PasswordSafe.instance.set(credentialAttributes, null)
        }
        
        PGDocGenLogger.info("Profile saved: ${config.name}")
    }
    
    /**
     * Load connection profile by ID
     */
    fun loadProfile(id: String): ConnectionConfig? {
        val profileData = state.profiles.find { it.id == id } ?: return null
        
        // Load password if saved
        var password: String? = null
        if (profileData.savePassword) {
            val credentialAttributes = CredentialAttributes(
                getPasswordKey(id),
                profileData.name,
                ConnectionProfileService::class.java
            )
            password = PasswordSafe.instance.getPassword(credentialAttributes)
        }
        
        return ConnectionConfig(
            id = profileData.id,
            name = profileData.name,
            host = profileData.host,
            port = profileData.port,
            database = profileData.database,
            username = profileData.username,
            password = password,
            useSsl = profileData.useSsl,
            sslMode = SslMode.values().find { it.value == profileData.sslMode } ?: SslMode.PREFER,
            connectionTimeout = profileData.connectionTimeout,
            socketTimeout = profileData.socketTimeout,
            schemaFilter = profileData.schemaFilter.toList(),
            savePassword = profileData.savePassword
        )
    }
    
    /**
     * Get all saved profiles
     */
    fun getAllProfiles(): List<ConnectionConfig> {
        return state.profiles.mapNotNull { loadProfile(it.id) }
    }
    
    /**
     * Delete connection profile
     */
    fun deleteProfile(id: String) {
        val profileData = state.profiles.find { it.id == id }
        if (profileData != null) {
            // Remove password
            val credentialAttributes = CredentialAttributes(
                getPasswordKey(id),
                profileData.name,
                ConnectionProfileService::class.java
            )
            PasswordSafe.instance.set(credentialAttributes, null)
            
            state.profiles.remove(profileData)
            PGDocGenLogger.info("Profile deleted: ${profileData.name}")
        }
    }
    
    /**
     * Check if profile exists
     */
    fun profileExists(id: String): Boolean {
        return state.profiles.any { it.id == id }
    }
}

