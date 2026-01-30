package ru.fso13.dbdocgen.ui.dialogs

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.reports.DatabaseReportGenerator
import ru.fso13.dbdocgen.core.reports.DatabaseStatistics
import ru.fso13.dbdocgen.core.reports.DatabaseIssue
import ru.fso13.dbdocgen.core.reports.IssueSeverity
import ru.fso13.dbdocgen.core.reports.IssueCategory
import ru.fso13.dbdocgen.core.reports.NamingConventionAnalysis
import ru.fso13.dbdocgen.core.reports.NamingIssue
import ru.fso13.dbdocgen.core.reports.ReportExporter
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Dimension
import java.awt.Font
import java.io.File
import javax.swing.*
import javax.swing.filechooser.FileNameExtensionFilter
import javax.swing.table.DefaultTableCellRenderer
import javax.swing.table.DefaultTableModel

/**
 * Dialog for displaying database reports including statistics, issues, and naming analysis
 */
class ReportsDialog(
    project: Project,
    private val metadata: DatabaseMetadata
) : DialogWrapper(project) {
    
    private val reportGenerator = DatabaseReportGenerator(metadata)
    private val tabbedPane = JTabbedPane()
    
    private lateinit var statisticsPanel: JPanel
    private lateinit var issuesPanel: JPanel
    private lateinit var namingPanel: JPanel
    
    private lateinit var issuesTable: JTable
    private lateinit var namingIssuesTable: JTable
    
    private var statistics: DatabaseStatistics? = null
    private var issues: List<DatabaseIssue> = emptyList()
    private var namingAnalysis: NamingConventionAnalysis? = null
    
    init {
        title = "Database Reports - ${metadata.databaseName}"
        init()
        
        // Generate reports
        generateReports()
        
        // Build UI
        buildStatisticsPanel()
        buildIssuesPanel()
        buildNamingPanel()
        
        // Add tabs
        tabbedPane.addTab("Statistics", statisticsPanel)
        tabbedPane.addTab("Issues", issuesPanel)
        tabbedPane.addTab("Naming Analysis", namingPanel)
    }
    
    private fun generateReports() {
        try {
            statistics = reportGenerator.generateStatistics()
            issues = reportGenerator.identifyIssues()
            namingAnalysis = reportGenerator.analyzeNamingConventions()
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(
                null,
                "Error generating reports: ${e.message}",
                "Error",
                JOptionPane.ERROR_MESSAGE
            )
        }
    }
    
    private fun buildStatisticsPanel() {
        val stats = statistics ?: return
        
        statisticsPanel = JPanel(BorderLayout())
        
        val scrollPane = JScrollPane()
        val contentPanel = JPanel()
        contentPanel.layout = BoxLayout(contentPanel, BoxLayout.Y_AXIS)
        contentPanel.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
        
        // General Statistics
        contentPanel.add(createSectionTitle("General Statistics"))
        contentPanel.add(createStatsRow("Total Schemas", stats.totalSchemas.toString()))
        contentPanel.add(createStatsRow("Total Tables", stats.totalTables.toString()))
        contentPanel.add(createStatsRow("Total Views", stats.totalViews.toString()))
        contentPanel.add(createStatsRow("Total Functions", stats.totalFunctions.toString()))
        contentPanel.add(createStatsRow("Total Sequences", stats.totalSequences.toString()))
        contentPanel.add(createStatsRow("Total Triggers", stats.totalTriggers.toString()))
        contentPanel.add(createStatsRow("Total Indexes", stats.totalIndexes.toString()))
        contentPanel.add(createStatsRow("Total Constraints", stats.totalConstraints.toString()))
        contentPanel.add(createStatsRow("Primary Keys", stats.totalPrimaryKeys.toString()))
        contentPanel.add(createStatsRow("Foreign Keys", stats.totalForeignKeys.toString()))
        
        contentPanel.add(Box.createVerticalStrut(10))
        
        // Size Statistics
        contentPanel.add(createSectionTitle("Size Statistics"))
        contentPanel.add(createStatsRow("Total Database Size", formatBytes(stats.totalDatabaseSize)))
        contentPanel.add(createStatsRow("Average Table Size", formatBytes(stats.averageTableSize)))
        contentPanel.add(createStatsRow("Largest Table Size", formatBytes(stats.largestTableSize)))
        stats.largestTableName?.let {
            contentPanel.add(createStatsRow("Largest Table", it))
        }
        
        contentPanel.add(Box.createVerticalStrut(10))
        
        // Table Statistics
        contentPanel.add(createSectionTitle("Table Statistics"))
        contentPanel.add(createStatsRow("Tables with Comments", "${stats.tablesWithComments} (${(stats.tablesWithComments * 100.0 / stats.totalTables.coerceAtLeast(1)).toInt()}%)"))
        contentPanel.add(createStatsRow("Tables without Comments", stats.tablesWithoutComments.toString()))
        contentPanel.add(createStatsRow("Tables with Row Count", stats.tablesWithRowCount.toString()))
        contentPanel.add(createStatsRow("Average Columns per Table", String.format("%.2f", stats.averageColumnsPerTable)))
        contentPanel.add(createStatsRow("Max Columns per Table", "${stats.maxColumnsPerTable} (${stats.maxColumnsTableName ?: "N/A"})"))
        contentPanel.add(createStatsRow("Tables without Indexes", stats.tablesWithoutIndexes.toString()))
        contentPanel.add(createStatsRow("Tables without Primary Keys", stats.tablesWithoutPrimaryKeys.toString()))
        
        contentPanel.add(Box.createVerticalStrut(10))
        
        // Column Statistics
        contentPanel.add(createSectionTitle("Column Statistics"))
        contentPanel.add(createStatsRow("Total Columns", stats.totalColumns.toString()))
        contentPanel.add(createStatsRow("Nullable Columns", "${stats.nullableColumns} (${(stats.nullableColumns * 100.0 / stats.totalColumns.coerceAtLeast(1)).toInt()}%)"))
        contentPanel.add(createStatsRow("NOT NULL Columns", "${stats.notNullColumns} (${(stats.notNullColumns * 100.0 / stats.totalColumns.coerceAtLeast(1)).toInt()}%)"))
        contentPanel.add(createStatsRow("Columns with Defaults", stats.columnsWithDefaults.toString()))
        contentPanel.add(createStatsRow("Columns with Comments", stats.columnsWithComments.toString()))
        
        contentPanel.add(Box.createVerticalStrut(10))
        
        // Index Statistics
        contentPanel.add(createSectionTitle("Index Statistics"))
        contentPanel.add(createStatsRow("Unique Indexes", stats.uniqueIndexes.toString()))
        contentPanel.add(createStatsRow("BTREE Indexes", stats.btreeIndexes.toString()))
        contentPanel.add(createStatsRow("GIN Indexes", stats.ginIndexes.toString()))
        contentPanel.add(createStatsRow("GIST Indexes", stats.gistIndexes.toString()))
        
        contentPanel.add(Box.createVerticalStrut(10))
        
        // Naming Statistics
        contentPanel.add(createSectionTitle("Naming Statistics"))
        contentPanel.add(createStatsRow("Tables with Inconsistent Naming", stats.tablesWithInconsistentNaming.toString()))
        contentPanel.add(createStatsRow("Columns with Inconsistent Naming", stats.columnsWithInconsistentNaming.toString()))
        
        contentPanel.add(Box.createVerticalStrut(10))
        
        // Schema Statistics
        if (stats.schemaStatistics.isNotEmpty()) {
            contentPanel.add(createSectionTitle("Schema Statistics"))
            val schemaTable = createSchemaTable(stats.schemaStatistics)
            contentPanel.add(schemaTable)
        }
        
        scrollPane.setViewportView(contentPanel)
        statisticsPanel.add(scrollPane, BorderLayout.CENTER)
    }
    
    private fun buildIssuesPanel() {
        issuesPanel = JPanel(BorderLayout())
        
        val filterPanel = JPanel()
        val severityFilter = JComboBox<String>().apply {
            addItem("All")
            addItem("Errors")
            addItem("Warnings")
            addItem("Info")
        }
        val categoryFilter = JComboBox<String>().apply {
            addItem("All")
            IssueCategory.values().forEach { addItem(it.name) }
        }
        
        filterPanel.add(JLabel("Severity:"))
        filterPanel.add(severityFilter)
        filterPanel.add(Box.createHorizontalStrut(10))
        filterPanel.add(JLabel("Category:"))
        filterPanel.add(categoryFilter)
        
        val updateFilter: () -> Unit = {
            val selectedSeverity = severityFilter.selectedItem as? String
            val selectedCategory = categoryFilter.selectedItem as? String
            
            val filteredIssues = issues.filter { issue ->
                val severityMatch = selectedSeverity == "All" || 
                    (selectedSeverity == "Errors" && issue.severity == IssueSeverity.ERROR) ||
                    (selectedSeverity == "Warnings" && issue.severity == IssueSeverity.WARNING) ||
                    (selectedSeverity == "Info" && issue.severity == IssueSeverity.INFO)
                
                val categoryMatch = selectedCategory == "All" || issue.category.name == selectedCategory
                
                severityMatch && categoryMatch
            }
            
            updateIssuesTable(filteredIssues)
        }
        
        severityFilter.addActionListener { updateFilter() }
        categoryFilter.addActionListener { updateFilter() }
        
        // Issues table
        val columnNames = arrayOf("Severity", "Category", "Title", "Object", "Description", "Recommendation")
        val tableModel = object : DefaultTableModel(columnNames, 0) {
            override fun isCellEditable(row: Int, column: Int): Boolean = false
        }
        
        issuesTable = JTable(tableModel).apply {
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
            autoResizeMode = JTable.AUTO_RESIZE_ALL_COLUMNS
            rowHeight = 60
            setDefaultRenderer(Any::class.java, object : DefaultTableCellRenderer() {
                override fun getTableCellRendererComponent(
                    table: JTable?,
                    value: Any?,
                    isSelected: Boolean,
                    hasFocus: Boolean,
                    row: Int,
                    column: Int
                ): Component {
                    val component = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column) as JLabel
                    
                    if (column == 0 && value is String) {
                        when (value) {
                            "ERROR" -> component.foreground = Color.RED
                            "WARNING" -> component.foreground = Color.ORANGE
                            "INFO" -> component.foreground = Color.BLUE
                        }
                        component.font = component.font.deriveFont(Font.BOLD)
                    }
                    
                    if (column >= 3) {
                        component.toolTipText = value?.toString()
                    }
                    
                    return component
                }
            })
        }
        
        // Set column widths
        issuesTable.columnModel.getColumn(0).preferredWidth = 70
        issuesTable.columnModel.getColumn(1).preferredWidth = 120
        issuesTable.columnModel.getColumn(2).preferredWidth = 200
        issuesTable.columnModel.getColumn(3).preferredWidth = 150
        issuesTable.columnModel.getColumn(4).preferredWidth = 300
        issuesTable.columnModel.getColumn(5).preferredWidth = 300
        
        updateIssuesTable(issues)
        
        val scrollPane = JScrollPane(issuesTable)
        scrollPane.preferredSize = Dimension(1000, 500)
        
        issuesPanel.add(filterPanel, BorderLayout.NORTH)
        issuesPanel.add(scrollPane, BorderLayout.CENTER)
        
        // Summary label
        val summaryLabel = JLabel().apply {
            text = "Total Issues: ${issues.size} (Errors: ${issues.count { it.severity == IssueSeverity.ERROR }}, " +
                   "Warnings: ${issues.count { it.severity == IssueSeverity.WARNING }}, " +
                   "Info: ${issues.count { it.severity == IssueSeverity.INFO }})"
            border = BorderFactory.createEmptyBorder(5, 10, 5, 10)
        }
        issuesPanel.add(summaryLabel, BorderLayout.SOUTH)
    }
    
    private fun updateIssuesTable(issuesToShow: List<DatabaseIssue>) {
        val tableModel = issuesTable.model as DefaultTableModel
        tableModel.rowCount = 0
        
        issuesToShow.forEach { issue ->
            tableModel.addRow(arrayOf(
                issue.severity.name,
                issue.category.name,
                issue.title,
                issue.affectedObject,
                issue.description,
                issue.recommendation ?: ""
            ))
        }
    }
    
    private fun buildNamingPanel() {
        val analysis = namingAnalysis ?: return
        
        namingPanel = JPanel(BorderLayout())
        
        val topPanel = JPanel()
        topPanel.layout = BoxLayout(topPanel, BoxLayout.Y_AXIS)
        topPanel.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
        
        // Overall score
        topPanel.add(createSectionTitle("Overall Naming Consistency Score"))
        val scoreLabel = JLabel().apply {
            val score = (analysis.overallScore * 100).toInt()
            val color = when {
                score >= 80 -> Color.GREEN.darker()
                score >= 60 -> Color.ORANGE
                else -> Color.RED
            }
            text = "<html><h2>${score}%</h2></html>"
            foreground = color
            font = font.deriveFont(24f)
        }
        topPanel.add(scoreLabel)
        
        topPanel.add(Box.createVerticalStrut(10))
        
        // Scores by category
        topPanel.add(createSectionTitle("Scores by Category"))
        topPanel.add(createStatsRow("Tables", "${(analysis.tableNamingScore * 100).toInt()}% (${analysis.tableNamingIssues.size} issues)"))
        topPanel.add(createStatsRow("Columns", "${(analysis.columnNamingScore * 100).toInt()}% (${analysis.columnNamingIssues.size} issues)"))
        topPanel.add(createStatsRow("Indexes", "${(analysis.indexNamingScore * 100).toInt()}% (${analysis.indexNamingIssues.size} issues)"))
        topPanel.add(createStatsRow("Constraints", "${(analysis.constraintNamingScore * 100).toInt()}% (${analysis.constraintNamingIssues.size} issues)"))
        
        topPanel.add(Box.createVerticalStrut(10))
        
        // Detected patterns
        if (analysis.detectedPatterns.isNotEmpty()) {
            topPanel.add(createSectionTitle("Detected Naming Patterns"))
            analysis.detectedPatterns.forEach { pattern ->
                topPanel.add(createStatsRow("", pattern))
            }
        }
        
        topPanel.add(Box.createVerticalStrut(10))
        
        // Recommendations
        if (analysis.recommendations.isNotEmpty()) {
            topPanel.add(createSectionTitle("Recommendations"))
            analysis.recommendations.forEach { recommendation ->
                topPanel.add(JLabel("• $recommendation"))
            }
        }
        
        // Naming issues table
        val allNamingIssues = analysis.tableNamingIssues + 
                             analysis.columnNamingIssues + 
                             analysis.indexNamingIssues + 
                             analysis.constraintNamingIssues
        
        if (allNamingIssues.isNotEmpty()) {
            val columnNames = arrayOf("Object Type", "Object Name", "Full Path", "Issue", "Suggestion")
            val tableModel = object : DefaultTableModel(columnNames, 0) {
                override fun isCellEditable(row: Int, column: Int): Boolean = false
            }
            
            namingIssuesTable = JTable(tableModel).apply {
                setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
                autoResizeMode = JTable.AUTO_RESIZE_ALL_COLUMNS
                rowHeight = 50
            }
            
            allNamingIssues.forEach { issue ->
                tableModel.addRow(arrayOf(
                    issue.objectType,
                    issue.objectName,
                    issue.fullPath,
                    issue.issue,
                    issue.suggestion ?: ""
                ))
            }
            
            // Set column widths
            namingIssuesTable.columnModel.getColumn(0).preferredWidth = 100
            namingIssuesTable.columnModel.getColumn(1).preferredWidth = 150
            namingIssuesTable.columnModel.getColumn(2).preferredWidth = 200
            namingIssuesTable.columnModel.getColumn(3).preferredWidth = 300
            namingIssuesTable.columnModel.getColumn(4).preferredWidth = 200
            
            val scrollPane = JScrollPane(namingIssuesTable)
            scrollPane.preferredSize = Dimension(1000, 300)
            
            namingPanel.add(topPanel, BorderLayout.NORTH)
            namingPanel.add(scrollPane, BorderLayout.CENTER)
        } else {
            val scrollPane = JScrollPane(topPanel)
            namingPanel.add(scrollPane, BorderLayout.CENTER)
        }
    }
    
    private fun createSectionTitle(title: String): JLabel {
        return JLabel().apply {
            text = "<html><b>$title</b></html>"
            font = font.deriveFont(Font.BOLD, 14f)
            border = BorderFactory.createEmptyBorder(5, 0, 5, 0)
        }
    }
    
    private fun createStatsRow(label: String, value: String): JPanel {
        val panel = JPanel(BorderLayout())
        panel.border = BorderFactory.createEmptyBorder(2, 5, 2, 5)
        panel.add(JLabel(label), BorderLayout.WEST)
        panel.add(JLabel(value).apply { 
            horizontalAlignment = SwingConstants.RIGHT
            foreground = Color.DARK_GRAY
        }, BorderLayout.EAST)
        return panel
    }
    
    private fun createSchemaTable(schemaStats: List<ru.fso13.dbdocgen.core.reports.SchemaStatistics>): JScrollPane {
        val columnNames = arrayOf("Schema", "Tables", "Views", "Functions", "Sequences", "Size", "Tables with Comments", "Tables without PK")
        val tableModel = object : DefaultTableModel(columnNames, 0) {
            override fun isCellEditable(row: Int, column: Int): Boolean = false
        }
        
        schemaStats.forEach { stats ->
            tableModel.addRow(arrayOf(
                stats.schemaName,
                stats.tablesCount,
                stats.viewsCount,
                stats.functionsCount,
                stats.sequencesCount,
                formatBytes(stats.totalSize),
                stats.tablesWithComments,
                stats.tablesWithoutPrimaryKeys
            ))
        }
        
        val table = JTable(tableModel)
        table.autoResizeMode = JTable.AUTO_RESIZE_ALL_COLUMNS
        
        return JScrollPane(table).apply {
            preferredSize = Dimension(800, 200)
        }
    }
    
    private fun formatBytes(bytes: Long?): String {
        if (bytes == null) return "N/A"
        
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        
        return when {
            gb >= 1.0 -> String.format("%.2f GB", gb)
            mb >= 1.0 -> String.format("%.2f MB", mb)
            kb >= 1.0 -> String.format("%.2f KB", kb)
            else -> "$bytes bytes"
        }
    }
    
    override fun createCenterPanel(): JComponent {
        val mainPanel = JPanel(BorderLayout())
        mainPanel.preferredSize = Dimension(1020, 600)
        mainPanel.add(tabbedPane, BorderLayout.CENTER)
        return mainPanel
    }
    
    override fun createActions(): Array<Action> {
        val exportAction = object : DialogWrapperAction("Export Report") {
            override fun doAction(e: java.awt.event.ActionEvent?) {
                exportReport()
            }
        }
        return arrayOf(exportAction, okAction)
    }
    
    private fun exportReport() {
        if (statistics == null || namingAnalysis == null) {
            JOptionPane.showMessageDialog(
                null,
                "Reports are not generated yet. Please wait for reports to be generated.",
                "Error",
                JOptionPane.ERROR_MESSAGE
            )
            return
        }
        
        // Show format selection dialog
        val formats = arrayOf("HTML", "CSV", "Excel")
        val selectedFormat = JOptionPane.showInputDialog(
            null,
            "Select export format:",
            "Export Report",
            JOptionPane.QUESTION_MESSAGE,
            null,
            formats,
            formats[0]
        ) as? String ?: return
        
        // Choose file location using JFileChooser
        val fileChooser = JFileChooser()
        fileChooser.dialogTitle = "Save Report As"
        val defaultFileName = "database_report_${metadata.databaseName}_${System.currentTimeMillis()}"
        val extension = when (selectedFormat) {
            "HTML" -> ".html"
            "CSV" -> ".csv"
            "Excel" -> ".xlsx"
            else -> ".html"
        }
        fileChooser.selectedFile = File(defaultFileName + extension)
        
        when (selectedFormat) {
            "HTML" -> fileChooser.fileFilter = FileNameExtensionFilter("HTML Files (*.html)", "html")
            "CSV" -> fileChooser.fileFilter = FileNameExtensionFilter("CSV Files (*.csv)", "csv")
            "Excel" -> fileChooser.fileFilter = FileNameExtensionFilter("Excel Files (*.xlsx)", "xlsx")
        }
        
        val result = fileChooser.showSaveDialog(null)
        if (result == JFileChooser.APPROVE_OPTION) {
            val file = fileChooser.selectedFile
            val exporter = ReportExporter(statistics!!, issues, namingAnalysis!!, metadata.databaseName)
            
            val success = when (selectedFormat) {
                "HTML" -> exporter.exportToHtml(file)
                "CSV" -> exporter.exportToCsv(file)
                "Excel" -> exporter.exportToExcel(file)
                else -> false
            }
            
            if (success) {
                JOptionPane.showMessageDialog(
                    null,
                    "Report exported successfully to:\n${file.absolutePath}",
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
                )
            } else {
                JOptionPane.showMessageDialog(
                    null,
                    "Error exporting report. Please check the logs for details.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
                )
            }
        }
    }
}
