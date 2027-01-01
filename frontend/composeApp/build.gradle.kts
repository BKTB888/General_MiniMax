import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    kotlin("multiplatform") version "2.5.0"
    kotlin("plugin.compose") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

repositories {
    google()
    mavenCentral()
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    // For LocalAppLocale, since expect objects are in beta.
    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
            implementation("org.jetbrains.compose.material3:material3:1.13.0")
            implementation("org.jetbrains.compose.components:components-resources:1.13.0")
            implementation("io.ktor:ktor-client-websockets:3.6.3")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
        }
        wasmJsMain.dependencies {
            implementation("io.ktor:ktor-client-js:3.6.3")
        }
    }
}

compose.resources {
    packageOfResClass = "resources"
}
