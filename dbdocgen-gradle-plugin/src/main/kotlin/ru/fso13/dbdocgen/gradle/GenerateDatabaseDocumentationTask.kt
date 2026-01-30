package ru.fso13.dbdocgen.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import ru.fso13.dbdocgen.core.connection.ConnectionConfig
import ru.fso13.dbdocgen.core.connection.ConnectionManager
import ru.fso13.dbdocgen.core.analyzer.DatabaseMetadataAnalyzer
import ru.fso13.dbdocgen.generator.DocumentationGenerator
import ru.fso13.dbdocgen.generator.GenerationOptions
import ru.fso13.dbdocgen.generator.html.HtmlDocumentationGenerator
import ru.fso13.dbdocgen.generator.pdf.PdfDocumentationGenerator
import ru.fso13.dbdocgen.generator.markdown.MarkdownDocumentationGenerator
import java.io.File

/**
 * Gradle task that generates database documentation.
 */
open class GenerateDatabaseDocumentationTask : DefaultTask() {

    @Internal
    var extension: DBDocGenExtension? = null

    init {
        description = "Generates database documentation from PostgreSQL"
        group = "documentation"
    }

    @TaskAction
    fun generate() {
        val ext = extension ?: throw IllegalStateException("DBDocGen extension not configured. Add 'dbdocgen { ... }' block.")
        val hostVal = ext.host.get()
        val portVal = ext.port.get()
        val databaseVal = ext.database.get()
        val userVal = ext.user.get()
        val passwordVal = ext.password.getOrElse("")
        val schemaList = ext.schemas.getOrElse(emptyList())
        val formatVal = ext.format.get().lowercase()
        val outputDirFile = ext.outputDir.get().asFile

        require(formatVal in listOf("html", "pdf", "markdown")) {
            "format must be one of: html, pdf, markdown (got: $formatVal)"
        }
        require(databaseVal.isNotBlank()) { "database is required" }
        require(userVal.isNotBlank()) { "user is required" }

        logger.lifecycle("DBDocGen: connecting to {}:{}/{} as {}", hostVal, portVal, databaseVal, userVal)
        logger.lifecycle("DBDocGen: format={}, schemas={}, output={}", formatVal, schemaList.ifEmpty { listOf("(all)") }, outputDirFile)

        val config = ConnectionConfig(
            name = "gradle-${project.name}",
            host = hostVal,
            port = portVal,
            database = databaseVal,
            username = userVal,
            password = passwordVal.ifBlank { null },
            useSsl = ext.useSsl.get(),
            schemaFilter = schemaList
        )

        val connectionManager = ConnectionManager()
        try {
            val connection = connectionManager.createConnection(config)
            try {
                val analyzer = DatabaseMetadataAnalyzer(connection)
                val metadata = analyzer.analyzeDatabase(
                    schemaFilter = schemaList,
                    useCache = false,
                    progressReporter = GradleProgressReporter(logger),
                    callback = null
                )
                logger.lifecycle("DBDocGen: analyzed {} schemas, {} tables",
                    metadata.schemas.size,
                    metadata.schemas.sumOf { it.tables.size })

                val options = GenerationOptions(
                    includeSchemas = schemaList,
                    includeTables = emptyList(),
                    includeViews = true,
                    includeFunctions = true,
                    includeSequences = true,
                    includeIndexes = true,
                    includeConstraints = true,
                    includeComments = true,
                    includeRowCounts = false,
                    includeSizes = true
                )

                val generator: DocumentationGenerator = when (formatVal) {
                    "html" -> HtmlDocumentationGenerator()
                    "pdf" -> PdfDocumentationGenerator()
                    "markdown" -> MarkdownDocumentationGenerator()
                    else -> throw IllegalStateException("format: $formatVal")
                }

                val outputPath = if (formatVal == "pdf") {
                    outputDirFile
                } else {
                    File(outputDirFile, formatVal).also { it.mkdirs() }
                }
                val result = generator.generate(metadata, outputPath, options)
                logger.lifecycle("DBDocGen: documentation written to {}", result.absolutePath)
            } finally {
                connectionManager.closeConnection(config.id)
            }
        } finally {
            connectionManager.closeAllConnections()
        }
    }

    private class GradleProgressReporter(
        private val logger: org.gradle.api.logging.Logger
    ) : ru.fso13.dbdocgen.core.analyzer.ProgressReporter {
        override fun checkCanceled() {}
        override var text: String? = null
            get() = field
            set(value) {
                field = value
                value?.let { logger.lifecycle("[DBDocGen] {}", it) }
            }
        override var text2: String? = null
            get() = field
            set(value) { field = value }
        override var fraction: Double = 0.0
            get() = field
            set(value) { field = value }
    }
}
