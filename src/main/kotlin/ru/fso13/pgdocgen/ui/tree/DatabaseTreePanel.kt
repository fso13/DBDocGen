package ru.fso13.pgdocgen.ui.tree

import com.intellij.openapi.project.Project
import ru.fso13.pgdocgen.core.connection.ConnectionManager
import ru.fso13.pgdocgen.core.metadata.DatabaseMetadata
import javax.swing.*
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
    
    init {
        tree = JTree(treeModel)
        tree.isRootVisible = false
        tree.showsRootHandles = true
        
        viewport.view = tree
    }
    
    fun updateTree(metadata: DatabaseMetadata) {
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

