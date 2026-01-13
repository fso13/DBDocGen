plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "1.9.25"
    id("org.jetbrains.intellij.platform") version "2.3.0"
}

group = "ru.fso13"
version = "0.2.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

// Configure Gradle IntelliJ Plugin
// Read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html
dependencies {
    intellijPlatform {
        create("IC", "2024.2.5")
//        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)

        // Add necessary plugin dependencies for compilation here, example:
        // bundledPlugin("com.intellij.java")
    }
    
    // PostgreSQL JDBC Driver - must be included in plugin distribution
    // Using runtimeOnly ensures it's included in the plugin's lib/ folder
    implementation("org.postgresql:postgresql:42.7.3")
    
    // HikariCP connection pool
    implementation("com.zaxxer:HikariCP:5.1.0")
    
    // Apache FreeMarker for templates
    implementation("org.freemarker:freemarker:2.3.32")
    
    // Apache PDFBox for PDF generation
    implementation("org.apache.pdfbox:pdfbox:3.0.3")
    
    // PlantUML for diagram generation
    implementation("net.sourceforge.plantuml:plantuml:1.2024.5")
    
    // Jackson for JSON serialization
    implementation("com.fasterxml.jackson.core:jackson-databind:2.16.1")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.16.1")
    
    // Kotlinx Serialization (optional, for additional serialization support)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "242"
        }

        changeNotes = """
      Initial version
    """.trimIndent()
    }
}

tasks {
    // Set the JVM compatibility versions
    withType<JavaCompile> {
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }
    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        kotlinOptions.jvmTarget = "21"
    }
}

// Disable instrumentCode task to avoid JDK path issues
// This task is used for bytecode instrumentation but can cause problems with JDK paths
// It's safe to disable for plugin development
afterEvaluate {
    tasks.findByName("instrumentCode")?.enabled = false
}
