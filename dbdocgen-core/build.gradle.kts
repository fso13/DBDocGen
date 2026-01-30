plugins {
    id("java-library")
    id("org.jetbrains.kotlin.jvm") version "1.9.25"
    id("maven-publish")
}

group = "ru.fso13"
version = "0.2.7"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
    implementation("org.postgresql:postgresql:42.7.3")
    implementation("com.zaxxer:HikariCP:5.1.0")
    implementation("org.freemarker:freemarker:2.3.32")
    implementation("org.apache.pdfbox:pdfbox:3.0.3")
    implementation("org.slf4j:slf4j-api:2.0.9")
    implementation("org.slf4j:slf4j-simple:2.0.9")
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    kotlinOptions.jvmTarget = "17"
}

tasks.withType<JavaCompile> {
    sourceCompatibility = "17"
    targetCompatibility = "17"
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            groupId = "ru.fso13"
            artifactId = "dbdocgen-core"
            version = project.version.toString()
        }
    }
    repositories {
        mavenLocal()
    }
}
