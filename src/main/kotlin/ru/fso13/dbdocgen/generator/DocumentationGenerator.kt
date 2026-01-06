package ru.fso13.dbdocgen.generator

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import java.io.File

/**
 * Base interface for documentation generators
 */
interface DocumentationGenerator {
    /**
     * Generate documentation from database metadata
     */
    fun generate(metadata: DatabaseMetadata, outputPath: File, options: GenerationOptions = GenerationOptions()): File
}

/**
 * Options for documentation generation
 */
data class GenerationOptions(
    val includeSchemas: List<String> = emptyList(), // Empty means all schemas
    val includeTables: List<String> = emptyList(), // Empty means all tables
    val includeViews: Boolean = true,
    val includeFunctions: Boolean = true,
    val includeSequences: Boolean = true,
    val includeIndexes: Boolean = true,
    val includeConstraints: Boolean = true,
    val includeComments: Boolean = true,
    val includeRowCounts: Boolean = false, // Can be slow for large tables
    val includeSizes: Boolean = true
)

