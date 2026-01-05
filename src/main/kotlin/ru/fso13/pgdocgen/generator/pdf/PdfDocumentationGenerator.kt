package ru.fso13.pgdocgen.generator.pdf

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import org.apache.pdfbox.util.Matrix
import ru.fso13.pgdocgen.core.metadata.*
import ru.fso13.pgdocgen.generator.DocumentationGenerator
import ru.fso13.pgdocgen.generator.GenerationOptions
import ru.fso13.pgdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.pgdocgen.utils.logging.PGDocGenLogger
import java.awt.Font
import java.io.File
import java.io.File as JavaFile
import java.time.format.DateTimeFormatter

/**
 * PDF documentation generator using Apache PDFBox
 */
class PdfDocumentationGenerator : DocumentationGenerator {
    
    // Fonts will be loaded lazily to support Unicode/cyrillic
    private var titleFont: org.apache.pdfbox.pdmodel.font.PDFont? = null
    private var headingFont: org.apache.pdfbox.pdmodel.font.PDFont? = null
    private var subheadingFont: org.apache.pdfbox.pdmodel.font.PDFont? = null
    private var bodyFont: org.apache.pdfbox.pdmodel.font.PDFont? = null
    private var codeFont: org.apache.pdfbox.pdmodel.font.PDFont? = null
    
    /**
     * Initialize fonts with Unicode support
     */
    private fun initializeFonts(document: PDDocument) {
        try {
            // Try to find and load system font files that support Unicode/Cyrillic
            val fontNames = listOf(
                "Arial", "DejaVu Sans", "Liberation Sans", "Noto Sans", 
                "Tahoma", "Verdana", "Calibri", "Times New Roman"
            )
            
            PGDocGenLogger.info("Searching for Unicode fonts...")
            var baseFontName: String? = null
            for (fontName in fontNames) {
                try {
                    val testFont = Font(fontName, Font.PLAIN, 12)
                    if (testFont.canDisplay('А') && testFont.canDisplay('Я') && testFont.canDisplay('а') && testFont.canDisplay('я')) {
                        baseFontName = fontName
                        PGDocGenLogger.info("Found Unicode-capable font: $fontName")
                        break
                    }
                } catch (e: Exception) {
                    PGDocGenLogger.debug("Font $fontName not available: ${e.message}")
                }
            }
            
            if (baseFontName == null) {
                PGDocGenLogger.warn("No Unicode-capable font found in system fonts list")
            }
            
            if (baseFontName != null) {
                try {
                    // Try to find font file in system font directories
                    val fontFile = findFontFile(baseFontName)
                    val boldFontFile = findFontFile(baseFontName, bold = true)
                    
                    if (fontFile != null && fontFile.exists()) {
                        try {
                            // Load fonts from files
                            bodyFont = PDType0Font.load(document, fontFile)
                            PGDocGenLogger.info("Successfully loaded body font from: ${fontFile.absolutePath}")
                            
                            if (boldFontFile != null && boldFontFile.exists()) {
                                try {
                                    headingFont = PDType0Font.load(document, boldFontFile)
                                    titleFont = PDType0Font.load(document, boldFontFile)
                                    subheadingFont = PDType0Font.load(document, boldFontFile)
                                    PGDocGenLogger.info("Successfully loaded bold font from: ${boldFontFile.absolutePath}")
                                } catch (e: Exception) {
                                    PGDocGenLogger.warn("Failed to load bold font, using regular: ${e.message}")
                                    // Use regular font for bold if bold version fails
                                    headingFont = bodyFont
                                    titleFont = bodyFont
                                    subheadingFont = bodyFont
                                }
                            } else {
                                // Use regular font for bold if bold version not found
                                headingFont = bodyFont
                                titleFont = bodyFont
                                subheadingFont = bodyFont
                                PGDocGenLogger.info("Bold font not found, using regular font for headings")
                            }
                            
                            // Try to load Courier New for code
                            val courierFile = findFontFile("Courier New")
                            if (courierFile != null && courierFile.exists()) {
                                try {
                                    codeFont = PDType0Font.load(document, courierFile)
                                    PGDocGenLogger.info("Successfully loaded code font from: ${courierFile.absolutePath}")
                                } catch (e: Exception) {
                                    PGDocGenLogger.warn("Failed to load Courier New, using standard Courier: ${e.message}")
                                    codeFont = PDType1Font(Standard14Fonts.FontName.COURIER)
                                }
                            } else {
                                codeFont = PDType1Font(Standard14Fonts.FontName.COURIER)
                            }
                            
                            PGDocGenLogger.info("Successfully loaded Unicode fonts: $baseFontName")
                            return
                        } catch (e: Exception) {
                            PGDocGenLogger.error("Failed to load font file ${fontFile.absolutePath}: ${e.message}", e)
                            throw e
                        }
                    } else {
                        PGDocGenLogger.warn("Font file not found for: $baseFontName")
                    }
                } catch (e: Exception) {
                    PGDocGenLogger.error("Failed to load font file for $baseFontName: ${e.message}", e)
                }
            }
            
            // Fallback to standard fonts (will have issues with Cyrillic)
            PGDocGenLogger.warn("Using standard fonts (may not support Cyrillic)")
            titleFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            headingFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            subheadingFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            bodyFont = PDType1Font(Standard14Fonts.FontName.HELVETICA)
            codeFont = PDType1Font(Standard14Fonts.FontName.COURIER)
        } catch (e: Exception) {
            PGDocGenLogger.warn("Failed to load Unicode fonts, using standard fonts: ${e.message}")
            // Fallback to standard fonts
            titleFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            headingFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            subheadingFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            bodyFont = PDType1Font(Standard14Fonts.FontName.HELVETICA)
            codeFont = PDType1Font(Standard14Fonts.FontName.COURIER)
        }
    }
    
