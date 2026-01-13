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
            addSchema(schema)
        }
        
        // Refresh tree
        treeModel.reload()
        
        // Expand root and database node only
        tree.expandRow(0)
        if (rootNode.childCount > 0) {
            tree.expandRow(1)
        }
    }
    
    /**
     * Initialize tree with database name
     */
    fun initializeTree(databaseName: String) {
        currentMetadata = null
        rootNode.removeAllChildren()
        val dbNode = DefaultMutableTreeNode(databaseName)
        rootNode.add(dbNode)
        treeModel.reload()
        tree.expandRow(0)
    }
    
    /**
     * Add schema to tree (incremental update)
     */
    fun addSchema(schema: Schema) {
        val dbNode = rootNode.getChildAt(0) as? DefaultMutableTreeNode ?: return
        
        // Check if schema already exists
        val existingSchemaNode = findSchemaNode(schema.name)
        if (existingSchemaNode != null) {
            return // Schema already exists
        }
        
        val schemaNode = DefaultMutableTreeNode("Schema: ${schema.name}")
        dbNode.add(schemaNode)
        
        // Update metadata
        val dbName = dbNode.userObject?.toString() ?: "Database"
        if (currentMetadata != null) {
            val existingSchema = currentMetadata!!.schemas.find { it.name == schema.name }
            if (existingSchema == null) {
                currentMetadata = currentMetadata!!.copy(
                    schemas = currentMetadata!!.schemas + schema
                )
            }
        } else {
            // Create new metadata
            currentMetadata = ru.fso13.dbdocgen.core.metadata.DatabaseMetadata(
                databaseName = dbName,
                serverVersion = null,
                schemas = listOf(schema),
                roles = emptyList()
            )
        }
        
        // Update tree in EDT
        SwingUtilities.invokeLater {
            treeModel.reload()
            if (rootNode.childCount > 0) {
                tree.expandRow(1)
            }
        }
    }
    
    /**
     * Add tables to schema (incremental update)
     */
    fun addTables(schemaName: String, tables: List<Table>) {
        val schemaNode = findSchemaNode(schemaName) ?: return
        
        // Remove existing tables node if present
        val existingTablesNode = findChildNode(schemaNode) { it.userObject.toString().startsWith("Tables (") }
        existingTablesNode?.let { schemaNode.remove(it) }
        
        if (tables.isNotEmpty()) {
            val tablesNode = DefaultMutableTreeNode("Tables (${tables.size})")
            schemaNode.add(tablesNode)
            
            // Add table nodes (without details yet)
            tables.forEach { table ->
                val tableNode = DefaultMutableTreeNode(table.name)
                tablesNode.add(tableNode)
            }
            
            // Update metadata
            updateMetadataSchema(schemaName) { schema ->
                schema.copy(tables = tables)
            }
            
            // Update tree in EDT
            SwingUtilities.invokeLater {
                treeModel.reload()
            }
        }
    }
    
    /**
     * Update table with details (incremental update)
     */
    fun updateTable(schemaName: String, table: Table) {
        val schemaNode = findSchemaNode(schemaName) ?: return
        val tablesNode = findChildNode(schemaNode) { it.userObject.toString().startsWith("Tables (") } ?: return
        val tableNode = findChildNode(tablesNode) { it.userObject == table.name } ?: return
        
        // Remove existing children (columns, triggers)
        tableNode.removeAllChildren()
        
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
        
        // Update metadata
        updateMetadataSchema(schemaName) { schema ->
            val existingTableIndex = schema.tables.indexOfFirst { it.name == table.name }
            if (existingTableIndex >= 0) {
                schema.copy(tables = schema.tables.toMutableList().apply {
                    this[existingTableIndex] = table
                })
            } else {
                schema.copy(tables = schema.tables + table)
            }
        }
        
        // Update tree in EDT
        SwingUtilities.invokeLater {
            treeModel.nodeChanged(tableNode)
        }
    }
    
    /**
     * Add views to schema (incremental update)
     */
    fun addViews(schemaName: String, views: List<ru.fso13.dbdocgen.core.metadata.View>) {
        val schemaNode = findSchemaNode(schemaName) ?: return
        
        // Remove existing views node if present
        val existingViewsNode = findChildNode(schemaNode) { it.userObject.toString().startsWith("Views (") }
        existingViewsNode?.let { schemaNode.remove(it) }
        
        if (views.isNotEmpty()) {
            val viewsNode = DefaultMutableTreeNode("Views (${views.size})")
            schemaNode.add(viewsNode)
            views.forEach { view ->
                viewsNode.add(DefaultMutableTreeNode(view.name))
            }
            
            // Update metadata
            updateMetadataSchema(schemaName) { schema ->
                schema.copy(views = views)
            }
            
            // Update tree in EDT
            SwingUtilities.invokeLater {
                treeModel.reload()
            }
        }
    }
    
    /**
     * Add functions to schema (incremental update)
     */
    fun addFunctions(schemaName: String, functions: List<ru.fso13.dbdocgen.core.metadata.Function>) {
        val schemaNode = findSchemaNode(schemaName) ?: return
        
        // Remove existing functions node if present
        val existingFunctionsNode = findChildNode(schemaNode) { it.userObject.toString().startsWith("Functions (") }
        existingFunctionsNode?.let { schemaNode.remove(it) }
        
        if (functions.isNotEmpty()) {
            val functionsNode = DefaultMutableTreeNode("Functions (${functions.size})")
            schemaNode.add(functionsNode)
            functions.forEach { function ->
                functionsNode.add(DefaultMutableTreeNode(function.name))
            }
            
            // Update metadata
            updateMetadataSchema(schemaName) { schema ->
                schema.copy(functions = functions)
            }
            
            // Update tree in EDT
            SwingUtilities.invokeLater {
                treeModel.reload()
            }
        }
    }
    
    /**
     * Add sequences to schema (incremental update)
     */
    fun addSequences(schemaName: String, sequences: List<ru.fso13.dbdocgen.core.metadata.Sequence>) {
        val schemaNode = findSchemaNode(schemaName) ?: return
        
        // Remove existing sequences node if present
        val existingSequencesNode = findChildNode(schemaNode) { it.userObject.toString().startsWith("Sequences (") }
        existingSequencesNode?.let { schemaNode.remove(it) }
        
        if (sequences.isNotEmpty()) {
            val sequencesNode = DefaultMutableTreeNode("Sequences (${sequences.size})")
            schemaNode.add(sequencesNode)
            sequences.forEach { sequence ->
                sequencesNode.add(DefaultMutableTreeNode(sequence.name))
            }
            
            // Update metadata
            updateMetadataSchema(schemaName) { schema ->
                schema.copy(sequences = sequences)
            }
            
            // Update tree in EDT
            SwingUtilities.invokeLater {
                treeModel.reload()
            }
        }
    }
    
    /**
     * Helper to find schema node
     */
    private fun findSchemaNode(schemaName: String): DefaultMutableTreeNode? {
        val dbNode = rootNode.getChildAt(0) as? DefaultMutableTreeNode ?: return null
        for (i in 0 until dbNode.childCount) {
            val node = dbNode.getChildAt(i) as? DefaultMutableTreeNode
            if (node?.userObject?.toString() == "Schema: $schemaName") {
                return node
            }
        }
        return null
    }
    
    /**
     * Helper to find child node by predicate
     */
    private fun findChildNode(parent: DefaultMutableTreeNode, predicate: (DefaultMutableTreeNode) -> Boolean): DefaultMutableTreeNode? {
        for (i in 0 until parent.childCount) {
            val node = parent.getChildAt(i) as? DefaultMutableTreeNode
            if (node != null && predicate(node)) {
                return node
            }
        }
        return null
    }
    
    /**
     * Helper to update metadata schema
     */
    private fun updateMetadataSchema(schemaName: String, updater: (Schema) -> Schema) {
        if (currentMetadata != null) {
            val schemaIndex = currentMetadata!!.schemas.indexOfFirst { it.name == schemaName }
            if (schemaIndex >= 0) {
                val updatedSchema = updater(currentMetadata!!.schemas[schemaIndex])
                currentMetadata = currentMetadata!!.copy(
                    schemas = currentMetadata!!.schemas.toMutableList().apply {
                        this[schemaIndex] = updatedSchema
                    }
                )
            } else {
                // Schema not found, create new one
                val newSchema = updater(Schema(name = schemaName, owner = "", comment = null, tables = emptyList(), views = emptyList(), functions = emptyList(), sequences = emptyList()))
                currentMetadata = currentMetadata!!.copy(
                    schemas = currentMetadata!!.schemas + newSchema
                )
            }
        } else {
            // Create new metadata with schema
            val newSchema = updater(Schema(name = schemaName, owner = "", comment = null, tables = emptyList(), views = emptyList(), functions = emptyList(), sequences = emptyList()))
            val dbNode = rootNode.getChildAt(0) as? DefaultMutableTreeNode
            val dbName = dbNode?.userObject?.toString() ?: "Database"
            currentMetadata = ru.fso13.dbdocgen.core.metadata.DatabaseMetadata(
                databaseName = dbName,
                serverVersion = null,
                schemas = listOf(newSchema),
                roles = emptyList()
            )
        }
    }
}

