import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.2.20"
    kotlin("plugin.serialization") version "2.2.20"
    application
    jacoco
}

group = "nuist.setu"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation(kotlin("test"))
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

application {
    mainClass.set("nuist.setu.expensetracker.MainKt")
}

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
        html.outputLocation.set(layout.buildDirectory.dir("reports/coverage"))
    }
}

// Static analysis: detekt run through a JavaExec task instead of the Gradle
// plugin, so the analysis tool is pinned like every other dependency and does
// not depend on plugin compatibility.
val detektClasspath by configurations.creating
dependencies {
    detektClasspath("io.gitlab.arturbosch.detekt:detekt-cli:1.23.7")
}

tasks.register<JavaExec>("detekt") {
    group = "verification"
    description = "Static analysis of the Kotlin sources."
    mainClass.set("io.gitlab.arturbosch.detekt.cli.Main")
    classpath = detektClasspath
    args(
        "--input", "src/main/kotlin",
        "--report", "txt:build/reports/detekt/detekt.txt",
        "--report", "html:build/reports/detekt/detekt.html",
    )
}

tasks.named("check") {
    dependsOn("detekt")
}
