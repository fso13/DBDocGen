package ru.fso13.dbdocgen.core.analyzer

import ru.fso13.dbdocgen.core.metadata.Function
import ru.fso13.dbdocgen.core.metadata.FunctionParameter
import ru.fso13.dbdocgen.core.metadata.ParameterMode
import ru.fso13.dbdocgen.core.connection.DatabaseConnection
import ru.fso13.dbdocgen.utils.exceptions.DatabaseAnalysisException
import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger

/**
 * Analyzer for database functions and procedures
 */
class FunctionAnalyzer(private val connection: DatabaseConnection) {
    
    /**
     * Analyze all functions in a schema
     */
    fun analyzeFunctions(schemaName: String): List<Function> {
        DBDocGenLogger.debug("Analyzing functions in schema: $schemaName")
        
        return try {
            connection.getConnection().use { conn ->
                val functions = mutableListOf<Function>()
                
                val query = """
                    SELECT
                        p.proname as function_name,
                        pg_get_function_identity_arguments(p.oid) as signature,
                        pg_get_function_result(p.oid) as return_type,
                        l.lanname as language,
                        pg_get_functiondef(p.oid) as body,
                        obj_description(p.oid, 'pg_proc') as comment,
                        p.proisstrict as is_strict,
                        CASE p.provolatile
                            WHEN 'i' THEN false
                            WHEN 's' THEN false
                            WHEN 'v' THEN true
                            ELSE true
                        END as is_volatile,
                        p.prosecdef as security_definer
                    FROM pg_proc p
                    JOIN pg_namespace n ON n.oid = p.pronamespace
                    JOIN pg_language l ON l.oid = p.prolang
                    WHERE n.nspname = ?
                      AND p.prokind IN ('f', 'p', 'a', 'w')  -- function, procedure, aggregate, window
                    ORDER BY p.proname, p.oid
                """.trimIndent()
                
                conn.prepareStatement(query).use { stmt ->
                    stmt.setString(1, schemaName)
                    stmt.executeQuery().use { rs ->
                        while (rs.next()) {
                            val functionName = rs.getString("function_name")
                            val signature = rs.getString("signature")
                            val returnType = rs.getString("return_type")
                            val language = rs.getString("language")
                            val body = rs.getString("body")
                            val comment = rs.getString("comment")
                            val isStrict = rs.getBoolean("is_strict")
                            val isVolatile = rs.getBoolean("is_volatile")
                            val securityDefiner = rs.getBoolean("security_definer")
                            
                            // Get function parameters
                            val parameters = getFunctionParameters(conn, schemaName, functionName, signature)
                            
                            // Build full signature
                            val fullSignature = if (signature.isNotEmpty()) {
                                "$functionName($signature)"
                            } else {
                                functionName
                            }
                            
                            functions.add(
                                Function(
                                    name = functionName,
                                    schema = schemaName,
                                    signature = fullSignature,
                                    returnType = returnType,
                                    language = language,
                                    body = body,
                                    parameters = parameters,
                                    comment = comment,
                                    isStrict = isStrict,
                                    isVolatile = isVolatile,
                                    securityDefiner = securityDefiner
                                )
                            )
                        }
                    }
                }
                
                DBDocGenLogger.info("Found ${functions.size} functions in schema $schemaName")
                functions
            }
        } catch (e: Exception) {
            val errorMsg = "Failed to analyze functions in schema $schemaName: ${e.message}"
            DBDocGenLogger.error(errorMsg, e)
            throw DatabaseAnalysisException(errorMsg, e)
        }
    }
    
