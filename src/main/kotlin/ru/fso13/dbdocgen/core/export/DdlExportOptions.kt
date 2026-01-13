package ru.fso13.dbdocgen.core.export

/**
 * Options for DDL export
 */
data class DdlExportOptions(
    /**
     * Export only structure (DDL) or include data (INSERT statements)
     */
    val includeData: Boolean = false,
    
    /**
     * Format SQL output (indentation, line breaks)
     */
    val formatSql: Boolean = true,
    
    /**
     * Include CREATE SCHEMA statements
     */
    val includeSchemas: Boolean = true,
    
    /**
     * Include CREATE TABLE statements
     */
    val includeTables: Boolean = true,
    
    /**
     * Include CREATE INDEX statements
     */
    val includeIndexes: Boolean = true,
    
    /**
     * Include constraint statements (ALTER TABLE ... ADD CONSTRAINT)
     */
    val includeConstraints: Boolean = true,
    
    /**
     * Include CREATE VIEW statements
     */
    val includeViews: Boolean = true,
    
    /**
     * Include CREATE FUNCTION statements
     */
    val includeFunctions: Boolean = true,
    
    /**
     * Include CREATE SEQUENCE statements
     */
    val includeSequences: Boolean = true,
    
    /**
     * Include CREATE TRIGGER statements
     */
    val includeTriggers: Boolean = true,
    
    /**
     * Include comments (COMMENT ON ...)
     */
    val includeComments: Boolean = true,
    
    /**
     * Include SET statements (search_path, etc.)
     */
    val includeSetStatements: Boolean = true,
    
    /**
     * Include IF NOT EXISTS clauses (if supported)
     */
    val useIfNotExists: Boolean = false,
    
    /**
     * Include DROP statements before CREATE
     */
    val includeDrops: Boolean = false
)
