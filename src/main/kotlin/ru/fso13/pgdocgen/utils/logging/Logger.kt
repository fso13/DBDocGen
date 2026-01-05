package ru.fso13.pgdocgen.utils.logging

import com.intellij.openapi.diagnostic.Logger

/**
 * Logger utility for PGDocGen plugin
 */
object PGDocGenLogger {
    private val logger: Logger = Logger.getInstance("ru.fso13.pgdocgen")
    
    fun debug(message: String) {
        logger.debug(message)
    }
    
    fun info(message: String) {
        logger.info(message)
    }
    
    fun warn(message: String, throwable: Throwable? = null) {
        logger.warn(message, throwable)
    }
    
    fun error(message: String, throwable: Throwable? = null) {
        logger.error(message, throwable)
    }
}

