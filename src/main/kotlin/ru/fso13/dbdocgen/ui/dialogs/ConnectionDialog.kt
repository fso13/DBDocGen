package ru.fso13.dbdocgen.ui.dialogs

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.core.connection.ConnectionManager
import ru.fso13.dbdocgen.core.connection.ConnectionProfileService
import ru.fso13.dbdocgen.core.connection.SslMode
import ru.fso13.dbdocgen.utils.i18n.I18n
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.util.*
import javax.swing.*

/**
 * Dialog for database connection configuration
 */
class ConnectionDialog(project: Project) : DialogWrapper(project) {
    private val hostField = JTextField("localhost")
    private val portField = JTextField("5432")
    private val databaseField = JTextField("postgres")
    private val usernameField = JTextField()
    private val passwordField = JPasswordField()
    private val nameField = JTextField()
    private val useSslCheckbox = JCheckBox("Use SSL")
    private val sslModeCombo = JComboBox(SslMode.values())
    private val savePasswordCheckbox = JCheckBox("Save password")
    private val testButton = JButton(I18n.get("connection.test"))
    
    private var connectionConfig: ConnectionConfig? = null
    private var editingConfigId: String? = null
    
    init {
        title = I18n.get("connection.title")
        init()
        
        // Set default SSL mode
        sslModeCombo.selectedItem = SslMode.PREFER
        
        // Test connection button
        testButton.addActionListener {
            testConnection()
        }
    }
    
