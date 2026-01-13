package ru.fso13.dbdocgen.visualization.functions

import ru.fso13.dbdocgen.core.metadata.*
import ru.fso13.dbdocgen.core.metadata.Function as MetadataFunction
import ru.fso13.dbdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File
import java.io.FileWriter

/**
 * Function call graph generator for visualizing function call dependencies
 */
class FunctionCallGraphGenerator {
    
    /**
     * Generate function call graph in PlantUML format
     */
    fun generatePlantUml(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: FunctionCallGraphOptions = FunctionCallGraphOptions()
    ): File {
        DBDocGenLogger.info("Generating function call graph (PlantUML)...")
        
        return try {
            val schemas = metadata.schemas.filter { 
                options.schemaFilter.isEmpty() || options.schemaFilter.contains(it.name) 
            }
            
            // Build function call graph
            val graph = buildFunctionCallGraph(schemas, options)
            
            // Detect recursive calls
            val recursiveFunctions = detectRecursiveCalls(graph)
            
            FileWriter(outputFile).use { writer ->
                writer.write("@startuml\n")
                writer.write("!theme plain\n")
                writer.write("skinparam linetype ortho\n")
                writer.write("skinparam roundcorner 5\n")
                writer.write("skinparam shadowing false\n\n")
                
                // Write title and info
                writer.write("title Function Call Graph\n\n")
                
                if (recursiveFunctions.isNotEmpty() && options.showRecursion) {
                    writer.write("note right\n")
                    writer.write("  <b>WARNING: Recursive functions detected!</b>\n")
                    recursiveFunctions.forEach { function ->
                        writer.write("  - ${if (options.showSchemaName) "${function.function.schema}.${function.function.name}" else function.function.name}\n")
                    }
                    writer.write("end note\n\n")
                }
                
                // Write functions as nodes
                graph.keys.forEach { functionNode ->
                    val function = functionNode.function
                    val nodeId = getNodeId(function.schema, function.signature)
                    val label = if (options.showSchemaName) {
                        "${function.schema}.${function.name}"
                    } else {
                        function.name
                    }
                    
                    // Color code based on recursion or depth
                    val color = when {
                        recursiveFunctions.contains(functionNode) -> "#FF6B6B" // Red for recursive
                        options.colorByDepth -> {
                            val depth = calculateCallDepth(functionNode, graph)
                            getColorByDepth(depth)
                        }
                        else -> "#E8E8E8"
                    }
                    
                    val languageInfo = if (options.showLanguage) "\\n(${function.language})" else ""
                    writer.write("component \"$label$languageInfo\" as $nodeId $color\n")
                }
                
                writer.write("\n")
                
                // Write function calls as edges
                graph.forEach { (fromNode, calls) ->
                    calls.forEach { call ->
                        val fromId = getNodeId(fromNode.function.schema, fromNode.function.signature)
                        val toId = getNodeId(call.function.function.schema, call.function.function.signature)
                        
                        // Highlight recursive calls
                        val edgeStyle = if (recursiveFunctions.contains(fromNode) && 
                                           recursiveFunctions.contains(call.function) &&
                                           fromNode == call.function) {
                            " #red"
                        } else {
                            ""
                        }
                        
                        writer.write("$fromId --> $toId$edgeStyle\n")
                    }
                }
                
                writer.write("\n")
                
                // Write legend if needed
                if (options.colorByDepth && graph.isNotEmpty()) {
                    writer.write("legend right\n")
                    writer.write("  | Depth | Color |\n")
                    writer.write("  | 0 (leaves) | #E8E8E8 |\n")
                    writer.write("  | 1 | #D4EDDA |\n")
                    writer.write("  | 2 | #C3E6CB |\n")
                    writer.write("  | 3+ | #B3D9BB |\n")
                    if (options.showRecursion) {
                        writer.write("  | Recursive | #FF6B6B |\n")
                    }
                    writer.write("end legend\n")
                }
                
                writer.write("@enduml\n")
            }
            
            DBDocGenLogger.info("Function call graph generated successfully: ${outputFile.absolutePath}")
            DBDocGenLogger.info("Found ${recursiveFunctions.size} recursive functions")
            
            outputFile
        } catch (e: Exception) {
            val errorMsg = "Failed to generate function call graph: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    /**
     * Build function call graph from database metadata
     */
    private fun buildFunctionCallGraph(
        schemas: List<Schema>,
        options: FunctionCallGraphOptions
    ): Map<FunctionNode, List<FunctionCallEdge>> {
        val graph = mutableMapOf<FunctionNode, MutableList<FunctionCallEdge>>()
        val functionMapBySignature = mutableMapOf<Pair<String, String>, FunctionNode>() // (schema, signature) -> FunctionNode
        val functionMapByName = mutableMapOf<Pair<String, String>, MutableList<FunctionNode>>() // (schema, functionName) -> List<FunctionNode>
        
        // Build map of all functions first
        schemas.forEach { schema ->
            schema.functions
                .filter { options.functionFilter.isEmpty() || options.functionFilter.contains(it.name) }
                .forEach { function ->
                    // Create node for each function signature (same name, different parameters)
                    val signatureKey = Pair(function.schema, function.signature)
                    if (!functionMapBySignature.containsKey(signatureKey)) {
                        val node = FunctionNode(function)
                        functionMapBySignature[signatureKey] = node
                        graph[node] = mutableListOf()
                        
                        // Also index by name for faster lookup
                        val nameKey = Pair(function.schema, function.name)
                        functionMapByName.getOrPut(nameKey) { mutableListOf() }.add(node)
                    }
                }
        }
        
        // Parse function bodies to find function calls
        schemas.forEach { schema ->
            schema.functions
                .filter { options.functionFilter.isEmpty() || options.functionFilter.contains(it.name) }
                .forEach { function ->
                    val fromKey = Pair(function.schema, function.signature)
                    val fromNode = functionMapBySignature[fromKey] ?: return@forEach
                    
                    // Parse function body to find calls
                    val calledFunctions = parseFunctionCalls(function.body ?: "", functionMapByName, options)
                    calledFunctions.forEach { calledNode ->
                        graph[fromNode]?.add(
                            FunctionCallEdge(
                                function = calledNode
                            )
                        )
                    }
                }
        }
        
        return graph
    }
    
    /**
     * Parse SQL function body to find function calls
     */
    private fun parseFunctionCalls(
        body: String,
        functionMapByName: Map<Pair<String, String>, List<FunctionNode>>,
        options: FunctionCallGraphOptions
    ): Set<FunctionNode> {
        val calledFunctions = mutableSetOf<FunctionNode>()
        
        if (body.isBlank()) {
            return calledFunctions
        }
        
        try {
            // Pattern: schema.function_name(args) or function_name(args)
            // This regex matches function calls like:
            // - function_name(...)
            // - schema.function_name(...)
            // - "schema"."function_name"(...)
            val functionCallPattern = """(?:"?([a-zA-Z_][a-zA-Z0-9_]*)"?\s*\.\s*)?["']?([a-zA-Z_][a-zA-Z0-9_]*)"?\s*\(""".toRegex(RegexOption.IGNORE_CASE)
            
            // Remove comments and string literals to avoid false positives
            val cleanedBody = removeCommentsAndStrings(body)
            
            // Find all function call matches
            val matches = functionCallPattern.findAll(cleanedBody).toList()
            
            for (match in matches) {
                val schemaName = match.groupValues[1].takeIf { it.isNotEmpty() }
                val functionName = match.groupValues[2]
                
                if (functionName.isBlank()) continue
                
                // Skip PostgreSQL built-in functions if option is set
                if (!options.includeBuiltinFunctions && isBuiltinFunction(functionName)) {
                    continue
                }
                
                // Try to find matching functions in our map
                val candidates = if (schemaName != null) {
                    // Try exact schema match
                    val nameKey = Pair(schemaName, functionName)
                    functionMapByName[nameKey] ?: emptyList()
                } else {
                    // Try all schemas - find all functions with matching name across all schemas
                    functionMapByName.filterKeys { it.second.equals(functionName, ignoreCase = true) }
                        .values
                        .flatten()
                }
                
                // Add all candidates (might be overloaded functions)
                calledFunctions.addAll(candidates)
            }
            
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to parse function calls from body", e)
        }
        
        return calledFunctions
    }
    
    /**
     * Remove SQL comments and string literals from function body
     */
    private fun removeCommentsAndStrings(body: String): String {
        var cleaned = body
        
        // Remove single-line comments (-- ...)
        cleaned = cleaned.replace(Regex("--.*?(\n|$)"), "\n")
        
        // Remove multi-line comments (/* ... */)
        cleaned = cleaned.replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), " ")
        
        // Remove string literals (simplified - handles basic cases)
        // Single quotes
        cleaned = cleaned.replace(Regex("'([^'\\\\]|\\\\.)*'"), " '' ")
        
        // Double quotes (for identifiers)
        // Note: We're more careful with double quotes as they might be function names
        // We'll keep them but be aware they might be identifiers
        
        return cleaned
    }
    
