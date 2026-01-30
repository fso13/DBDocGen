plugins {
    id("java-gradle-plugin")
    id("org.jetbrains.kotlin.jvm") version "1.9.25"
    id("maven-publish")
    id("com.gradle.plugin-publish") version "2.0.0"
}

group = "ru.fso13"
version = "0.2.7"

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":dbdocgen-core"))
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
}

gradlePlugin {
    website.set("https://github.com/fso13/DBDocGen/dbdocgen-gradle-plugin")
    vcsUrl.set("https://github.com/fso13/DBDocGen/dbdocgen-gradle-plugin")
    plugins {
        create("dbdocgen") {
            id = "ru.fso13.dbdocgen"
            implementationClass = "ru.fso13.dbdocgen.gradle.DBDocGenPlugin"
            displayName = "DBDocGen - Database Documentation Generator"
            description = "Generates database documentation (HTML, PDF, Markdown) from PostgreSQL"
            tags.set(listOf("db", "dbml", "documentation"))
        }
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    kotlinOptions.jvmTarget = "17"
}

tasks.withType<JavaCompile> {
    sourceCompatibility = "17"
    targetCompatibility = "17"
}

publishing {
    repositories {
        mavenLocal()
        mavenCentral()
    }
}