    /**
     * Find font file in system font directories
     */
    private fun findFontFile(fontName: String, bold: Boolean = false): JavaFile? {
        // Fallback: search file system
        val os = System.getProperty("os.name").lowercase()
        val fontDirs = when {
            os.contains("win") -> listOf(
                "C:\\Windows\\Fonts",
                "C:\\WINNT\\Fonts"
            )
            os.contains("mac") -> listOf(
                "/System/Library/Fonts/Supplemental",
                "/System/Library/Fonts",
                "/Library/Fonts",
                System.getProperty("user.home") + "/Library/Fonts",
                "/Library/Fonts/Microsoft" // Microsoft fonts on Mac
            )
            else -> listOf(
                "/usr/share/fonts",
                "/usr/share/fonts/truetype",
                "/usr/local/share/fonts",
                System.getProperty("user.home") + "/.fonts"
            )
        }
        
        val fontVariants = if (bold) {
            listOf(
                "${fontName}-Bold.ttf",
                "${fontName}Bold.ttf",
                "${fontName}_Bold.ttf",
                "${fontName}-Bold.otf",
                "${fontName}Bold.otf",
                "${fontName}_Bold.otf",
                "${fontName} Bold.ttf",
                "${fontName} Bold.otf"
            )
        } else {
            listOf(
                "${fontName}.ttf",
                "${fontName}.otf",
                "${fontName}-Regular.ttf",
                "${fontName}Regular.ttf",
                "${fontName}_Regular.ttf",
                "${fontName} Regular.ttf"
            )
        }
        
        // First try exact variants
        for (fontDir in fontDirs) {
            val dir = JavaFile(fontDir)
            if (dir.exists() && dir.isDirectory) {
                for (variant in fontVariants) {
                    val fontFile = JavaFile(dir, variant)
                    if (fontFile.exists() && fontFile.isFile) {
                        PGDocGenLogger.info("Found font file: ${fontFile.absolutePath}")
                        return fontFile
                    }
                }
            }
        }
        
        // Then try case-insensitive search
        for (fontDir in fontDirs) {
            val dir = JavaFile(fontDir)
            if (dir.exists() && dir.isDirectory) {
                val files = dir.listFiles()
                if (files != null) {
                    for (file in files) {
                        if (file.isFile && (file.name.endsWith(".ttf", ignoreCase = true) || 
                                           file.name.endsWith(".otf", ignoreCase = true) ||
                                           file.name.endsWith(".ttc", ignoreCase = true))) {
                            val fileName = file.name.lowercase()
                            val searchName = fontName.lowercase()
                            val isBold = bold && (fileName.contains("bold") || fileName.contains("b"))
                            
                            if (!bold && !fileName.contains("bold") && !fileName.contains("b") && 
                                !fileName.contains("italic") && !fileName.contains("oblique")) {
                                if (fileName.startsWith(searchName) || fileName.contains(searchName)) {
                                    PGDocGenLogger.info("Found font file (case-insensitive): ${file.absolutePath}")
                                    return file
                                }
                            } else if (bold && isBold) {
                                if (fileName.startsWith(searchName) || fileName.contains(searchName)) {
                                    PGDocGenLogger.info("Found bold font file (case-insensitive): ${file.absolutePath}")
                                    return file
                                }
                            }
                        } else if (file.isDirectory) {
                            // Recursively search in subdirectories (for macOS font collections)
                            val subFile = findFontFileInDir(file, fontName, bold)
                            if (subFile != null) {
                                return subFile
                            }
                        }
                    }
                }
            }
        }
        
        PGDocGenLogger.warn("Font file not found for: $fontName (bold=$bold)")
        return null
    }
    
