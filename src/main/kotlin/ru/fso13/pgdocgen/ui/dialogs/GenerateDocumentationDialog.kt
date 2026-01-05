package ru.fso13.pgdocgen.ui.dialogs

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.vfs.VirtualFile
import ru.fso13.pgdocgen.core.metadata.DatabaseMetadata
import ru.fso13.pgdocgen.generator.GenerationOptions
import ru.fso13.pgdocgen.generator.html.HtmlDocumentationGenerator
import ru.fso13.pgdocgen.utils.i18n.I18n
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
        val panel = JPanel(GridBagLayout())
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.anchor = GridBagConstraints.WEST
        
        // Format selection
        gbc.gridx = 0
        gbc.gridy = 0
        panel.add(JLabel("Format:"), gbc)
        gbc.gridx = 1
        gbc.fill = GridBagConstraints.HORIZONTAL
        gbc.weightx = 1.0
        panel.add(formatCombo, gbc)
        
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
        
        // Options
        gbc.gridx = 0
        gbc.gridy = 3
        gbc.gridwidth = 3
        panel.add(JLabel("<html><b>Options:</b></html>"), gbc)
        
        gbc.gridy = 4
        panel.add(includeViewsCheckbox, gbc)
        
        gbc.gridy = 5
        panel.add(includeFunctionsCheckbox, gbc)
        
        gbc.gridy = 6
        panel.add(includeSequencesCheckbox, gbc)
        
        gbc.gridy = 7
        panel.add(includeIndexesCheckbox, gbc)
        
        gbc.gridy = 8
        panel.add(includeConstraintsCheckbox, gbc)
        
        gbc.gridy = 9
        panel.add(includeCommentsCheckbox, gbc)
        
        gbc.gridy = 10
        panel.add(includeRowCountsCheckbox, gbc)
        
        gbc.gridy = 11
        panel.add(includeSizesCheckbox, gbc)
        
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
    
    fun getFormat(): DocumentationFormat = formatCombo.selectedItem as DocumentationFormat
    
    fun getOptions(): GenerationOptions {
        return GenerationOptions(
            includeSchemas = emptyList(), // All schemas
            includeTables = emptyList(), // All tables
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

