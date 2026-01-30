package ru.fso13.dbdocgen.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Gradle plugin for generating database documentation from PostgreSQL.
 *
 * Apply with: plugins { id("ru.fso13.dbdocgen") }
 *
 * Configuration:
 * ```kotlin
 * dbdocgen {
 *     host.set("localhost")
 *     port.set(5432)
 *     database.set("mydb")
 *     user.set("postgres")
 *     password.set("secret")
 *     schemas.set(listOf("public", "app"))
 *     format.set("html")  // "html" | "pdf" | "markdown"
 *     outputDir.set(layout.buildDirectory.dir("db-docs"))
 * }
 * ```
 */
class DBDocGenPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("dbdocgen", DBDocGenExtension::class.java, project)
        project.tasks.register("generateDatabaseDocumentation", GenerateDatabaseDocumentationTask::class.java) { task ->
            task.description = "Generates database documentation (HTML, PDF or Markdown)"
            task.group = "documentation"
            task.extension = extension
            task.outputs.dir(extension.outputDir)
        }
    }
}
