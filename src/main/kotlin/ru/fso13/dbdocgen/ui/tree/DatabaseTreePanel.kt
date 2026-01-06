package ru.fso13.dbdocgen.ui.tree

import com.intellij.openapi.project.Project
import ru.fso13.dbdocgen.core.connection.ConnectionManager
import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.metadata.Schema
import ru.fso13.dbdocgen.core.metadata.Table
import javax.swing.*
import javax.swing.event.TreeSelectionEvent
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

/**
 * Panel with database structure tree
 */
class DatabaseTreePanel(
    private val project: Project,
    private val connectionManager: ConnectionManager
) : JScrollPane() {
    private val tree: JTree
    private val rootNode = DefaultMutableTreeNode("Database")
    private val treeModel = DefaultTreeModel(rootNode)
    private var currentMetadata: DatabaseMetadata? = null
    private var selectionListener: ((Table?, Schema?) -> Unit)? = null
    
    init {
        tree = JTree(treeModel)
        tree.isRootVisible = false
        tree.showsRootHandles = true
        
        // Add selection listener
        tree.addTreeSelectionListener { e: TreeSelectionEvent ->
            handleSelection(e)
        }
        
        viewport.view = tree
    }
    
    fun setSelectionListener(listener: (Table?, Schema?) -> Unit) {
        selectionListener = listener
    }
    
    private fun handleSelection(e: TreeSelectionEvent) {
        val selectedNode = tree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return
        val userObject = selectedNode.userObject
        
        // Try to find table from selected node
        val table = findTableFromNode(selectedNode)
        val schema = findSchemaFromNode(selectedNode)
        
        selectionListener?.invoke(table, schema)
    }
    
    private fun findTableFromNode(node: DefaultMutableTreeNode): Table? {
        if (currentMetadata == null) return null
        
        // Navigate up to find table name
        var currentNode: DefaultMutableTreeNode? = node
        var tableName: String? = null
        var schemaName: String? = null
        
        while (currentNode != null && currentNode != rootNode) {
            val obj = currentNode.userObject
            when {
                obj is String && obj.startsWith("Schema: ") -> {
                    schemaName = obj.substring(8) // Remove "Schema: " prefix
                }
                obj is String && !obj.contains("(") && !obj.contains(":") && tableName == null -> {
                    // This might be a table name
                    // Check if parent is "Tables" node or if current node is directly under "Tables"
                    val parent = currentNode.parent as? DefaultMutableTreeNode
                    val parentObj = parent?.userObject?.toString() ?: ""
                    if (parentObj.startsWith("Tables")) {
                        tableName = obj
                    }
                }
            }
            currentNode = currentNode.parent as? DefaultMutableTreeNode
        }
        
        if (tableName != null && schemaName != null) {
            return currentMetadata?.schemas
                ?.find { it.name == schemaName }
                ?.tables
                ?.find { it.name == tableName }
        }
        
        return null
    }
    
    private fun findSchemaFromNode(node: DefaultMutableTreeNode): Schema? {
        if (currentMetadata == null) return null
        
        var currentNode: DefaultMutableTreeNode? = node
        
        while (currentNode != null && currentNode != rootNode) {
            val obj = currentNode.userObject
            if (obj is String && obj.startsWith("Schema: ")) {
                val schemaName = obj.substring(8) // Remove "Schema: " prefix
                return currentMetadata?.schemas?.find { it.name == schemaName }
            }
            currentNode = currentNode.parent as? DefaultMutableTreeNode
        }
        
        return null
    }
    
    fun updateTree(metadata: DatabaseMetadata) {
        currentMetadata = metadata
        
        // Clear existing nodes
        rootNode.removeAllChildren()
        
        // Add database node
        val dbNode = DefaultMutableTreeNode(metadata.databaseName)
        rootNode.add(dbNode)
        
        // Add schemas
        metadata.schemas.forEach { schema ->
            val schemaNode = DefaultMutableTreeNode("Schema: ${schema.name}")
            dbNode.add(schemaNode)
            
            // Add tables
            if (schema.tables.isNotEmpty()) {
                val tablesNode = DefaultMutableTreeNode("Tables (${schema.tables.size})")
                schemaNode.add(tablesNode)
                
                schema.tables.forEach { table ->
                    val tableNode = DefaultMutableTreeNode(table.name)
                    tablesNode.add(tableNode)
                    
                    // Add columns
                    if (table.columns.isNotEmpty()) {
                        val columnsNode = DefaultMutableTreeNode("Columns (${table.columns.size})")
                        tableNode.add(columnsNode)
                        
                        table.columns.forEach { column ->
                            columnsNode.add(DefaultMutableTreeNode(column.name))
                        }
                    }
                }
            }
        }
        
        // Refresh tree
        treeModel.reload()
        
        // Expand root
        var row = 0
        while (row < tree.rowCount) {
            tree.expandRow(row)
            row++
        }
    }
}

