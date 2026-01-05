package ru.fso13.pgdocgen.utils.exceptions

/**
 * Base exception for PGDocGen plugin
 */
open class PGDocGenException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Exception for database connection errors
 */
class DatabaseConnectionException(message: String, cause: Throwable? = null) : PGDocGenException(message, cause)

/**
 * Exception for database analysis errors
 */
class DatabaseAnalysisException(message: String, cause: Throwable? = null) : PGDocGenException(message, cause)

/**
 * Exception for documentation generation errors
 */
class DocumentationGenerationException(message: String, cause: Throwable? = null) : PGDocGenException(message, cause)

/**
 * Exception for validation errors
 */
class ValidationException(message: String) : PGDocGenException(message)

