package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.View
import ru.fso13.dbdocgen.core.metadata.ViewDependency
import ru.fso13.dbdocgen.core.metadata.DependencyType
import ru.fso13.dbdocgen.core.metadata.Column
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database views
 */
class ViewAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all views in a schema
     */
    fun analyzeViews(schemaName: String): List<View> {
        DBDocGenLogger.debug("Analyzing views in schema: $schemaName")
        
        return try {
            connection.getConnection().use { conn ->
                val views = mutableListOf<View>()
                
                // Query for regular views
                val regularViewsQuery = """
                    SELECT
                        v.table_name as view_name,
                        pg_get_userbyid(c.relowner) as owner,
                        pg_get_viewdef(c.oid, true) as definition,
                        obj_description(c.oid, 'pg_class') as comment
                    FROM information_schema.views v
                    JOIN pg_class c ON c.relname = v.table_name
                    JOIN pg_namespace n ON n.oid = c.relnamespace AND n.nspname = v.table_schema
                    WHERE v.table_schema = ?
                    ORDER BY v.table_name
                """.trimIndent()
                
                conn.prepareStatement(regularViewsQuery).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val viewName = rs.getString("view_name")
                            val owner = rs.getString("owner")
                            val definition = rs.getString("definition")
                            val comment = rs.getString("comment")
                            
                            // Get dependencies
                            val dependencies = getViewDependencies(conn, schemaName, viewName)
                            
                            // Get columns
                            val columns = getViewColumns(conn, schemaName, viewName)
                            
                            views.add(
                                View(
                                    name = viewName,
                                    schema = schemaName,
                                    owner = owner,
                                    definition = definition,
                                    isMaterialized = false,
                                    comment = comment,
                                    dependencies = dependencies,
                                    columns = columns
                                )
                            )
                        }
                    }
                }
                
                // Query for materialized views
                val materializedViewsQuery = """
                    SELECT
                        c.relname as view_name,
                        pg_get_userbyid(c.relowner) as owner,
                        pg_get_viewdef(c.oid, true) as definition,
                        obj_description(c.oid, 'pg_class') as comment
                    FROM pg_class c
                    JOIN pg_namespace n ON n.oid = c.relnamespace
                    WHERE n.nspname = ?
                      AND c.relkind = 'm'
                    ORDER BY c.relname
                """.trimIndent()
                
                conn.prepareStatement(materializedViewsQuery).use { stmt2 ->
                    stmt2.setString(1, schemaName)
                    stmt2.executeQuery().use { rs2 ->
                        while (rs2.next()) {
                            val viewName = rs2.getString("view_name")
                            val owner = rs2.getString("owner")
                            val definition = rs2.getString("definition")
                            val comment = rs2.getString("comment")
                            
                            // Get dependencies
                            val dependencies = getViewDependencies(conn, schemaName, viewName)
                            
                            // Get columns
                            val columns = getViewColumns(conn, schemaName, viewName)
                            
                            views.add(
                                View(
                                    name = viewName,
                                    schema = schemaName,
                                    owner = owner,
                                    definition = definition,
                                    isMaterialized = true,
                                    comment = comment,
                                    dependencies = dependencies,
                                    columns = columns
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.info("Found ${views.size} views in schema $schemaName")
                views
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze views in schema $schemaName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Get columns for a view
     */
    private fun getViewColumns(conn: java.sql.Connection, schemaName: String, viewName: String): List<Column> {
        return try {
            val columns = mutableListOf<Column>()
            
            val query = """
                SELECT 
                    c.column_name,
                    c.data_type,
                    c.is_nullable,
                    c.column_default,
                    c.character_maximum_length,
                    c.numeric_precision,
                    c.numeric_scale,
                    col_description(a.attrelid, a.attnum) as comment
                FROM information_schema.columns c
                JOIN pg_class v ON v.relname = c.table_name
                JOIN pg_namespace n ON n.oid = v.relnamespace AND n.nspname = c.table_schema
                JOIN pg_attribute a ON a.attrelid = v.oid AND a.attname = c.column_name
                WHERE c.table_schema = ?
                  AND c.table_name = ?
                  AND a.attnum > 0
                  AND NOT a.attisdropped
                ORDER BY c.ordinal_position
            """.trimIndent()
            
            conn.prepareStatement(query).use { stmt ->
                stmt.setString(1, schemaName)
                stmt.setString(2, viewName)
                stmt.executeQuery().use { rs ->
                    while (rs.next()) {
                        val columnName = rs.getString("column_name")
                        val dataType = rs.getString("data_type")
                        val isNullable = rs.getString("is_nullable") == "YES"
                        val defaultValue = rs.getString("column_default")
                        val charMaxLength = rs.getObject("character_maximum_length") as? Int
                        val numericPrecision = rs.getObject("numeric_precision") as? Int
                        val numericScale = rs.getObject("numeric_scale") as? Int
                        val comment = rs.getString("comment")
                        
                        columns.add(
                            Column(
                                name = columnName,
                                tableName = viewName,
                                schema = schemaName,
                                dataType = dataType,
                                isNullable = isNullable,
                                defaultValue = defaultValue,
                                isUnique = false, // Views don't have unique constraints
                                comment = comment,
                                characterMaximumLength = charMaxLength,
                                numericPrecision = numericPrecision,
                                numericScale = numericScale
                            )
                        )
                    }
                }
            }
            
            DBDocGenLogger.debug("Found ${columns.size} columns in view $schemaName.$viewName")
            columns
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get columns for view $schemaName.$viewName", e)
            emptyList()
        }
    }
    
    /**
     * Get dependencies for a view (tables and other views used in the view definition)
     */
    private fun getViewDependencies(conn: java.sql.Connection, schemaName: String, viewName: String): List<ViewDependency> {
        return try {
            val query = """
                SELECT DISTINCT
                    n.nspname as dep_schema,
                    c.relname as dep_name,
                    CASE 
                        WHEN c.relkind = 'r' THEN 'TABLE'
                        WHEN c.relkind = 'v' THEN 'VIEW'
                        WHEN c.relkind = 'm' THEN 'VIEW'
                        ELSE NULL
                    END as dep_type
                FROM pg_depend d
                JOIN pg_rewrite r ON r.oid = d.objid
                JOIN pg_class v ON v.oid = r.ev_class
                JOIN pg_namespace vn ON vn.oid = v.relnamespace
                JOIN pg_depend d2 ON d2.refobjid = d.refobjid
                JOIN pg_class c ON c.oid = d2.objid
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE vn.nspname = ?
                  AND v.relname = ?
                  AND d.deptype = 'n'
                  AND d2.deptype = 'n'
                  AND c.relkind IN ('r', 'v', 'm')
                  AND n.nspname NOT IN ('pg_catalog', 'information_schema')
            """.trimIndent()
            
            val stmt = conn.prepareStatement(query)
            stmt.setString(1, schemaName)
            stmt.setString(2, viewName)
            val rs = stmt.executeQuery()
            
            val dependencies = mutableListOf<ViewDependency>()
            while (rs.next()) {
                val depSchema = rs.getString("dep_schema")
                val depName = rs.getString("dep_name")
                val depTypeStr = rs.getString("dep_type")
                
                val depType = when (depTypeStr) {
                    "TABLE" -> DependencyType.TABLE
                    "VIEW" -> DependencyType.VIEW
                    else -> null
                }
                
                if (depType != null) {
                    dependencies.add(
                        ViewDependency(
                            name = depName,
                            schema = depSchema,
                            type = depType
                        )
                    )
                }
            }
            
            rs.close()
            stmt.close()
            dependencies
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get dependencies for view $schemaName.$viewName", e)
            emptyList()
        }
    }
}

