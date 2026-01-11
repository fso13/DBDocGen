package ru.fso13.dbdocgen.ui.dialogs

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.ui.components.SchemaTableSelector
import ru.fso13.dbdocgen.visualization.er.ErDiagramOptions
import ru.fso13.dbdocgen.visualization.dependencies.DependencyGraphOptions
import ru.fso13.dbdocgen.visualization.functions.FunctionCallGraphOptions
import java.awt.BorderLayout
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.io.File
import javax.swing.*

/**
 * Dialog for database visualization
 */
class VisualizationDialog(
    project: Project,
    private val metadata: DatabaseMetadata
) : DialogWrapper(project) {
    
    private val visualizationTypeCombo = JComboBox<VisualizationType>(VisualizationType.values())
    private val outputPathField = JTextField()
    private val browseButton = JButton("Browse...")
    
    // Schema and table selector
    private val schemaTableSelector = SchemaTableSelector(metadata)
    
    // ER Diagram options
    private val showColumnsCheckbox = JCheckBox("Show Columns", true)
    private val showDataTypesCheckbox = JCheckBox("Show Data Types", true)
    private val showPrimaryKeysCheckbox = JCheckBox("Show Primary Keys", true)
    private val showForeignKeysCheckbox = JCheckBox("Show Foreign Keys", true)
    private val showIndexesCheckbox = JCheckBox("Show Indexes", false)
    private val exportFormatCombo = JComboBox<ErDiagramExportFormat>(ErDiagramExportFormat.values())
    private val tablePrefixField = JTextField()
    
    // Dependency Graph options
    private val showSchemaNameCheckbox = JCheckBox("Show Schema Name", true)
    private val colorByDepthCheckbox = JCheckBox("Color by Depth", true)
    private val showCyclesCheckbox = JCheckBox("Highlight Cycles", true)
    
    // Function Call Graph options
    private val functionShowSchemaNameCheckbox = JCheckBox("Show Schema Name", true)
    private val functionShowLanguageCheckbox = JCheckBox("Show Language", true)
    private val functionColorByDepthCheckbox = JCheckBox("Color by Depth", true)
    private val functionShowRecursionCheckbox = JCheckBox("Highlight Recursion", true)
    private val functionIncludeBuiltinCheckbox = JCheckBox("Include Built-in Functions", false)
    
    // Options panel container
    private val optionsPanel = JPanel(GridBagLayout())
    private val erOptionsPanel = JPanel(GridBagLayout())
    private val dependencyOptionsPanel = JPanel(GridBagLayout())
    private val functionCallGraphOptionsPanel = JPanel(GridBagLayout())
    private val topPanel = JPanel(GridBagLayout())
    private val formatLabel = JLabel("Export Format:")
    
    private var outputFile: File? = null
    
    enum class VisualizationType(val displayName: String) {
        ER_DIAGRAM("ER Diagram (PlantUML)"),
        DEPENDENCY_GRAPH("Dependency Graph"),
        FUNCTION_CALL_GRAPH("Function Call Graph");
        
        override fun toString(): String = displayName
    }
    
    enum class ErDiagramExportFormat(val displayName: String, val extension: String) {
        PLANTUML("PlantUML (.puml)", "puml"),
        PNG("PNG Image", "png"),
        SVG("SVG Image", "svg"),
        PDF("PDF Document", "pdf");
        
        override fun toString(): String = displayName
    }
    
    init {
        title = "Visualize Database"
        init()
        
        // Set default output path
        val defaultPath = File(System.getProperty("user.home"), "Documents/${metadata.databaseName}_diagrams")
        outputPathField.text = defaultPath.absolutePath
        
        // Browse button
        browseButton.addActionListener {
            val descriptor = FileChooserDescriptor(false, true, false, false, false, false)
                .withTitle("Select Output Directory")
                .withDescription("Select directory where diagrams will be saved")
            
            FileChooser.chooseFiles(descriptor, project, null) { files ->
                if (files.isNotEmpty()) {
                    outputPathField.text = files[0].path
                }
            }
        }
        
        // Update options panel when visualization type changes
        visualizationTypeCombo.addActionListener {
            updateOptionsPanel()
            updateExportFormatVisibility()
        }
        
        // Initialize export format visibility
        updateExportFormatVisibility()
        
        // Initialize options panels
        createErOptionsPanel()
        createDependencyOptionsPanel()
        createFunctionCallGraphOptionsPanel()
        updateOptionsPanel()
    }
    
    override fun createCenterPanel(): JComponent {
        val mainPanel = JPanel(BorderLayout())
        
        // Top panel with visualization type and output path
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        
        // Visualization type
        gbc.gridx = 0
        gbc.gridy = 0
        topPanel.add(JLabel("Visualization Type:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        topPanel.add(visualizationTypeCombo, gbc)
        
        // Output path
        gbc.gridx = 0
        gbc.gridy = 1
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        topPanel.add(JLabel("Output Path:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        topPanel.add(outputPathField, gbc)
        gbc.gridx = 2
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        topPanel.add(browseButton, gbc)
        
        // Export format (only for ER diagrams)
        gbc.gridx = 0
        gbc.gridy = 2
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        formatLabel.isVisible = visualizationTypeCombo.selectedItem == VisualizationType.ER_DIAGRAM
        topPanel.add(formatLabel, gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        exportFormatCombo.isVisible = visualizationTypeCombo.selectedItem == VisualizationType.ER_DIAGRAM
        topPanel.add(exportFormatCombo, gbc)
        
        mainPanel.add(topPanel, BorderLayout.NORTH)
        
        // Center panel with tabbed pane
        val centerPanel = JPanel(BorderLayout())
        val tabbedPane = JTabbedPane()
        
        // Schema/Table selection tab
        tabbedPane.addTab("Schemas & Tables", schemaTableSelector)
        
        // Visualization-specific options tab
        tabbedPane.addTab("Options", optionsPanel)
        
        centerPanel.add(tabbedPane, BorderLayout.CENTER)
        mainPanel.add(centerPanel, BorderLayout.CENTER)
        
        return mainPanel
    }
    
    override fun doOKAction() {
        val outputPath = outputPathField.text.trim()
        if (outputPath.isEmpty()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Please specify output path",
                "Validation Error",
                JOptionPane.WARNING_MESSAGE
            )
            return
        }
        
        val outputDir = File(outputPath)
        if (!outputDir.exists() && !outputDir.mkdirs()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Cannot create output directory: $outputPath",
                "Error",
                JOptionPane.ERROR_MESSAGE
            )
            return
        }
        
        outputFile = outputDir
        super.doOKAction()
    }
    
    fun getOutputFile(): File? = outputFile
    
    fun getVisualizationType(): VisualizationType = visualizationTypeCombo.selectedItem as VisualizationType
    
    private fun createErOptionsPanel() {
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        gbc.gridx = 0
        gbc.gridy = 0
        
        erOptionsPanel.add(JLabel("<html><b>ER Diagram Options:</b></html>"), gbc)
        
        gbc.gridy = 1
        erOptionsPanel.add(showColumnsCheckbox, gbc)
        
        gbc.gridy = 2
        erOptionsPanel.add(showDataTypesCheckbox, gbc)
        
        gbc.gridy = 3
        erOptionsPanel.add(showPrimaryKeysCheckbox, gbc)
        
        gbc.gridy = 4
        erOptionsPanel.add(showForeignKeysCheckbox, gbc)
        
        gbc.gridy = 5
        erOptionsPanel.add(showIndexesCheckbox, gbc)
        
        gbc.gridy = 6
        erOptionsPanel.add(JSeparator(), gbc)
        
        gbc.gridy = 7
        erOptionsPanel.add(JLabel("<html><b>Filter Options:</b></html>"), gbc)
        
        gbc.gridy = 8
        erOptionsPanel.add(JLabel("Table Name Prefixes (comma-separated):"), gbc)
        
        gbc.gridy = 9
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        tablePrefixField.toolTipText = "Enter table name prefixes separated by commas (e.g., user_, order_)"
        erOptionsPanel.add(tablePrefixField, gbc)
    }
    
    private fun updateExportFormatVisibility() {
        val isErDiagram = visualizationTypeCombo.selectedItem == VisualizationType.ER_DIAGRAM
        formatLabel.isVisible = isErDiagram
        exportFormatCombo.isVisible = isErDiagram
        topPanel.revalidate()
        topPanel.repaint()
    }
    
    private fun createDependencyOptionsPanel() {
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        gbc.gridx = 0
        gbc.gridy = 0
        
        dependencyOptionsPanel.add(JLabel("<html><b>Dependency Graph Options:</b></html>"), gbc)
        
        gbc.gridy = 1
        dependencyOptionsPanel.add(showSchemaNameCheckbox, gbc)
        
        gbc.gridy = 2
        dependencyOptionsPanel.add(colorByDepthCheckbox, gbc)
        
        gbc.gridy = 3
        dependencyOptionsPanel.add(showCyclesCheckbox, gbc)
    }
    
    private fun createFunctionCallGraphOptionsPanel() {
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        gbc.gridx = 0
        gbc.gridy = 0
        
        functionCallGraphOptionsPanel.add(JLabel("<html><b>Function Call Graph Options:</b></html>"), gbc)
        
        gbc.gridy = 1
        functionCallGraphOptionsPanel.add(functionShowSchemaNameCheckbox, gbc)
        
        gbc.gridy = 2
        functionCallGraphOptionsPanel.add(functionShowLanguageCheckbox, gbc)
        
        gbc.gridy = 3
        functionCallGraphOptionsPanel.add(functionColorByDepthCheckbox, gbc)
        
        gbc.gridy = 4
        functionCallGraphOptionsPanel.add(functionShowRecursionCheckbox, gbc)
        
        gbc.gridy = 5
        functionCallGraphOptionsPanel.add(functionIncludeBuiltinCheckbox, gbc)
    }
    
    private fun updateOptionsPanel() {
        optionsPanel.removeAll()
        
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.NORTHWEST
        gbc.gridx = 0
        gbc.gridy = 0
        gbc.fill = GridBagConstraints.BOTH
        gbc.weightx = 1.0
        gbc.weighty = 1.0
        
        when (visualizationTypeCombo.selectedItem as? VisualizationType) {
            VisualizationType.ER_DIAGRAM -> {
                optionsPanel.add(erOptionsPanel, gbc)
            }
            VisualizationType.DEPENDENCY_GRAPH -> {
                optionsPanel.add(dependencyOptionsPanel, gbc)
            }
            VisualizationType.FUNCTION_CALL_GRAPH -> {
                optionsPanel.add(functionCallGraphOptionsPanel, gbc)
            }
            else -> {
                // No specific options
            }
        }
        
        optionsPanel.revalidate()
        optionsPanel.repaint()
        pack()
    }
    
    fun getErDiagramOptions(): ErDiagramOptions {
        // getSelectedSchemas() and getSelectedTableNames() already return empty list if all are selected
        val tablePrefixes = tablePrefixField.text.trim()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        
        return ErDiagramOptions(
            schemaFilter = schemaTableSelector.getSelectedSchemas(),
            tableFilter = schemaTableSelector.getSelectedTableNames(),
            tableNamePrefixes = tablePrefixes,
            showColumns = showColumnsCheckbox.isSelected,
            showDataTypes = showDataTypesCheckbox.isSelected,
            showPrimaryKeys = showPrimaryKeysCheckbox.isSelected,
            showForeignKeys = showForeignKeysCheckbox.isSelected,
            showIndexes = showIndexesCheckbox.isSelected
        )
    }
    
    fun getErDiagramExportFormat(): ErDiagramExportFormat = exportFormatCombo.selectedItem as ErDiagramExportFormat
    
    fun getDependencyGraphOptions(): DependencyGraphOptions {
        // getSelectedSchemas() and getSelectedTableNames() already return empty list if all are selected
        return DependencyGraphOptions(
            schemaFilter = schemaTableSelector.getSelectedSchemas(),
            tableFilter = schemaTableSelector.getSelectedTableNames(),
            showSchemaName = showSchemaNameCheckbox.isSelected,
            colorByDepth = colorByDepthCheckbox.isSelected,
            showCycles = showCyclesCheckbox.isSelected
        )
    }
    
    fun getFunctionCallGraphOptions(): FunctionCallGraphOptions {
        // getSelectedSchemas() already returns empty list if all are selected
        // For functions, we use schema filter only (function filter is empty = all functions)
        return FunctionCallGraphOptions(
            schemaFilter = schemaTableSelector.getSelectedSchemas(),
            functionFilter = emptyList(), // All functions (could be extended later with function selector)
            showSchemaName = functionShowSchemaNameCheckbox.isSelected,
            showLanguage = functionShowLanguageCheckbox.isSelected,
            colorByDepth = functionColorByDepthCheckbox.isSelected,
            showRecursion = functionShowRecursionCheckbox.isSelected,
            includeBuiltinFunctions = functionIncludeBuiltinCheckbox.isSelected
        )
    }
}

