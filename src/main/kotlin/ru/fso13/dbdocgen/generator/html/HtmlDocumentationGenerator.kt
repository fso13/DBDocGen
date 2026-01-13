package ru.fso13.dbdocgen.generator.html

import freemarker.cache.ClassTemplateLoader
import freemarker.core.HTMLOutputFormat
import freemarker.template.Configuration
import freemarker.template.TemplateExceptionHandler
import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.generator.DocumentationGenerator
import ru.fso13.dbdocgen.generator.GenerationOptions
import ru.fso13.dbdocgen.generator.markdown.MermaidDiagramGenerator
import ru.fso13.dbdocgen.generator.markdown.DbmlDiagramGenerator
import ru.fso13.dbdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File
import java.io.FileWriter

/**
 * HTML documentation generator using FreeMarker templates
 */
class HtmlDocumentationGenerator : DocumentationGenerator {
    
    private val templateConfig: Configuration = Configuration(Configuration.VERSION_2_3_32).apply {
        templateLoader = ClassTemplateLoader(HtmlDocumentationGenerator::class.java, "/templates/html")
        defaultEncoding = "UTF-8"
        outputFormat = HTMLOutputFormat.INSTANCE
        templateExceptionHandler = TemplateExceptionHandler.RETHROW_HANDLER
        logTemplateExceptions = false
        wrapUncheckedExceptions = true
        fallbackOnNullLoopVariable = false
    }
    
    override fun generate(metadata: DatabaseMetadata, outputPath: File, options: GenerationOptions): File {
        DBDocGenLogger.info("Generating HTML documentation...")
        
        return try {
            // Create output directory if it doesn't exist
            if (!outputPath.exists()) {
                outputPath.mkdirs()
            }
            
            // Generate main index page
            val indexFile = File(outputPath, "index.html")
            generateIndexPage(metadata, indexFile, options)
            
            // Generate ER and DBML diagram pages for entire database
            generateErDiagramPageForDatabase(metadata, outputPath, options)
            generateDbmlDiagramPageForDatabase(metadata, outputPath, options)
            
            // Generate schema pages
            metadata.schemas
                .filter { options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) }
                .forEach { schema ->
                    generateSchemaPage(schema, metadata, outputPath, options)
                }
            
            // Copy CSS and JS files
            copyResources(outputPath)
            
            DBDocGenLogger.info("HTML documentation generated successfully: ${indexFile.absolutePath}")
            indexFile
        } catch (e: Exception) {
            val errorMsg = "Failed to generate HTML documentation: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    private fun generateIndexPage(metadata: DatabaseMetadata, outputFile: File, options: GenerationOptions) {
        val template = templateConfig.getTemplate("index.ftl")
        val dataModel = mapOf(
            "database" to metadata,
            "options" to options,
            "schemas" to metadata.schemas.filter { 
                options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) 
            },
            "analyzedAtFormatted" to metadata.analyzedAt.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        )
        
