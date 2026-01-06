package ru.fso13.dbdocgen.utils.logging

import com.intellij.openapi.diagnostic.Logger

/**
 * Logger utility for DBDocGen plugin
 */
object DBDocGenLogger {
    private val logger: Logger = Logger.getInstance("ru.fso13.dbdocgen")
    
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

