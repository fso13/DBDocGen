package ru.fso13.dbdocgen.ui.details

import ru.fso13.dbdocgen.core.metadata.*
import ru.fso13.dbdocgen.core.metadata.Function as DbFunction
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
    
    fun showView(view: View, schema: Schema) {
        currentTable = null
        currentSchema = schema
        
        // Update info tab for view
        updateViewInfoTab(view, schema)
        
        // Update SQL tab with view definition
        updateViewSqlTab(view)
        
        // Clear other tabs
        (columnsTable.model as DefaultTableModel).rowCount = 0
        (indexesTable.model as DefaultTableModel).rowCount = 0
        (constraintsTable.model as DefaultTableModel).rowCount = 0
    }
    
    fun showFunction(function: DbFunction, schema: Schema) {
        currentTable = null
        currentSchema = schema
        
        // Update info tab for function
        updateFunctionInfoTab(function, schema)
        
        // Update SQL tab with function definition
        updateFunctionSqlTab(function)
        
        // Clear other tabs
        (columnsTable.model as DefaultTableModel).rowCount = 0
        (indexesTable.model as DefaultTableModel).rowCount = 0
        (constraintsTable.model as DefaultTableModel).rowCount = 0
    }
    
    fun showSequence(sequence: Sequence, schema: Schema) {
        currentTable = null
        currentSchema = schema
        
        // Update info tab for sequence
        updateSequenceInfoTab(sequence, schema)
        
        // Clear other tabs
        (columnsTable.model as DefaultTableModel).rowCount = 0
        (indexesTable.model as DefaultTableModel).rowCount = 0
        (constraintsTable.model as DefaultTableModel).rowCount = 0
        sqlTextArea.text = ""
    }
    
    fun showTrigger(trigger: Trigger, schema: Schema) {
        currentTable = null
        currentSchema = schema
        
        // Update info tab for trigger
        updateTriggerInfoTab(trigger, schema)
        
        // Clear other tabs
        (columnsTable.model as DefaultTableModel).rowCount = 0
        (indexesTable.model as DefaultTableModel).rowCount = 0
        (constraintsTable.model as DefaultTableModel).rowCount = 0
        sqlTextArea.text = ""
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
        
        if (table.triggers.isNotEmpty()) {
            info.append("<tr><td><b>Triggers:</b></td><td>${table.triggers.size}</td></tr>")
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
    
    private fun updateViewInfoTab(view: View, schema: Schema) {
        infoPanel.removeAll()
        
        val info = StringBuilder()
        info.append("<html>")
        info.append("<h3>${view.name}</h3>")
        info.append("<table cellpadding='5'>")
        
        info.append("<tr><td><b>${I18n.get("details.info.schema")}:</b></td><td>${schema.name}</td></tr>")
        
        if (view.owner != null) {
            info.append("<tr><td><b>${I18n.get("details.info.owner")}:</b></td><td>${view.owner}</td></tr>")
        }
        
        info.append("<tr><td><b>Type:</b></td><td>${if (view.isMaterialized) "Materialized View" else "View"}</td></tr>")
        
        if (view.comment != null) {
            info.append("<tr><td><b>${I18n.get("details.info.comment")}:</b></td><td>${view.comment}</td></tr>")
        }
        
        if (view.dependencies.isNotEmpty()) {
            val deps = view.dependencies.joinToString(", ") { "${it.schema}.${it.name} (${it.type.name})" }
            info.append("<tr><td><b>Dependencies:</b></td><td>$deps</td></tr>")
        }
        
        info.append("</table>")
        info.append("</html>")
        
        val label = JLabel(info.toString())
        label.verticalAlignment = SwingConstants.TOP
        infoPanel.add(label)
        infoPanel.revalidate()
        infoPanel.repaint()
    }
    
    private fun updateViewSqlTab(view: View) {
        sqlTextArea.text = view.definition
        sqlTextArea.caretPosition = 0
    }
    
    private fun updateFunctionInfoTab(function: DbFunction, schema: Schema) {
        infoPanel.removeAll()
        
        val info = StringBuilder()
        info.append("<html>")
        info.append("<h3>${function.name}</h3>")
        info.append("<table cellpadding='5'>")
        
        info.append("<tr><td><b>${I18n.get("details.info.schema")}:</b></td><td>${schema.name}</td></tr>")
        info.append("<tr><td><b>Signature:</b></td><td>${function.signature}</td></tr>")
        info.append("<tr><td><b>Return Type:</b></td><td>${function.returnType}</td></tr>")
        info.append("<tr><td><b>Language:</b></td><td>${function.language}</td></tr>")
        
        if (function.parameters.isNotEmpty()) {
            val params = function.parameters.joinToString(", ") { param ->
                val mode = param.mode?.name ?: "IN"
                "${param.name}: ${param.dataType} ($mode)"
            }
            info.append("<tr><td><b>Parameters:</b></td><td>$params</td></tr>")
        }
        
        info.append("<tr><td><b>Strict:</b></td><td>${if (function.isStrict) "Yes" else "No"}</td></tr>")
        info.append("<tr><td><b>Volatile:</b></td><td>${if (function.isVolatile) "Yes" else "No"}</td></tr>")
        info.append("<tr><td><b>Security Definer:</b></td><td>${if (function.securityDefiner) "Yes" else "No"}</td></tr>")
        
        if (function.comment != null) {
            info.append("<tr><td><b>${I18n.get("details.info.comment")}:</b></td><td>${function.comment}</td></tr>")
        }
        
        info.append("</table>")
        info.append("</html>")
        
        val label = JLabel(info.toString())
        label.verticalAlignment = SwingConstants.TOP
        infoPanel.add(label)
        infoPanel.revalidate()
        infoPanel.repaint()
    }
    
    private fun updateFunctionSqlTab(function: DbFunction) {
        val sql = function.body ?: "No body available"
        sqlTextArea.text = sql
        sqlTextArea.caretPosition = 0
    }
    
    private fun updateSequenceInfoTab(sequence: Sequence, schema: Schema) {
        infoPanel.removeAll()
        
        val info = StringBuilder()
        info.append("<html>")
        info.append("<h3>${sequence.name}</h3>")
        info.append("<table cellpadding='5'>")
        
        info.append("<tr><td><b>${I18n.get("details.info.schema")}:</b></td><td>${schema.name}</td></tr>")
        
        if (sequence.owner != null) {
            info.append("<tr><td><b>${I18n.get("details.info.owner")}:</b></td><td>${sequence.owner}</td></tr>")
        }
        
        if (sequence.currentValue != null) {
            info.append("<tr><td><b>Current Value:</b></td><td>${sequence.currentValue}</td></tr>")
        }
        
        info.append("<tr><td><b>Increment:</b></td><td>${sequence.increment}</td></tr>")
        
        if (sequence.minValue != null) {
            info.append("<tr><td><b>Min Value:</b></td><td>${sequence.minValue}</td></tr>")
        }
        
        if (sequence.maxValue != null) {
            info.append("<tr><td><b>Max Value:</b></td><td>${sequence.maxValue}</td></tr>")
        }
        
        if (sequence.startValue != null) {
            info.append("<tr><td><b>Start Value:</b></td><td>${sequence.startValue}</td></tr>")
        }
        
        if (sequence.comment != null) {
            info.append("<tr><td><b>${I18n.get("details.info.comment")}:</b></td><td>${sequence.comment}</td></tr>")
        }
        
        info.append("</table>")
        info.append("</html>")
        
        val label = JLabel(info.toString())
        label.verticalAlignment = SwingConstants.TOP
        infoPanel.add(label)
        infoPanel.revalidate()
        infoPanel.repaint()
    }
    
    private fun updateTriggerInfoTab(trigger: Trigger, schema: Schema) {
        infoPanel.removeAll()
        
        val info = StringBuilder()
        info.append("<html>")
        info.append("<h3>${trigger.name}</h3>")
        info.append("<table cellpadding='5'>")
        
        info.append("<tr><td><b>${I18n.get("details.info.schema")}:</b></td><td>${schema.name}</td></tr>")
        info.append("<tr><td><b>Table:</b></td><td>${trigger.tableName}</td></tr>")
        
        val events = trigger.events.joinToString(", ") { it.name }
        info.append("<tr><td><b>Events:</b></td><td>$events</td></tr>")
        
        info.append("<tr><td><b>Timing:</b></td><td>${trigger.timing.name}</td></tr>")
        info.append("<tr><td><b>Function:</b></td><td>${trigger.functionSchema}.${trigger.functionName}</td></tr>")
        
        if (trigger.condition != null) {
            info.append("<tr><td><b>Condition:</b></td><td>${trigger.condition}</td></tr>")
        }
        
        if (trigger.comment != null) {
            info.append("<tr><td><b>${I18n.get("details.info.comment")}:</b></td><td>${trigger.comment}</td></tr>")
        }
        
        info.append("</table>")
        info.append("</html>")
        
        val label = JLabel(info.toString())
        label.verticalAlignment = SwingConstants.TOP
        infoPanel.add(label)
        infoPanel.revalidate()
        infoPanel.repaint()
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

