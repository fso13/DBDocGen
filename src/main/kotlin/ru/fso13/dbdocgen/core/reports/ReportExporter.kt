package ru.fso13.dbdocgen.core.reports

import freemarker.template.Configuration
import freemarker.template.SimpleNumber
import freemarker.template.SimpleScalar
import freemarker.template.TemplateMethodModelEx
import freemarker.template.TemplateModel
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File
import java.io.FileWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.*

/**
 * Exporter for database reports to various formats (HTML, CSV, Excel)
 */
class ReportExporter(
    private val statistics: DatabaseStatistics,
    private val issues: List<DatabaseIssue>,
    private val namingAnalysis: NamingConventionAnalysis,
    private val databaseName: String
) {
    
    /**
     * Export report to HTML format with filters
     */
    fun exportToHtml(outputFile: File): Boolean {
        return try {
            DBDocGenLogger.info("Exporting report to HTML: ${outputFile.absolutePath}")
            
            val config = Configuration(Configuration.VERSION_2_3_32)
            config.setClassForTemplateLoading(this::class.java, "/templates/html")
            config.defaultEncoding = "UTF-8"
            
            val template = config.getTemplate("report.ftl")
            
            // Convert issues to a format that FreeMarker can handle
            val issuesForTemplate = issues.map { issue ->
                mapOf(
                    "severity" to issue.severity.name,
                    "category" to issue.category.name,
                    "title" to issue.title,
                    "description" to issue.description,
                    "affectedObject" to issue.affectedObject,
                    "recommendation" to (issue.recommendation ?: ""),
                    "objectType" to (issue.objectType ?: "")
                )
            }
            
            val dataModel = mapOf(
                "databaseName" to databaseName,
                "generationDate" to SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date()),
                "statistics" to statistics,
                "issues" to issuesForTemplate,
                "namingAnalysis" to namingAnalysis,
                "severities" to IssueSeverity.values().map { it.name },
                "categories" to IssueCategory.values().map { it.name },
                "formatBytes" to object : TemplateMethodModelEx {
                    @Suppress("UNCHECKED_CAST")
                    override fun exec(arguments: MutableList<*>): Any? {
                        if (arguments.isEmpty()) return SimpleScalar("N/A")
                        val arg = arguments[0] as? TemplateModel ?: return SimpleScalar("N/A")
                        val bytes = when (arg) {
                            is SimpleNumber -> arg.asNumber.toLong()
                            is SimpleScalar -> {
                                try {
                                    arg.asString.toLongOrNull() ?: return SimpleScalar("N/A")
                                } catch (e: Exception) {
                                    return SimpleScalar("N/A")
                                }
                            }
                            else -> return SimpleScalar("N/A")
                        }
                        return SimpleScalar(formatBytes(bytes))
                    }
                }
            )
            
            val writer = StringWriter()
            template.process(dataModel, writer)
            
            FileWriter(outputFile).use { fileWriter ->
                fileWriter.write(writer.toString())
            }
            
            DBDocGenLogger.info("HTML report exported successfully")
            true
        } catch (e: Exception) {
            DBDocGenLogger.error("Error exporting HTML report", e)
            false
        }
    }
    
    /**
     * Export report to CSV format
     */
    fun exportToCsv(outputFile: File): Boolean {
        return try {
            DBDocGenLogger.info("Exporting report to CSV: ${outputFile.absolutePath}")
            
            val csv = StringBuilder()
            
            // Header
            csv.append("Database Report - $databaseName\n")
            csv.append("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date())}\n\n")
            
            // Statistics section
            csv.append("=== STATISTICS ===\n")
            csv.append("Total Schemas,${statistics.totalSchemas}\n")
            csv.append("Total Tables,${statistics.totalTables}\n")
            csv.append("Total Views,${statistics.totalViews}\n")
            csv.append("Total Functions,${statistics.totalFunctions}\n")
            csv.append("Total Sequences,${statistics.totalSequences}\n")
            csv.append("Total Triggers,${statistics.totalTriggers}\n")
            csv.append("Total Indexes,${statistics.totalIndexes}\n")
            csv.append("Total Constraints,${statistics.totalConstraints}\n")
            csv.append("Total Primary Keys,${statistics.totalPrimaryKeys}\n")
            csv.append("Total Foreign Keys,${statistics.totalForeignKeys}\n")
            statistics.totalDatabaseSize?.let {
                csv.append("Total Database Size,${formatBytes(it)}\n")
            }
            csv.append("Tables with Comments,${statistics.tablesWithComments}\n")
            csv.append("Tables without Comments,${statistics.tablesWithoutComments}\n")
            csv.append("Tables without Indexes,${statistics.tablesWithoutIndexes}\n")
            csv.append("Tables without Primary Keys,${statistics.tablesWithoutPrimaryKeys}\n")
            csv.append("\n")
            
            // Issues section
            csv.append("=== ISSUES ===\n")
            csv.append("Severity,Category,Title,Affected Object,Description,Recommendation,Object Type\n")
            issues.forEach { issue ->
                csv.append("\"${issue.severity.name}\",")
                csv.append("\"${issue.category.name}\",")
                csv.append("\"${escapeCsv(issue.title)}\",")
                csv.append("\"${escapeCsv(issue.affectedObject)}\",")
                csv.append("\"${escapeCsv(issue.description)}\",")
                csv.append("\"${escapeCsv(issue.recommendation ?: "")}\",")
                csv.append("\"${escapeCsv(issue.objectType ?: "")}\"\n")
            }
            csv.append("\n")
            
            // Naming Analysis section
            csv.append("=== NAMING ANALYSIS ===\n")
            csv.append("Overall Score,${(namingAnalysis.overallScore * 100).toInt()}%\n")
            csv.append("Total Objects Analyzed,${namingAnalysis.totalObjectsAnalyzed}\n")
            csv.append("Consistent Objects,${namingAnalysis.consistentObjects}\n")
            csv.append("Inconsistent Objects,${namingAnalysis.inconsistentObjects}\n")
            csv.append("Table Naming Score,${(namingAnalysis.tableNamingScore * 100).toInt()}%\n")
            csv.append("Column Naming Score,${(namingAnalysis.columnNamingScore * 100).toInt()}%\n")
            csv.append("Index Naming Score,${(namingAnalysis.indexNamingScore * 100).toInt()}%\n")
            csv.append("Constraint Naming Score,${(namingAnalysis.constraintNamingScore * 100).toInt()}%\n")
            csv.append("\n")
            
            csv.append("=== NAMING ISSUES ===\n")
            csv.append("Object Type,Object Name,Full Path,Issue,Suggestion\n")
            val allNamingIssues = namingAnalysis.tableNamingIssues +
                    namingAnalysis.columnNamingIssues +
                    namingAnalysis.indexNamingIssues +
                    namingAnalysis.constraintNamingIssues
            allNamingIssues.forEach { issue ->
                csv.append("\"${escapeCsv(issue.objectType)}\",")
                csv.append("\"${escapeCsv(issue.objectName)}\",")
                csv.append("\"${escapeCsv(issue.fullPath)}\",")
                csv.append("\"${escapeCsv(issue.issue)}\",")
                csv.append("\"${escapeCsv(issue.suggestion ?: "")}\"\n")
            }
            
            FileWriter(outputFile).use { fileWriter ->
                fileWriter.write(csv.toString())
            }
            
            DBDocGenLogger.info("CSV report exported successfully")
            true
        } catch (e: Exception) {
            DBDocGenLogger.error("Error exporting CSV report", e)
            false
        }
    }
    
    /**
     * Export report to Excel format
     */
    fun exportToExcel(outputFile: File): Boolean {
        return try {
            DBDocGenLogger.info("Exporting report to Excel: ${outputFile.absolutePath}")
            
            val workbook = XSSFWorkbook()
            val creationHelper = workbook.creationHelper
            
            // Create styles
            val headerStyle = workbook.createCellStyle().apply {
                fillForegroundColor = IndexedColors.GREY_25_PERCENT.index
                fillPattern = FillPatternType.SOLID_FOREGROUND
                val font = workbook.createFont()
                font.bold = true
                setFont(font)
            }
            
            val dateStyle = workbook.createCellStyle().apply {
                dataFormat = creationHelper.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss")
            }
            
            // Statistics sheet
            createStatisticsSheet(workbook, headerStyle)
            
            // Issues sheet
            createIssuesSheet(workbook, headerStyle)
            
            // Naming Analysis sheet
            createNamingAnalysisSheet(workbook, headerStyle)
            
            // Schema Statistics sheet
            createSchemaStatisticsSheet(workbook, headerStyle)
            
            // Write to file
            workbook.write(outputFile.outputStream())
            workbook.close()
            
            DBDocGenLogger.info("Excel report exported successfully")
            true
        } catch (e: Exception) {
            DBDocGenLogger.error("Error exporting Excel report", e)
            false
        }
    }
    
    private fun createStatisticsSheet(workbook: Workbook, headerStyle: CellStyle) {
        val sheet = workbook.createSheet("Statistics")
        var rowNum = 0
        
        // Title
        val titleRow = sheet.createRow(rowNum++)
        titleRow.createCell(0).setCellValue("Database Report - $databaseName")
        val titleFont = workbook.createFont()
        titleFont.fontHeightInPoints = 16
        titleFont.bold = true
        val titleStyle = workbook.createCellStyle()
        titleStyle.setFont(titleFont)
        titleRow.getCell(0).cellStyle = titleStyle
        
        rowNum++
        
        // General Statistics
        var row = sheet.createRow(rowNum++)
        row.createCell(0).setCellValue("General Statistics")
        row.getCell(0).cellStyle = headerStyle
        
        addStatRow(sheet, rowNum++, "Total Schemas", statistics.totalSchemas.toString())
        addStatRow(sheet, rowNum++, "Total Tables", statistics.totalTables.toString())
        addStatRow(sheet, rowNum++, "Total Views", statistics.totalViews.toString())
        addStatRow(sheet, rowNum++, "Total Functions", statistics.totalFunctions.toString())
        addStatRow(sheet, rowNum++, "Total Sequences", statistics.totalSequences.toString())
        addStatRow(sheet, rowNum++, "Total Triggers", statistics.totalTriggers.toString())
        addStatRow(sheet, rowNum++, "Total Indexes", statistics.totalIndexes.toString())
        addStatRow(sheet, rowNum++, "Total Constraints", statistics.totalConstraints.toString())
        addStatRow(sheet, rowNum++, "Primary Keys", statistics.totalPrimaryKeys.toString())
        addStatRow(sheet, rowNum++, "Foreign Keys", statistics.totalForeignKeys.toString())
        
        rowNum++
        
        // Size Statistics
        row = sheet.createRow(rowNum++)
        row.createCell(0).setCellValue("Size Statistics")
        row.getCell(0).cellStyle = headerStyle
        
        statistics.totalDatabaseSize?.let {
            addStatRow(sheet, rowNum++, "Total Database Size", formatBytes(it))
        }
        statistics.averageTableSize?.let {
            addStatRow(sheet, rowNum++, "Average Table Size", formatBytes(it))
        }
        statistics.largestTableSize?.let {
            addStatRow(sheet, rowNum++, "Largest Table Size", formatBytes(it))
        }
        statistics.largestTableName?.let {
            addStatRow(sheet, rowNum++, "Largest Table", it)
        }
        
        rowNum++
        
        // Table Statistics
        row = sheet.createRow(rowNum++)
        row.createCell(0).setCellValue("Table Statistics")
        row.getCell(0).cellStyle = headerStyle
        
        addStatRow(sheet, rowNum++, "Tables with Comments", statistics.tablesWithComments.toString())
        addStatRow(sheet, rowNum++, "Tables without Comments", statistics.tablesWithoutComments.toString())
        addStatRow(sheet, rowNum++, "Tables without Indexes", statistics.tablesWithoutIndexes.toString())
        addStatRow(sheet, rowNum++, "Tables without Primary Keys", statistics.tablesWithoutPrimaryKeys.toString())
        
        // Auto-size columns
        sheet.autoSizeColumn(0)
        sheet.autoSizeColumn(1)
    }
    
    private fun createIssuesSheet(workbook: Workbook, headerStyle: CellStyle) {
        val sheet = workbook.createSheet("Issues")
        var rowNum = 0
        
        // Header row
        val headerRow = sheet.createRow(rowNum++)
        val headers = arrayOf("Severity", "Category", "Title", "Affected Object", "Description", "Recommendation", "Object Type")
        headers.forEachIndexed { index, header ->
            val cell = headerRow.createCell(index)
            cell.setCellValue(header)
            cell.cellStyle = headerStyle
        }
        
        // Data rows
        issues.forEach { issue ->
            val row = sheet.createRow(rowNum++)
            row.createCell(0).setCellValue(issue.severity.name)
            row.createCell(1).setCellValue(issue.category.name)
            row.createCell(2).setCellValue(issue.title)
            row.createCell(3).setCellValue(issue.affectedObject)
            row.createCell(4).setCellValue(issue.description)
            row.createCell(5).setCellValue(issue.recommendation ?: "")
            row.createCell(6).setCellValue(issue.objectType ?: "")
        }
        
        // Auto-size columns
        for (i in headers.indices) {
            sheet.autoSizeColumn(i)
        }
    }
    
    private fun createNamingAnalysisSheet(workbook: Workbook, headerStyle: CellStyle) {
        val sheet = workbook.createSheet("Naming Analysis")
        var rowNum = 0
        
        // Summary
        var row = sheet.createRow(rowNum++)
        row.createCell(0).setCellValue("Overall Score")
        row.createCell(1).setCellValue("${(namingAnalysis.overallScore * 100).toInt()}%")
        
        addStatRow(sheet, rowNum++, "Total Objects Analyzed", namingAnalysis.totalObjectsAnalyzed.toString())
        addStatRow(sheet, rowNum++, "Consistent Objects", namingAnalysis.consistentObjects.toString())
        addStatRow(sheet, rowNum++, "Inconsistent Objects", namingAnalysis.inconsistentObjects.toString())
        addStatRow(sheet, rowNum++, "Table Naming Score", "${(namingAnalysis.tableNamingScore * 100).toInt()}%")
        addStatRow(sheet, rowNum++, "Column Naming Score", "${(namingAnalysis.columnNamingScore * 100).toInt()}%")
        addStatRow(sheet, rowNum++, "Index Naming Score", "${(namingAnalysis.indexNamingScore * 100).toInt()}%")
        addStatRow(sheet, rowNum++, "Constraint Naming Score", "${(namingAnalysis.constraintNamingScore * 100).toInt()}%")
        
        rowNum++
        
        // Naming Issues
        row = sheet.createRow(rowNum++)
        val headers = arrayOf("Object Type", "Object Name", "Full Path", "Issue", "Suggestion")
        headers.forEachIndexed { index, header ->
            val cell = row.createCell(index)
            cell.setCellValue(header)
            cell.cellStyle = headerStyle
        }
        
        val allNamingIssues = namingAnalysis.tableNamingIssues +
                namingAnalysis.columnNamingIssues +
                namingAnalysis.indexNamingIssues +
                namingAnalysis.constraintNamingIssues
        
        allNamingIssues.forEach { issue ->
            val dataRow = sheet.createRow(rowNum++)
            dataRow.createCell(0).setCellValue(issue.objectType)
            dataRow.createCell(1).setCellValue(issue.objectName)
            dataRow.createCell(2).setCellValue(issue.fullPath)
            dataRow.createCell(3).setCellValue(issue.issue)
            dataRow.createCell(4).setCellValue(issue.suggestion ?: "")
        }
        
        // Auto-size columns
        for (i in headers.indices) {
            sheet.autoSizeColumn(i)
        }
    }
    
    private fun createSchemaStatisticsSheet(workbook: Workbook, headerStyle: CellStyle) {
        val sheet = workbook.createSheet("Schema Statistics")
        var rowNum = 0
        
        // Header row
        val headerRow = sheet.createRow(rowNum++)
        val headers = arrayOf("Schema", "Tables", "Views", "Functions", "Sequences", "Size", "Tables with Comments", "Tables without PK")
        headers.forEachIndexed { index, header ->
            val cell = headerRow.createCell(index)
            cell.setCellValue(header)
            cell.cellStyle = headerStyle
        }
        
        // Data rows
        statistics.schemaStatistics.forEach { schemaStats ->
            val row = sheet.createRow(rowNum++)
            row.createCell(0).setCellValue(schemaStats.schemaName)
            row.createCell(1).setCellValue(schemaStats.tablesCount.toDouble())
            row.createCell(2).setCellValue(schemaStats.viewsCount.toDouble())
            row.createCell(3).setCellValue(schemaStats.functionsCount.toDouble())
            row.createCell(4).setCellValue(schemaStats.sequencesCount.toDouble())
            row.createCell(5).setCellValue(schemaStats.totalSize?.let { formatBytes(it) } ?: "N/A")
            row.createCell(6).setCellValue(schemaStats.tablesWithComments.toDouble())
            row.createCell(7).setCellValue(schemaStats.tablesWithoutPrimaryKeys.toDouble())
        }
        
        // Auto-size columns
        for (i in headers.indices) {
            sheet.autoSizeColumn(i)
        }
    }
    
    private fun addStatRow(sheet: Sheet, rowNum: Int, label: String, value: String) {
        val row = sheet.createRow(rowNum)
        row.createCell(0).setCellValue(label)
        row.createCell(1).setCellValue(value)
    }
    
    private fun escapeCsv(value: String): String {
        return value.replace("\"", "\"\"")
    }
    
    private fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        
        return when {
            gb >= 1.0 -> String.format("%.2f GB", gb)
            mb >= 1.0 -> String.format("%.2f MB", mb)
            kb >= 1.0 -> String.format("%.2f KB", kb)
            else -> "$bytes bytes"
        }
    }
}
