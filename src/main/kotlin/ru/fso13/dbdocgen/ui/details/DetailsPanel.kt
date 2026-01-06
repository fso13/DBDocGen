package ru.fso13.dbdocgen.ui.details

import ru.fso13.dbdocgen.core.metadata.*
import ru.fso13.dbdocgen.utils.i18n.I18n
import java.awt.BorderLayout
import java.awt.Font
import javax.swing.*
import javax.swing.table.DefaultTableModel
import kotlin.collections.joinToString

/**
 * Panel for displaying details of selected database objects
 */
class DetailsPanel : JPanel(BorderLayout()) {
    private val tabbedPane = JTabbedPane()
    private val infoPanel = JPanel()
    private val columnsTable: JTable
    private val indexesTable: JTable
    private val constraintsTable: JTable
    private val sqlTextArea = JTextArea()
    
    private var currentTable: Table? = null
    private var currentSchema: Schema? = null
    
    init {
        // Create tables
        columnsTable = createColumnsTable()
        indexesTable = createIndexesTable()
        constraintsTable = createConstraintsTable()
        
        // Create info panel
        createInfoPanel()
        
        // Create SQL panel
        createSqlPanel()
        
        // Set borders for tables
        columnsTable.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
        indexesTable.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
        constraintsTable.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
        
        // Add tabs
        tabbedPane.addTab(I18n.get("details.tab.info"), infoPanel)
        tabbedPane.addTab(I18n.get("details.tab.columns"), JScrollPane(columnsTable))
        tabbedPane.addTab(I18n.get("details.tab.indexes"), JScrollPane(indexesTable))
        tabbedPane.addTab(I18n.get("details.tab.constraints"), JScrollPane(constraintsTable))
        tabbedPane.addTab(I18n.get("details.tab.sql"), JScrollPane(sqlTextArea))
        
        add(tabbedPane, BorderLayout.CENTER)
        
        // Show empty state initially
        showEmptyState()
    }
    
