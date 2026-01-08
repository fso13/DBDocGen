package ru.fso13.dbdocgen.ui.toolwindow

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import ru.fso13.dbdocgen.core.analyzer.DatabaseMetadataAnalyzer
import ru.fso13.dbdocgen.generator.html.HtmlDocumentationGenerator
import ru.fso13.dbdocgen.generator.markdown.MarkdownDocumentationGenerator
import ru.fso13.dbdocgen.generator.pdf.PdfDocumentationGenerator
import ru.fso13.dbdocgen.ui.dialogs.GenerateDocumentationDialog
import ru.fso13.dbdocgen.ui.dialogs.VisualizationDialog
import ru.fso13.dbdocgen.visualization.er.ErDiagramGenerator
import ru.fso13.dbdocgen.visualization.dependencies.DependencyDiagramGenerator
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.core.connection.ConnectionManager
import ru.fso13.dbdocgen.core.connection.ConnectionProfileService
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.ui.dialogs.ConnectionDialog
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
    
    private val connectionCombo = JComboBox<String>()
    private val refreshButton = JButton(I18n.get("toolwindow.refresh"))
    private val generateButton = JButton(I18n.get("toolwindow.generate"))
    private val visualizeButton = JButton(I18n.get("toolwindow.visualize"))
    
    init {
        createToolbar()
        createContent()
        loadSavedProfiles()
        setupTreeSelectionListener()
    }
    
    private fun createToolbar() {
        val toolbar = JToolBar()
        toolbar.isFloatable = false
        
        // Connection combo box
        connectionCombo.addItem("-- Select Connection --")
        connectionCombo.addActionListener {
            val selected = connectionCombo.selectedItem as? String
            if (selected != null && selected != "-- Select Connection --") {
                loadConnection(selected)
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
        val profiles = ConnectionProfileService.getInstance().getAllProfiles()
        profiles.forEach { profile ->
            connectionCombo.addItem(profile.name)
        }
    }
    
    private fun connectToDatabase(config: ConnectionConfig) {
        try {
            // Test connection first
            connectionManager.testConnection(config)
            
            // Create and store connection
            val connection = connectionManager.createConnection(config)
            currentConnection = connection
            currentConfig = config
            
            // Save profile if requested
            if (config.savePassword) {
                ConnectionProfileService.getInstance().saveProfile(config)
            }
            
            // Add to combo box if not already there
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
            connectionCombo.selectedItem = config.name
            
            // Load database metadata
            loadDatabaseMetadata()
            
            // Enable buttons
            refreshButton.isEnabled = true
            generateButton.isEnabled = true
            visualizeButton.isEnabled = true
            
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(
                this,
                I18n.get("connection.failed") + ": ${e.message}",
                I18n.get("error.connection"),
                JOptionPane.ERROR_MESSAGE
            )
            DBDocGenLogger.error("Failed to connect to database", e)
        }
    }
    
    private fun loadConnection(profileName: String) {
        val profileService = ConnectionProfileService.getInstance()
        val profiles = profileService.getAllProfiles()
        var config = profiles.find { it.name == profileName }
        
        // If profile found but password is null, try to load it
        if (config != null && config.password == null && config.savePassword) {
            config = profileService.loadProfile(config.id)
        }
        
        if (config != null) {
            connectToDatabase(config)
        } else {
            Messages.showErrorDialog(
                "Connection profile not found: $profileName",
                "Error"
            )
        }
    }
    
    private fun loadDatabaseMetadata() {
        val connection = currentConnection ?: return
        val config = currentConfig ?: return
        
        // Run in background thread
        Thread {
            try {
                DBDocGenLogger.info("Loading database metadata...")
                val analyzer = DatabaseMetadataAnalyzer(connection)
                val metadata = analyzer.analyzeDatabase(config.schemaFilter)
                
                // Update UI in EDT
                SwingUtilities.invokeLater {
                    currentMetadata = metadata
                    treePanel.updateTree(metadata)
                    DBDocGenLogger.info("Database metadata loaded successfully")
                }
            } catch (e: Exception) {
                DBDocGenLogger.error("Failed to load database metadata", e)
                SwingUtilities.invokeLater {
                    Messages.showErrorDialog(
                        "Failed to load database metadata: ${e.message}",
                        "Error"
                    )
                }
            }
        }.start()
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
                                val generator = ErDiagramGenerator()
                                val diagramFile = File(outputFile, "${metadata.databaseName}_er_diagram.puml")
                                generator.generatePlantUml(metadata, diagramFile, options)
                                
                                SwingUtilities.invokeLater {
                                    Messages.showInfoMessage(
                                        "ER diagram generated successfully!\n\nLocation: ${diagramFile.absolutePath}\n\nYou can view it using PlantUML or online at http://www.plantuml.com/plantuml/uml/",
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
                                SwingUtilities.invokeLater {
                                    Messages.showInfoMessage(
                                        "Function call graph visualization will be implemented soon",
                                        "Coming Soon"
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
}