        FileWriter(outputFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateSchemaPage(
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        // Create schema directory: schemas/${schema.name}/
        val schemaDir = File(outputPath, "schemas/${schema.name}")
        schemaDir.mkdirs()
        
        // Schema file should be in schemas/${schema.name}/schema.html or index.html
        // But for consistency with links, let's put it as schema.html
        val schemaFile = File(schemaDir, "schema.html")
        val template = templateConfig.getTemplate("schema.ftl")
        val filteredTables = schema.tables.filter {
            options.includeTables.isEmpty() || options.includeTables.contains(it.name)
        }
        val mermaidDiagramRaw = MermaidDiagramGenerator.generateErDiagram(schema, metadata, options)
        // Extract Mermaid code from markdown format (remove ```mermaid and ```)
        val mermaidDiagram = mermaidDiagramRaw
            .replace("```mermaid", "")
            .replace("```", "")
            .trim()
        val dataModel = mapOf(
            "schema" to schema,
            "database" to metadata,
            "options" to options,
            "tables" to filteredTables,
            "mermaidDiagram" to mermaidDiagram
        )
        
        FileWriter(schemaFile).use { writer ->
            template.process(dataModel, writer)
        }
        
        // Generate ER diagram page for schema
        generateErDiagramPage(schema, metadata, schemaDir, options)
        
        // Generate DBML diagram page for schema
        generateDbmlDiagramPage(schema, metadata, schemaDir, options)
        
        // Generate table pages
        schema.tables
            .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
            .forEach { table ->
                generateTablePage(table, schema, metadata, outputPath, options)
            }
        
        // Generate view pages
        if (options.includeViews) {
            schema.views
                .forEach { view ->
                    generateViewPage(view, schema, metadata, outputPath, options)
                }
        }
        
        // Generate function pages
        if (options.includeFunctions) {
            schema.functions
                .forEach { function ->
                    generateFunctionPage(function, schema, metadata, outputPath, options)
                }
        }
    }
    
    private fun generateTablePage(
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val tableDir = File(outputPath, "schemas/${schema.name}/tables")
        tableDir.mkdirs()
        
        val tableFile = File(tableDir, "${table.name}.html")
        val template = templateConfig.getTemplate("table.ftl")
        val mermaidDiagramRaw = MermaidDiagramGenerator.generateErDiagramForTable(table, schema, metadata, options)
        // Extract Mermaid code from markdown format (remove ```mermaid and ```)
        val mermaidDiagram = mermaidDiagramRaw
            .replace("```mermaid", "")
            .replace("```", "")
            .trim()
        val dataModel = mapOf(
            "table" to table,
            "schema" to schema,
            "options" to options,
            "mermaidDiagram" to mermaidDiagram
        )
        
        FileWriter(tableFile).use { writer ->
            template.process(dataModel, writer)
        }
        
        // Generate ER diagram page for table
        val tableErDiagramFile = File(tableDir, "${table.name}-er-diagram.html")
        generateErDiagramPageForTable(table, schema, metadata, tableErDiagramFile, options)
        
        // Generate DBML diagram page for table
        val tableDbmlDiagramFile = File(tableDir, "${table.name}-dbml-diagram.html")
        generateDbmlDiagramPageForTable(table, schema, metadata, tableDbmlDiagramFile, options)
    }
    
    private fun generateErDiagramPage(
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        schemaDir: File,
        options: GenerationOptions
    ) {
        val erDiagramFile = File(schemaDir, "er-diagram.html")
        val template = templateConfig.getTemplate("er-diagram.ftl")
        val mermaidDiagramRaw = MermaidDiagramGenerator.generateErDiagram(schema, metadata, options)
        // Extract Mermaid code from markdown format (remove ```mermaid and ```)
        val mermaidDiagram = mermaidDiagramRaw
            .replace("```mermaid", "")
            .replace("```", "")
            .trim()
        
        val dataModel = mapOf(
            "schema" to schema,
            "database" to metadata,
            "options" to options,
            "mermaidDiagram" to mermaidDiagram
        )
        
        FileWriter(erDiagramFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateErDiagramPageForTable(
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        erDiagramFile: File,
        options: GenerationOptions
    ) {
        val template = templateConfig.getTemplate("er-diagram.ftl")
        val mermaidDiagramRaw = MermaidDiagramGenerator.generateErDiagramForTable(table, schema, metadata, options)
        // Extract Mermaid code from markdown format (remove ```mermaid and ```)
        val mermaidDiagram = mermaidDiagramRaw
            .replace("```mermaid", "")
            .replace("```", "")
            .trim()
        
        val dataModel = mapOf(
            "table" to table,
            "schema" to schema,
            "database" to metadata,
            "options" to options,
            "mermaidDiagram" to mermaidDiagram
        )
        
        FileWriter(erDiagramFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateViewPage(
        view: ru.fso13.dbdocgen.core.metadata.View,
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val viewDir = File(outputPath, "schemas/${schema.name}/views")
        viewDir.mkdirs()
        
        val viewFile = File(viewDir, "${view.name}.html")
        val template = templateConfig.getTemplate("view.ftl")
        val dataModel = mapOf(
            "view" to view,
            "schema" to schema,
            "database" to metadata,
            "options" to options
        )
        
        FileWriter(viewFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateFunctionPage(
        function: ru.fso13.dbdocgen.core.metadata.Function,
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val functionDir = File(outputPath, "schemas/${schema.name}/functions")
        functionDir.mkdirs()
        
        val functionFile = File(functionDir, "${function.name}.html")
        val template = templateConfig.getTemplate("function.ftl")
        // Create a map with boolean properties accessible without 'is' prefix for FreeMarker
        val functionMap = mapOf(
            "name" to function.name,
            "schema" to function.schema,
            "signature" to function.signature,
            "returnType" to function.returnType,
            "language" to function.language,
            "body" to function.body,
            "parameters" to function.parameters,
            "comment" to function.comment,
            "strict" to function.isStrict,
            "volatile" to function.isVolatile,
            "securityDefiner" to function.securityDefiner
        )
        val dataModel = mapOf(
            "function" to functionMap,
            "schema" to schema,
            "database" to metadata,
            "options" to options
        )
        
        FileWriter(functionFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateDbmlDiagramPage(
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        schemaDir: File,
        options: GenerationOptions
    ) {
        val dbmlDiagramFile = File(schemaDir, "dbml-diagram.html")
        val template = templateConfig.getTemplate("dbml-diagram.ftl")
        val dbmlContent = DbmlDiagramGenerator.generateDbml(schema, metadata, options)
        val dbmlViewerScript = loadDbmlViewerScript()
        
        val dataModel = mapOf(
            "schema" to schema,
            "database" to metadata,
            "options" to options,
            "dbmlContent" to dbmlContent,
            "dbmlViewerScript" to dbmlViewerScript
        )
        
        FileWriter(dbmlDiagramFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateDbmlDiagramPageForTable(
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        dbmlDiagramFile: File,
        options: GenerationOptions
    ) {
        val template = templateConfig.getTemplate("dbml-diagram.ftl")
        val dbmlContent = DbmlDiagramGenerator.generateDbmlForTable(table, schema, metadata, options)
        val dbmlViewerScript = loadDbmlViewerScript()
        
        val dataModel = mapOf(
            "table" to table,
            "schema" to schema,
            "database" to metadata,
            "options" to options,
            "dbmlContent" to dbmlContent,
            "dbmlViewerScript" to dbmlViewerScript
        )
        
        FileWriter(dbmlDiagramFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateErDiagramPageForDatabase(
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val erDiagramFile = File(outputPath, "er-diagram.html")
        val template = templateConfig.getTemplate("er-diagram.ftl")
        val mermaidDiagramRaw = MermaidDiagramGenerator.generateErDiagramForDatabase(metadata, options)
        // Extract Mermaid code from markdown format (remove ```mermaid and ```)
        val mermaidDiagram = mermaidDiagramRaw
            .replace("```mermaid", "")
            .replace("```", "")
            .trim()
        
        val dataModel = mapOf(
            "database" to metadata,
            "options" to options,
            "mermaidDiagram" to mermaidDiagram
        )
        
        FileWriter(erDiagramFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateDbmlDiagramPageForDatabase(
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val dbmlDiagramFile = File(outputPath, "dbml-diagram.html")
        val template = templateConfig.getTemplate("dbml-diagram.ftl")
        val dbmlContent = DbmlDiagramGenerator.generateDbmlForDatabase(metadata, options)
        val dbmlViewerScript = loadDbmlViewerScript()
        
        val dataModel = mapOf(
            "database" to metadata,
            "options" to options,
            "dbmlContent" to dbmlContent,
            "dbmlViewerScript" to dbmlViewerScript
        )
        
        FileWriter(dbmlDiagramFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun loadDbmlViewerScript(): String {
        return try {
            HtmlDocumentationGenerator::class.java.getResourceAsStream("/templates/html/js/dbml-viewer.js")
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: throw IllegalStateException("dbml-viewer.js resource not found")
        } catch (e: Exception) {
            System.err.println("Error loading dbml-viewer.js: ${e.message}")
            e.printStackTrace()
            "" // Return empty string if file can't be loaded
        }
    }
    
    private fun copyResources(outputPath: File) {
        // Create js directory
        val jsDir = File(outputPath, "js")
        jsDir.mkdirs()
        
        // Create css directory
        val cssDir = File(outputPath, "css")
        cssDir.mkdirs()
        
        // Copy JavaScript files
        val jsFiles = listOf("app.js", "dbml-viewer.js", "dbml-diagram.min.js")
        jsFiles.forEach { jsFile ->
            val resource = HtmlDocumentationGenerator::class.java.getResourceAsStream("/templates/html/js/$jsFile")
            if (resource != null) {
                val targetFile = File(jsDir, jsFile)
                targetFile.outputStream().use { output ->
                    resource.copyTo(output)
                }
                resource.close()
            }
        }
        
        // Copy CSS files
        val cssFiles = listOf("dbml-diagram.css")
        cssFiles.forEach { cssFile ->
            val resource = HtmlDocumentationGenerator::class.java.getResourceAsStream("/templates/html/css/$cssFile")
            if (resource != null) {
                val targetFile = File(cssDir, cssFile)
                targetFile.outputStream().use { output ->
                    resource.copyTo(output)
                }
                resource.close()
            }
        }
    }
}

