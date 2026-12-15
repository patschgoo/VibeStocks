import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Builds the big ranked list on GitHub every night (see .github/workflows/ranking.yml).
plugins {
    kotlin("jvm")
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":core"))
    // The same HTTP client as the app, whose requests Yahoo accepts.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation(kotlin("test"))
}

application { mainClass.set("com.vibestocks.ranker.MainKt") }

tasks.test { useJUnitPlatform() }
