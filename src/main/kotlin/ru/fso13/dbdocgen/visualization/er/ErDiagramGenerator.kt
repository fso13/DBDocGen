package ru.fso13.dbdocgen.visualization.er

import net.sourceforge.plantuml.FileFormat
import net.sourceforge.plantuml.FileFormatOption
import net.sourceforge.plantuml.SourceStringReader
import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.metadata.Schema
import ru.fso13.dbdocgen.utils.GraphvizChecker
import ru.fso13.dbdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File
import java.io.FileOutputStream
import java.io.FileWriter

/**
 * ER diagram generator using PlantUML
 */
class ErDiagramGenerator {
    
    /**
     * Generate ER diagram in PlantUML format
     */
    fun generatePlantUml(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: ErDiagramOptions = ErDiagramOptions()
    ): File {
        DBDocGenLogger.info("Generating ER diagram (PlantUML)...")
        
        return try {
            val schemas = metadata.schemas.filter { 
                options.schemaFilter.isEmpty() || options.schemaFilter.contains(it.name) 
            }
            
            FileWriter(outputFile).use { writer ->
                writer.write("@startuml\n")
                writer.write("!theme plain\n")
                writer.write("skinparam linetype ortho\n\n")
                
                // Generate entities (tables)
                schemas.forEach { schema ->
                    schema.tables
                        .filter { matchesTableFilter(it.name, options) }
                        .forEach { table ->
                            generateTableEntity(writer, table, schema, options)
                        }
                }
                
                writer.write("\n")
                
                // Generate relationships (foreign keys)
                schemas.forEach { schema ->
                    schema.tables
                        .filter { matchesTableFilter(it.name, options) }
                        .forEach { table ->
                            generateRelationships(writer, table, schema, metadata, options)
                        }
                }
                
                writer.write("@enduml\n")
            }
            
            DBDocGenLogger.info("ER diagram generated successfully: ${outputFile.absolutePath}")
            outputFile
        } catch (e: Exception) {
            val errorMsg = "Failed to generate ER diagram: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    private fun generateTableEntity(
        writer: FileWriter,
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: Schema,
        options: ErDiagramOptions
    ) {
        val entityName = "${schema.name}_${table.name}"
        writer.write("entity \"${table.name}\" as ${entityName} {\n")
        
        // Find primary key columns
        val pkColumns = table.constraints
            .filterIsInstance<ru.fso13.dbdocgen.core.metadata.Constraint.PrimaryKey>()
            .flatMap { it.columns }
            .toSet()
        
        // Write columns
        if (options.showColumns) {
            table.columns.forEach { column ->
                val isPk = pkColumns.contains(column.name)
                val nullable = if (column.isNullable) "" else " *"
                val pkMarker = if (isPk && options.showPrimaryKeys) " <<PK>>" else ""
                val dataType = if (options.showDataTypes) " : ${column.dataType}" else ""
                writer.write("  ${column.name}${dataType}${nullable}${pkMarker}\n")
            }
        }
        
        // Write indexes if enabled
        if (options.showIndexes && table.indexes.isNotEmpty()) {
            writer.write("  --\n")
            writer.write("  '' Indexes ''\n")
            table.indexes.forEach { index ->
                val uniqueMarker = if (index.isUnique) " (unique)" else ""
                val columns = index.columns.joinToString(", ") { it.columnName }
                writer.write("  ${index.name}${uniqueMarker} : ${columns}\n")
            }
        }
        
        writer.write("}\n\n")
    }
    
    private fun generateRelationships(
        writer: FileWriter,
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: Schema,
        metadata: DatabaseMetadata,
        options: ErDiagramOptions
    ) {
        val fkConstraints = table.constraints
            .filterIsInstance<ru.fso13.dbdocgen.core.metadata.Constraint.ForeignKey>()
        
        fkConstraints.forEach { fk ->
            // Find referenced table
            val refSchema = metadata.schemas.find { it.name == fk.referencedSchema }
            val refTable = refSchema?.tables?.find { it.name == fk.referencedTable }
            
            if (refTable != null && 
                matchesTableFilter(table.name, options) && 
                matchesTableFilter(refTable.name, options)) {
                
                val fromEntity = "${schema.name}_${table.name}"
                val toEntity = "${fk.referencedSchema}_${fk.referencedTable}"
                
                writer.write("${fromEntity} ||--o{ ${toEntity} : \"${fk.name}\"\n")
            }
        }
    }
    
    /**
     * Check if table name matches filter criteria (exact match or prefix match)
     */
    private fun matchesTableFilter(tableName: String, options: ErDiagramOptions): Boolean {
        // If tableFilter is not empty, use it for exact match (ignore prefixes)
        if (options.tableFilter.isNotEmpty()) {
            return options.tableFilter.contains(tableName)
        }
        
        // If tableNamePrefixes is not empty, check for prefix matches
        if (options.tableNamePrefixes.isNotEmpty()) {
            return options.tableNamePrefixes.any { prefix -> 
                tableName.startsWith(prefix, ignoreCase = true) 
            }
        }
        
        // If both filters are empty, include all tables
        return true
    }
    
    /**
     * Generate ER diagram as PNG
     */
    fun generatePng(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: ErDiagramOptions = ErDiagramOptions()
    ): File {
        DBDocGenLogger.info("Generating ER diagram (PNG)...")
        
        // Check if Graphviz is available before attempting generation
        if (!GraphvizChecker.isAvailable()) {
            val errorMsg = GraphvizChecker.getErrorMessage()
            DBDocGenLogger.error("Graphviz not available: $errorMsg")
            throw DocumentationGenerationException(errorMsg)
        }
        
        return try {
            val pumlFile = File(outputFile.parent, "${outputFile.nameWithoutExtension}.puml")
            generatePlantUml(metadata, pumlFile, options)
            
            val pumlContent = pumlFile.readText()
            val reader = SourceStringReader(pumlContent)
            
            FileOutputStream(outputFile).use { outputStream ->
                reader.generateImage(outputStream, FileFormatOption(FileFormat.PNG))
            }
            
            // Verify that the file was created and is not empty
            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw DocumentationGenerationException(
                    "PNG file was not created or is empty. Graphviz may not be working correctly."
                )
            }
            
            // Check if file is a valid PNG (PNG files start with PNG signature: 89 50 4E 47)
            val fileContent = outputFile.readBytes()
            val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
            if (fileContent.size < 4 || !fileContent.take(4).toByteArray().contentEquals(pngSignature)) {
                // File doesn't have PNG signature, might contain error text
                val contentString = String(fileContent.take(200).toByteArray(), Charsets.UTF_8).lowercase()
                if (contentString.contains("dot executable does not exist") || 
                    contentString.contains("cannot find graphviz") ||
                    contentString.contains("dot executable")) {
                    // File contains error text, not image
                    throw DocumentationGenerationException(
                        "PlantUML generated an error instead of an image. ${GraphvizChecker.getErrorMessage()}"
                    )
                }
                // Unknown format
                throw DocumentationGenerationException(
                    "Generated file is not a valid PNG image. ${GraphvizChecker.getErrorMessage()}"
                )
            }
            
            DBDocGenLogger.info("ER diagram (PNG) generated successfully: ${outputFile.absolutePath}")
            outputFile
        } catch (e: DocumentationGenerationException) {
            // Re-throw our custom exceptions
            throw e
        } catch (e: Exception) {
            // Check if error is related to Graphviz
            val errorMessage = e.message ?: ""
            if (errorMessage.contains("dot") || errorMessage.contains("graphviz") || 
                errorMessage.contains("Graphviz") || errorMessage.contains("Dot")) {
                val errorMsg = "Failed to generate ER diagram (PNG): Graphviz error. ${GraphvizChecker.getErrorMessage()}"
                DBDocGenLogger.error(errorMsg, e)
                throw DocumentationGenerationException(errorMsg, e)
            }
            val errorMsg = "Failed to generate ER diagram (PNG): ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    /**
     * Generate ER diagram as SVG
     */
    fun generateSvg(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: ErDiagramOptions = ErDiagramOptions()
    ): File {
        DBDocGenLogger.info("Generating ER diagram (SVG)...")
        
        // Check if Graphviz is available before attempting generation
        // SVG also requires Graphviz for ER diagrams
        if (!GraphvizChecker.isAvailable()) {
            val errorMsg = GraphvizChecker.getErrorMessage()
            DBDocGenLogger.error("Graphviz not available: $errorMsg")
            throw DocumentationGenerationException(errorMsg)
        }
        
        return try {
            val pumlFile = File(outputFile.parent, "${outputFile.nameWithoutExtension}.puml")
            generatePlantUml(metadata, pumlFile, options)
            
            val pumlContent = pumlFile.readText()
            val reader = SourceStringReader(pumlContent)
            
            FileOutputStream(outputFile).use { outputStream ->
                reader.generateImage(outputStream, FileFormatOption(FileFormat.SVG))
            }
            
            // Verify that the file was created and is not empty
            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw DocumentationGenerationException(
                    "SVG file was not created or is empty. Graphviz may not be working correctly."
                )
            }
            
            // Check if file contains error text instead of SVG
            val fileContent = outputFile.readBytes()
            val contentString = String(fileContent.take(200).toByteArray(), Charsets.UTF_8).lowercase()
            if (contentString.contains("dot executable does not exist") || 
                contentString.contains("cannot find graphviz") ||
                contentString.contains("dot executable") ||
                (!contentString.contains("<svg") && !contentString.contains("<?xml"))) {
                // File contains error text, not SVG
                throw DocumentationGenerationException(
                    "PlantUML generated an error instead of SVG. ${GraphvizChecker.getErrorMessage()}"
                )
            }
            
            DBDocGenLogger.info("ER diagram (SVG) generated successfully: ${outputFile.absolutePath}")
            outputFile
        } catch (e: DocumentationGenerationException) {
            // Re-throw our custom exceptions
            throw e
        } catch (e: Exception) {
            // Check if error is related to Graphviz
            val errorMessage = e.message ?: ""
            if (errorMessage.contains("dot") || errorMessage.contains("graphviz") || 
                errorMessage.contains("Graphviz") || errorMessage.contains("Dot")) {
                val errorMsg = "Failed to generate ER diagram (SVG): Graphviz error. ${GraphvizChecker.getErrorMessage()}"
                DBDocGenLogger.error(errorMsg, e)
                throw DocumentationGenerationException(errorMsg, e)
            }
            val errorMsg = "Failed to generate ER diagram (SVG): ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    /**
     * Generate ER diagram as PDF
     */
    fun generatePdf(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: ErDiagramOptions = ErDiagramOptions()
    ): File {
        DBDocGenLogger.info("Generating ER diagram (PDF)...")
        
        // Check if Graphviz is available before attempting generation
        // PDF generation uses PNG internally, so Graphviz is required
        if (!GraphvizChecker.isAvailable()) {
            val errorMsg = GraphvizChecker.getErrorMessage()
            DBDocGenLogger.error("Graphviz not available: $errorMsg")
            throw DocumentationGenerationException(errorMsg)
        }
        
        return try {
            // First generate as PNG, then convert to PDF
            val tempPngFile = File(outputFile.parent, "${outputFile.nameWithoutExtension}_temp.png")
            generatePng(metadata, tempPngFile, options)
            
            // Verify PNG was created successfully
            if (!tempPngFile.exists() || tempPngFile.length() == 0L) {
                throw DocumentationGenerationException(
                    "PNG file was not created successfully. Cannot convert to PDF."
                )
            }
            
            // Convert PNG to PDF using PDFBox
            val pdfGenerator = ru.fso13.dbdocgen.generator.pdf.PdfDocumentationGenerator()
            pdfGenerator.convertImageToPdf(tempPngFile, outputFile)
            
            // Clean up temporary PNG file
            tempPngFile.delete()
            
            // Verify PDF was created
            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw DocumentationGenerationException(
                    "PDF file was not created successfully."
                )
            }
            
            DBDocGenLogger.info("ER diagram (PDF) generated successfully: ${outputFile.absolutePath}")
            outputFile
        } catch (e: DocumentationGenerationException) {
            // Re-throw our custom exceptions
            throw e
        } catch (e: Exception) {
            // Check if error is related to Graphviz
            val errorMessage = e.message ?: ""
            if (errorMessage.contains("dot") || errorMessage.contains("graphviz") || 
                errorMessage.contains("Graphviz") || errorMessage.contains("Dot")) {
                val errorMsg = "Failed to generate ER diagram (PDF): Graphviz error. ${GraphvizChecker.getErrorMessage()}"
                DBDocGenLogger.error(errorMsg, e)
                throw DocumentationGenerationException(errorMsg, e)
            }
            val errorMsg = "Failed to generate ER diagram (PDF): ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
}

/**
 * Options for ER diagram generation
 */
data class ErDiagramOptions(
    val schemaFilter: List<String> = emptyList(), // Empty means all schemas
    val tableFilter: List<String> = emptyList(), // Empty means all tables (exact match)
    val tableNamePrefixes: List<String> = emptyList(), // Empty means all tables (prefix match)
    val showColumns: Boolean = true,
    val showDataTypes: Boolean = true,
    val showPrimaryKeys: Boolean = true,
    val showForeignKeys: Boolean = true,
    val showIndexes: Boolean = false, // Indexes are optional
    val colorBySchema: Boolean = true
)

