plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "1.9.25"
    id("org.jetbrains.intellij.platform") version "2.3.0"
}

group = "ru.fso13"
version = "0.2.7"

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
    
    // Apache POI for Excel export
    implementation("org.apache.poi:poi:5.2.5")
    implementation("org.apache.poi:poi-ooxml:5.2.5")
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "242"
        }

        changeNotes = """
      <h3>Version 0.2.7</h3>
      <ul>
        <li><b>Отчеты и статистика по базе данных</b> - генерация статистики, выявление проблем в структуре БД, анализ согласованности именования</li>
        <li>Улучшена обработка ошибок при анализе метаданных</li>
        <li>Оптимизирована работа с большими базами данных</li>
      </ul>
      
      <h3>Version 0.2.6</h3>
      <ul>
        <li><b>Экспорт DDL скриптов</b> - генерация CREATE TABLE, CREATE INDEX, CREATE VIEW, CREATE FUNCTION и других DDL команд</li>
        <li>Экспорт структуры и данных (INSERT statements) с батчингом</li>
        <li>Настройки форматирования и опции экспорта</li>
      </ul>
      
      <h3>Version 0.2.5</h3>
      <ul>
        <li><b>Граф вызовов функций</b> - парсинг SQL кода функций, визуализация зависимостей, обнаружение рекурсивных вызовов</li>
      </ul>
      
      <h3>Version 0.2.4</h3>
      <ul>
        <li><b>Диаграммы зависимостей</b> - построение графа зависимостей по внешним ключам, поиск циклических зависимостей</li>
      </ul>
      
      <h3>Version 0.2.3</h3>
      <ul>
        <li><b>Расширенные возможности ER-диаграмм</b> - экспорт в PNG, SVG и PDF форматы, фильтрация по префиксам имен таблиц</li>
      </ul>
      
      <h3>Version 0.2.2</h3>
      <ul>
        <li>Анализаторы для всех типов объектов БД (представления, функции, триггеры, последовательности, роли)</li>
        <li>Поддержка новых объектов в генераторах документации</li>
      </ul>
      
      <h3>Version 0.2.1</h3>
      <ul>
        <li><b>Кэширование метаданных</b> - кэш в памяти с инвалидацией, значительное улучшение производительности</li>
        <li>Mermaid диаграммы в Markdown документации</li>
      </ul>
      
      <h3>Version 0.2.0</h3>
      <ul>
        <li><b>Генерация PDF документации</b> - полноценный PDF генератор с поддержкой Unicode и кириллицы</li>
        <li><b>ER-диаграммы (PlantUML)</b> - автоматическое расположение таблиц, цветовое кодирование, отображение связей</li>
        <li>UI для визуализации с настройками диаграмм</li>
        <li>Улучшенная генерация HTML и Markdown документации</li>
      </ul>
      
      <h3>Version 0.1.0</h3>
      <ul>
        <li>Базовая функциональность: подключение к PostgreSQL, анализ структуры БД</li>
        <li>Генерация документации в HTML и Markdown форматах</li>
        <li>Tool Window с деревом объектов БД и панелью деталей</li>
        <li>Управление профилями подключений с безопасным хранением паролей</li>
      </ul>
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
