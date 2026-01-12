package ru.fso13.dbdocgen.ui.toolwindow

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.PerformInBackgroundOption
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import ru.fso13.dbdocgen.core.analyzer.AnalysisProgressCallback
import ru.fso13.dbdocgen.core.analyzer.DatabaseMetadataAnalyzer
import ru.fso13.dbdocgen.generator.html.HtmlDocumentationGenerator
import ru.fso13.dbdocgen.generator.markdown.MarkdownDocumentationGenerator
import ru.fso13.dbdocgen.generator.pdf.PdfDocumentationGenerator
import ru.fso13.dbdocgen.ui.dialogs.GenerateDocumentationDialog
import ru.fso13.dbdocgen.ui.dialogs.VisualizationDialog
import ru.fso13.dbdocgen.ui.dialogs.ExportDdlDialog
import ru.fso13.dbdocgen.core.export.DdlExporter
import ru.fso13.dbdocgen.visualization.er.ErDiagramGenerator
import ru.fso13.dbdocgen.visualization.dependencies.DependencyDiagramGenerator
import ru.fso13.dbdocgen.visualization.functions.FunctionCallGraphGenerator
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.core.connection.ConnectionManager
import ru.fso13.dbdocgen.core.connection.ConnectionProfileService
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.ui.dialogs.ConnectionDialog
import ru.fso13.dbdocgen.ui.dialogs.ReportsDialog
import ru.fso13.dbdocgen.ui.tree.DatabaseTreePanel
import ru.fso13.dbdocgen.ui.details.DetailsPanel
import ru.fso13.dbdocgen.utils.i18n.I18n
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.awt.BorderLayout
import java.io.File
import javax.swing.*

/**
 * Main tool window panel
 */
class DBDocGenToolWindowPanel(private val project: Project) : JPanel(BorderLayout()) {
    private val connectionManager = ConnectionManager()
    private val treePanel = DatabaseTreePanel(project, connectionManager)
    private val detailsPanel = DetailsPanel()
    private var currentConnection: DatabaseConnection? = null
    private var currentConfig: ConnectionConfig? = null
    private var currentMetadata: ru.fso13.dbdocgen.core.metadata.DatabaseMetadata? = null
    private var isProgrammaticChange = false // Flag to prevent recursive calls
    private var isLoadingConnection = false // Flag to prevent concurrent loading
    private var requestedProfileName: String? = null // Track which profile is being loaded
    
    private val connectionCombo = JComboBox<String>()
    private val refreshButton = JButton(I18n.get("toolwindow.refresh"))
    private val generateButton = JButton(I18n.get("toolwindow.generate"))
    private val visualizeButton = JButton(I18n.get("toolwindow.visualize"))
    private val exportDdlButton = JButton("Export DDL")
    private val reportsButton = JButton("Reports")
    
    init {
        createToolbar()
        createContent()
        loadSavedProfiles()
        setupTreeSelectionListener()
    }
    
    /**
     * Cleanup resources when panel is disposed
     */
    fun dispose() {
        DBDocGenLogger.info("Disposing DBDocGenToolWindowPanel and closing all connections")
        currentConnection?.let {
            connectionManager.closeConnection(it.getConfig().id)
        }
        connectionManager.closeAllConnections()
        currentConnection = null
        currentConfig = null
        currentMetadata = null
    }
    