    /**
     * Check if a function name is a PostgreSQL built-in function
     */
    private fun isBuiltinFunction(functionName: String): Boolean {
        // List of common PostgreSQL built-in functions
        val builtinFunctions = setOf(
            "count", "sum", "avg", "max", "min", "abs", "round", "trunc",
            "length", "substring", "upper", "lower", "trim", "coalesce",
            "nullif", "case", "now", "current_date", "current_timestamp",
            "extract", "date_part", "cast", "to_char", "to_number",
            "array_agg", "string_agg", "json_agg", "jsonb_agg",
            "pg_sleep", "pg_backend_pid", "pg_current_database",
            "pg_database_size", "pg_relation_size", "pg_size_pretty"
        )
        return builtinFunctions.any { it.equals(functionName, ignoreCase = true) }
    }
    
    /**
     * Detect recursive function calls using DFS
     */
    private fun detectRecursiveCalls(graph: Map<FunctionNode, List<FunctionCallEdge>>): Set<FunctionNode> {
        val recursiveFunctions = mutableSetOf<FunctionNode>()
        val visited = mutableSetOf<FunctionNode>()
        val recursionStack = mutableSetOf<FunctionNode>()
        
        fun dfs(node: FunctionNode) {
            visited.add(node)
            recursionStack.add(node)
            
            graph[node]?.forEach { edge ->
                val neighbor = edge.function
                if (neighbor in recursionStack) {
                    // Found recursion
                    recursiveFunctions.add(node)
                    recursiveFunctions.add(neighbor)
                } else if (neighbor !in visited) {
                    dfs(neighbor)
                }
            }
            
            recursionStack.remove(node)
        }
        
        graph.keys.forEach { node ->
            if (node !in visited) {
                dfs(node)
            }
        }
        
        return recursiveFunctions
    }
    
