## Kotlin/Native Hot-Reload / Gradle Plugin

This Gradle plugin configures Kotlin/Native application targeting
macOS and iOS (Simulators) to enable the experimental hot-reload runtime.

```kotlin
import me.gabryon.kgp.hotReload

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    // The plugin is registered as `native-hot-reload`
    id("native-hot-reload") version "0.1.0-SNAPSHOT"
    id("org.jetbrains.compose") version "1.10.0"
}

kotlin {

    sourceSets.commonMain.dependencies {
        implementation(compose.ui)
        implementation(compose.runtime)
        implementation(compose.foundation)
        implementation(compose.material3)
    }
    
    macosArm64 {
        // Enable the hot-reload runtime for macosArm64 target.
        // Full list can be found in: [NativeHotReloadExtension.kt]
        hotReload {
            // Flag used for debugging purposes (runtime outputs logs)
            debugRuntime = true
            // At what port the hot-reload listener thread listen for requests
            serverPort = 5567
        }
    }
}

```