    /**
     * Recursively search for font file in directory
     */
    private fun findFontFileInDir(dir: JavaFile, fontName: String, bold: Boolean): JavaFile? {
        val files = dir.listFiles() ?: return null
        
        val fontVariants = if (bold) {
            listOf(
                "${fontName}-Bold.ttf", "${fontName}Bold.ttf", "${fontName}_Bold.ttf",
                "${fontName}-Bold.otf", "${fontName}Bold.otf", "${fontName}_Bold.otf"
            )
        } else {
            listOf(
                "${fontName}.ttf", "${fontName}.otf",
                "${fontName}-Regular.ttf", "${fontName}Regular.ttf", "${fontName}_Regular.ttf"
            )
        }
        
        for (file in files) {
            if (file.isFile) {
                val fileName = file.name.lowercase()
                val searchName = fontName.lowercase()
                
                if (file.name.endsWith(".ttf", ignoreCase = true) || 
                    file.name.endsWith(".otf", ignoreCase = true)) {
                    val isBold = bold && (fileName.contains("bold") || fileName.contains("b"))
                    
                    if (!bold && !fileName.contains("bold") && !fileName.contains("b")) {
                        if (fileName.startsWith(searchName) || fileName.contains(searchName)) {
                            return file
                        }
                    } else if (bold && isBold) {
                        if (fileName.startsWith(searchName) || fileName.contains(searchName)) {
                            return file
                        }
                    }
                }
            } else if (file.isDirectory) {
                val found = findFontFileInDir(file, fontName, bold)
                if (found != null) {
                    return found
                }
            }
        }
        
        return null
    }
    
    /**
     * Safe showText that handles unsupported characters
     */
    private fun safeShowText(cs: PDPageContentStream, font: org.apache.pdfbox.pdmodel.font.PDFont, text: String, x: Float, y: Float, fontSize: Float = bodyFontSize) {
        try {
            cs.beginText()
            cs.setFont(font, fontSize)
            cs.newLineAtOffset(x, y)
            cs.showText(text)
            cs.endText()
        } catch (e: IllegalArgumentException) {
            // If font doesn't support the character, replace unsupported characters
            if (e.message?.contains("not available in the font") == true || 
                e.message?.contains("not available") == true) {
                val safeText = text.map { char ->
                    try {
                        // Try to get the width of the character - if it fails, the character is not supported
                        // This is a reliable way to check if the font can handle the character
                        font.getStringWidth(char.toString())
                        char
                    } catch (ex: Exception) {
                        // Character cannot be encoded by this font, replace with placeholder
                        '?'
                    }
                }.joinToString("")
                try {
                    cs.beginText()
                    cs.setFont(font, fontSize)
                    cs.newLineAtOffset(x, y)
                    cs.showText(safeText)
                    cs.endText()
                } catch (e2: Exception) {
                    PGDocGenLogger.warn("Failed to show text even after character replacement: ${e2.message}")
                    // If still fails, just skip this text
                }
            } else {
                throw e
            }
        }
    }
    
