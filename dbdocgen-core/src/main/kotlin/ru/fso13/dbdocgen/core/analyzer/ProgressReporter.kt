package ru.fso13.dbdocgen.core.analyzer

/**
 * Headless progress reporter for database analysis (used by Gradle plugin and other non-IDE clients).
 * IntelliJ plugin can adapt ProgressIndicator to this interface.
 */
interface ProgressReporter {
    fun checkCanceled()
    var text: String?
    var text2: String?
    var fraction: Double
}