    private fun createInfoPanel() {
        infoPanel.layout = BoxLayout(infoPanel, BoxLayout.Y_AXIS)
        infoPanel.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)
    }
    
    private fun createColumnsTable(): JTable {
        val columnNames = arrayOf(
            I18n.get("details.columns.name"),
            I18n.get("details.columns.type"),
            I18n.get("details.columns.nullable"),
            I18n.get("details.columns.default"),
            I18n.get("details.columns.comment")
        )
        val model = object : DefaultTableModel(columnNames, 0) {
            override fun isCellEditable(row: Int, column: Int) = false
        }
        val table = JTable(model)
        table.autoResizeMode = JTable.AUTO_RESIZE_ALL_COLUMNS
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        return table
    }
    
    private fun createIndexesTable(): JTable {
        val columnNames = arrayOf(
            I18n.get("details.indexes.name"),
            I18n.get("details.indexes.type"),
            I18n.get("details.indexes.unique"),
            I18n.get("details.indexes.columns"),
            I18n.get("details.indexes.condition"),
            I18n.get("details.indexes.comment")
        )
        val model = object : DefaultTableModel(columnNames, 0) {
            override fun isCellEditable(row: Int, column: Int) = false
        }
        val table = JTable(model)
        table.autoResizeMode = JTable.AUTO_RESIZE_ALL_COLUMNS
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        return table
    }
    
    private fun createConstraintsTable(): JTable {
        val columnNames = arrayOf(
            I18n.get("details.constraints.name"),
            I18n.get("details.constraints.type"),
            I18n.get("details.constraints.columns"),
            I18n.get("details.constraints.details"),
            I18n.get("details.constraints.comment")
        )
        val model = object : DefaultTableModel(columnNames, 0) {
            override fun isCellEditable(row: Int, column: Int) = false
        }
        val table = JTable(model)
        table.autoResizeMode = JTable.AUTO_RESIZE_ALL_COLUMNS
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        return table
    }
    
    private fun createSqlPanel() {
        sqlTextArea.font = Font(Font.MONOSPACED, Font.PLAIN, 12)
        sqlTextArea.isEditable = false
        sqlTextArea.lineWrap = false
        sqlTextArea.border = BorderFactory.createEmptyBorder(5, 5, 5, 5)
    }
    
    fun showTable(table: Table, schema: Schema) {
        currentTable = table
        currentSchema = schema
        
        // Update info tab
        updateInfoTab(table, schema)
        
        // Update columns tab
        updateColumnsTab(table)
        
        // Update indexes tab
        updateIndexesTab(table)
        
        // Update constraints tab
        updateConstraintsTab(table)
        
        // Update SQL tab
        updateSqlTab(table, schema)
    }
    
    private fun updateInfoTab(table: Table, schema: Schema) {
        infoPanel.removeAll()
        
        val info = StringBuilder()
        info.append("<html>")
        info.append("<h3>${table.name}</h3>")
        info.append("<table cellpadding='5'>")
        
        info.append("<tr><td><b>${I18n.get("details.info.schema")}:</b></td><td>${schema.name}</td></tr>")
        
        if (table.owner != null) {
            info.append("<tr><td><b>${I18n.get("details.info.owner")}:</b></td><td>${table.owner}</td></tr>")
        }
        
        if (table.comment != null) {
            info.append("<tr><td><b>${I18n.get("details.info.comment")}:</b></td><td>${table.comment}</td></tr>")
        }
        
        info.append("<tr><td><b>${I18n.get("details.info.columns")}:</b></td><td>${table.columns.size}</td></tr>")
        
        if (table.indexes.isNotEmpty()) {
            info.append("<tr><td><b>${I18n.get("details.info.indexes")}:</b></td><td>${table.indexes.size}</td></tr>")
        }
        
        if (table.constraints.isNotEmpty()) {
            info.append("<tr><td><b>${I18n.get("details.info.constraints")}:</b></td><td>${table.constraints.size}</td></tr>")
        }
        
        if (table.rowCount != null) {
            info.append("<tr><td><b>${I18n.get("details.info.rowCount")}:</b></td><td>${table.rowCount}</td></tr>")
        }
        
        if (table.totalSize != null) {
            val sizeMB = table.totalSize / 1024.0 / 1024.0
            info.append("<tr><td><b>${I18n.get("details.info.size")}:</b></td><td>${String.format("%.2f", sizeMB)} MB</td></tr>")
        }
        
        if (table.inheritedTables.isNotEmpty()) {
            info.append("<tr><td><b>${I18n.get("details.info.inheritedTables")}:</b></td><td>${table.inheritedTables.joinToString(", ")}</td></tr>")
        }
        
        info.append("</table>")
        info.append("</html>")
        
        val label = JLabel(info.toString())
        label.verticalAlignment = SwingConstants.TOP
        infoPanel.add(label)
        infoPanel.revalidate()
        infoPanel.repaint()
    }
    
    private fun updateColumnsTab(table: Table) {
        val model = columnsTable.model as DefaultTableModel
        model.rowCount = 0
        
        table.columns.forEach { column ->
            val dataType = buildDataTypeString(column)
            val nullable = if (column.isNullable) I18n.get("details.yes") else I18n.get("details.no")
            val defaultValue = column.defaultValue ?: ""
            val comment = column.comment ?: ""
            
            model.addRow(arrayOf(column.name, dataType, nullable, defaultValue, comment))
        }
    }
    
    private fun buildDataTypeString(column: Column): String {
        val sb = StringBuilder(column.dataType)
        
        when {
            column.characterMaximumLength != null -> {
                sb.append("(${column.characterMaximumLength})")
            }
            column.numericPrecision != null -> {
                sb.append("(${column.numericPrecision}")
                if (column.numericScale != null) {
                    sb.append(",${column.numericScale}")
                }
                sb.append(")")
            }
        }
        
        return sb.toString()
    }
    
    private fun updateIndexesTab(table: Table) {
        val model = indexesTable.model as DefaultTableModel
        model.rowCount = 0
        
        table.indexes.forEach { index ->
            val columns = index.columns.joinToString(", ") { col ->
                val sb = StringBuilder(col.columnName)
                if (col.sortOrder == ru.fso13.dbdocgen.core.metadata.SortOrder.DESC) {
                    sb.append(" DESC")
                }
                if (col.nullsOrder != null) {
                    sb.append(" NULLS ${col.nullsOrder.name}")
                }
                sb.toString()
            }
            val unique = if (index.isUnique) I18n.get("details.yes") else I18n.get("details.no")
            val condition = index.condition ?: ""
            val comment = index.comment ?: ""
            
            model.addRow(arrayOf(
                index.name,
                index.indexType.name,
                unique,
                columns,
                condition,
                comment
            ))
        }
    }
    
    private fun updateConstraintsTab(table: Table) {
        val model = constraintsTable.model as DefaultTableModel
        model.rowCount = 0
        
        table.constraints.forEach { constraint ->
            val details = when (constraint) {
                is Constraint.PrimaryKey -> ""
                is Constraint.ForeignKey -> {
                    "${I18n.get("details.constraints.references")} ${constraint.referencedSchema}.${constraint.referencedTable}(${constraint.referencedColumns.joinToString(", ")})" +
                            (if (constraint.onDelete != null) " ON DELETE ${constraint.onDelete.name}" else "") +
                            (if (constraint.onUpdate != null) " ON UPDATE ${constraint.onUpdate.name}" else "")
                }
                is Constraint.Unique -> ""
                is Constraint.Check -> constraint.condition
            }
            
            val columns = when (constraint) {
                is Constraint.PrimaryKey -> constraint.columns.joinToString(", ")
                is Constraint.ForeignKey -> constraint.columns.joinToString(", ")
                is Constraint.Unique -> constraint.columns.joinToString(", ")
                is Constraint.Check -> ""
            }
            
            val comment = constraint.comment ?: ""
            
            model.addRow(arrayOf(
                constraint.name,
                constraint.type,
                columns,
                details,
                comment
            ))
        }
    }
    
    private fun updateSqlTab(table: Table, schema: Schema) {
        val sql = SqlFormatter.formatCreateTable(table, schema)
        sqlTextArea.text = sql
        sqlTextArea.caretPosition = 0
    }
    
    fun showEmptyState() {
        currentTable = null
        currentSchema = null
        
        infoPanel.removeAll()
        val label = JLabel("<html><center><h3>${I18n.get("details.empty.title")}</h3><p>${I18n.get("details.empty.message")}</p></center></html>")
        label.horizontalAlignment = SwingConstants.CENTER
        label.verticalAlignment = SwingConstants.CENTER
        infoPanel.add(label)
        infoPanel.revalidate()
        infoPanel.repaint()
        
        // Clear tables
        (columnsTable.model as DefaultTableModel).rowCount = 0
        (indexesTable.model as DefaultTableModel).rowCount = 0
        (constraintsTable.model as DefaultTableModel).rowCount = 0
        sqlTextArea.text = ""
    }
}

