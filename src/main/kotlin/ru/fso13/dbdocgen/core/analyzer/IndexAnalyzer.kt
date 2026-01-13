package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Index
import ru.fso13.dbdocgen.core.metadata.IndexType
import ru.fso13.dbdocgen.core.metadata.IndexColumn
import ru.fso13.dbdocgen.core.metadata.SortOrder
import ru.fso13.dbdocgen.core.metadata.NullsOrder
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database indexes
 */
class IndexAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all indexes for a table
     */
    fun analyzeIndexes(schemaName: String, tableName: String): List<Index> {
        DBDocGenLogger.debug("Analyzing indexes for table: $schemaName.$tableName")
        
        return try {
            connection.getConnection().use { conn ->
                val indexes = mutableListOf<Index>()
                
                // Query to get all indexes for a table
                val query = """
                    SELECT
                        i.indexname as index_name,
                        i.indexdef as index_definition,
                        am.amname as access_method,
                        idx.indisunique as is_unique,
                        obj_description(c.oid, 'pg_class') as comment
                    FROM pg_indexes i
                    JOIN pg_class c ON c.relname = i.indexname
                    JOIN pg_namespace n ON n.oid = c.relnamespace AND n.nspname = i.schemaname
                    JOIN pg_index idx ON idx.indexrelid = c.oid
                    JOIN pg_am am ON am.oid = c.relam
                    WHERE i.schemaname = ?
                      AND i.tablename = ?
                    ORDER BY i.indexname
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.setString(2, tableName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val indexName = rs.getString("index_name")
                            val accessMethod = rs.getString("access_method")
                            val isUnique = rs.getBoolean("is_unique")
                            val comment = rs.getString("comment")
                            
                            // Get index type
                            val indexType = parseIndexType(accessMethod)
                            
                            // Get index columns with sort order
                            val columns = getIndexColumns(conn, schemaName, indexName)
                            
                            // Get partial index condition
                            val condition = getIndexCondition(conn, schemaName, indexName)
                            
                            indexes.add(
                                Index(
                                    name = indexName,
                                    tableName = tableName,
                                    schema = schemaName,
                                    indexType = indexType,
                                    isUnique = isUnique,
                                    columns = columns,
                                    condition = condition,
                                    comment = comment
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.debug("Found ${indexes.size} indexes for table $schemaName.$tableName")
                indexes
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze indexes for table $schemaName.$tableName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Parse index type from access method
     */
    private fun parseIndexType(accessMethod: String): IndexType {
        return when (accessMethod.uppercase()) {
            "BTREE" -> IndexType.BTREE
            "HASH" -> IndexType.HASH
            "GIST" -> IndexType.GIST
            "GIN" -> IndexType.GIN
            "BRIN" -> IndexType.BRIN
            "SPGIST" -> IndexType.SPGIST
            else -> IndexType.UNKNOWN
        }
    }
    
    /**
     * Get columns for an index with their sort order
     */
    private fun getIndexColumns(conn: java.sql.Connection, schemaName: String, indexName: String): List<IndexColumn> {
        return try {
            val query = """
                SELECT
                    a.attname as column_name,
                    CASE 
                        WHEN idx.indoption[i.ordinality - 1] & 1 = 1 THEN 'DESC'
                        ELSE 'ASC'
                    END as sort_order,
                    CASE 
                        WHEN idx.indoption[i.ordinality - 1] & 2 = 2 THEN 'FIRST'
                        WHEN idx.indoption[i.ordinality - 1] & 4 = 4 THEN 'LAST'
                        ELSE NULL
                    END as nulls_order
                FROM pg_index idx
                JOIN pg_class c ON c.oid = idx.indexrelid
                JOIN pg_namespace n ON n.oid = c.relnamespace
                JOIN LATERAL unnest(idx.indkey) WITH ORDINALITY AS i(attnum, ordinality) ON true
                JOIN pg_attribute a ON a.attrelid = idx.indrelid AND a.attnum = i.attnum AND NOT a.attisdropped
                WHERE n.nspname = ?
                  AND c.relname = ?
                ORDER BY i.ordinality
            """.trimIndent()
            
            val stmt = conn.prepareStatement(query)
            stmt.setString(1, schemaName)
            stmt.setString(2, indexName)
            val rs = stmt.executeQuery()
            
            val columns = mutableListOf<IndexColumn>()
            while (rs.next()) {
                val columnName = rs.getString("column_name")
                val sortOrderStr = rs.getString("sort_order")
                val nullsOrderStr = rs.getString("nulls_order")
                
                val sortOrder = when (sortOrderStr) {
                    "DESC" -> SortOrder.DESC
                    else -> SortOrder.ASC
                }
                
                val nullsOrder = when (nullsOrderStr) {
                    "FIRST" -> NullsOrder.FIRST
                    "LAST" -> NullsOrder.LAST
                    else -> null
                }
                
                columns.add(
                    IndexColumn(
                        columnName = columnName,
                        sortOrder = sortOrder,
                        nullsOrder = nullsOrder
                    )
                )
            }
            
            rs.close()
            stmt.close()
            columns
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get columns for index $schemaName.$indexName", e)
            emptyList()
        }
    }
    
    /**
     * Get condition for partial index
     */
    private fun getIndexCondition(conn: java.sql.Connection, schemaName: String, indexName: String): String? {
        return try {
            val query = """
                SELECT pg_get_expr(idx.indpred, idx.indrelid) as condition
                FROM pg_index idx
                JOIN pg_class c ON c.oid = idx.indexrelid
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE n.nspname = ?
                  AND c.relname = ?
                  AND idx.indpred IS NOT NULL
            """.trimIndent()
            
            val stmt = conn.prepareStatement(query)
            stmt.setString(1, schemaName)
            stmt.setString(2, indexName)
            val rs = stmt.executeQuery()
            
            val condition = if (rs.next()) {
                rs.getString("condition")
            } else {
                null
            }
            
            rs.close()
            stmt.close()
            condition
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get condition for index $schemaName.$indexName", e)
            null
        }
    }
}

