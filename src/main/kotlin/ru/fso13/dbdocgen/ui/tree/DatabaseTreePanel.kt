package ru.fso13.dbdocgen.ui.tree

import com.intellij.openapi.project.Project
import ru.fso13.dbdocgen.core.connection.ConnectionManager
import ru.fso13.dbdocgen.core.metadata.*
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
    private var selectionListener: ((Any?, Schema?) -> Unit)? = null
    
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
    
    fun setSelectionListener(listener: (Any?, Schema?) -> Unit) {
        selectionListener = listener
    }
    
    private fun handleSelection(e: TreeSelectionEvent) {
        val selectedNode = tree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return
        val userObject = selectedNode.userObject
        
        // Try to find object from selected node (Table, View, Function, Sequence, Trigger)
        val obj = findObjectFromNode(selectedNode)
        val schema = findSchemaFromNode(selectedNode)
        
        selectionListener?.invoke(obj, schema)
    }
    
    private fun findObjectFromNode(node: DefaultMutableTreeNode): Any? {
        if (currentMetadata == null) return null
        
        // Navigate up to find object name and type
        var currentNode: DefaultMutableTreeNode? = node
        var objectName: String? = null
        var objectType: String? = null
        var schemaName: String? = null
        
        while (currentNode != null && currentNode != rootNode) {
            val obj = currentNode.userObject
            when {
                obj is String && obj.startsWith("Schema: ") -> {
                    schemaName = obj.substring(8) // Remove "Schema: " prefix
                }
                obj is String && obj.startsWith("Tables") -> {
                    objectType = "Table"
                }
                obj is String && obj.startsWith("Views") -> {
                    objectType = "View"
                }
                obj is String && obj.startsWith("Functions") -> {
                    objectType = "Function"
                }
                obj is String && obj.startsWith("Sequences") -> {
                    objectType = "Sequence"
                }
                obj is String && obj.startsWith("Triggers") -> {
                    objectType = "Trigger"
                }
                obj is String && !obj.contains("(") && !obj.contains(":") && objectName == null -> {
                    // This might be an object name
                    val parent = currentNode.parent as? DefaultMutableTreeNode
                    val parentObj = parent?.userObject?.toString() ?: ""
                    if (parentObj.startsWith("Tables") || parentObj.startsWith("Views") || 
                        parentObj.startsWith("Functions") || parentObj.startsWith("Sequences") ||
                        parentObj.startsWith("Triggers")) {
                        objectName = obj
                    }
                }
            }
            currentNode = currentNode.parent as? DefaultMutableTreeNode
        }
        
        if (objectName != null && objectType != null && schemaName != null) {
            val schema = currentMetadata?.schemas?.find { it.name == schemaName } ?: return null
            
            return when (objectType) {
                "Table" -> schema.tables.find { it.name == objectName }
                "View" -> schema.views.find { it.name == objectName }
                "Function" -> schema.functions.find { it.name == objectName }
                "Sequence" -> schema.sequences.find { it.name == objectName }
                "Trigger" -> {
                    // For triggers, we need to find the table first
                    // Navigate up: Trigger -> Triggers -> Table -> Tables -> Schema
                    var triggerNode: DefaultMutableTreeNode? = node
                    var tableName: String? = null
                    
                    while (triggerNode != null && triggerNode != rootNode) {
                        val parent = triggerNode.parent as? DefaultMutableTreeNode
                        val parentObj = parent?.userObject?.toString() ?: ""
                        
                        if (parentObj.startsWith("Triggers")) {
                            // Found Triggers node, now get the table node
                            val tableNode = parent?.parent as? DefaultMutableTreeNode
                            tableName = tableNode?.userObject?.toString()
                            break
                        }
                        triggerNode = parent
                    }
                    
                    if (tableName != null && objectName != null) {
                        schema.tables.find { it.name == tableName }?.triggers?.find { it.name == objectName }
                    } else null
                }
                else -> null
            }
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
                    
                    // Add triggers
                    if (table.triggers.isNotEmpty()) {
                        val triggersNode = DefaultMutableTreeNode("Triggers (${table.triggers.size})")
                        tableNode.add(triggersNode)
                        
                        table.triggers.forEach { trigger ->
                            triggersNode.add(DefaultMutableTreeNode(trigger.name))
                        }
                    }
                }
            }
            
            // Add views
            if (schema.views.isNotEmpty()) {
                val viewsNode = DefaultMutableTreeNode("Views (${schema.views.size})")
                schemaNode.add(viewsNode)
                
                schema.views.forEach { view ->
                    viewsNode.add(DefaultMutableTreeNode(view.name))
                }
            }
            
            // Add functions
            if (schema.functions.isNotEmpty()) {
                val functionsNode = DefaultMutableTreeNode("Functions (${schema.functions.size})")
                schemaNode.add(functionsNode)
                
                schema.functions.forEach { function ->
                    functionsNode.add(DefaultMutableTreeNode(function.name))
                }
            }
            
            // Add sequences
            if (schema.sequences.isNotEmpty()) {
                val sequencesNode = DefaultMutableTreeNode("Sequences (${schema.sequences.size})")
                schemaNode.add(sequencesNode)
                
                schema.sequences.forEach { sequence ->
                    sequencesNode.add(DefaultMutableTreeNode(sequence.name))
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

