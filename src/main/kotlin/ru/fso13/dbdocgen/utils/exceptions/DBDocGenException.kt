package ru.fso13.dbdocgen.utils.exceptions

/**
 * Base exception for DBDocGen plugin
 */
open class DBDocGenException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Exception for database connection errors
 */
class DatabaseConnectionException(message: String, cause: Throwable? = null) : DBDocGenException(message, cause)

/**
 * Exception for database analysis errors
 */
class DatabaseAnalysisException(message: String, cause: Throwable? = null) : DBDocGenException(message, cause)

/**
 * Exception for documentation generation errors
 */
class DocumentationGenerationException(message: String, cause: Throwable? = null) : DBDocGenException(message, cause)

/**
 * Exception for validation errors
 */
class ValidationException(message: String) : DBDocGenException(message)

