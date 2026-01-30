package ru.fso13.dbdocgen.gradle

import org.gradle.api.Project
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ProviderFactory

/**
 * Extension for DBDocGen Gradle plugin.
 *
 * Connection and generation parameters.
 */
abstract class DBDocGenExtension(project: Project) {
    private val providers: ProviderFactory = project.providers

    /** PostgreSQL host (default: localhost) */
    abstract val host: Property<String>

    /** PostgreSQL port (default: 5432) */
    abstract val port: Property<Int>

    /** Database name */
    abstract val database: Property<String>

    /** Database user */
    abstract val user: Property<String>

    /** Database password (optional; can use env or gradle property) */
    abstract val password: Property<String>

    /** Schemas to document (empty = all) */
    abstract val schemas: ListProperty<String>

    /** Output format: "html", "pdf", or "markdown" (default: html) */
    abstract val format: Property<String>

    /** Output directory for generated documentation */
    abstract val outputDir: DirectoryProperty

    /** Use SSL (default: false) */
    abstract val useSsl: Property<Boolean>

    init {
        host.convention("localhost")
        port.convention(5432)
        password.convention(providers.environmentVariable("DBDOCGEN_PASSWORD").orElse(""))
        schemas.convention(emptyList())
        format.convention("html")
        outputDir.convention(project.layout.buildDirectory.dir("db-docs"))
        useSsl.convention(false)
    }

    fun schemas(vararg names: String) {
        schemas.set(names.toList())
    }

    fun schemas(names: List<String>) {
        schemas.set(names)
    }
}