    private fun createToolbar() {
        val toolbar = JToolBar()
        toolbar.isFloatable = false
        
        // Connection combo box
        connectionCombo.addItem("-- Select Connection --")
        connectionCombo.addActionListener {
            // Ignore events triggered by programmatic changes
            if (isProgrammaticChange) {
                return@addActionListener
            }
            
            val selected = connectionCombo.selectedItem as? String
            if (selected != null && selected != "-- Select Connection --") {
                // Prevent concurrent loading
                if (!isLoadingConnection) {
                    loadConnection(selected)
                }
            }
        }
        toolbar.add(connectionCombo)
        toolbar.addSeparator()
        
        // Connect button
        val connectButton = JButton(I18n.get("connection.connect"))
        connectButton.addActionListener {
            val dialog = ConnectionDialog(project)
            if (dialog.showAndGet()) {
                val config = dialog.getConnectionConfig()
                if (config != null) {
                    connectToDatabase(config)
                }
            }
        }
        toolbar.add(connectButton)
        toolbar.addSeparator()
        
        // Refresh button
        refreshButton.isEnabled = false
        refreshButton.addActionListener {
            refreshDatabase()
        }
        toolbar.add(refreshButton)
        
        // Generate Documentation button
        generateButton.isEnabled = false
        generateButton.addActionListener {
            generateDocumentation()
        }
        toolbar.add(generateButton)
        
        // Visualize button
        visualizeButton.isEnabled = false
        visualizeButton.addActionListener {
            visualizeDatabase()
        }
        toolbar.add(visualizeButton)
        
        // Export DDL button
        exportDdlButton.isEnabled = false
        exportDdlButton.addActionListener {
            exportDdl()
        }
        toolbar.add(exportDdlButton)
        
        // Reports button
        reportsButton.isEnabled = false
        reportsButton.addActionListener {
            showReports()
        }
        toolbar.add(reportsButton)
        
        add(toolbar, BorderLayout.NORTH)
    }
    
    private fun createContent() {
        val splitPane = JSplitPane(JSplitPane.HORIZONTAL_SPLIT)
        splitPane.leftComponent = treePanel
        splitPane.rightComponent = detailsPanel
        splitPane.dividerLocation = 300
        add(splitPane, BorderLayout.CENTER)
    }
    
    private fun setupTreeSelectionListener() {
        treePanel.setSelectionListener { obj, schema ->
            if (obj != null && schema != null) {
                when (obj) {
                    is ru.fso13.dbdocgen.core.metadata.Table -> {
                        detailsPanel.showTable(obj, schema)
                    }
                    is ru.fso13.dbdocgen.core.metadata.View -> {
                        detailsPanel.showView(obj, schema)
                    }
                    is ru.fso13.dbdocgen.core.metadata.Function -> {
                        detailsPanel.showFunction(obj, schema)
                    }
                    is ru.fso13.dbdocgen.core.metadata.Sequence -> {
                        detailsPanel.showSequence(obj, schema)
                    }
                    is ru.fso13.dbdocgen.core.metadata.Trigger -> {
                        detailsPanel.showTrigger(obj, schema)
                    }
                    is ru.fso13.dbdocgen.core.metadata.Column -> {
                        // For columns, show the parent table
                        val table = schema.tables.find { table ->
                            table.columns.any { it.name == obj.name && it.tableName == obj.tableName }
                        }
                        if (table != null) {
                            detailsPanel.showTable(table, schema)
                        } else {
                            detailsPanel.showEmptyState()
                        }
                    }
                    else -> {
                        detailsPanel.showEmptyState()
                    }
                }
            } else {
                detailsPanel.showEmptyState()
            }
        }
    }
    
    private fun loadSavedProfiles() {
        // Load profiles in background thread to avoid EDT blocking
        if (ApplicationManager.getApplication().isDispatchThread) {
            ApplicationManager.getApplication().executeOnPooledThread {
                val profiles = ConnectionProfileService.getInstance().getAllProfiles()
                // Update UI in EDT
                SwingUtilities.invokeLater {
                    // Temporarily disable action listener to prevent events when adding items
                    isProgrammaticChange = true
                    try {
                        profiles.forEach { profile ->
                            connectionCombo.addItem(profile.name)
                        }
                    } finally {
                        isProgrammaticChange = false
                    }
                }
            }
        } else {
            val profiles = ConnectionProfileService.getInstance().getAllProfiles()
            SwingUtilities.invokeLater {
                // Temporarily disable action listener to prevent events when adding items
                isProgrammaticChange = true
                try {
                    profiles.forEach { profile ->
                        connectionCombo.addItem(profile.name)
                    }
                } finally {
                    isProgrammaticChange = false
                }
            }
        }
    }
    
