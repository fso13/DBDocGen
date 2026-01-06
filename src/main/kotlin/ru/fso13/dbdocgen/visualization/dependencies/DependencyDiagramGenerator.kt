package ru.fso13.dbdocgen.visualization.dependencies

import ru.fso13.dbdocgen.core.metadata.*
import ru.fso13.dbdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File
import java.io.FileWriter

/**
 * Dependency graph generator for visualizing table dependencies via foreign keys
 */
class DependencyDiagramGenerator {
    
    /**
     * Generate dependency graph in PlantUML format
     */
    fun generatePlantUml(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: DependencyGraphOptions = DependencyGraphOptions()
    ): File {
        DBDocGenLogger.info("Generating dependency graph (PlantUML)...")
        
        return try {
            val schemas = metadata.schemas.filter { 
                options.schemaFilter.isEmpty() || options.schemaFilter.contains(it.name) 
            }
            
            // Build dependency graph
            val graph = buildDependencyGraph(schemas, options)
            
            // Detect cycles
            val cycles = detectCycles(graph)
            
            FileWriter(outputFile).use { writer ->
                writer.write("@startuml\n")
                writer.write("!theme plain\n")
                writer.write("skinparam linetype ortho\n")
                writer.write("skinparam roundcorner 5\n")
                writer.write("skinparam shadowing false\n\n")
                
                // Write title and info
                writer.write("title Dependency Graph\n\n")

                //todo Write warning about cycles
//                if (cycles.isNotEmpty()) {
//                    writer.write("note right\n")
//                    writer.write("  <b>WARNING: Cyclic dependencies detected!</b>\n")
//                    cycles.forEachIndexed { index, cycle ->
//                        val cycleNames = cycle.joinToString(" -> ") { node ->
//                            if (options.showSchemaName) {
//                                "${node.table.schema}.${node.table.name}"
//                            } else {
//                                node.table.name
//                            }
//                        }
//                        writer.write("  Cycle ${index + 1}: $cycleNames -> ...\n")
//                    }
//                    writer.write("end note\n\n")
//                }
                
                // Write tables as nodes
                graph.keys.forEach { tableNode ->
                    val table = tableNode.table
                    val nodeId = getNodeId(table.schema, table.name)
                    val label = if (options.showSchemaName) {
                        "${table.schema}.${table.name}"
                    } else {
                        table.name
                    }
                    
                    // Color code based on depth or cycles
                    val color = when {
                        cycles.any { cycle -> cycle.contains(tableNode) } -> "#FF6B6B" // Red for cycles
                        options.colorByDepth -> {
                            val depth = calculateDepth(tableNode, graph)
                            getColorByDepth(depth)
                        }
                        else -> "#E8E8E8"
                    }
                    
                    writer.write("component \"$label\" as $nodeId $color\n")
                }
                
                writer.write("\n")
                
                // Write dependencies as edges
                graph.forEach { (fromNode, dependencies) ->
                    dependencies.forEach { dependency ->
                        val fromId = getNodeId(fromNode.table.schema, fromNode.table.name)
                        val toId = getNodeId(dependency.table.table.schema, dependency.table.table.name)
                        val label = dependency.fkName
                        
                        // Highlight cyclic dependencies
                        val edgeStyle = if (cycles.any { cycle: List<TableNode> -> 
                            cycle.contains(fromNode) && cycle.contains(dependency.table) 
                        }) {
                            " #red"
                        } else {
                            ""
                        }
                        
                        writer.write("$fromId --> $toId : \"$label\"$edgeStyle\n")
                    }
                }
                
                writer.write("\n")
                
                // Write legend if needed
                if (options.colorByDepth && graph.isNotEmpty()) {
                    writer.write("legend right\n")
                    writer.write("  | Depth | Color |\n")
                    writer.write("  | 0 | #E8E8E8 |\n")
                    writer.write("  | 1 | #D4EDDA |\n")
                    writer.write("  | 2 | #C3E6CB |\n")
                    writer.write("  | 3+ | #B3D9BB |\n")
                    writer.write("end legend\n")
                }
                
                writer.write("@enduml\n")
            }
            
            DBDocGenLogger.info("Dependency graph generated successfully: ${outputFile.absolutePath}")
            DBDocGenLogger.info("Found ${cycles.size} cyclic dependency chains")
            
            outputFile
        } catch (e: Exception) {
            val errorMsg = "Failed to generate dependency graph: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    /**
     * Build dependency graph from database metadata
     */
    private fun buildDependencyGraph(
        schemas: List<Schema>,
        options: DependencyGraphOptions
    ): Map<TableNode, List<DependencyEdge>> {
        val graph = mutableMapOf<TableNode, MutableList<DependencyEdge>>()
        val tableMap = mutableMapOf<Pair<String, String>, TableNode>() // (schema, table) -> TableNode
        
        // First pass: create all table nodes
        schemas.forEach { schema ->
            schema.tables
                .filter { options.tableFilter.isEmpty() || options.tableFilter.contains(it.name) }
                .forEach { table ->
                    val node = TableNode(table)
                    tableMap[Pair(table.schema, table.name)] = node
                    graph[node] = mutableListOf()
                }
        }
        
        // Second pass: create dependency edges
        schemas.forEach { schema ->
            schema.tables
                .filter { options.tableFilter.isEmpty() || options.tableFilter.contains(it.name) }
                .forEach { table ->
                    val fromNode = tableMap[Pair(table.schema, table.name)] ?: return@forEach
                    
                    table.constraints
                        .filterIsInstance<Constraint.ForeignKey>()
                        .forEach { fk ->
                            val toNode = tableMap[Pair(fk.referencedSchema, fk.referencedTable)]
                            if (toNode != null) {
                                graph[fromNode]?.add(
                                    DependencyEdge(
                                        table = toNode,
                                        fkName = fk.name,
                                        fk = fk
                                    )
                                )
                            }
                        }
                }
        }
        
        return graph
    }
    
    /**
     * Detect cycles in dependency graph using DFS
     */
    private fun detectCycles(graph: Map<TableNode, List<DependencyEdge>>): List<List<TableNode>> {
        val cycles = mutableListOf<List<TableNode>>()
        val visited = mutableSetOf<TableNode>()
        val recursionStack = mutableSetOf<TableNode>()
        val path = mutableListOf<TableNode>()
        
        fun dfs(node: TableNode) {
            visited.add(node)
            recursionStack.add(node)
            path.add(node)
            
            graph[node]?.forEach { edge ->
                val neighbor = edge.table
                if (neighbor in recursionStack) {
                    // Found a cycle
                    val cycleStart = path.indexOf(neighbor)
                    if (cycleStart >= 0) {
                        val cycle = path.subList(cycleStart, path.size) + neighbor
                        // Check if this cycle is not already found
                        if (cycles.none { existingCycle ->
                            existingCycle.size == cycle.size && 
                            existingCycle.toSet() == cycle.toSet()
                        }) {
                            cycles.add(cycle.toList())
                        }
                    }
                } else if (neighbor !in visited) {
                    dfs(neighbor)
                }
            }
            
            recursionStack.remove(node)
            path.removeLast()
        }
        
        graph.keys.forEach { node ->
            if (node !in visited) {
                dfs(node)
            }
        }
        
        return cycles
    }
    
    /**
     * Calculate dependency depth of a table (longest path from root)
     */
    private fun calculateDepth(node: TableNode, graph: Map<TableNode, List<DependencyEdge>>): Int {
        val visited = mutableSetOf<TableNode>()
        var maxDepth = 0
        
        fun dfs(current: TableNode, depth: Int) {
            if (current in visited) return
            visited.add(current)
            maxDepth = maxOf(maxDepth, depth)
            
            graph[current]?.forEach { edge ->
                dfs(edge.table, depth + 1)
            }
            
            visited.remove(current)
        }
        
        dfs(node, 0)
        return maxDepth
    }
    
    /**
     * Get color by depth level
     */
    private fun getColorByDepth(depth: Int): String {
        return when {
            depth == 0 -> "#E8E8E8" // Light gray for root tables
            depth == 1 -> "#D4EDDA" // Light green for depth 1
            depth == 2 -> "#C3E6CB" // Medium green for depth 2
            else -> "#B3D9BB" // Darker green for depth 3+
        }
    }
    
    /**
     * Generate unique node ID for PlantUML
     */
    private fun getNodeId(schema: String, table: String): String {
        return "${schema}_${table}".replace(Regex("[^a-zA-Z0-9_]"), "_")
    }
    
    /**
     * Perform topological sort on dependency graph
     */
    fun topologicalSort(graph: Map<TableNode, List<DependencyEdge>>): List<TableNode> {
        val inDegree = mutableMapOf<TableNode, Int>()
        val queue = ArrayDeque<TableNode>()
        val result = mutableListOf<TableNode>()
        
        // Initialize in-degree for all nodes
        graph.keys.forEach { node ->
            inDegree[node] = 0
        }
        
        // Calculate in-degrees
        graph.forEach { (_, dependencies) ->
            dependencies.forEach { edge ->
                inDegree[edge.table] = (inDegree[edge.table] ?: 0) + 1
            }
        }
        
        // Add all nodes with in-degree 0 to queue
        inDegree.forEach { (node, degree) ->
            if (degree == 0) {
                queue.add(node)
            }
        }
        
        // Process queue
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            result.add(node)
            
            graph[node]?.forEach { edge ->
                val neighbor = edge.table
                val currentDegree = inDegree[neighbor] ?: 0
                inDegree[neighbor] = currentDegree - 1
                
                if (inDegree[neighbor] == 0) {
                    queue.add(neighbor)
                }
            }
        }
        
        // If there are cycles, add remaining nodes
        inDegree.forEach { (node, degree) ->
            if (degree > 0 && node !in result) {
                result.add(node)
            }
        }
        
        return result
    }
    
    /**
     * Table node in dependency graph
     */
    data class TableNode(
        val table: Table
    )
    
    /**
     * Dependency edge representing a foreign key relationship
     */
    data class DependencyEdge(
        val table: TableNode,
        val fkName: String,
        val fk: Constraint.ForeignKey
    )
}

/**
 * Options for dependency graph generation
 */
data class DependencyGraphOptions(
    val schemaFilter: List<String> = emptyList(), // Empty means all schemas
    val tableFilter: List<String> = emptyList(), // Empty means all tables
    val showSchemaName: Boolean = true, // Show schema.table or just table
    val colorByDepth: Boolean = true, // Color nodes by dependency depth
    val showCycles: Boolean = true // Highlight cyclic dependencies
)



