package ru.fso13.dbdocgen.generator.markdown

import freemarker.cache.ClassTemplateLoader
import freemarker.template.Configuration
import freemarker.template.TemplateExceptionHandler
import freemarker.template.TemplateMethodModelEx
import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.generator.DocumentationGenerator
import ru.fso13.dbdocgen.generator.GenerationOptions
import ru.fso13.dbdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File
import java.io.FileWriter

/**
 * Markdown documentation generator using FreeMarker templates
 */
class MarkdownDocumentationGenerator : DocumentationGenerator {
    
    private val templateConfig: Configuration = Configuration(Configuration.VERSION_2_3_32).apply {
        templateLoader = ClassTemplateLoader(MarkdownDocumentationGenerator::class.java, "/templates/markdown")
        defaultEncoding = "UTF-8"
        templateExceptionHandler = TemplateExceptionHandler.RETHROW_HANDLER
        logTemplateExceptions = false
        wrapUncheckedExceptions = true
        fallbackOnNullLoopVariable = false
    }
    
    /**
     * FreeMarker method for generating ER diagrams
     */
    private inner class ErDiagramMethod(
        private val metadata: DatabaseMetadata,
        private val options: GenerationOptions
    ) : TemplateMethodModelEx {
        override fun exec(arguments: MutableList<*>?): Any {
            if (arguments == null || arguments.isEmpty()) {
                return MermaidDiagramGenerator.generateErDiagramForDatabase(metadata, options)
            }
            
            // If schema is provided as first argument
            if (arguments.size >= 1) {
                val schemaArg = arguments[0]
                if (schemaArg is ru.fso13.dbdocgen.core.metadata.Schema) {
                    return MermaidDiagramGenerator.generateErDiagram(schemaArg, metadata, options)
                }
            }
            
            // If table and schema are provided
            if (arguments.size >= 2) {
                val tableArg = arguments[0]
                val schemaArg = arguments[1]
                if (tableArg is ru.fso13.dbdocgen.core.metadata.Table &&
                    schemaArg is ru.fso13.dbdocgen.core.metadata.Schema) {
                    return MermaidDiagramGenerator.generateErDiagramForTable(tableArg, schemaArg, metadata, options)
                }
            }
            
            return ""
        }
    }
    
    override fun generate(metadata: DatabaseMetadata, outputPath: File, options: GenerationOptions): File {
        DBDocGenLogger.info("Generating Markdown documentation...")
        
        return try {
            // Create output directory if it doesn't exist
            if (!outputPath.exists()) {
                outputPath.mkdirs()
            }
            
            // Generate main README
            val readmeFile = File(outputPath, "README.md")
            generateReadme(metadata, readmeFile, options)
            
            // Generate schema documentation
            metadata.schemas
                .filter { options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) }
                .forEach { schema ->
                    generateSchemaDoc(schema, metadata, outputPath, options)
                }
            
            DBDocGenLogger.info("Markdown documentation generated successfully: ${readmeFile.absolutePath}")
            readmeFile
        } catch (e: Exception) {
            val errorMsg = "Failed to generate Markdown documentation: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    private fun generateReadme(metadata: DatabaseMetadata, outputFile: File, options: GenerationOptions) {
        val template = templateConfig.getTemplate("README.ftl")
        val dataModel = mapOf(
            "database" to metadata,
            "options" to options,
            "schemas" to metadata.schemas.filter { 
                options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) 
            },
            "analyzedAtFormatted" to metadata.analyzedAt.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
            "generateErDiagram" to ErDiagramMethod(metadata, options)
        )
        
        FileWriter(outputFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateSchemaDoc(
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val schemaDir = File(outputPath, "schemas")
        schemaDir.mkdirs()
        
        val schemaFile = File(schemaDir, "${schema.name}.md")
        val template = templateConfig.getTemplate("schema.ftl")
        val dataModel = mapOf(
            "schema" to schema,
            "database" to metadata,
            "options" to options,
            "tables" to schema.tables.filter {
                options.includeTables.isEmpty() || options.includeTables.contains(it.name)
            },
            "generateErDiagram" to ErDiagramMethod(metadata, options)
        )
        
        FileWriter(schemaFile).use { writer ->
            template.process(dataModel, writer)
        }
        
        // Generate table documentation
        schema.tables
            .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
            .forEach { table ->
                generateTableDoc(table, schema, metadata, outputPath, options)
            }
        
        // Generate view documentation
        if (options.includeViews) {
            schema.views
                .forEach { view ->
                    generateViewDoc(view, schema, metadata, outputPath, options)
                }
        }
    }
    
    private fun generateTableDoc(
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val tableDir = File(outputPath, "schemas/${schema.name}/tables")
        tableDir.mkdirs()
        
        val tableFile = File(tableDir, "${table.name}.md")
        val template = templateConfig.getTemplate("table.ftl")
        val dataModel = mapOf(
            "table" to table,
            "schema" to schema,
            "options" to options,
            "generateErDiagram" to ErDiagramMethod(metadata, options)
        )
        
        FileWriter(tableFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun generateViewDoc(
        view: ru.fso13.dbdocgen.core.metadata.View,
        schema: ru.fso13.dbdocgen.core.metadata.Schema,
        metadata: DatabaseMetadata,
        outputPath: File,
        options: GenerationOptions
    ) {
        val viewDir = File(outputPath, "schemas/${schema.name}/views")
        viewDir.mkdirs()
        
        val viewFile = File(viewDir, "${view.name}.md")
        val template = templateConfig.getTemplate("view.ftl")
        val dataModel = mapOf(
            "view" to view,
            "schema" to schema,
            "options" to options,
            "generateErDiagram" to ErDiagramMethod(metadata, options)
        )
        
        FileWriter(viewFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
}