    private fun connectToDatabase(config: ConnectionConfig) {
        try {
            // Close existing connection if any
            currentConnection?.let {
                DBDocGenLogger.info("Closing existing connection before creating new one")
                connectionManager.closeConnection(it.getConfig().id)
            }
            currentConnection = null
            
            // Test connection first
            connectionManager.testConnection(config)
            
            // Create and store connection
            val connection = connectionManager.createConnection(config)
            currentConnection = connection
            currentConfig = config
            
            // Add to combo box if not already there (do it in EDT)
            var found = false
            for (i in 0 until connectionCombo.itemCount) {
                if (connectionCombo.getItemAt(i) == config.name) {
                    found = true
                    break
                }
            }
            if (!found) {
                connectionCombo.addItem(config.name)
            }
            // Set selection programmatically without triggering action event
            isProgrammaticChange = true
            try {
                connectionCombo.selectedItem = config.name
            } finally {
                isProgrammaticChange = false
            }
            
            // Enable buttons
            refreshButton.isEnabled = true
            generateButton.isEnabled = true
            visualizeButton.isEnabled = true
            exportDdlButton.isEnabled = true
            reportsButton.isEnabled = true
            
            // Save profile if requested
            if (config.savePassword) {
                try {
                    DBDocGenLogger.info("DBDocGenToolWindowPanel: Saving profile '${config.name}' with savePassword=true, password is null: ${config.password == null}, password length: ${config.password?.length ?: 0}")
                    
                    // Check if password is present before saving
                    if (config.password == null || config.password!!.isEmpty()) {
                        DBDocGenLogger.warn("Attempting to save profile '${config.name}' with savePassword=true but password is null or empty")
                        // Try to load password from PasswordSafe first
                        val existingProfile = ConnectionProfileService.getInstance().loadProfile(config.id)
                        if (existingProfile?.password != null) {
                            // Use existing password if available
                            val configWithPassword = config.copy(password = existingProfile.password)
                            DBDocGenLogger.info("Using existing password from PasswordSafe for profile: ${config.name}")
                            ConnectionProfileService.getInstance().saveProfile(configWithPassword)
                        } else {
                            DBDocGenLogger.warn("No password available for profile '${config.name}', saving without password")
                            ConnectionProfileService.getInstance().saveProfile(config)
                        }
                    } else {
                        // Save with password
                        DBDocGenLogger.info("Saving profile with password (length: ${config.password!!.length}) for: ${config.name}")
                        ConnectionProfileService.getInstance().saveProfile(config)
                    }
                } catch (e: Exception) {
                    DBDocGenLogger.error("Failed to save connection profile", e)
                    SwingUtilities.invokeLater {
                        Messages.showWarningDialog(
                            "Failed to save connection profile: ${e.message}",
                            "Warning"
                        )
                    }
                }
            }
            
            // Load database metadata
            loadDatabaseMetadata()
            
        } catch (e: Exception) {
            val errorMessage = e.message ?: "Unknown error"
            val displayMessage = if (errorMessage.contains("SCRAM") && errorMessage.contains("no password")) {
                "Password is required for database connection.\n\n" +
                        "The server requires SCRAM-based authentication, but no password was provided.\n\n" +
                        "Please edit the connection and enter a password."
            } else {
                I18n.get("connection.failed") + ": $errorMessage"
            }
            
            JOptionPane.showMessageDialog(
                this,
                displayMessage,
                I18n.get("error.connection"),
                JOptionPane.ERROR_MESSAGE
            )
            DBDocGenLogger.error("Failed to connect to database", e)
        }
    }
    
