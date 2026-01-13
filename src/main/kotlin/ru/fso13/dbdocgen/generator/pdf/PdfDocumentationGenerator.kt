package ru.fso13.dbdocgen.generator.pdf

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import org.apache.pdfbox.util.Matrix
import ru.fso13.dbdocgen.core.metadata.*
import ru.fso13.dbdocgen.generator.DocumentationGenerator
import ru.fso13.dbdocgen.generator.GenerationOptions
import ru.fso13.dbdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.File
import java.io.File as JavaFile
import javax.imageio.ImageIO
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
            
            DBDocGenLogger.info("Searching for Unicode fonts...")
            var baseFontName: String? = null
            for (fontName in fontNames) {
                try {
                    val testFont = Font(fontName, Font.PLAIN, 12)
                    if (testFont.canDisplay('А') && testFont.canDisplay('Я') && testFont.canDisplay('а') && testFont.canDisplay('я')) {
                        baseFontName = fontName
                        DBDocGenLogger.info("Found Unicode-capable font: $fontName")
                        break
                    }
                } catch (e: Exception) {
                    DBDocGenLogger.debug("Font $fontName not available: ${e.message}")
                }
            }
            
            if (baseFontName == null) {
                DBDocGenLogger.warn("No Unicode-capable font found in system fonts list")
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
                            DBDocGenLogger.info("Successfully loaded body font from: ${fontFile.absolutePath}")
                            
                            if (boldFontFile != null && boldFontFile.exists()) {
                                try {
                                    headingFont = PDType0Font.load(document, boldFontFile)
                                    titleFont = PDType0Font.load(document, boldFontFile)
                                    subheadingFont = PDType0Font.load(document, boldFontFile)
                                    DBDocGenLogger.info("Successfully loaded bold font from: ${boldFontFile.absolutePath}")
                                } catch (e: Exception) {
                                    DBDocGenLogger.warn("Failed to load bold font, using regular: ${e.message}")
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
                                DBDocGenLogger.info("Bold font not found, using regular font for headings")
                            }
                            
                            // Try to load Courier New for code
                            val courierFile = findFontFile("Courier New")
                            if (courierFile != null && courierFile.exists()) {
                                try {
                                    codeFont = PDType0Font.load(document, courierFile)
                                    DBDocGenLogger.info("Successfully loaded code font from: ${courierFile.absolutePath}")
                                } catch (e: Exception) {
                                    DBDocGenLogger.warn("Failed to load Courier New, using standard Courier: ${e.message}")
                                    codeFont = PDType1Font(Standard14Fonts.FontName.COURIER)
                                }
                            } else {
                                codeFont = PDType1Font(Standard14Fonts.FontName.COURIER)
                            }
                            
                            DBDocGenLogger.info("Successfully loaded Unicode fonts: $baseFontName")
                            return
                        } catch (e: Exception) {
                            DBDocGenLogger.error("Failed to load font file ${fontFile.absolutePath}: ${e.message}", e)
                            throw e
                        }
                    } else {
                        DBDocGenLogger.warn("Font file not found for: $baseFontName")
                    }
                } catch (e: Exception) {
                    DBDocGenLogger.error("Failed to load font file for $baseFontName: ${e.message}", e)
                }
            }
            
            // Fallback to standard fonts (will have issues with Cyrillic)
            DBDocGenLogger.warn("Using standard fonts (may not support Cyrillic)")
            titleFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            headingFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            subheadingFont = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
            bodyFont = PDType1Font(Standard14Fonts.FontName.HELVETICA)
            codeFont = PDType1Font(Standard14Fonts.FontName.COURIER)
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to load Unicode fonts, using standard fonts: ${e.message}")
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
                        DBDocGenLogger.info("Found font file: ${fontFile.absolutePath}")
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
                                    DBDocGenLogger.info("Found font file (case-insensitive): ${file.absolutePath}")
                                    return file
                                }
                            } else if (bold && isBold) {
                                if (fileName.startsWith(searchName) || fileName.contains(searchName)) {
                                    DBDocGenLogger.info("Found bold font file (case-insensitive): ${file.absolutePath}")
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
        
        DBDocGenLogger.warn("Font file not found for: $fontName (bold=$bold)")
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
     * Uses setTextMatrix for absolute positioning to avoid offset accumulation
     */
    private fun safeShowText(cs: PDPageContentStream, font: org.apache.pdfbox.pdmodel.font.PDFont, text: String, x: Float, y: Float, fontSize: Float = bodyFontSize) {
        try {
            cs.beginText()
            cs.setFont(font, fontSize)
            cs.setTextMatrix(Matrix.getTranslateInstance(x, y))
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
                    cs.setTextMatrix(Matrix.getTranslateInstance(x, y))
                    cs.showText(safeText)
                    cs.endText()
                } catch (e2: Exception) {
                    DBDocGenLogger.warn("Failed to show text even after character replacement: ${e2.message}")
                    // If still fails, just skip this text
                }
            } else {
                throw e
            }
        }
    }
    
    // Color scheme - modern professional palette
    private val primaryColor = floatArrayOf(0.2f, 0.4f, 0.8f)      // Blue
    private val secondaryColor = floatArrayOf(0.1f, 0.6f, 0.5f)   // Teal
    private val accentColor = floatArrayOf(0.9f, 0.3f, 0.2f)      // Red/Orange
    private val darkGray = floatArrayOf(0.2f, 0.2f, 0.2f)          // Dark gray
    private val lightGray = floatArrayOf(0.9f, 0.9f, 0.9f)        // Light gray
    private val tableHeaderColor = floatArrayOf(0.25f, 0.45f, 0.85f) // Lighter blue for table headers
    private val tableRowColor = floatArrayOf(0.98f, 0.98f, 0.99f)    // Very light blue-gray for alternating rows
    private val borderColor = floatArrayOf(0.7f, 0.7f, 0.75f)       // Soft gray for borders
    
    private val titleFontSize = 32f  // Increased for more impact
    private val headingFontSize = 20f  // Increased
    private val subheadingFontSize = 15f  // Increased
    private val bodyFontSize = 11f
    private val codeFontSize = 9f
    
    private val margin = 50f
    private val topMargin = 80f  // Increased for header space
    private val bottomMargin = 60f  // Increased for footer space
    private val lineHeight = 16f  // Increased from 14f to 16f (1.45x bodyFontSize) for better readability
    private val paragraphSpacing = 12f  // Increased from 10f for better spacing
    
    private var currentY: Float = 0f
    private var currentPage: PDPage? = null
    private var contentStream: PDPageContentStream? = null
    private var document: PDDocument? = null
    private val pageWidth = PDRectangle.A4.width
    private val pageHeight = PDRectangle.A4.height
    private val contentWidth = pageWidth - 2 * margin
    
    private val outlineItems = mutableListOf<PDOutlineItem>()
    private val pageBookmarks = mutableMapOf<String, Int>() // Bookmark name -> page number
    
    /**
     * Wrap text to fit within given width
     * @param text The text to wrap
     * @param font The font to use for width calculation
     * @param fontSize The font size
     * @param maxWidth The maximum width in points
     * @return List of text lines that fit within the width
     */
    private fun wrapText(text: String, font: org.apache.pdfbox.pdmodel.font.PDFont, fontSize: Float, maxWidth: Float): List<String> {
        if (text.isEmpty()) {
            return listOf("")
        }
        
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = ""
        
        words.forEach { word ->
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            
            // Calculate actual text width using font metrics
            val testWidthPoints = try {
                font.getStringWidth(testLine) / 1000f * fontSize
            } catch (e: Exception) {
                // Fallback to approximate if font calculation fails
                fontSize * testLine.length * 0.6f
            }
            
            if (testWidthPoints > maxWidth && currentLine.isNotEmpty()) {
                // Current line is full, start new line
                lines.add(currentLine)
                currentLine = word
            } else {
                currentLine = testLine
            }
        }
        
        // Add the last line
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine)
        }
        
        return if (lines.isEmpty()) listOf("") else lines
    }
    
    override fun generate(metadata: DatabaseMetadata, outputPath: File, options: GenerationOptions): File {
        DBDocGenLogger.info("Generating PDF documentation...")
        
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
            
            DBDocGenLogger.info("PDF documentation generated successfully: ${pdfFile.absolutePath}")
            pdfFile
        } catch (e: Exception) {
            document?.close()
            val errorMsg = "Failed to generate PDF documentation: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    private fun generateTitlePage(metadata: DatabaseMetadata, options: GenerationOptions) {
        val page = PDPage(PDRectangle.A4)
        document?.addPage(page)
        currentPage = page
        
        contentStream = PDPageContentStream(document, page)
        val cs = contentStream!!
        
        // Draw decorative header bar
        cs.setNonStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
        cs.addRect(0f, pageHeight - 100f, pageWidth, 100f)
        cs.fill()
        
        // Add subtle pattern/decoration
        cs.setNonStrokingColor(0.15f, 0.35f, 0.75f)
        cs.addRect(0f, pageHeight - 100f, pageWidth, 5f)
        cs.fill()
        
        currentY = pageHeight - 120f
        
        // Title with color
        cs.setNonStrokingColor(1f, 1f, 1f)  // White text on colored background
        safeShowText(cs, titleFont!!, "Database Documentation", margin, currentY, titleFontSize)
        currentY -= lineHeight * 3
        
        // Draw decorative line
        cs.setStrokingColor(secondaryColor[0], secondaryColor[1], secondaryColor[2])
        cs.setLineWidth(3f)
        cs.moveTo(margin, currentY + 10f)
        cs.lineTo(margin + 150f, currentY + 10f)
        cs.stroke()
        
        currentY -= lineHeight * 2
        
        // Database name with primary color
        cs.setNonStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
        safeShowText(cs, headingFont!!, metadata.databaseName, margin, currentY, headingFontSize + 4f)
        currentY -= lineHeight * 3
        
        // Info box with light background
        val infoBoxY = currentY
        val infoBoxHeight = 200f
        cs.setNonStrokingColor(lightGray[0], lightGray[1], lightGray[2])
        cs.addRect(margin, currentY - infoBoxHeight, contentWidth, infoBoxHeight)
        cs.fill()
        
        // Border for info box
        cs.setStrokingColor(borderColor[0], borderColor[1], borderColor[2])
        cs.setLineWidth(1f)
        cs.addRect(margin, currentY - infoBoxHeight, contentWidth, infoBoxHeight)
        cs.stroke()
        
        currentY -= 30f
        
        // Server version
        cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
        if (metadata.serverVersion != null) {
            safeShowText(cs, bodyFont!!, "PostgreSQL Version: ${metadata.serverVersion}", margin + 20f, currentY)
            currentY -= lineHeight * 1.8f
        }
        
        // Analyzed date
        val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val analyzedAt = metadata.analyzedAt.format(dateFormatter)
        safeShowText(cs, bodyFont!!, "Generated: $analyzedAt", margin + 20f, currentY)
        currentY -= lineHeight * 2.5f
        
        // Statistics section with icons/decoration
        cs.setNonStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
        safeShowText(cs, subheadingFont!!, "Statistics", margin + 20f, currentY, subheadingFontSize)
        currentY -= lineHeight * 2
        
        val schemaCount = metadata.schemas.filter { 
            options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) 
        }.size
        val tableCount = metadata.schemas
            .filter { options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) }
            .sumOf { it.tables.filter { t -> 
                options.includeTables.isEmpty() || options.includeTables.contains(t.name) 
            }.size }
        
        cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
        safeShowText(cs, bodyFont!!, "• Schemas: $schemaCount", margin + 40f, currentY)
        currentY -= lineHeight * 1.8f
        
        safeShowText(cs, bodyFont!!, "• Tables: $tableCount", margin + 40f, currentY)
        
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
        
        // TOC Title with styling
        cs.setNonStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
        safeShowText(cs, headingFont!!, "Table of Contents", margin, currentY, headingFontSize)
        
        // Decorative line under title
        cs.setStrokingColor(secondaryColor[0], secondaryColor[1], secondaryColor[2])
        cs.setLineWidth(2f)
        cs.moveTo(margin, currentY - 10f)
        cs.lineTo(margin + 200f, currentY - 10f)
        cs.stroke()
        
        currentY -= lineHeight * 2.5f
        
        // Add outline item for TOC
        val tocOutline = PDOutlineItem()
        tocOutline.title = "Table of Contents"
        outlineItems.add(tocOutline)
        
        // Schemas
        val filteredSchemas = metadata.schemas.filter { 
            options.includeSchemas.isEmpty() || options.includeSchemas.contains(it.name) 
        }
        
        cs.setNonStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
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
            
            // Bullet point in accent color
            cs.setNonStrokingColor(secondaryColor[0], secondaryColor[1], secondaryColor[2])
            safeShowText(cs, bodyFont!!, "•", margin + 20f, currentY)
            
            // Schema name in dark gray
            cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
            safeShowText(cs, bodyFont!!, " $schemaName", margin + 35f, currentY)
            
            // Dotted line
            cs.setStrokingColor(borderColor[0], borderColor[1], borderColor[2])
            cs.setLineWidth(0.5f)
            val dotStartX = margin + 35f + try {
                bodyFont!!.getStringWidth(" $schemaName") / 1000f * bodyFontSize
            } catch (e: Exception) {
                bodyFontSize * (" $schemaName").length * 0.6f
            } + 10f
            val dotEndX = pageWidth - margin - 50f
            // Draw dotted line
            var dotX = dotStartX
            while (dotX < dotEndX) {
                cs.moveTo(dotX, currentY - 3f)
                cs.lineTo(dotX + 2f, currentY - 3f)
                dotX += 4f
            }
            cs.stroke()
            
            // Page number will be filled later
            val pageNumX = pageWidth - margin - 30f
            cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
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
            
            // Table header (Nullable column removed, indicated by * above field name)
            val columnHeaders = if (options.includeComments) {
                listOf("Name", "Type", "Default", "Comment")
            } else {
                listOf("Name", "Type", "Default")
            }
            val columnWidths = if (options.includeComments) {
                listOf(0.25f, 0.2f, 0.2f, 0.35f)
            } else {
                listOf(0.35f, 0.4f, 0.25f)
            }
            
            // Draw table
            val tableStartY = currentY
            // Increase row height to accommodate comments and prevent text overlap
            val baseRowHeight = lineHeight * 2.2f  // Increased from 1.8f to 2.2f for better spacing
            val headerRowHeight = baseRowHeight * 1.1f  // Slightly taller header
            var tableY = tableStartY
            
            // Check if we have enough space for at least the header - if not, create new page
            // Don't do full recursive call, just ensure we have space for header
            if (currentY < bottomMargin + headerRowHeight + lineHeight * 2) {
                cs.close()
                val newPage = PDPage(PDRectangle.A4)
                document?.addPage(newPage)
                currentPage = newPage
                contentStream = PDPageContentStream(document, newPage)
                cs = contentStream!!
                currentY = pageHeight - topMargin
                addPageHeader(cs, document!!.pages.indexOf(newPage))
                tableY = currentY
            }
            
            // Header row with colored background
            cs.setNonStrokingColor(tableHeaderColor[0], tableHeaderColor[1], tableHeaderColor[2])
            cs.addRect(margin, tableY - headerRowHeight, contentWidth, headerRowHeight)
            cs.fill()
            
            // Header border
            cs.setStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
            cs.setLineWidth(1.5f)
            cs.addRect(margin, tableY - headerRowHeight, contentWidth, headerRowHeight)
            cs.stroke()
            
            var x = margin
            columnHeaders.forEachIndexed { index, header ->
                // Better vertical centering for header text (white on colored background)
                val textY = tableY - headerRowHeight / 2 + subheadingFontSize / 3
                cs.setNonStrokingColor(1f, 1f, 1f)  // White text
                safeShowText(cs, subheadingFont!!, header, x + 5f, textY, subheadingFontSize * 0.85f)
                x += contentWidth * columnWidths[index]
            }
            
            tableY -= headerRowHeight
            
            // Data rows
            table.columns.forEachIndexed { rowIndex, column ->
                // Prepare cell values (Nullable column removed)
                // Add asterisk (*) after name for NOT NULL fields
                val isNotNull = !column.isNullable
                val columnName = if (isNotNull) "${column.name}*" else column.name
                val columnType = formatColumnType(column)
                val defaultValue = column.defaultValue ?: "-"
                val comment = if (options.includeComments) (column.comment ?: "-") else null
                
                val cellValues = if (options.includeComments) {
                    listOf(columnName, columnType, defaultValue, comment ?: "-")
                } else {
                    listOf(columnName, columnType, defaultValue)
                }
                
                // Wrap text for each cell and calculate maximum number of lines needed
                val wrappedCells = mutableListOf<List<String>>()
                var maxLines = 1
                
                cellValues.forEachIndexed { index, value ->
                    val cellWidth = contentWidth * columnWidths[index] - 10f  // Leave 5px padding on each side
                    // Use bold font for Name column if field is NOT NULL
                    val fontToUse = if (index == 0 && isNotNull) subheadingFont!! else bodyFont!!
                    val wrapped = wrapText(value, fontToUse, bodyFontSize, cellWidth)
                    wrappedCells.add(wrapped)
                    maxLines = maxOf(maxLines, wrapped.size)
                }
                
                // Calculate row height based on number of lines needed
                // Add extra padding for top and bottom to prevent border overlap
                val cellTopPadding = 8f  // Padding from top border (increased from 6f)
                val cellBottomPadding = 8f  // Padding from bottom border (increased from 6f)
                val lineSpacing = bodyFontSize * 1.4f  // Line spacing (increased from 1.3f for better readability)
                // Calculate text height: first line is bodyFontSize, additional lines use lineSpacing
                val textHeight = if (maxLines > 1) {
                    bodyFontSize + (maxLines - 1) * lineSpacing
                } else {
                    bodyFontSize
                }
                val rowHeight = cellTopPadding + textHeight + cellBottomPadding
                
                if (tableY < bottomMargin + rowHeight) {
                    cs.close()
                    val newPage = PDPage(PDRectangle.A4)
                    document?.addPage(newPage)
                    currentPage = newPage
                    contentStream = PDPageContentStream(document, newPage)
                    cs = contentStream!!
                    currentY = pageHeight - topMargin
                    addPageHeader(cs, document!!.pages.indexOf(newPage))
                    tableY = currentY
                    
                    // Redraw header with colored background
                    cs.setNonStrokingColor(tableHeaderColor[0], tableHeaderColor[1], tableHeaderColor[2])
                    cs.addRect(margin, tableY - headerRowHeight, contentWidth, headerRowHeight)
                    cs.fill()
                    
                    cs.setStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
                    cs.setLineWidth(1.5f)
                    cs.addRect(margin, tableY - headerRowHeight, contentWidth, headerRowHeight)
                    cs.stroke()
                    
                    var headerX = margin
                    columnHeaders.forEachIndexed { idx, header ->
                        val textY = tableY - headerRowHeight / 2 + subheadingFontSize / 3
                        cs.setNonStrokingColor(1f, 1f, 1f)  // White text
                        safeShowText(cs, subheadingFont!!, header, headerX + 5f, textY, subheadingFontSize * 0.85f)
                        headerX += contentWidth * columnWidths[idx]
                    }
                    
                    tableY -= headerRowHeight
                }
                
                // Alternating row background color
                if (rowIndex % 2 == 1) {
                    cs.setNonStrokingColor(tableRowColor[0], tableRowColor[1], tableRowColor[2])
                    cs.addRect(margin, tableY - rowHeight, contentWidth, rowHeight)
                    cs.fill()
                }
                
                // Draw top row border (this will be the bottom border of previous row)
                cs.setStrokingColor(borderColor[0], borderColor[1], borderColor[2])
                cs.setLineWidth(0.5f)
                cs.moveTo(margin, tableY)
                cs.lineTo(margin + contentWidth, tableY)
                cs.stroke()
                
                // Draw cell content with text wrapping
                var cellX = margin
                
                // Calculate vertical position - start from below the border with padding
                // In PDF, Y decreases downward, so text should be at tableY - cellTopPadding
                // But safeShowText uses baseline, so first line should account for descent
                val cellTopY = tableY - cellTopPadding
                
                wrappedCells.forEachIndexed { index, wrappedLines ->
                    val cellWidth = contentWidth * columnWidths[index]
                    
                    // Use bold font for Name column if field is NOT NULL
                    val fontToUse = if (index == 0 && isNotNull) subheadingFont!! else bodyFont!!
                    
                    // Draw each line of text - start from top and go down
                    wrappedLines.forEachIndexed { lineIndex, line ->
                        // Each line goes down by lineSpacing from the top
                        // Y coordinate decreases downward in PDF, so subtract spacing for each line
                        val lineY = cellTopY - (lineIndex * lineSpacing)
                        // Use dark gray for text
                        cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
                        safeShowText(cs, fontToUse, line, cellX + 5f, lineY)
                    }
                    
                    cellX += cellWidth
                }
                
                // Move to bottom of row (for next row's top border)
                tableY -= rowHeight
            }
            
            // Draw bottom border with primary color
            cs.setStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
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
        
        // Draw decorative background for heading
        val headingHeight = headingFontSize + 10f
        cs.setNonStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
        cs.addRect(margin - 5f, currentY - headingHeight + 5f, contentWidth + 10f, headingHeight)
        cs.fill()
        
        // Heading text in white
        cs.setNonStrokingColor(1f, 1f, 1f)
        safeShowText(cs, headingFont!!, text, margin, currentY, headingFontSize)
        currentY -= lineHeight * 2.5f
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
        
        // Draw accent line before subheading
        cs.setStrokingColor(secondaryColor[0], secondaryColor[1], secondaryColor[2])
        cs.setLineWidth(2f)
        cs.moveTo(margin, currentY + 5f)
        cs.lineTo(margin + 30f, currentY + 5f)
        cs.stroke()
        
        // Subheading text in primary color
        cs.setNonStrokingColor(primaryColor[0], primaryColor[1], primaryColor[2])
        safeShowText(cs, subheadingFont!!, text, margin + 35f, currentY, subheadingFontSize)
        currentY -= lineHeight * 1.8f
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
        
        // Word wrap with accurate text width calculation
        val words = text.split(" ")
        var line = ""
        var lineY = currentPageY
        val maxWidthPoints = contentWidth - indent
        
        words.forEach { word ->
            val testLine = if (line.isEmpty()) word else "$line $word"
            
            // Calculate actual text width using font metrics (convert from font units to points)
            val testWidthPoints = try {
                bodyFont!!.getStringWidth(testLine) / 1000f * bodyFontSize
            } catch (e: Exception) {
                // Fallback to approximate if font calculation fails
                bodyFontSize * testLine.length * 0.6f
            }
            
            if (testWidthPoints > maxWidthPoints && line.isNotEmpty()) {
                // Draw current line
                try {
                    cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
                    safeShowText(cs, bodyFont!!, line, margin + indent, lineY)
                } catch (e: Exception) {
                    DBDocGenLogger.warn("Failed to show text: ${e.message}")
                }
                
                line = word
                lineY -= lineHeight
                
                if (lineY < bottomMargin + lineHeight) {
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
                cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
                safeShowText(cs, bodyFont!!, line, margin + indent, lineY)
            } catch (e: Exception) {
                DBDocGenLogger.warn("Failed to show text: ${e.message}")
            }
        }
        
        currentY = lineY - lineHeight
    }
    
    private fun addPageHeader(cs: PDPageContentStream, pageNumber: Int) {
        // Draw header line
        cs.setStrokingColor(borderColor[0], borderColor[1], borderColor[2])
        cs.setLineWidth(0.5f)
        cs.moveTo(margin, pageHeight - 60f)
        cs.lineTo(pageWidth - margin, pageHeight - 60f)
        cs.stroke()
        
        // Page number with styling
        val pageNumText = "Page $pageNumber"
        cs.setNonStrokingColor(darkGray[0], darkGray[1], darkGray[2])
        val textWidth = try {
            bodyFont!!.getStringWidth(pageNumText) / 1000f * bodyFontSize
        } catch (e: Exception) {
            bodyFontSize * pageNumText.length * 0.6f
        }
        safeShowText(cs, bodyFont!!, pageNumText, pageWidth - margin - textWidth, pageHeight - 45f)
        
        // Draw footer line
        cs.setStrokingColor(borderColor[0], borderColor[1], borderColor[2])
        cs.setLineWidth(0.5f)
        cs.moveTo(margin, bottomMargin + 10f)
        cs.lineTo(pageWidth - margin, bottomMargin + 10f)
        cs.stroke()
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
    
    /**
     * Convert an image file to PDF
     */
    fun convertImageToPdf(imageFile: File, outputPdfFile: File) {
        DBDocGenLogger.info("Converting image to PDF: ${imageFile.absolutePath} -> ${outputPdfFile.absolutePath}")
        
        try {
            // Load the image
            val image: BufferedImage = ImageIO.read(imageFile)
            if (image == null) {
                throw DocumentationGenerationException("Failed to load image: ${imageFile.absolutePath}")
            }
            
            // Create PDF document
            val document = PDDocument()
            
            try {
                // Calculate page size to fit image (A4 landscape or portrait based on image aspect ratio)
                val imageWidth = image.width.toFloat()
                val imageHeight = image.height.toFloat()
                val aspectRatio = imageWidth / imageHeight
                
                val pageWidth: Float
                val pageHeight: Float
                
                // Use A4 size as base, choose orientation based on aspect ratio
                if (aspectRatio > 1.0) {
                    // Landscape orientation (swap width and height)
                    pageWidth = PDRectangle.A4.height
                    pageHeight = PDRectangle.A4.width
                } else {
                    // Portrait orientation
                    pageWidth = PDRectangle.A4.width
                    pageHeight = PDRectangle.A4.height
                }
                
                // Scale image to fit page with margins
                val margin = 36f // 0.5 inch margins
                val maxImageWidth = pageWidth - 2 * margin
                val maxImageHeight = pageHeight - 2 * margin
                
                val scaleX = maxImageWidth / imageWidth
                val scaleY = maxImageHeight / imageHeight
                val scale = minOf(scaleX, scaleY)
                
                val scaledWidth = imageWidth * scale
                val scaledHeight = imageHeight * scale
                
                // Center image on page
                val x = (pageWidth - scaledWidth) / 2
                val y = (pageHeight - scaledHeight) / 2
                
                // Create page
                val page = PDPage(PDRectangle(pageWidth, pageHeight))
                document.addPage(page)
                
                // Create PDImageXObject from BufferedImage using LosslessFactory
                val pdImage = LosslessFactory.createFromImage(document, image)
                
                // Draw image on page
                PDPageContentStream(document, page).use { contentStream ->
                    contentStream.drawImage(pdImage, x, y, scaledWidth, scaledHeight)
                }
                
                // Save PDF
                document.save(outputPdfFile)
                
                DBDocGenLogger.info("Image successfully converted to PDF: ${outputPdfFile.absolutePath}")
            } finally {
                document.close()
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to convert image to PDF: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
}