    /**
     * Get parameters for a function
     */
    private fun getFunctionParameters(
        conn: java.sql.Connection,
        schemaName: String,
        functionName: String,
        signature: String
    ): List<FunctionParameter> {
        return try {
            // Get function OID first
            val oidQuery = """
                SELECT p.oid
                FROM pg_proc p
                JOIN pg_namespace n ON n.oid = p.pronamespace
                WHERE n.nspname = ?
                  AND p.proname = ?
                  AND pg_get_function_identity_arguments(p.oid) = ?
                LIMIT 1
            """.trimIndent()
            
            val oidStmt = conn.prepareStatement(oidQuery)
            oidStmt.setString(1, schemaName)
            oidStmt.setString(2, functionName)
            oidStmt.setString(3, signature)
            val oidRs = oidStmt.executeQuery()
            
            if (!oidRs.next()) {
                oidRs.close()
                oidStmt.close()
                return emptyList()
            }
            
            val functionOid = oidRs.getLong("oid")
            oidRs.close()
            oidStmt.close()
            
            // Get parameters
            val paramQuery = """
                SELECT
                    COALESCE(pg_catalog.pg_get_function_arguments(p.oid), '') as all_args,
                    unnest(p.proargnames) as param_name,
                    unnest(p.proargtypes)::regtype as param_type,
                    unnest(
                        CASE 
                            WHEN array_length(p.proargmodes, 1) IS NOT NULL 
                            THEN p.proargmodes 
                            ELSE array_fill('i'::char, ARRAY[array_length(p.proargnames, 1)])
                        END
                    ) as param_mode,
                    unnest(
                        CASE 
                            WHEN array_length(p.proargdefaults, 1) IS NOT NULL
                            THEN pg_get_expr(p.proargdefaults, 0)
                            ELSE array_fill(NULL::text, ARRAY[array_length(p.proargnames, 1)])
                        END
                    ) as param_default
                FROM pg_proc p
                WHERE p.oid = ?
            """.trimIndent()
            
            // Simplified approach: parse parameters from signature
            // This is more reliable than the complex query above
            val parameters = parseParametersFromSignature(signature)
            
            parameters
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to get parameters for function $schemaName.$functionName", e)
            emptyList()
        }
    }
    
    /**
     * Parse parameters from function signature
     * This is a simplified parser that handles common cases
     */
    private fun parseParametersFromSignature(signature: String): List<FunctionParameter> {
        if (signature.isBlank()) {
            return emptyList()
        }
        
        val parameters = mutableListOf<FunctionParameter>()
        
        try {
            // Split by comma, but be careful with nested parentheses
            val parts = mutableListOf<String>()
            var current = StringBuilder()
            var depth = 0
            
            for (char in signature) {
                when (char) {
                    '(' -> {
                        depth++
                        if (depth > 1) current.append(char)
                    }
                    ')' -> {
                        depth--
                        if (depth > 0) current.append(char)
                    }
                    ',' -> {
                        if (depth == 1) {
                            parts.add(current.toString().trim())
                            current = StringBuilder()
                        } else {
                            current.append(char)
                        }
                    }
                    else -> current.append(char)
                }
            }
            if (current.isNotEmpty()) {
                parts.add(current.toString().trim())
            }
            
            // Parse each parameter
            for (part in parts) {
                val trimmed = part.trim()
                if (trimmed.isEmpty()) continue
                
                // Try to extract parameter name, mode, type, and default
                // Format can be: name type, IN name type, name type DEFAULT value, etc.
                val paramRegex = """(?:(IN|OUT|INOUT|VARIADIC)\s+)?(\w+)?\s+(\S+)(?:\s+DEFAULT\s+(.+))?""".toRegex(RegexOption.IGNORE_CASE)
                val match = paramRegex.find(trimmed)
                
                if (match != null) {
                    val modeStr = match.groupValues[1]
                    val name = match.groupValues[2].takeIf { it.isNotEmpty() }
                    val type = match.groupValues[3]
                    val defaultValue = match.groupValues[4].takeIf { it.isNotEmpty() }
                    
                    val mode = when (modeStr.uppercase()) {
                        "IN" -> ParameterMode.IN
                        "OUT" -> ParameterMode.OUT
                        "INOUT" -> ParameterMode.INOUT
                        "VARIADIC" -> ParameterMode.VARIADIC
                        else -> ParameterMode.IN
                    }
                    
                    parameters.add(
                        FunctionParameter(
                            name = name ?: "",
                            dataType = type,
                            mode = mode,
                            defaultValue = defaultValue
                        )
                    )
                } else {
                    // Fallback: treat entire part as type
                    parameters.add(
                        FunctionParameter(
                            name = "",
                            dataType = trimmed,
                            mode = ParameterMode.IN,
                            defaultValue = null
                        )
                    )
                }
            }
        } catch (e: Exception) {
            DBDocGenLogger.warn("Failed to parse parameters from signature: $signature", e)
        }
        
        return parameters
    }
}