    private fun loadConnection(profileName: String) {
        // Prevent concurrent loading of the same or different profile
        if (isLoadingConnection) {
            DBDocGenLogger.debug("Connection loading already in progress, ignoring request for: $profileName")
            return
        }
        
        // Check if we're already connected to this profile
        if (currentConfig?.name == profileName && currentConnection != null) {
            DBDocGenLogger.debug("Already connected to profile: $profileName")
            return
        }
        
        isLoadingConnection = true
        requestedProfileName = profileName
        
        // Load profile in background thread to avoid EDT blocking
        ApplicationManager.getApplication().executeOnPooledThread {
            try {
                val profileService = ConnectionProfileService.getInstance()
                val profiles = profileService.getAllProfiles()
                var config = profiles.find { it.name == profileName }
                
                // If profile found but password is null, try to load it
                if (config != null && config.password == null && config.savePassword) {
                    config = profileService.loadProfile(config.id)
                }
                
                // Update UI in EDT
                SwingUtilities.invokeLater {
                    try {
                        // Check if user has switched to a different profile while we were loading
                        if (requestedProfileName != profileName) {
                            DBDocGenLogger.debug("Profile changed during loading, ignoring result for: $profileName")
                            return@invokeLater
                        }
                        
                        if (config != null) {
                            connectToDatabase(config)
                        } else {
                            Messages.showErrorDialog(
                                "Connection profile not found: $profileName",
                                "Error"
                            )
                        }
                    } finally {
                        isLoadingConnection = false
                        requestedProfileName = null
                    }
                }
            } catch (e: Exception) {
                DBDocGenLogger.error("Failed to load connection profile: $profileName", e)
                SwingUtilities.invokeLater {
                    // Only show error if this is still the requested profile
                    if (requestedProfileName == profileName) {
                        Messages.showErrorDialog(
                            "Failed to load connection profile: ${e.message}",
                            "Error"
                        )
                    }
                    isLoadingConnection = false
                    requestedProfileName = null
                }
            }
        }
    }
    
    private fun loadDatabaseMetadata() {
        val connection = currentConnection ?: return
        val config = currentConfig ?: return
        
        // Use IntelliJ Platform ProgressManager for background task with progress bar
        ProgressManager.getInstance().run(object : Task.Backgroundable(
            project,
            "Loading Database Metadata",
            true, // can be cancelled
            PerformInBackgroundOption.ALWAYS_BACKGROUND // run in background
        ) {
            private var analyzer: DatabaseMetadataAnalyzer? = null
            
            override fun run(indicator: com.intellij.openapi.progress.ProgressIndicator) {
                try {
                    DBDocGenLogger.info("Loading database metadata...")
                    indicator.isIndeterminate = false
                    indicator.fraction = 0.0
                    
                    analyzer = DatabaseMetadataAnalyzer(connection)
                    
                    // Create callback for incremental UI updates
                    val callback = object : AnalysisProgressCallback {
                        override fun onDatabaseInfo(databaseName: String, serverVersion: String?) {
                            SwingUtilities.invokeLater {
                                treePanel.initializeTree(databaseName)
                            }
                        }
                        
                        override fun onSchemasAnalyzed(schemas: List<ru.fso13.dbdocgen.core.metadata.Schema>) {
                            SwingUtilities.invokeLater {
                                schemas.forEach { schema ->
                                    treePanel.addSchema(schema)
                                }
                            }
                        }
                        
                        override fun onTablesAnalyzed(schemaName: String, tables: List<ru.fso13.dbdocgen.core.metadata.Table>) {
                            SwingUtilities.invokeLater {
                                treePanel.addTables(schemaName, tables)
                            }
                        }
                        
                        override fun onTableDetailsAnalyzed(schemaName: String, table: ru.fso13.dbdocgen.core.metadata.Table) {
                            SwingUtilities.invokeLater {
                                treePanel.updateTable(schemaName, table)
                            }
                        }
                        
                        override fun onViewsAnalyzed(schemaName: String, views: List<ru.fso13.dbdocgen.core.metadata.View>) {
                            SwingUtilities.invokeLater {
                                treePanel.addViews(schemaName, views)
                            }
                        }
                        
                        override fun onFunctionsAnalyzed(schemaName: String, functions: List<ru.fso13.dbdocgen.core.metadata.Function>) {
                            SwingUtilities.invokeLater {
                                treePanel.addFunctions(schemaName, functions)
                            }
                        }
                        
                        override fun onSequencesAnalyzed(schemaName: String, sequences: List<ru.fso13.dbdocgen.core.metadata.Sequence>) {
                            SwingUtilities.invokeLater {
                                treePanel.addSequences(schemaName, sequences)
                            }
                        }
                        
                        override fun onRolesAnalyzed(roles: List<ru.fso13.dbdocgen.core.metadata.Role>) {
                            // Roles are database-level, not shown in tree
                        }
                        
                        override fun onAnalysisCompleted(metadata: ru.fso13.dbdocgen.core.metadata.DatabaseMetadata) {
                            SwingUtilities.invokeLater {
                                currentMetadata = metadata
                                DBDocGenLogger.info("Database metadata loaded successfully")
                            }
                        }
                        
                        override fun onAnalysisFailed(error: Throwable) {
                            SwingUtilities.invokeLater {
                                Messages.showErrorDialog(
                                    project,
                                    "Failed to load database metadata: ${error.message}",
                                    "Error"
                                )
                            }
                        }
                    }
                    
                    val metadata = analyzer!!.analyzeDatabase(
                        schemaFilter = config.schemaFilter,
                        useCache = true,
                        progressIndicator = indicator,
                        callback = callback
                    )
                    
                } catch (e: Exception) {
                    DBDocGenLogger.error("Failed to load database metadata", e)
                    SwingUtilities.invokeLater {
                        Messages.showErrorDialog(
                            project,
                            "Failed to load database metadata: ${e.message}",
                            "Error"
                        )
                    }
                }
            }
            
            override fun onCancel() {
                DBDocGenLogger.info("Database metadata loading cancelled by user")
            }
        })
    }
    
