package ru.fso13.dbdocgen.core.reports

/**
 * Analysis result for naming conventions
 */
data class NamingConventionAnalysis(
    val overallScore: Double, // 0.0 to 1.0
    val totalObjectsAnalyzed: Int,
    val consistentObjects: Int,
    val inconsistentObjects: Int,
    
    // Table naming analysis
    val tableNamingIssues: List<NamingIssue>,
    val tableNamingScore: Double,
    
    // Column naming analysis
    val columnNamingIssues: List<NamingIssue>,
    val columnNamingScore: Double,
    
    // Index naming analysis
    val indexNamingIssues: List<NamingIssue>,
    val indexNamingScore: Double,
    
    // Constraint naming analysis
    val constraintNamingIssues: List<NamingIssue>,
    val constraintNamingScore: Double,
    
    // Common patterns detected
    val detectedPatterns: List<String>,
    
    // Recommendations
    val recommendations: List<String>
)

/**
 * Represents a naming convention issue
 */
data class NamingIssue(
    val objectType: String, // "TABLE", "COLUMN", "INDEX", "CONSTRAINT"
    val objectName: String,
    val fullPath: String, // e.g., "schema.table" or "schema.table.column"
    val issue: String, // Description of the issue
    val suggestion: String? = null // Suggested name
)
