package ru.fso13.dbdocgen.utils

import ru.fso13.dbdocgen.utils.logging.DBDocGenLogger
import java.io.File

/**
 * Utility class for checking Graphviz availability
 */
object GraphvizChecker {
    
    private var cachedDotPath: String? = null
    private var cacheChecked = false
    
    /**
     * Check if Graphviz (dot executable) is available in the system
     * @return path to dot executable if found, null otherwise
     */
    fun findDotExecutable(): String? {
        if (cacheChecked) {
            return cachedDotPath
        }
        
        cacheChecked = true
        
        // Common paths for dot executable
        val commonPaths = listOf(
            "/usr/local/bin/dot",
            "/usr/bin/dot",
            "/opt/local/bin/dot",
            "/opt/homebrew/bin/dot",
            "/usr/local/opt/graphviz/bin/dot",
            System.getenv("GRAPHVIZ_DOT") // Environment variable
        )
        
        // First check common paths
        for (path in commonPaths) {
            if (path != null && File(path).exists() && File(path).canExecute()) {
                cachedDotPath = path
                DBDocGenLogger.info("Found Graphviz dot executable at: $path")
                return path
            }
        }
        
        // Try to find dot in PATH
        val pathEnv = System.getenv("PATH") ?: ""
        val pathDirs = pathEnv.split(File.pathSeparator)
        
        for (dir in pathDirs) {
            val dotPath = File(dir, "dot")
            if (dotPath.exists() && dotPath.canExecute()) {
                cachedDotPath = dotPath.absolutePath
                DBDocGenLogger.info("Found Graphviz dot executable in PATH: ${dotPath.absolutePath}")
                return dotPath.absolutePath
            }
        }
        
        DBDocGenLogger.warn("Graphviz dot executable not found. PNG/PDF export may fail.")
        return null
    }
    
    /**
     * Check if Graphviz is available
     * @return true if Graphviz is available, false otherwise
     */
    fun isAvailable(): Boolean {
        return findDotExecutable() != null
    }
    
    /**
     * Get user-friendly error message if Graphviz is not available
     */
    fun getErrorMessage(): String {
        val osName = System.getProperty("os.name", "").lowercase()
        val installInstructions = when {
            osName.contains("mac") -> {
                """
                To install Graphviz on macOS:
                - Using Homebrew: brew install graphviz
                - Using MacPorts: sudo port install graphviz
                """
            }
            osName.contains("linux") -> {
                """
                To install Graphviz on Linux:
                - Ubuntu/Debian: sudo apt-get install graphviz
                - Fedora/RHEL: sudo dnf install graphviz
                - Arch Linux: sudo pacman -S graphviz
                """
            }
            osName.contains("win") -> {
                """
                To install Graphviz on Windows:
                - Download installer from: https://graphviz.org/download/
                - Or use chocolatey: choco install graphviz
                """
            }
            else -> {
                """
                To install Graphviz:
                - Download from: https://graphviz.org/download/
                """
            }
        }.trimIndent()
        
        return """Graphviz is not installed or not found in PATH.

Graphviz is required for generating PNG, SVG, and PDF diagrams from PlantUML.

$installInstructions

After installation, restart IntelliJ IDEA for the changes to take effect."""
    }
    
    /**
     * Clear cache (useful for testing or after installation)
     */
    fun clearCache() {
        cachedDotPath = null
        cacheChecked = false
    }
}
