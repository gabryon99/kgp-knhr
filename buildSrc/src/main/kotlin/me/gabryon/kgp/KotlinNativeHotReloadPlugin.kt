package me.gabryon.kgp

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class KotlinNativeHotReloadPlugin : Plugin<Project> {
    companion object {
        private const val KMP_PLUGIN_ID: String = "org.jetbrains.kotlin.multiplatform"
    }

    override fun apply(target: Project) {
        target.pluginManager.withPlugin(KMP_PLUGIN_ID) {
            val kotlin = target.extensions.getByType<KotlinMultiplatformExtension>()
            kotlin.extensions.create("nativeHotReload", NativeHotReloadExtension::class.java)
        }
    }
}