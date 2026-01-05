package ru.fso13.pgdocgen.ui.dialogs

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import ru.fso13.pgdocgen.core.metadata.DatabaseMetadata
import ru.fso13.pgdocgen.visualization.er.ErDiagramOptions
import ru.fso13.pgdocgen.visualization.dependencies.DependencyGraphOptions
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
    
    // Common options
    private val schemaFilterField = JTextField()
    private val tableFilterField = JTextField()
    
    // ER Diagram options
    private val showColumnsCheckbox = JCheckBox("Show Columns", true)
    private val showDataTypesCheckbox = JCheckBox("Show Data Types", true)
    private val showPrimaryKeysCheckbox = JCheckBox("Show Primary Keys", true)
    private val showForeignKeysCheckbox = JCheckBox("Show Foreign Keys", true)
    
    // Dependency Graph options
    private val showSchemaNameCheckbox = JCheckBox("Show Schema Name", true)
    private val colorByDepthCheckbox = JCheckBox("Color by Depth", true)
    private val showCyclesCheckbox = JCheckBox("Highlight Cycles", true)
    
    // Options panel container
    private val optionsPanel = JPanel(GridBagLayout())
    private val erOptionsPanel = JPanel(GridBagLayout())
    private val dependencyOptionsPanel = JPanel(GridBagLayout())
    
    private var outputFile: File? = null
    
    enum class VisualizationType(val displayName: String) {
        ER_DIAGRAM("ER Diagram (PlantUML)"),
        DEPENDENCY_GRAPH("Dependency Graph"),
        FUNCTION_CALL_GRAPH("Function Call Graph");
        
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
        }
        
        // Initialize options panels
        createErOptionsPanel()
        createDependencyOptionsPanel()
        updateOptionsPanel()
    }
    
    override fun createCenterPanel(): JComponent {
        val panel = JPanel(GridBagLayout())
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        
        // Visualization type
        gbc.gridx = 0
        gbc.gridy = 0
        panel.add(JLabel("Visualization Type:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(visualizationTypeCombo, gbc)
        
        // Output path
        gbc.gridx = 0
        gbc.gridy = 1
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        panel.add(JLabel("Output Path:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(outputPathField, gbc)
        gbc.gridx = 2
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        panel.add(browseButton, gbc)
        
        // Separator
        gbc.gridx = 0
        gbc.gridy = 2
        gbc.gridwidth = 3
        gbc.fill = GridBagConstraints.HORIZONTAL
        panel.add(JSeparator(), gbc)
        
        // Common options (always visible)
        gbc.gridy = 3
        gbc.gridwidth = 3
        panel.add(JLabel("<html><b>Common Options:</b></html>"), gbc)
        
        gbc.gridy = 4
        panel.add(JLabel("Schema Filter (comma-separated, empty for all):"), gbc)
        gbc.gridy = 5
        panel.add(schemaFilterField, gbc)
        
        gbc.gridy = 6
        panel.add(JLabel("Table Filter (comma-separated, empty for all):"), gbc)
        gbc.gridy = 7
        panel.add(tableFilterField, gbc)
        
        // Separator
        gbc.gridy = 8
        panel.add(JSeparator(), gbc)
        
        // Options panel (dynamic based on visualization type)
        gbc.gridy = 9
        gbc.gridwidth = 3
        gbc.fill = GridBagConstraints.BOTH
        gbc.weighty = 1.0
        optionsPanel.preferredSize = java.awt.Dimension(500, 200)
        panel.add(optionsPanel, gbc)
        
        return panel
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
                optionsPanel.add(JLabel("Options for function call graph will be available soon"), gbc)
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
        val schemaFilter = schemaFilterField.text.trim()
            .takeIf { it.isNotEmpty() }
            ?.split(",")
            ?.map { it.trim() }
            ?: emptyList()
        
        val tableFilter = tableFilterField.text.trim()
            .takeIf { it.isNotEmpty() }
            ?.split(",")
            ?.map { it.trim() }
            ?: emptyList()
        
        return ErDiagramOptions(
            schemaFilter = schemaFilter,
            tableFilter = tableFilter,
            showColumns = showColumnsCheckbox.isSelected,
            showDataTypes = showDataTypesCheckbox.isSelected,
            showPrimaryKeys = showPrimaryKeysCheckbox.isSelected,
            showForeignKeys = showForeignKeysCheckbox.isSelected
        )
    }
    
    fun getDependencyGraphOptions(): DependencyGraphOptions {
        val schemaFilter = schemaFilterField.text.trim()
            .takeIf { it.isNotEmpty() }
            ?.split(",")
            ?.map { it.trim() }
            ?: emptyList()
        
        val tableFilter = tableFilterField.text.trim()
            .takeIf { it.isNotEmpty() }
            ?.split(",")
            ?.map { it.trim() }
            ?: emptyList()
        
        return DependencyGraphOptions(
            schemaFilter = schemaFilter,
            tableFilter = tableFilter,
            showSchemaName = showSchemaNameCheckbox.isSelected,
            colorByDepth = colorByDepthCheckbox.isSelected,
            showCycles = showCyclesCheckbox.isSelected
        )
    }
}