    /**
     * Calculate call depth of a function (longest path from leaf)
     */
    private fun calculateCallDepth(node: FunctionNode, graph: Map<FunctionNode, List<FunctionCallEdge>>): Int {
        val visited = mutableSetOf<FunctionNode>()
        var maxDepth = 0
        
        fun dfs(current: FunctionNode, depth: Int) {
            if (current in visited) return
            visited.add(current)
            maxDepth = maxOf(maxDepth, depth)
            
            graph[current]?.forEach { edge ->
                dfs(edge.function, depth + 1)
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
            depth == 0 -> "#E8E8E8" // Light gray for leaves (functions that don't call others)
            depth == 1 -> "#D4EDDA" // Light green for depth 1
            depth == 2 -> "#C3E6CB" // Medium green for depth 2
            else -> "#B3D9BB" // Darker green for depth 3+
        }
    }
    
    /**
     * Generate unique node ID for PlantUML
     */
    private fun getNodeId(schema: String, functionSignature: String): String {
        // Use signature for uniqueness (handles function overloading)
        return "${schema}_${functionSignature}"
            .replace(Regex("[^a-zA-Z0-9_]"), "_")
            .take(50) // Limit length for PlantUML compatibility
    }
    
    /**
     * Function node in call graph
     */
    data class FunctionNode(
        val function: MetadataFunction
    )
    
    /**
     * Function call edge representing a call from one function to another
     */
    data class FunctionCallEdge(
        val function: FunctionNode
    )
}

/**
 * Options for function call graph generation
 */
data class FunctionCallGraphOptions(
    val schemaFilter: List<String> = emptyList(), // Empty means all schemas
    val functionFilter: List<String> = emptyList(), // Empty means all functions
    val showSchemaName: Boolean = true, // Show schema.function or just function
    val showLanguage: Boolean = true, // Show function language in node
    val colorByDepth: Boolean = true, // Color nodes by call depth
    val showRecursion: Boolean = true, // Highlight recursive functions
    val includeBuiltinFunctions: Boolean = false // Include PostgreSQL built-in functions
)