    private fun refreshDatabase() {
        loadDatabaseMetadata()
    }
    
    private fun generateDocumentation() {
        val metadata = currentMetadata
        if (metadata == null) {
            Messages.showWarningDialog(
                "Please connect to a database and load metadata first",
                "No Database Metadata"
            )
            return
        }
        
        val dialog = GenerateDocumentationDialog(project, metadata)
        if (dialog.showAndGet()) {
            val outputFile = dialog.getOutputFile()
            val format = dialog.getFormat()
            val options = dialog.getOptions()
            
            if (outputFile != null) {
                // Run generation in background thread
                Thread {
                    try {
                        DBDocGenLogger.info("Generating ${format.displayName} documentation...")
                        
                        val generator = when (format) {
                            GenerateDocumentationDialog.DocumentationFormat.HTML -> HtmlDocumentationGenerator()
                            GenerateDocumentationDialog.DocumentationFormat.MARKDOWN -> MarkdownDocumentationGenerator()
                            GenerateDocumentationDialog.DocumentationFormat.PDF -> PdfDocumentationGenerator()
                        }
                        
                        val resultFile = generator.generate(metadata, outputFile, options)
                        
                        SwingUtilities.invokeLater {
                            Messages.showInfoMessage(
                                "Documentation generated successfully!\n\nLocation: ${resultFile.absolutePath}",
                                "Success"
                            )
                        }
                    } catch (e: Exception) {
                        DBDocGenLogger.error("Failed to generate documentation", e)
                        SwingUtilities.invokeLater {
                            Messages.showErrorDialog(
                                "Failed to generate documentation: ${e.message}",
                                "Error"
                            )
                        }
                    }
                }.start()
            }
        }
    }
    
