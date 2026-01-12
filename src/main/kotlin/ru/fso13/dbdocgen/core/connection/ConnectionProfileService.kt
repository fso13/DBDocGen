package ru.fso13.dbdocgen.core.connection

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.*
import com.intellij.util.xmlb.XmlSerializerUtil
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Service for managing connection profiles with encrypted password storage
 */
@State(
    name = "DBDocGenConnectionProfiles",
    storages = [Storage("dbdocgen-profiles.xml")]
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
        var savePassword: Boolean = true
    )
    
    private var state = State()
    
    companion object {
        fun getInstance(): ConnectionProfileService {
            return ApplicationManager.getApplication().getService(ConnectionProfileService::class.java)
        }
        
        private fun getPasswordKey(profileId: String): String = "dbdocgen.password.$profileId"
    }
    
    override fun getState(): State = state
    
    override fun loadState(state: State) {
        XmlSerializerUtil.copyBean(state, this.state)
        DBDocGenLogger.debug("Loaded ${state.profiles.size} connection profiles")
    }
    
    /**
     * Save connection profile
     * Note: Password saving is always asynchronous due to PasswordSafe limitations
     */
    fun saveProfile(config: ConnectionConfig) {
        DBDocGenLogger.info("saveProfile called for profile: ${config.name} (ID: ${config.id}, savePassword=${config.savePassword}, password is null: ${config.password == null}, password length: ${config.password?.length ?: 0})")
        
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
        // Note: PasswordSafe operations must be done outside EDT as they are slow operations
        DBDocGenLogger.info("Checking password save: savePassword=${config.savePassword}, password is null: ${config.password == null}, password empty: ${config.password?.isEmpty() ?: true}")
        
        if (config.savePassword) {
            val credentialAttributes = CredentialAttributes(
                getPasswordKey(config.id),
                config.name,
                ConnectionProfileService::class.java
            )
            
            if (config.password != null && config.password.isNotEmpty()) {
                val savePasswordBlock: () -> Unit = {
                    try {
                        DBDocGenLogger.info("Saving password for profile: ${config.name} (ID: ${config.id}, key: ${getPasswordKey(config.id)}, password length: ${config.password!!.length})")
                        val credentials = Credentials(config.username, config.password)
                        PasswordSafe.instance.set(credentialAttributes, credentials)
                        DBDocGenLogger.info("Password saved in PasswordSafe for profile: ${config.name}")
                        
                        // Verify password was saved
                        val savedPassword = PasswordSafe.instance.getPassword(credentialAttributes)
                        if (savedPassword != null) {
                            DBDocGenLogger.info("Password verification successful for profile: ${config.name} (saved length: ${savedPassword.length})")
                        } else {
                            DBDocGenLogger.error("Password save verification FAILED for profile: ${config.name} - password not found after save")
                        }
                    } catch (e: Exception) {
                        DBDocGenLogger.error("Failed to save password for profile: ${config.name}", e)
                        throw e
                    }
                }
                
                // Execute synchronously if not on EDT, otherwise in background thread
                if (ApplicationManager.getApplication().isDispatchThread) {
                    // On EDT - execute in background but wait
                    val future = ApplicationManager.getApplication().executeOnPooledThread(savePasswordBlock)
                    future.get() // Wait for completion
                } else {
                    // Not on EDT - can execute synchronously
                    savePasswordBlock()
                }
            } else {
                // Remove password if not saving or password is empty
                val removePasswordBlock: () -> Unit = {
                    DBDocGenLogger.info("Removing password for profile: ${config.name} (savePassword=${config.savePassword}, password is null or empty)")
                    PasswordSafe.instance.set(credentialAttributes, null)
                }
                
                if (ApplicationManager.getApplication().isDispatchThread) {
                    val future = ApplicationManager.getApplication().executeOnPooledThread(removePasswordBlock)
                    future.get()
                } else {
                    removePasswordBlock()
                }
            }
        }
        
        DBDocGenLogger.info("Profile saved: ${config.name}")
    }
    
    /**
     * Load connection profile by ID
     * Note: Password loading is done in background thread if called from EDT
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
            try {
                DBDocGenLogger.info("Loading password for profile: ${profileData.name} (ID: $id, key: ${getPasswordKey(id)})")

                password = PasswordSafe.instance.getPassword(credentialAttributes)

                // Execute synchronously if not on EDT, otherwise in background thread with wait
//                password = if (ApplicationManager.getApplication().isDispatchThread) {
//                    // On EDT - execute in background but wait
//                    val future = ApplicationManager.getApplication().executeOnPooledThread(loadPasswordBlock)
//                    future.get()
//                } else {
//                    // Not on EDT - can execute synchronously
//                    loadPasswordBlock()
//                }
                
                if (password == null) {
                    DBDocGenLogger.warn("Password not found in PasswordSafe for profile: ${profileData.name} (ID: $id, key: ${getPasswordKey(id)})")
                } else {
                    DBDocGenLogger.info("Password loaded from PasswordSafe for profile: ${profileData.name} (length: ${password.length})")
                }
            } catch (e: Exception) {
                DBDocGenLogger.error("Failed to load password from PasswordSafe for profile: ${profileData.name}", e)
            }
        }

        val connectionConfig = ConnectionConfig(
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
        return connectionConfig
    }
    
    /**
     * Get all saved profiles
     */
    fun getAllProfiles(): List<ConnectionConfig> {
        return state.profiles.mapNotNull { loadProfile(it.id) }
    }
    
    /**
     * Delete connection profile
     * Note: Password removal is done in background thread if called from EDT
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
            DBDocGenLogger.info("Profile deleted: ${profileData.name}")
        }
    }
    
    /**
     * Check if profile exists
     */
    fun profileExists(id: String): Boolean {
        return state.profiles.any { it.id == id }
    }
}

