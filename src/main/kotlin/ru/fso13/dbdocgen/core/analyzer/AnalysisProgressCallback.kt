package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Schema
import ru.fso13.dbdocgen.core.metadata.Table

/**
 * Callback interface for incremental analysis progress updates
 */
interface AnalysisProgressCallback {
    /**
     * Called when database metadata (name, version) is obtained
     */
    fun onDatabaseInfo(databaseName: String, serverVersion: String?)
    
    /**
     * Called when schemas are analyzed
     */
    fun onSchemasAnalyzed(schemas: List<Schema>)
    
    /**
     * Called when tables for a schema are analyzed (without details)
     */
    fun onTablesAnalyzed(schemaName: String, tables: List<Table>)
    
    /**
     * Called when table details (columns, constraints, indexes, triggers) are analyzed
     */
    fun onTableDetailsAnalyzed(schemaName: String, table: Table)
    
    /**
     * Called when views for a schema are analyzed
     */
    fun onViewsAnalyzed(schemaName: String, views: List<ru.fso13.dbdocgen.core.metadata.View>)
    
    /**
     * Called when functions for a schema are analyzed
     */
    fun onFunctionsAnalyzed(schemaName: String, functions: List<ru.fso13.dbdocgen.core.metadata.Function>)
    
    /**
     * Called when sequences for a schema are analyzed
     */
    fun onSequencesAnalyzed(schemaName: String, sequences: List<ru.fso13.dbdocgen.core.metadata.Sequence>)
    
    /**
     * Called when roles are analyzed
     */
    fun onRolesAnalyzed(roles: List<ru.fso13.dbdocgen.core.metadata.Role>)
    
    /**
     * Called when analysis is completed
     */
    fun onAnalysisCompleted(metadata: ru.fso13.dbdocgen.core.metadata.DatabaseMetadata)
    
    /**
     * Called when analysis fails
     */
    fun onAnalysisFailed(error: Throwable)
}
