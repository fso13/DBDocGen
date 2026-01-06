package ru.fso13.dbdocgen.ui.components

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import java.awt.BorderLayout
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import javax.swing.*

/**
 * Component for selecting schemas and tables from database metadata
 */
class SchemaTableSelector(private val metadata: DatabaseMetadata) : JPanel(BorderLayout()) {
    
    private val schemaListModel = DefaultListModel<String>()
    private val schemaList = JList(schemaListModel).apply {
        selectionMode = ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
    }
    
    private val tableListModel = DefaultListModel<String>()
    private val tableList = JList(tableListModel).apply {
        selectionMode = ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
    }
    
    private val selectAllSchemasButton = JButton("Select All")
    private val deselectAllSchemasButton = JButton("Deselect All")
    private val selectAllTablesButton = JButton("Select All")
    private val deselectAllTablesButton = JButton("Deselect All")
    
    init {
        // Initialize schema list
        metadata.schemas.forEach { schema ->
            schemaListModel.addElement(schema.name)
        }
        
        // Select all schemas by default
        val allSchemaIndices = IntArray(schemaListModel.size) { it }
        schemaList.selectedIndices = allSchemaIndices
        
        // Update table list when schema selection changes
        schemaList.addListSelectionListener { e ->
            if (!e.valueIsAdjusting) {
                updateTableList()
            }
        }
        
        // Initialize table list with all tables from selected schemas
        updateTableList()
        
        // Select all tables by default
        val allTableIndices = IntArray(tableListModel.size) { it }
        tableList.selectedIndices = allTableIndices
        
        // Buttons
        selectAllSchemasButton.addActionListener {
            val allIndices = IntArray(schemaListModel.size) { it }
            schemaList.selectedIndices = allIndices
        }
        
        deselectAllSchemasButton.addActionListener {
            schemaList.clearSelection()
        }
        
        selectAllTablesButton.addActionListener {
            val allIndices = IntArray(tableListModel.size) { it }
            tableList.selectedIndices = allIndices
        }
        
        deselectAllTablesButton.addActionListener {
            tableList.clearSelection()
        }
        
        createUI()
    }
    
    private fun createUI() {
        val mainPanel = JPanel(GridBagLayout())
        val gbc = GridBagConstraints()
        gbc.insets = java.awt.Insets(5, 5, 5, 5)
        gbc.fill = GridBagConstraints.BOTH
        gbc.weightx = 1.0
        gbc.weighty = 1.0
        
        // Schemas panel
        val schemasPanel = JPanel(BorderLayout())
        schemasPanel.border = BorderFactory.createTitledBorder("Schemas")
        
        val schemaScrollPane = JScrollPane(schemaList).apply {
            preferredSize = java.awt.Dimension(200, 200)
        }
        schemasPanel.add(schemaScrollPane, BorderLayout.CENTER)
        
        val schemaButtonsPanel = JPanel()
        schemaButtonsPanel.add(selectAllSchemasButton)
        schemaButtonsPanel.add(deselectAllSchemasButton)
        schemasPanel.add(schemaButtonsPanel, BorderLayout.SOUTH)
        
        gbc.gridx = 0
        gbc.gridy = 0
        mainPanel.add(schemasPanel, gbc)
        
        // Tables panel
        val tablesPanel = JPanel(BorderLayout())
        tablesPanel.border = BorderFactory.createTitledBorder("Tables")
        
        val tableScrollPane = JScrollPane(tableList).apply {
            preferredSize = java.awt.Dimension(200, 200)
        }
        tablesPanel.add(tableScrollPane, BorderLayout.CENTER)
        
        val tableButtonsPanel = JPanel()
        tableButtonsPanel.add(selectAllTablesButton)
        tableButtonsPanel.add(deselectAllTablesButton)
        tablesPanel.add(tableButtonsPanel, BorderLayout.SOUTH)
        
        gbc.gridx = 1
        gbc.gridy = 0
        mainPanel.add(tablesPanel, gbc)
        
        add(mainPanel, BorderLayout.CENTER)
    }
    
    private fun updateTableList() {
        val selectedSchemas = schemaList.selectedValuesList
        val previousSelection = tableList.selectedValuesList.toSet()
        tableListModel.clear()
        
        val schemasToShow = if (selectedSchemas.isEmpty()) {
            // If no schemas selected, show all schemas (means "all selected")
            metadata.schemas.map { it.name }
        } else {
            selectedSchemas
        }
        
        // Show tables from selected schemas
        schemasToShow.forEach { schemaName ->
            val schema = metadata.schemas.find { it.name == schemaName }
            schema?.tables?.forEach { table ->
                val tableKey = "${schema.name}.${table.name}"
                tableListModel.addElement(tableKey)
            }
        }
        
        // Try to restore previous selection if items still exist
        val indicesToSelect = mutableListOf<Int>()
        for (i in 0 until tableListModel.size) {
            val item = tableListModel.getElementAt(i)
            if (previousSelection.contains(item)) {
                indicesToSelect.add(i)
            }
        }
        
        if (indicesToSelect.isNotEmpty()) {
            tableList.selectedIndices = indicesToSelect.toIntArray()
        } else if (tableListModel.size > 0) {
            // If nothing was selected before or selection is invalid, select all
            val allIndices = IntArray(tableListModel.size) { it }
            tableList.selectedIndices = allIndices
        }
    }
    
    /**
     * Get selected table names (format: schema.table)
     */
    fun getSelectedTables(): List<String> {
        return tableList.selectedValuesList
    }
    
    /**
     * Get selected schema names (empty list means all schemas)
     */
    fun getSelectedSchemas(): List<String> {
        val selected = schemaList.selectedValuesList
        // If nothing selected or all selected, return empty list (means "all")
        return if (selected.isEmpty() || selected.size == schemaListModel.size) {
            emptyList()
        } else {
            selected
        }
    }
    
    /**
     * Get selected table names without schema prefix (just table names)
     * Empty list means all tables
     */
    fun getSelectedTableNames(): List<String> {
        val selected = tableList.selectedValuesList
        // If nothing selected or all selected, return empty list (means "all")
        return if (selected.isEmpty() || selected.size == tableListModel.size) {
            emptyList()
        } else {
            selected.map { it.substringAfter(".") }
        }
    }
    
    /**
     * Check if all schemas are selected (or none selected means all)
     */
    fun isAllSchemasSelected(): Boolean {
        val selected = schemaList.selectedValuesList
        return selected.isEmpty() || selected.size == schemaListModel.size
    }
    
    /**
     * Check if all tables are selected (or none selected means all)
     */
    fun isAllTablesSelected(): Boolean {
        val selected = tableList.selectedValuesList
        return selected.isEmpty() || selected.size == tableListModel.size
    }
}

