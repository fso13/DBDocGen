package ru.fso13.dbdocgen.utils.logging

import org.slf4j.LoggerFactory

/**
 * Logger for DBDocGen core (headless / Gradle). Uses SLF4J.
 */
object DBDocGenLogger {
    private val logger = LoggerFactory.getLogger("ru.fso13.dbdocgen")

    fun debug(message: String) {
        logger.debug(message)
    }

    fun info(message: String) {
        logger.info(message)
    }

    fun warn(message: String, throwable: Throwable? = null) {
        if (throwable != null) logger.warn(message, throwable) else logger.warn(message)
    }

    fun error(message: String, throwable: Throwable? = null) {
        if (throwable != null) logger.error(message, throwable) else logger.error(message)
    }
}
