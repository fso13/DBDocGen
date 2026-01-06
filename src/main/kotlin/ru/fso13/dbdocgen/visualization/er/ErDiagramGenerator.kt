package ru.fso13.dbdocgen.visualization.er

import ru.fso13.dbdocgen.core.metadata.DatabaseMetadata
import ru.fso13.dbdocgen.core.metadata.Schema
import ru.fso13.dbdocgen.utils.exceptions.DocumentationGenerationException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File
import java.io.FileWriter

/**
 * ER diagram generator using PlantUML
 */
class ErDiagramGenerator {
    
    /**
     * Generate ER diagram in PlantUML format
     */
    fun generatePlantUml(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: ErDiagramOptions = ErDiagramOptions()
    ): File {
        DBDocGenLogger.info("Generating ER diagram (PlantUML)...")
        
        return try {
            val schemas = metadata.schemas.filter { 
                options.schemaFilter.isEmpty() || options.schemaFilter.contains(it.name) 
            }
            
            FileWriter(outputFile).use { writer ->
                writer.write("@startuml\n")
                writer.write("!theme plain\n")
                writer.write("skinparam linetype ortho\n\n")
                
                // Generate entities (tables)
                schemas.forEach { schema ->
                    schema.tables
                        .filter { options.tableFilter.isEmpty() || options.tableFilter.contains(it.name) }
                        .forEach { table ->
                            generateTableEntity(writer, table, schema, options)
                        }
                }
                
                writer.write("\n")
                
                // Generate relationships (foreign keys)
                schemas.forEach { schema ->
                    schema.tables
                        .filter { options.tableFilter.isEmpty() || options.tableFilter.contains(it.name) }
                        .forEach { table ->
                            generateRelationships(writer, table, schema, metadata, options)
                        }
                }
                
                writer.write("@enduml\n")
            }
            
            DBDocGenLogger.info("ER diagram generated successfully: ${outputFile.absolutePath}")
            outputFile
        } catch (e: Exception) {
            val errorMsg = "Failed to generate ER diagram: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DocumentationGenerationException(errorMsg, e)
        }
    }
    
    private fun generateTableEntity(
        writer: FileWriter,
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: Schema,
        options: ErDiagramOptions
    ) {
        val entityName = "${schema.name}_${table.name}"
        writer.write("entity \"${table.name}\" as ${entityName} {\n")
        
        // Find primary key columns
        val pkColumns = table.constraints
            .filterIsInstance<ru.fso13.dbdocgen.core.metadata.Constraint.PrimaryKey>()
            .flatMap { it.columns }
            .toSet()
        
        // Write columns
        table.columns.forEach { column ->
            val isPk = pkColumns.contains(column.name)
            val nullable = if (column.isNullable) "" else " *"
            val pkMarker = if (isPk) " <<PK>>" else ""
            writer.write("  ${column.name} : ${column.dataType}${nullable}${pkMarker}\n")
        }
        
        writer.write("}\n\n")
    }
    
    private fun generateRelationships(
        writer: FileWriter,
        table: ru.fso13.dbdocgen.core.metadata.Table,
        schema: Schema,
        metadata: DatabaseMetadata,
        options: ErDiagramOptions
    ) {
        val fkConstraints = table.constraints
            .filterIsInstance<ru.fso13.dbdocgen.core.metadata.Constraint.ForeignKey>()
        
        fkConstraints.forEach { fk ->
            // Find referenced table
            val refSchema = metadata.schemas.find { it.name == fk.referencedSchema }
            val refTable = refSchema?.tables?.find { it.name == fk.referencedTable }
            
            if (refTable != null && 
                (options.tableFilter.isEmpty() || 
                 (options.tableFilter.contains(table.name) && options.tableFilter.contains(refTable.name)))) {
                
                val fromEntity = "${schema.name}_${table.name}"
                val toEntity = "${fk.referencedSchema}_${fk.referencedTable}"
                
                writer.write("${fromEntity} ||--o{ ${toEntity} : \"${fk.name}\"\n")
            }
        }
    }
    
    /**
     * Generate ER diagram as PNG (requires PlantUML to be available)
     */
    fun generatePng(
        metadata: DatabaseMetadata,
        outputFile: File,
        options: ErDiagramOptions = ErDiagramOptions()
    ): File {
        val pumlFile = File(outputFile.parent, "${outputFile.nameWithoutExtension}.puml")
        generatePlantUml(metadata, pumlFile, options)
        
        // TODO: Use PlantUML library to generate PNG
        // For now, just return the PlantUML file
        DBDocGenLogger.warn("PNG generation not yet implemented. PlantUML file created: ${pumlFile.absolutePath}")
        return pumlFile
    }
}

/**
 * Options for ER diagram generation
 */
data class ErDiagramOptions(
    val schemaFilter: List<String> = emptyList(), // Empty means all schemas
    val tableFilter: List<String> = emptyList(), // Empty means all tables
    val showColumns: Boolean = true,
    val showDataTypes: Boolean = true,
    val showPrimaryKeys: Boolean = true,
    val showForeignKeys: Boolean = true,
    val colorBySchema: Boolean = true
)

