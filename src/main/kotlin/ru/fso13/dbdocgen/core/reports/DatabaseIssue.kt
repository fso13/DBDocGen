package ru.fso13.dbdocgen.core.reports

/**
 * Severity level for database issues
 */
enum class IssueSeverity {
    ERROR,      // Critical issues that need immediate attention
    WARNING,    // Issues that should be reviewed
    INFO        // Informational issues or recommendations
}

/**
 * Category of database issue
 */
enum class IssueCategory {
    PERFORMANCE,        // Performance-related issues
    DATA_INTEGRITY,     // Data integrity concerns
    NAMING_CONVENTIONS, // Naming convention violations
    DOCUMENTATION,      // Missing documentation
    DESIGN,             // Database design issues
    SECURITY            // Security-related issues
}

/**
 * Represents a database issue or problem
 */
data class DatabaseIssue(
    val severity: IssueSeverity,
    val category: IssueCategory,
    val title: String,
    val description: String,
    val affectedObject: String, // e.g., "schema.table" or "schema.view"
    val recommendation: String? = null,
    val objectType: String? = null // "TABLE", "VIEW", "FUNCTION", etc.
)
