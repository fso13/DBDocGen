package ru.fso13.pgdocgen.ui.dialogs

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.vfs.VirtualFile
import ru.fso13.pgdocgen.core.metadata.DatabaseMetadata
import ru.fso13.pgdocgen.generator.GenerationOptions
import ru.fso13.pgdocgen.generator.html.HtmlDocumentationGenerator
import ru.fso13.pgdocgen.ui.components.SchemaTableSelector
import ru.fso13.pgdocgen.utils.i18n.I18n
import java.awt.BorderLayout
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.io.File
import javax.swing.*

/**
 * Dialog for generating documentation
 */
class GenerateDocumentationDialog(
    project: Project,
    private val metadata: DatabaseMetadata
) : DialogWrapper(project) {
    
    private val formatCombo = JComboBox<DocumentationFormat>(DocumentationFormat.values())
    private val outputPathField = JTextField()
    private val browseButton = JButton("Browse...")
    
    // Schema and table selector
    private val schemaTableSelector = SchemaTableSelector(metadata)
    
    // Options
    private val includeViewsCheckbox = JCheckBox("Include Views", true)
    private val includeFunctionsCheckbox = JCheckBox("Include Functions", true)
    private val includeSequencesCheckbox = JCheckBox("Include Sequences", true)
    private val includeIndexesCheckbox = JCheckBox("Include Indexes", true)
    private val includeConstraintsCheckbox = JCheckBox("Include Constraints", true)
    private val includeCommentsCheckbox = JCheckBox("Include Comments", true)
    private val includeRowCountsCheckbox = JCheckBox("Include Row Counts", false)
    private val includeSizesCheckbox = JCheckBox("Include Table Sizes", true)
    
    private var outputFile: File? = null
    
    enum class DocumentationFormat(val displayName: String) {
        HTML("HTML"),
        MARKDOWN("Markdown"),
        PDF("PDF");
        
        override fun toString(): String = displayName
    }
    
    init {
        title = "Generate Documentation"
        init()
        
        // Set default output path
        val defaultPath = File(System.getProperty("user.home"), "Documents/${metadata.databaseName}_docs")
        outputPathField.text = defaultPath.absolutePath
        
        // Browse button
        browseButton.addActionListener {
            val descriptor = FileChooserDescriptor(false, true, false, false, false, false)
                .withTitle("Select Output Directory")
                .withDescription("Select directory where documentation will be generated")
            
            FileChooser.chooseFiles(descriptor, project, null) { files ->
                if (files.isNotEmpty()) {
                    outputPathField.text = files[0].path
                }
            }
        }
    }
    
    override fun createCenterPanel(): JComponent {
        val mainPanel = JPanel(BorderLayout())
        
        // Top panel with format and output path
        val topPanel = JPanel(GridBagLayout())
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        
        // Format selection
        gbc.gridx = 0
        gbc.gridy = 0
        topPanel.add(JLabel("Format:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        topPanel.add(formatCombo, gbc)
        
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
        
        mainPanel.add(topPanel, BorderLayout.NORTH)
        
        // Center panel with schema/table selector and options
        val centerPanel = JPanel(BorderLayout())
        
        // Create tabbed pane for schema/table selection and options
        val tabbedPane = JTabbedPane()
        
        // Schema/Table selection tab
        tabbedPane.addTab("Schemas & Tables", schemaTableSelector)
        
        // Options tab
        val optionsPanel = JPanel(GridBagLayout())
        val optionsGbc = GridBagConstraints()
        optionsGbc.insets = java.awt.Insets(5, 5, 5, 5)
        optionsGbc.anchor = GridBagConstraints.WEST
        
        optionsGbc.gridx = 0
        optionsGbc.gridy = 0
        optionsPanel.add(JLabel("<html><b>Include in Documentation:</b></html>"), optionsGbc)
        
        optionsGbc.gridy = 1
        optionsPanel.add(includeViewsCheckbox, optionsGbc)
        
        optionsGbc.gridy = 2
        optionsPanel.add(includeFunctionsCheckbox, optionsGbc)
        
        optionsGbc.gridy = 3
        optionsPanel.add(includeSequencesCheckbox, optionsGbc)
        
        optionsGbc.gridy = 4
        optionsPanel.add(includeIndexesCheckbox, optionsGbc)
        
        optionsGbc.gridy = 5
        optionsPanel.add(includeConstraintsCheckbox, optionsGbc)
        
        optionsGbc.gridy = 6
        optionsPanel.add(includeCommentsCheckbox, optionsGbc)
        
        optionsGbc.gridy = 7
        optionsPanel.add(includeRowCountsCheckbox, optionsGbc)
        
        optionsGbc.gridy = 8
        optionsPanel.add(includeSizesCheckbox, optionsGbc)
        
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
    
    fun getFormat(): DocumentationFormat = formatCombo.selectedItem as DocumentationFormat
    
    fun getOptions(): GenerationOptions {
        // getSelectedSchemas() and getSelectedTableNames() already return empty list if all are selected
        return GenerationOptions(
            includeSchemas = schemaTableSelector.getSelectedSchemas(),
            includeTables = schemaTableSelector.getSelectedTableNames(),
            includeViews = includeViewsCheckbox.isSelected,
            includeFunctions = includeFunctionsCheckbox.isSelected,
            includeSequences = includeSequencesCheckbox.isSelected,
            includeIndexes = includeIndexesCheckbox.isSelected,
            includeConstraints = includeConstraintsCheckbox.isSelected,
            includeComments = includeCommentsCheckbox.isSelected,
            includeRowCounts = includeRowCountsCheckbox.isSelected,
            includeSizes = includeSizesCheckbox.isSelected
        )
    }
}

