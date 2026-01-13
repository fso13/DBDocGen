package ru.fso13.dbdocgen.ui.dialogs

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import ru.fso13.dbdocgen.core.export.DdlExportOptions
import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.ui.components.SchemaTableSelector
import java.awt.BorderLayout
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.io.File
import javax.swing.*

/**
 * Dialog for exporting DDL scripts
 */
class ExportDdlDialog(
    project: Project,
    private val metadata: DatabaseMetadata
) : DialogWrapper(project) {
    
    private val outputPathField = JTextField()
    private val browseButton = JButton("Browse...")
    
    // Schema and table selector
    private val schemaTableSelector = SchemaTableSelector(metadata)
    
    // Export mode
    private val structureOnlyRadio = JRadioButton("Structure Only (DDL)", true)
    private val withDataRadio = JRadioButton("Structure + Data (DDL + INSERT)")
    private val buttonGroup = ButtonGroup()
    
    // Formatting options
    private val formatSqlCheckbox = JCheckBox("Format SQL", true)
    private val includeCommentsCheckbox = JCheckBox("Include Comments", true)
    private val useIfNotExistsCheckbox = JCheckBox("Use IF NOT EXISTS", false)
    private val includeDropsCheckbox = JCheckBox("Include DROP Statements", false)
    
    // Object type options
    private val includeSchemasCheckbox = JCheckBox("Include Schemas", true)
    private val includeTablesCheckbox = JCheckBox("Include Tables", true)
    private val includeIndexesCheckbox = JCheckBox("Include Indexes", true)
    private val includeConstraintsCheckbox = JCheckBox("Include Constraints", true)
    private val includeViewsCheckbox = JCheckBox("Include Views", true)
    private val includeFunctionsCheckbox = JCheckBox("Include Functions", true)
    private val includeSequencesCheckbox = JCheckBox("Include Sequences", true)
    private val includeTriggersCheckbox = JCheckBox("Include Triggers", true)
    
    private var outputFile: File? = null
    
    init {
        title = "Export DDL"
        init()
        
        // Set default output path
        val defaultPath = File(System.getProperty("user.home"), "Documents/${metadata.databaseName}_ddl.sql")
        outputPathField.text = defaultPath.absolutePath
        
        // Radio button group
        buttonGroup.add(structureOnlyRadio)
        buttonGroup.add(withDataRadio)
        
        // Browse button
        browseButton.addActionListener {
            val descriptor = FileChooserDescriptor(false, false, false, false, false, false)
                .withTitle("Select Output File")
                .withDescription("Select SQL file where DDL will be exported")
            
            FileChooser.chooseFiles(descriptor, project, null) { files ->
                if (files.isNotEmpty()) {
                    outputPathField.text = files[0].path
                }
            }
        }
        
        // Update data option when structure/data selection changes
        structureOnlyRadio.addActionListener {
            updateDataOptionEnabled()
        }
        withDataRadio.addActionListener {
            updateDataOptionEnabled()
        }
        
        updateDataOptionEnabled()
    }
    
    private fun updateDataOptionEnabled() {
        // When "Structure + Data" is selected, ensure tables are included
        if (withDataRadio.isSelected) {
            includeTablesCheckbox.isSelected = true
            includeTablesCheckbox.isEnabled = false
        } else {
            includeTablesCheckbox.isEnabled = true
        }
    }
    
    override fun createCenterPanel(): JComponent {
        val mainPanel = JPanel(BorderLayout())
        
        // Top panel with output path
        val topPanel = JPanel(GridBagLayout())
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        
        // Output path
        gbc.gridx = 0
        gbc.gridy = 0
        topPanel.add(JLabel("Output File:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        topPanel.add(outputPathField, gbc)
        gbc.gridx = 2
        gbc.fill = GridBagConstraints.NONE
        gbc.weightx = 0.0
        topPanel.add(browseButton, gbc)
        
        mainPanel.add(topPanel, BorderLayout.NORTH)
        
        // Center panel with tabs
        val centerPanel = JPanel(BorderLayout())
        val tabbedPane = JTabbedPane()
        
        // Schema/Table selection tab
        tabbedPane.addTab("Objects", schemaTableSelector)
        
        // Export mode tab
        val modePanel = JPanel(GridBagLayout())
        val modeGbc = GridBagConstraints()
        modeGbc.insets = java.awt.Insets(5, 5, 5, 5)
        modeGbc.anchor = GridBagConstraints.WEST
        
        modeGbc.gridx = 0
        modeGbc.gridy = 0
        modePanel.add(JLabel("<html><b>Export Mode:</b></html>"), modeGbc)
        
        modeGbc.gridy = 1
        modePanel.add(structureOnlyRadio, modeGbc)
        
        modeGbc.gridy = 2
        modePanel.add(withDataRadio, modeGbc)
        
        modeGbc.gridy = 3
        modePanel.add(Box.createVerticalStrut(10), modeGbc)
        
        modeGbc.gridy = 4
        modePanel.add(JLabel("<html><b>Formatting Options:</b></html>"), modeGbc)
        
        modeGbc.gridy = 5
        modePanel.add(formatSqlCheckbox, modeGbc)
        
        modeGbc.gridy = 6
        modePanel.add(includeCommentsCheckbox, modeGbc)
        
        modeGbc.gridy = 7
        modePanel.add(useIfNotExistsCheckbox, modeGbc)
        
        modeGbc.gridy = 8
        modePanel.add(includeDropsCheckbox, modeGbc)
        
        tabbedPane.addTab("Options", modePanel)
        
        // Object types tab
        val objectTypesPanel = JPanel(GridBagLayout())
        val typesGbc = GridBagConstraints()
        typesGbc.insets = java.awt.Insets(5, 5, 5, 5)
        typesGbc.anchor = GridBagConstraints.WEST
        
        typesGbc.gridx = 0
        typesGbc.gridy = 0
        objectTypesPanel.add(JLabel("<html><b>Include Object Types:</b></html>"), typesGbc)
        
        typesGbc.gridy = 1
        objectTypesPanel.add(includeSchemasCheckbox, typesGbc)
        
        typesGbc.gridy = 2
        objectTypesPanel.add(includeTablesCheckbox, typesGbc)
        
        typesGbc.gridy = 3
        objectTypesPanel.add(includeSequencesCheckbox, typesGbc)
        
        typesGbc.gridy = 4
        objectTypesPanel.add(includeIndexesCheckbox, typesGbc)
        
        typesGbc.gridy = 5
        objectTypesPanel.add(includeConstraintsCheckbox, typesGbc)
        
        typesGbc.gridy = 6
        objectTypesPanel.add(includeTriggersCheckbox, typesGbc)
        
        typesGbc.gridy = 7
        objectTypesPanel.add(includeViewsCheckbox, typesGbc)
        
        typesGbc.gridy = 8
        objectTypesPanel.add(includeFunctionsCheckbox, typesGbc)
        
        tabbedPane.addTab("Object Types", objectTypesPanel)
        
        centerPanel.add(tabbedPane, BorderLayout.CENTER)
        mainPanel.add(centerPanel, BorderLayout.CENTER)
        
        return mainPanel
    }
    
    override fun doOKAction() {
        val outputPath = outputPathField.text.trim()
        if (outputPath.isEmpty()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Please specify output file path",
                "Validation Error",
                JOptionPane.WARNING_MESSAGE
            )
            return
        }
        
        val outputFile = File(outputPath)
        val parentDir = outputFile.parentFile
        if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
            JOptionPane.showMessageDialog(
                contentPanel,
                "Cannot create output directory: ${parentDir.absolutePath}",
                "Error",
                JOptionPane.ERROR_MESSAGE
            )
            return
        }
        
        this.outputFile = outputFile
        super.doOKAction()
    }
    
    fun getOutputFile(): File? = outputFile
    
    fun getExportOptions(): DdlExportOptions {
        return DdlExportOptions(
            includeData = withDataRadio.isSelected,
            formatSql = formatSqlCheckbox.isSelected,
            includeSchemas = includeSchemasCheckbox.isSelected,
            includeTables = includeTablesCheckbox.isSelected,
            includeIndexes = includeIndexesCheckbox.isSelected,
            includeConstraints = includeConstraintsCheckbox.isSelected,
            includeViews = includeViewsCheckbox.isSelected,
            includeFunctions = includeFunctionsCheckbox.isSelected,
            includeSequences = includeSequencesCheckbox.isSelected,
            includeTriggers = includeTriggersCheckbox.isSelected,
            includeComments = includeCommentsCheckbox.isSelected,
            includeSetStatements = true,
            useIfNotExists = useIfNotExistsCheckbox.isSelected,
            includeDrops = includeDropsCheckbox.isSelected
        )
    }
    
    fun getSelectedSchemas(): List<String> {
        return schemaTableSelector.getSelectedSchemas()
    }
    
    fun getSelectedTableNames(): List<String> {
        return schemaTableSelector.getSelectedTableNames()
    }
}
