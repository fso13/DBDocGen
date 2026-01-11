package ru.fso13.dbdocgen.ui.tree

import com.intellij.icons.AllIcons
import com.intellij.openapi.project.Project
import com.intellij.ui.treeStructure.Tree
import ru.fso13.dbdocgen.core.connection.ConnectionManager
import ru.fso13.dbdocgen.core.metadata.*
import javax.swing.*
import javax.swing.event.TreeSelectionEvent
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeCellRenderer
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreeNode

/**
 * Panel with database structure tree with custom icons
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
        tree = Tree(treeModel)
        tree.isRootVisible = false
        tree.showsRootHandles = true
        
        // Set custom cell renderer with icons
        tree.cellRenderer = DatabaseTreeCellRenderer()
        
        // Add selection listener
        tree.addTreeSelectionListener { e: TreeSelectionEvent ->
            handleSelection(e)
        }
        
        setViewportView(tree)
    }
    
    /**
     * Custom cell renderer with icons for different node types
     */
    private class DatabaseTreeCellRenderer : DefaultTreeCellRenderer() {
        override fun getTreeCellRendererComponent(
            tree: JTree,
            value: Any?,
            sel: Boolean,
            expanded: Boolean,
            leaf: Boolean,
            row: Int,
            hasFocus: Boolean
        ): java.awt.Component {
            val component = super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus)
            
            val node = value as? DefaultMutableTreeNode
            val userObject = node?.userObject ?: return component
            
            when {
                // Database root node (child of root "Database" node)
                userObject is String && userObject != "Database" && 
                        !userObject.contains("(") && !userObject.contains(":") -> {
                    val parent = node.parent as? DefaultMutableTreeNode
                    val parentObj = parent?.userObject?.toString() ?: ""
                    
                    when {
                        parentObj == "Database" -> {
                            icon = AllIcons.Nodes.DataTables
                        }
                        parentObj.startsWith("Tables (") -> {
                            icon = AllIcons.Nodes.DataTables
                        }
                        parentObj.startsWith("Views (") -> {
                            icon = AllIcons.Nodes.DataSchema
                        }
                        parentObj.startsWith("Functions (") -> {
                            icon = AllIcons.Nodes.Function
                        }
                        parentObj.startsWith("Sequences (") -> {
                            icon = AllIcons.Nodes.Enum
                        }
                        parentObj.startsWith("Triggers (") -> {
                            icon = AllIcons.Nodes.ExceptionClass
                        }
                        parentObj.startsWith("Columns (") -> {
                            icon = AllIcons.Nodes.DataColumn
                        }
                        else -> {
                            icon = AllIcons.Nodes.Tag
                        }
                    }
                }
                // Schema node
                userObject is String && userObject.startsWith("Schema: ") -> {
                    icon = AllIcons.Nodes.ModuleGroup
                }
                // Category folders (Tables, Views, Functions, etc.)
                userObject is String && (userObject.startsWith("Tables (") || 
                        userObject.startsWith("Views (") || 
                        userObject.startsWith("Functions (") || 
                        userObject.startsWith("Sequences (") || 
                        userObject.startsWith("Triggers (") || 
                        userObject.startsWith("Columns (")) -> {
                    icon = AllIcons.Nodes.Folder
                }
                else -> {
                    icon = AllIcons.Nodes.Folder
                }
            }
            
            return component
        }
    }
    
    private fun extractSchemaName(userObject: Any?): String? {
        return if (userObject is String && userObject.startsWith("Schema: ")) {
            userObject.substring(8) // Remove "Schema: " prefix
        } else {
            null
        }
    }
    
    private fun findParentSchema(node: TreeNode?): DefaultMutableTreeNode? {
        var current: TreeNode? = node
        while (current != null) {
            if (current is DefaultMutableTreeNode && 
                current.userObject is String && 
                current.userObject.toString().startsWith("Schema: ")) {
                return current as DefaultMutableTreeNode
            }
            current = current.parent
        }
        return null
    }
    
    fun setSelectionListener(listener: (Any?, Schema?) -> Unit) {
        selectionListener = listener
    }
    
    private fun handleSelection(e: TreeSelectionEvent) {
        val selectedNode = tree.lastSelectedPathComponent as? DefaultMutableTreeNode ?: return
        val userObject = selectedNode.userObject
        
        // Skip selection of category nodes (Tables, Views, etc.) and schema nodes
        if (userObject is String && (userObject.contains("(") || userObject.startsWith("Schema: ") || userObject == "Database")) {
            selectionListener?.invoke(null, null)
            return
        }
        
        // Try to find object from selected node (Table, View, Function, Sequence, Trigger, Column)
        val obj = findObjectFromNode(selectedNode)
        val schema = findSchemaFromNode(selectedNode)
        
        selectionListener?.invoke(obj, schema)
    }
    
    private fun findObjectFromNode(node: DefaultMutableTreeNode): Any? {
        if (currentMetadata == null) return null
        
        val userObject = node.userObject
        if (userObject !is String || userObject.contains("(") || userObject.contains(":")) {
            return null
        }
        
        // Navigate up to find object type and schema
        var currentNode: DefaultMutableTreeNode? = node
        var schemaName: String? = null
        var parentCategory: String? = null
        var tableName: String? = null
        
        while (currentNode != null && currentNode != rootNode) {
            val obj = currentNode.userObject
            when {
                obj is String && obj.startsWith("Schema: ") -> {
                    schemaName = obj.substring(8) // Remove "Schema: " prefix
                    break
                }
                obj is String && obj.startsWith("Tables (") -> {
                    parentCategory = "Table"
                }
                obj is String && obj.startsWith("Views (") -> {
                    parentCategory = "View"
                }
                obj is String && obj.startsWith("Functions (") -> {
                    parentCategory = "Function"
                }
                obj is String && obj.startsWith("Sequences (") -> {
                    parentCategory = "Sequence"
                }
                obj is String && obj.startsWith("Triggers (") -> {
                    parentCategory = "Trigger"
                }
                obj is String && obj.startsWith("Columns (") -> {
                    parentCategory = "Column"
                    // Find table name
                    val tableNode = currentNode.parent as? DefaultMutableTreeNode
                    tableName = tableNode?.userObject?.toString()
                }
            }
            currentNode = currentNode.parent as? DefaultMutableTreeNode
        }
        
        if (schemaName == null) return null
        
        val schema = currentMetadata?.schemas?.find { it.name == schemaName } ?: return null
        
        return when (parentCategory) {
            "Table" -> schema.tables.find { it.name == userObject }
            "View" -> schema.views.find { it.name == userObject }
            "Function" -> schema.functions.find { it.name == userObject }
            "Sequence" -> schema.sequences.find { it.name == userObject }
            "Trigger" -> {
                // For triggers, find the parent table
                val triggerParent = node.parent as? DefaultMutableTreeNode
                val triggersNode = triggerParent?.parent as? DefaultMutableTreeNode
                val parentTableName = triggersNode?.userObject?.toString()
                if (parentTableName != null) {
                    schema.tables.find { it.name == parentTableName }?.triggers?.find { it.name == userObject }
                } else null
            }
            "Column" -> {
                // For columns, find the parent table
                if (tableName != null) {
                    schema.tables.find { it.name == tableName }?.columns?.find { it.name == userObject }
                } else null
            }
            else -> null
        }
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
        
        // Add schemas with all children immediately
        metadata.schemas.forEach { schema ->
            val schemaNode = DefaultMutableTreeNode("Schema: ${schema.name}")
            dbNode.add(schemaNode)
            
            // Add tables with columns and triggers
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
        
        // Expand root and database node only
        tree.expandRow(0)
        if (rootNode.childCount > 0) {
            tree.expandRow(1)
        }
    }
}