    private val titleFontSize = 24f
    private val headingFontSize = 18f
    private val subheadingFontSize = 14f
    private val bodyFontSize = 11f
    private val codeFontSize = 9f
    
    private val margin = 50f
    private val topMargin = 70f
    private val bottomMargin = 50f
    private val lineHeight = 14f
    private val paragraphSpacing = 8f
    
    private var currentY: Float = 0f
    private var currentPage: PDPage? = null
    private var contentStream: PDPageContentStream? = null
    private var document: PDDocument? = null
    private val pageWidth = PDRectangle.A4.width
    private val pageHeight = PDRectangle.A4.height
    private val contentWidth = pageWidth - 2 * margin
    
    private val outlineItems = mutableListOf<PDOutlineItem>()
    private val pageBookmarks = mutableMapOf<String, Int>() // Bookmark name -> page number
    
    override fun generate(metadata: DatabaseMetadata, outputPath: File, options: GenerationOptions): File {
        PGDocGenLogger.info("Generating PDF documentation...")
        
        return try {
            // Create output directory if it doesn't exist
            if (!outputPath.exists()) {
                outputPath.mkdirs()
            }
            
            // Create PDF file
            val pdfFile = if (outputPath.isDirectory) {
                File(outputPath, "${metadata.databaseName}_documentation.pdf")
            } else {
                outputPath
            }
            
            document = PDDocument()
            
            // Initialize fonts with Unicode support
            initializeFonts(document!!)
            
            // Generate title page
            generateTitlePage(metadata, options)
            
            // Generate table of contents
            val tocPage = generateTableOfContents(metadata, options)
            
            // Generate schema sections
            val filteredSchemas = metadata.schemas.filter { 
                options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) 
            }
            
            filteredSchemas.forEach { schema ->
                generateSchemaSection(schema, metadata, options)
            }
            
            // Add outline (bookmarks)
            addOutline(tocPage)
            
            // Save document
            document?.save(pdfFile)
            document?.close()
            
            PGDocGenLogger.info("PDF documentation generated successfully: ${pdfFile.absolutePath}")
            pdfFile
        } catch (e: Exception) {
            document?.close()
            val errorMsg = "Failed to generate PDF documentation: ${e.message}"
            PGDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    private fun generateTitlePage(metadata: DatabaseMetadata, options: GenerationOptions) {
        val page = PDPage(PDRectangle.A4)
        document?.addPage(page)
        currentPage = page
        
        contentStream = PDPageContentStream(document, page)
        val cs = contentStream!!
        
        currentY = pageHeight - topMargin
        
        // Title
        safeShowText(cs, titleFont!!, "Database Documentation", margin, currentY, titleFontSize)
        currentY -= lineHeight * 2
        
        // Database name
        safeShowText(cs, headingFont!!, metadata.databaseName, margin, currentY, headingFontSize)
        currentY -= lineHeight * 2
        
        // Server version
        if (metadata.serverVersion != null) {
            safeShowText(cs, bodyFont!!, "PostgreSQL Version: ${metadata.serverVersion}", margin, currentY)
            currentY -= lineHeight * 1.5f
        }
        
        // Analyzed date
        val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val analyzedAt = metadata.analyzedAt.format(dateFormatter)
        safeShowText(cs, bodyFont!!, "Generated: $analyzedAt", margin, currentY)
        currentY -= lineHeight * 3
        
        // Statistics
        val schemaCount = metadata.schemas.filter { 
            options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) 
        }.size
        val tableCount = metadata.schemas
            .filter { options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) }
            .sumOf { it.tables.filter { t -> 
                options.includeTables.isEmpty() || options.includeTables.contains(t.name) 
            }.size }
        
        safeShowText(cs, bodyFont!!, "Schemas: $schemaCount", margin, currentY)
        currentY -= lineHeight * 1.5f
        
        safeShowText(cs, bodyFont!!, "Tables: $tableCount", margin, currentY)
        