    override fun createCenterPanel(): JComponent {
        val panel = JPanel(GridBagLayout())
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        
        // Connection name
        gbc.gridx = 0
        gbc.gridy = 0
        panel.add(JLabel("Name:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(nameField, gbc)
        
        // Host
        gbc.gridx = 0
        gbc.gridy = 1
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        panel.add(JLabel(I18n.get("connection.host") + ":"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(hostField, gbc)
        
        // Port
        gbc.gridx = 0
        gbc.gridy = 2
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        panel.add(JLabel(I18n.get("connection.port") + ":"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(portField, gbc)
        
        // Database
        gbc.gridx = 0
        gbc.gridy = 3
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        panel.add(JLabel(I18n.get("connection.database") + ":"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(databaseField, gbc)
        
        // Username
        gbc.gridx = 0
        gbc.gridy = 4
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        panel.add(JLabel(I18n.get("connection.username") + ":"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(usernameField, gbc)
        
        // Password
        gbc.gridx = 0
        gbc.gridy = 5
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        panel.add(JLabel(I18n.get("connection.password") + ":"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(passwordField, gbc)
        
        // SSL options
        gbc.gridx = 0
        gbc.gridy = 6
        gbc.gridwidth = 2
        panel.add(useSslCheckbox, gbc)
        
        gbc.gridx = 0
        gbc.gridy = 7
        gbc.gridwidth = 1
        panel.add(JLabel("SSL Mode:"), gbc)
        gbc.gridx = 1
        panel.add(sslModeCombo, gbc)
        
        // Save password
        gbc.gridx = 0
        gbc.gridy = 8
        gbc.gridwidth = 2
        panel.add(savePasswordCheckbox, gbc)
        
        // Test button
        gbc.gridx = 0
        gbc.gridy = 9
        gbc.gridwidth = 2
        gbc.fill = GridBagConstraints.NONE
        panel.add(testButton, gbc)
        
        return panel
    }
    
    private fun testConnection() {
        val config = buildConnectionConfig() ?: return
        
        testButton.isEnabled = false
        testButton.text = "Testing..."
        
        try {
            val connectionManager = ConnectionManager()
            val success = connectionManager.testConnection(config)
            
            if (success) {
                JOptionPane.showMessageDialog(
                    contentPanel,
                    I18n.get("connection.success"),
                    "Connection Test",
                    JOptionPane.INFORMATION_MESSAGE
                )
            } else {
                JOptionPane.showMessageDialog(
                    contentPanel,
                    I18n.get("connection.failed"),
                    "Connection Test",
                    JOptionPane.ERROR_MESSAGE
                )
            }
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(
                contentPanel,
                I18n.get("connection.failed") + ": ${e.message}",
                "Connection Test",
                JOptionPane.ERROR_MESSAGE
            )
        } finally {
            testButton.isEnabled = true
            testButton.text = I18n.get("connection.test")
        }
    }
    
    private fun buildConnectionConfig(): ConnectionConfig? {
        val name = nameField.text.trim()
        val host = hostField.text.trim()
        val portText = portField.text.trim()
        val database = databaseField.text.trim()
        val username = usernameField.text.trim()
        val password = String(passwordField.password)
        
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Please enter a connection name",
                "Validation Error",
                JOptionPane.WARNING_MESSAGE
            )
            return null
        }
        
        if (host.isEmpty()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Please enter a host",
                "Validation Error",
                JOptionPane.WARNING_MESSAGE
            )
            return null
        }
        
        val port = try {
            portText.toInt()
        } catch (e: NumberFormatException) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Invalid port number",
                "Validation Error",
                JOptionPane.WARNING_MESSAGE
            )
            return null
        }
        
        if (database.isEmpty()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Please enter a database name",
                "Validation Error",
                JOptionPane.WARNING_MESSAGE
            )
            return null
        }
        
        if (username.isEmpty()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Please enter a username",
                "Validation Error",
                JOptionPane.WARNING_MESSAGE
            )
            return null
        }
        
        return ConnectionConfig(
            id = editingConfigId ?: UUID.randomUUID().toString(),
            name = name,
            host = host,
            port = port,
            database = database,
            username = username,
            password = password.ifEmpty { null },
            useSsl = useSslCheckbox.isSelected,
            sslMode = sslModeCombo.selectedItem as SslMode,
            savePassword = savePasswordCheckbox.isSelected
        )
    }
    
    override fun doOKAction() {
        val config = buildConnectionConfig()
        if (config != null) {
            // Warn if trying to save password but password is empty
            if (config.savePassword && config.password == null) {
                val result = JOptionPane.showConfirmDialog(
                    contentPanel,
                    "You selected 'Save password' but no password was entered.\n\n" +
                            "The connection profile will be saved, but you will need to enter the password each time you connect.\n\n" +
                            "Do you want to continue?",
                    "No Password Entered",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
                )
                if (result != JOptionPane.YES_OPTION) {
                    return
                }
            }
            
                    connectionConfig = config
            // Always save profile if savePassword is enabled (even if password is null, to update other settings)
            // This ensures the profile is updated with the latest configuration
            if (config.savePassword) {
                // Save synchronously to ensure password is stored before connection attempt
                try {
                    // Log password status before saving
                    val hasPassword = config.password != null && config.password!!.isNotEmpty()
                    DBDocGenLogger.info("ConnectionDialog: Saving profile with savePassword=true, hasPassword=$hasPassword, password length: ${config.password?.length ?: 0}")
                    
                    // Save profile (password saving is asynchronous)
                    ConnectionProfileService.getInstance().saveProfile(config)
                } catch (e: Exception) {
                    DBDocGenLogger.error("Failed to save connection profile", e)
                    JOptionPane.showMessageDialog(
                        contentPanel,
                        "Failed to save connection profile: ${e.message}",
                        "Save Error",
                        JOptionPane.ERROR_MESSAGE
                    )
                    return
                }
            }
            super.doOKAction()
        }
    }
    
    /**
     * Pre-fill dialog fields with existing connection config
     */
    fun setConnectionConfig(config: ConnectionConfig) {
        editingConfigId = config.id
        nameField.text = config.name
        hostField.text = config.host
        portField.text = config.port.toString()
        databaseField.text = config.database
        usernameField.text = config.username
        // Don't pre-fill password for security reasons
        passwordField.text = ""
        useSslCheckbox.isSelected = config.useSsl
        sslModeCombo.selectedItem = config.sslMode
        // Always enable save password when editing existing profile that requires password
        savePasswordCheckbox.isSelected = true
    }
    
    fun getConnectionConfig(): ConnectionConfig? = connectionConfig
}

