package ru.fso13.pgdocgen.generator.html

import freemarker.cache.ClassTemplateLoader
import freemarker.template.Configuration
import freemarker.template.TemplateExceptionHandler
import ru.fso13.pgdocgen.core.metadata.DatabaseMetadata
import ru.fso13.pgdocgen.generator.DocumentationGenerator
import ru.fso13.pgdocgen.generator.GenerationOptions
import ru.fso13.pgdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.pgdocgen.utils.logging.PGDocGenLogger
import java.io.File
import java.io.FileWriter
import java.io.StringWriter

/**
 * HTML documentation generator using FreeMarker templates
 */
class HtmlDocumentationGenerator : DocumentationGenerator {
    
    private val templateConfig: Configuration = Configuration(Configuration.VERSION_2_3_32).apply {
        templateLoader = ClassTemplateLoader(HtmlDocumentationGenerator::class.java, "/templates/html")
        defaultEncoding = "UTF-8"
        templateExceptionHandler = TemplateExceptionHandler.RETHROW_HANDLER
        logTemplateExceptions = false
        wrapUncheckedExceptions = true
        fallbackOnNullLoopVariable = false
    }
    
    override fun generate(metadata: DatabaseMetadata, outputPath: File, options: GenerationOptions): File {
        PGDocGenLogger.info("Generating HTML documentation...")
        
        return try {
            // Create output directory if it doesn't exist
            if (!outputPath.exists()) {
                outputPath.mkdirs()
            }
            
            // Generate main index page
            val indexFile = File(outputPath, "index.html")
            generateIndexPage(metadata, indexFile, options)
            
            // Generate schema pages
            metadata.schemas
                .filter { options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) }
                .forEach { schema ->
                    generateSchemaPage(schema, metadata, outputPath, options)
                }
            
            // Copy CSS and JS files
            copyResources(outputPath)
            
            PGDocGenLogger.info("HTML documentation generated successfully: ${indexFile.absolutePath}")
            indexFile
        } catch (e: Exception) {
            val errorMsg = "Failed to generate HTML documentation: ${e.message}"
            PGDocGenLogger.error(errorMsg, e)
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
        schema: ru.fso13.pgdocgen.core.metadata.Schema,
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
        val dataModel = mapOf(
            "schema" to schema,
            "database" to metadata,
            "options" to options,
            "tables" to schema.tables.filter {
                options.includeTables.isEmpty() || options.includeTables.contains(it.name)
            }
        )
        
        FileWriter(schemaFile).use { writer ->
            template.process(dataModel, writer)
        }
        
        // Generate table pages
        schema.tables
            .filter { options.includeTables.isEmpty() || options.includeTables.contains(it.name) }
            .forEach { table ->
                generateTablePage(table, schema, outputPath, options)
            }
    }
    
    private fun generateTablePage(
        table: ru.fso13.pgdocgen.core.metadata.Table,
        schema: ru.fso13.pgdocgen.core.metadata.Schema,
        outputPath: File,
        options: GenerationOptions
    ) {
        val tableDir = File(outputPath, "schemas/${schema.name}/tables")
        tableDir.mkdirs()
        
        val tableFile = File(tableDir, "${table.name}.html")
        val template = templateConfig.getTemplate("table.ftl")
        val dataModel = mapOf(
            "table" to table,
            "schema" to schema,
            "options" to options
        )
        
        FileWriter(tableFile).use { writer ->
            template.process(dataModel, writer)
        }
    }
    
    private fun copyResources(outputPath: File) {
        // Create js directory
        val jsDir = File(outputPath, "js")
        jsDir.mkdirs()
        
        // Copy JavaScript files
        val jsFiles = listOf("app.js")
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
    }
}