        cs.close()
        pageBookmarks["Title"] = document!!.pages.indexOf(page)
    }
    
    private fun generateTableOfContents(metadata: DatabaseMetadata, options: GenerationOptions): Int {
        val page = PDPage(PDRectangle.A4)
        document?.addPage(page)
        currentPage = page
        val tocPageNumber = document!!.pages.indexOf(page)
        
        contentStream = PDPageContentStream(document, page)
        var cs = contentStream!!
        
        currentY = pageHeight - topMargin
        
        // TOC Title
        safeShowText(cs, headingFont!!, "Table of Contents", margin, currentY, headingFontSize)
        currentY -= lineHeight * 2
        
        // Add outline item for TOC
        val tocOutline = PDOutlineItem()
        tocOutline.title = "Table of Contents"
        outlineItems.add(tocOutline)
        
        // Schemas
        val filteredSchemas = metadata.schemas.filter { 
            options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) 
        }
        
        safeShowText(cs, subheadingFont!!, "Schemas", margin, currentY, subheadingFontSize)
        currentY -= lineHeight * 1.5f
        
        filteredSchemas.forEach { schema ->
            if (currentY < bottomMargin + lineHeight * 3) {
                cs.close()
                val newPage = PDPage(PDRectangle.A4)
                document?.addPage(newPage)
                currentPage = newPage
                contentStream = PDPageContentStream(document, newPage)
                cs = contentStream!!
                currentY = pageHeight - topMargin
            }
            
            val schemaName = schema.name
            val pageRef = "Schema: $schemaName"
            
            safeShowText(cs, bodyFont!!, "• $schemaName", margin + 20f, currentY)
            
            // Page number will be filled later
            val pageNumX = pageWidth - margin - 30f
            safeShowText(cs, bodyFont!!, "...", pageNumX, currentY)
            
            pageBookmarks[pageRef] = -1 // Will be updated later
            currentY -= lineHeight * 1.2f
        }
        
        cs.close()
        pageBookmarks["Table of Contents"] = tocPageNumber
        return tocPageNumber
    }
    
    private fun generateSchemaSection(schema: Schema, metadata: DatabaseMetadata, options: GenerationOptions) {
        val page = PDPage(PDRectangle.A4)
        document?.addPage(page)
        currentPage = page
        val schemaPageNumber = document!!.pages.indexOf(page)
        pageBookmarks["Schema: ${schema.name}"] = schemaPageNumber
        
        contentStream?.close()
        contentStream = PDPageContentStream(document, page)
        
        currentY = pageHeight - topMargin
        
        // Schema heading
        addHeading("Schema: ${schema.name}", schemaPageNumber)
        
        // Schema info
        if (schema.owner != null) {
            addParagraph("Owner: ${schema.owner}")
        }
        
        if (schema.comment != null && options.includeComments) {
            addParagraph("Description: ${schema.comment}")
        }
        
        // Tables section
        val filteredTables = schema.tables.filter {
            options.includeTables.isEmpty() || options.includeTables.contains(it.name)
        }
        
        if (filteredTables.isNotEmpty()) {
            addSubheading("Tables")
            
            filteredTables.forEach { table ->
                if (currentY < bottomMargin + lineHeight * 10) {
                    contentStream?.close()
                    val newPage = PDPage(PDRectangle.A4)
                    document?.addPage(newPage)
                    currentPage = newPage
                    contentStream = PDPageContentStream(document, newPage)
                    currentY = pageHeight - topMargin
                }
                
                generateTableSection(table, schema, options)
            }
        }
        
        contentStream?.close()
    }
    
    private fun generateTableSection(
        table: Table,
        schema: Schema,
        options: GenerationOptions
    ) {
        var cs = contentStream ?: return
        // Table name
        addSubheading("Table: ${table.name}")
        
        // Table info
        if (table.owner != null) {
            addParagraph("Owner: ${table.owner}")
        }
        
        if (table.comment != null && options.includeComments) {
            addParagraph("Description: ${table.comment}")
        }
        
        if (table.totalSize != null && options.includeSizes) {
            val sizeMB = table.totalSize / (1024.0 * 1024.0)
            addParagraph("Size: ${String.format("%.2f", sizeMB)} MB")
        }
        
        if (table.rowCount != null && options.includeRowCounts) {
            addParagraph("Rows: ${table.rowCount}")
        }
        
        // Columns
        if (table.columns.isNotEmpty()) {
            addParagraph("Columns:", spacing = 0f)
            currentY -= paragraphSpacing / 2
            
            // Table header
            val columnHeaders = if (options.includeComments) {
                listOf("Name", "Type", "Nullable", "Default", "Comment")
            } else {
                listOf("Name", "Type", "Nullable", "Default")
            }
            val columnWidths = if (options.includeComments) {
                listOf(0.2f, 0.25f, 0.1f, 0.15f, 0.3f)
            } else {
                listOf(0.3f, 0.35f, 0.15f, 0.2f)
            }
            
            // Draw table
            val tableStartY = currentY
            // Increase row height to accommodate comments and prevent text overlap
            val baseRowHeight = lineHeight * 1.8f
            val headerRowHeight = baseRowHeight
            var tableY = tableStartY
            
            // Estimate total table height (header + rows with potential comments)
            val estimatedRowHeight = baseRowHeight * 1.15f // Average considering some rows may have comments
            val estimatedTableHeight = headerRowHeight + (table.columns.size * estimatedRowHeight) + lineHeight * 2
            if (currentY < bottomMargin + estimatedTableHeight) {
                contentStream?.close()
                val newPage = PDPage(PDRectangle.A4)
                document?.addPage(newPage)
                currentPage = newPage
                contentStream = PDPageContentStream(document, newPage)
                currentY = pageHeight - topMargin
                generateTableSection(table, schema, options)
                return
            }
            
            // Header row
            cs.setStrokingColor(0f, 0f, 0f)
            cs.setLineWidth(1.5f)
            cs.addRect(margin, tableY - headerRowHeight, contentWidth, headerRowHeight)
            cs.stroke()
            
            var x = margin
            columnHeaders.forEachIndexed { index, header ->
                // Better vertical centering for header text
                val textY = tableY - headerRowHeight / 2 + bodyFontSize / 3
                safeShowText(cs, subheadingFont!!, header, x + 5f, textY, bodyFontSize)
                x += contentWidth * columnWidths[index]
            }
            
            tableY -= headerRowHeight
            
            // Data rows
            table.columns.forEach { column ->
                // Calculate row height - increase if comment exists
                val hasComment = options.includeComments && column.comment != null && column.comment.isNotBlank()
                val rowHeight = if (hasComment) baseRowHeight * 1.3f else baseRowHeight
                
                if (tableY < bottomMargin + rowHeight) {
                    cs.close()
                    val newPage = PDPage(PDRectangle.A4)
                    document?.addPage(newPage)
                    currentPage = newPage
                    contentStream = PDPageContentStream(document, newPage)
                    cs = contentStream!!
                    currentY = pageHeight - topMargin
                    tableY = currentY
                    
                    // Redraw header
                    cs.setStrokingColor(0f, 0f, 0f)
                    cs.setLineWidth(1.5f)
                    cs.addRect(margin, tableY - headerRowHeight, contentWidth, headerRowHeight)
                    cs.stroke()
                    
                    var headerX = margin
                    columnHeaders.forEachIndexed { idx, header ->
                        val textY = tableY - headerRowHeight / 2 + bodyFontSize / 3
                        safeShowText(cs, subheadingFont!!, header, headerX + 5f, textY, bodyFontSize)
                        headerX += contentWidth * columnWidths[idx]
                    }
                    
                    tableY -= headerRowHeight
                }
                
                // Draw row border
                cs.setStrokingColor(0.7f, 0.7f, 0.7f)
                cs.setLineWidth(0.5f)
                cs.moveTo(margin, tableY)
                cs.lineTo(margin + contentWidth, tableY)
                cs.stroke()
                
                // Draw cell content
                var cellX = margin
                val columnName = column.name
                val columnType = formatColumnType(column)
                val nullable = if (column.isNullable) "Yes" else "No"
                val defaultValue = column.defaultValue ?: "-"
                val comment = if (options.includeComments) (column.comment ?: "-") else null
                
                val cellValues = if (options.includeComments) {
                    listOf(columnName, columnType, nullable, defaultValue, comment ?: "-")
                } else {
                    listOf(columnName, columnType, nullable, defaultValue)
                }
                
                // Calculate text Y position - better centering
                val textY = tableY - rowHeight / 2 + bodyFontSize / 3
                
                cellValues.forEachIndexed { index, value ->
                    // Truncate long values to fit in cell
                    val maxLength = when {
                        index == 0 -> 25 // Name
                        index == 1 -> 20 // Type
                        index == 2 -> 8  // Nullable
                        index == 3 -> 20 // Default
                        index == 4 -> 40 // Comment
                        else -> 30
                    }
                    val displayValue = if (value.length > maxLength) {
                        value.substring(0, maxLength - 3) + "..."
                    } else {
                        value
                    }
                    safeShowText(cs, bodyFont!!, displayValue, cellX + 5f, textY)
                    cellX += contentWidth * columnWidths[index]
                }
                
                tableY -= rowHeight
            }
            
            // Draw bottom border
            cs.setStrokingColor(0f, 0f, 0f)
            cs.setLineWidth(1.5f)
            cs.moveTo(margin, tableY)
            cs.lineTo(margin + contentWidth, tableY)
            cs.stroke()
            
            currentY = tableY - paragraphSpacing
        }
        
        // Constraints
        if (table.constraints.isNotEmpty() && options.includeConstraints) {
            addSubheading("Constraints")
            
            table.constraints.forEach { constraint ->
                when (constraint) {
                    is Constraint.PrimaryKey -> {
                        addParagraph("Primary Key: ${constraint.name} (${constraint.columns.joinToString(", ")})")
                    }
                    is Constraint.ForeignKey -> {
                        addParagraph("Foreign Key: ${constraint.name}")
                        addParagraph("  Columns: ${constraint.columns.joinToString(", ")}", indent = 20f)
                        addParagraph("  References: ${constraint.referencedSchema}.${constraint.referencedTable}(${constraint.referencedColumns.joinToString(", ")})", indent = 20f)
                    }
                    is Constraint.Unique -> {
                        addParagraph("Unique: ${constraint.name} (${constraint.columns.joinToString(", ")})")
                    }
                    is Constraint.Check -> {
                        addParagraph("Check: ${constraint.name}")
                        addParagraph("  Condition: ${constraint.condition}", indent = 20f)
                    }
                }
            }
        }
        
        // Indexes
        if (table.indexes.isNotEmpty() && options.includeIndexes) {
            addSubheading("Indexes")
            
            table.indexes.forEach { index ->
                val indexType = index.indexType.name
                val unique = if (index.isUnique) "UNIQUE " else ""
                val columns = index.columns.joinToString(", ") { it.columnName }
                addParagraph("$unique$indexType Index: ${index.name} ($columns)")
            }
        }
        
        currentY -= paragraphSpacing
    }
    
    private fun formatColumnType(column: Column): String {
        var type = column.dataType
        if (column.characterMaximumLength != null) {
            type += "(${column.characterMaximumLength})"
        } else if (column.numericPrecision != null) {
            if (column.numericScale != null) {
                type += "(${column.numericPrecision},${column.numericScale})"
            } else {
                type += "(${column.numericPrecision})"
            }
        }
        return type
    }
    
    private fun addHeading(text: String, pageNumber: Int) {
        val cs = contentStream ?: return
        
        if (currentY < bottomMargin + lineHeight * 3) {
            cs.close()
            val newPage = PDPage(PDRectangle.A4)
            document?.addPage(newPage)
            currentPage = newPage
            contentStream = PDPageContentStream(document, newPage)
            currentY = pageHeight - topMargin
            addHeading(text, pageNumber)
            return
        }
        
        // Add page number and header
        addPageHeader(cs, pageNumber)
        
        safeShowText(cs, headingFont!!, text, margin, currentY, headingFontSize)
        currentY -= lineHeight * 2
    }
    
    private fun addSubheading(text: String) {
        val cs = contentStream ?: return
        
        if (currentY < bottomMargin + lineHeight * 2) {
            cs.close()
            val newPage = PDPage(PDRectangle.A4)
            document?.addPage(newPage)
            currentPage = newPage
            contentStream = PDPageContentStream(document, newPage)
            currentY = pageHeight - topMargin
            addPageHeader(contentStream!!, document!!.pages.indexOf(newPage))
            addSubheading(text)
            return
        }
        
        currentY -= paragraphSpacing
        safeShowText(cs, subheadingFont!!, text, margin, currentY, subheadingFontSize)
        currentY -= lineHeight * 1.5f
    }
    
    private fun addParagraph(text: String, indent: Float = 0f, spacing: Float = paragraphSpacing) {
        var cs = contentStream ?: return
        var currentPageY = currentY
        
        if (currentPageY < bottomMargin + lineHeight) {
            cs.close()
            val newPage = PDPage(PDRectangle.A4)
            document?.addPage(newPage)
            currentPage = newPage
            contentStream = PDPageContentStream(document, newPage)
            cs = contentStream!!
            currentPageY = pageHeight - topMargin
            addPageHeader(cs, document!!.pages.indexOf(newPage))
            currentY = currentPageY
        }
        
        currentPageY -= spacing
        
        // Word wrap
        val words = text.split(" ")
        var line = ""
        var lineY = currentPageY
        
        words.forEach { word ->
            val testLine = if (line.isEmpty()) word else "$line $word"
            val testWidth = bodyFontSize * testLine.length * 0.6f // Approximate width
            
            if (testWidth > contentWidth - indent && line.isNotEmpty()) {
                // Draw current line
                try {
                    safeShowText(cs, bodyFont!!, line, margin + indent, lineY)
                } catch (e: Exception) {
                    PGDocGenLogger.warn("Failed to show text: ${e.message}")
                }
                
                line = word
                lineY -= lineHeight
                
                if (lineY < bottomMargin) {
                    cs.close()
                    val newPage = PDPage(PDRectangle.A4)
                    document?.addPage(newPage)
                    currentPage = newPage
                    contentStream = PDPageContentStream(document, newPage)
                    cs = contentStream!!
                    lineY = pageHeight - topMargin
                    addPageHeader(cs, document!!.pages.indexOf(newPage))
                }
            } else {
                line = testLine
            }
        }
        
        // Draw last line
        if (line.isNotEmpty()) {
            try {
                safeShowText(cs, bodyFont!!, line, margin + indent, lineY)
            } catch (e: Exception) {
                PGDocGenLogger.warn("Failed to show text: ${e.message}")
            }
        }
        
        currentY = lineY
    }
    
    private fun addPageHeader(cs: PDPageContentStream, pageNumber: Int) {
        val pageNumText = "Page $pageNumber"
        val textWidth = bodyFontSize * pageNumText.length * 0.6f
        safeShowText(cs, bodyFont!!, pageNumText, pageWidth - margin - textWidth, pageHeight - 30f)
    }
    
    private fun addOutline(tocPageNumber: Int) {
        val outline = PDDocumentOutline()
        document?.documentCatalog?.documentOutline = outline
        
        // TOC outline item
        val tocItem = PDOutlineItem()
        tocItem.title = "Table of Contents"
        val tocDest = PDPageFitDestination()
        tocDest.page = document!!.pages[tocPageNumber]
        tocItem.destination = tocDest
        outline.addLast(tocItem)
        
        // Schema outline items
        val schemaBookmarks = pageBookmarks.filterKeys { it.startsWith("Schema:") }
        schemaBookmarks.forEach { (name, pageNum) ->
            if (pageNum >= 0) {
                val schemaItem = PDOutlineItem()
                schemaItem.title = name.removePrefix("Schema: ")
                val schemaDest = PDPageFitDestination()
                schemaDest.page = document!!.pages[pageNum]
                schemaItem.destination = schemaDest
                outline.addLast(schemaItem)
            }
        }
    }
}