    private fun visualizeDatabase() {
        val metadata = currentMetadata
        if (metadata == null) {
            Messages.showWarningDialog(
                "Please connect to a database and load metadata first",
                "No Database Metadata"
            )
            return
        }
        
        val dialog = VisualizationDialog(project, metadata)
        if (dialog.showAndGet()) {
            val outputFile = dialog.getOutputFile()
            val visualizationType = dialog.getVisualizationType()
            
            if (outputFile != null) {
                // Run visualization in background thread
                Thread {
                    try {
                        DBDocGenLogger.info("Generating ${visualizationType.displayName}...")
                        
                        when (visualizationType) {
                            VisualizationDialog.VisualizationType.ER_DIAGRAM -> {
                                val options = dialog.getErDiagramOptions()
                                val exportFormat = dialog.getErDiagramExportFormat()
                                val generator = ErDiagramGenerator()
                                
                                val diagramFile = when (exportFormat) {
                                    VisualizationDialog.ErDiagramExportFormat.PLANTUML -> {
                                        File(outputFile, "${metadata.databaseName}_er_diagram.puml").also {
                                            generator.generatePlantUml(metadata, it, options)
                                        }
                                    }
                                    VisualizationDialog.ErDiagramExportFormat.PNG -> {
                                        File(outputFile, "${metadata.databaseName}_er_diagram.png").also {
                                            generator.generatePng(metadata, it, options)
                                        }
                                    }
                                    VisualizationDialog.ErDiagramExportFormat.SVG -> {
                                        File(outputFile, "${metadata.databaseName}_er_diagram.svg").also {
                                            generator.generateSvg(metadata, it, options)
                                        }
                                    }
                                    VisualizationDialog.ErDiagramExportFormat.PDF -> {
                                        File(outputFile, "${metadata.databaseName}_er_diagram.pdf").also {
                                            generator.generatePdf(metadata, it, options)
                                        }
                                    }
                                }
                                
                                SwingUtilities.invokeLater {
                                    val formatName = exportFormat.displayName
                                    Messages.showInfoMessage(
                                        "ER diagram generated successfully as $formatName!\n\nLocation: ${diagramFile.absolutePath}",
                                        "Success"
                                    )
                                }
                            }
                            VisualizationDialog.VisualizationType.DEPENDENCY_GRAPH -> {
                                val options = dialog.getDependencyGraphOptions()
                                val generator = DependencyDiagramGenerator()
                                val diagramFile = File(outputFile, "${metadata.databaseName}_dependency_graph.puml")
                                generator.generatePlantUml(metadata, diagramFile, options)
                                
                                SwingUtilities.invokeLater {
                                    Messages.showInfoMessage(
                                        "Dependency graph generated successfully!\n\nLocation: ${diagramFile.absolutePath}\n\nYou can view it using PlantUML or online at http://www.plantuml.com/plantuml/uml/",
                                        "Success"
                                    )
                                }
                            }
                            VisualizationDialog.VisualizationType.FUNCTION_CALL_GRAPH -> {
                                val options = dialog.getFunctionCallGraphOptions()
                                val generator = FunctionCallGraphGenerator()
                                val diagramFile = File(outputFile, "${metadata.databaseName}_function_call_graph.puml")
                                generator.generatePlantUml(metadata, diagramFile, options)
                                
                                SwingUtilities.invokeLater {
                                    Messages.showInfoMessage(
                                        "Function call graph generated successfully!\n\nLocation: ${diagramFile.absolutePath}\n\nYou can view it using PlantUML or online at http://www.plantuml.com/plantuml/uml/",
                                        "Success"
                                    )
                                }
                            }
                        }
                    } catch (e: Exception) {
                        DBDocGenLogger.error("Failed to generate visualization", e)
                        SwingUtilities.invokeLater {
                            Messages.showErrorDialog(
                                "Failed to generate visualization: ${e.message}",
                                "Error"
                            )
                        }
                    }
                }.start()
            }
        }
    }
    
    private fun exportDdl() {
        val metadata = currentMetadata
        val connection = currentConnection
        if (metadata == null || connection == null) {
            Messages.showWarningDialog(
                "Please connect to a database and load metadata first",
                "No Database Connection"
            )
            return
        }
        
        val dialog = ExportDdlDialog(project, metadata)
        if (dialog.showAndGet()) {
            val outputFile = dialog.getOutputFile()
            val options = dialog.getExportOptions()
            
            if (outputFile != null) {
                // Run export in background thread
                Thread {
                    try {
                        DBDocGenLogger.info("Exporting DDL to: ${outputFile.absolutePath}")
                        
                        val exporter = DdlExporter(connection, metadata)
                        val selectedSchemas = dialog.getSelectedSchemas()
                        val selectedTables = dialog.getSelectedTableNames()
                        exporter.exportToFile(outputFile, options, selectedSchemas, selectedTables)
                        
                        SwingUtilities.invokeLater {
                            Messages.showInfoMessage(
                                "DDL exported successfully!\n\nLocation: ${outputFile.absolutePath}",
                                "Export Successful"
                            )
                        }
                    } catch (e: Exception) {
                        DBDocGenLogger.error("Failed to export DDL", e)
                        SwingUtilities.invokeLater {
                            Messages.showErrorDialog(
                                "Failed to export DDL: ${e.message}",
                                "Export Error"
                            )
                        }
                    }
                }.start()
            }
        }
    }
    
    private fun showReports() {
        val metadata = currentMetadata
        if (metadata == null) {
            Messages.showWarningDialog(
                "Please connect to a database and load metadata first",
                "No Database Metadata"
            )
            return
        }
        
        val dialog = ReportsDialog(project, metadata)
        dialog.show()
    }
}

