@file:OptIn(ExperimentalPathApi::class)

package me.gabryon.kgp

import me.gabryon.kgp.NativeHotReloadEnvironmentVariables.KONAN_HOT_RELOAD_BOOT
import me.gabryon.kgp.NativeHotReloadEnvironmentVariables.KONAN_HOT_RELOAD_PORT
import me.gabryon.kgp.NativeHotReloadEnvironmentVariables.KONAN_ORC_RUNTIME_PATH
import me.gabryon.kgp.properties.KonanProperties
import me.gabryon.kgp.properties.OrcProvider
import me.gabryon.kgp.watcher.ReloadClient
import me.gabryon.kgp.watcher.ManifestReader
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinNativeBinaryContainer
import org.jetbrains.kotlin.gradle.plugin.mpp.Executable
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink
import org.jetbrains.kotlin.konan.target.KonanTarget
import kotlin.io.path.absolutePathString
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.ExperimentalPathApi
import java.io.File
import kotlin.io.path.deleteRecursively
import kotlin.io.path.moveTo
import kotlin.io.resolve
import kotlin.text.get

private val NATIVE_HR_ENABLED_TARGETS: Set<KonanTarget> = setOf(
    KonanTarget.MACOS_ARM64, // At the time of writing, only macOsArm64 supports native hot-reload.
    KonanTarget.IOS_SIMULATOR_ARM64
)

fun KotlinNativeTarget.hotReload(configure: NativeHotReloadExtension.() -> Unit) {
    require(konanTarget in NATIVE_HR_ENABLED_TARGETS) {
        "The current target (${konanTarget.visibleName}) does not support native hot-reload at the moment. Please remove the `hotReload` block."
    }

    val kotlinNativeVersion = project.extensions
        .getByType(org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension::class.java)
        .coreLibrariesVersion

    val konanProperties = KonanProperties.forVersion(kotlinNativeVersion)

    val extensions = (this as ExtensionAware).extensions
    val ext = extensions.findByType(NativeHotReloadExtension::class.java)
        ?: extensions.create("hotReload", NativeHotReloadExtension::class.java)

    val orcProvider = OrcProvider.create(konanProperties, konanTarget)

    with(project) {
        ext.setupConventions(konanProperties, orcProvider)
    }

    ext.configure()

    ext.validateProperties()

    binaries.configureHostFramework(ext)
    binaries.configureHostExecutable(ext)
    binaries.configureGuestObjects(ext)
}

private fun KotlinNativeBinaryContainer.configureHostFramework(ext: NativeHotReloadExtension) {
    val existingFramework = target.binaries.findFramework("", NativeBuildType.DEBUG.name)
    if (existingFramework == null) {
        println("Could not find base framework, will not create hot-reload target...")
        return
    }

    // TODO: use the baseName in the final name
    val baseName = existingFramework.baseName

    framework("host", listOf(DEBUG)) {
        linkTaskProvider.configureProviderForHostMode(ext)
    }
}

private fun KotlinNativeBinaryContainer.configureHostExecutable(ext: NativeHotReloadExtension) {
    executable("host", listOf(DEBUG)) {
        linkTaskProvider.configureProviderForHostMode(ext)

        // Configure proper path for bootstrap object
        val bootstrapFile = linkTaskProvider.flatMap { it.outputFile }
            .get()
            .toPath()
            .absolutePathString()
            .replace("kexe", "bootstrap.o")
        ext.bootstrapFile.set(File(bootstrapFile))

        configureEnvVariables(ext)
    }
}

private fun TaskProvider<out KotlinNativeLink>.configureProviderForHostMode(
    ext: NativeHotReloadExtension,
    extraTask: (KotlinNativeLink.() -> Unit)? = null
) {
    configure {
        toolOptions {
            freeCompilerArgs.apply {
                add("-Xhot-reload-split=host")
                if (ext.debugRuntime.get()) {
                    add("-Xbinary=stripDebugInfoFromNativeLibs=false")
                    add("-Xruntime-logs=hotReloader=debug")
                    add("-Xverbose-phases=Linker")
                }
            }
        }
        if (extraTask != null) extraTask()
    }
}

private fun KotlinNativeBinaryContainer.configureGuestObjects(ext: NativeHotReloadExtension) {
    // Well, technically is not a static library but an object file, nervetheless...
    staticLib("guestIc", listOf(DEBUG)) {
        linkTaskProvider.configure {
            val cacheFolder = ext.objetFilesCache.get()
            doFirst {
                cacheFolder.mkdirs()
            }
            toolOptions {
                freeCompilerArgs.apply {
                    add("-Xhot-reload-split=guest-ic")
                    add("-Xenable-incremental-compilation")
                    add("-Xic-cache-dir=${cacheFolder.absolutePath}")
                }
            }
            doLast {
                // We send reload requests only if we're in a continous mode
                if (!project.gradle.startParameter.isContinuous) return@doLast

                val outputDir = outputFile.get().parentFile.toPath()
                val manifest = outputDir.listDirectoryEntries("*.knhr_manifest").firstOrNull() ?: run {
                    logger.warn("Found no manifest file at: ${outputDir.absolutePathString()}")
                    return@doLast
                }

                val manifestReader = ManifestReader(manifest)
                val objectFiles = with(logger) {
                    manifestReader.readObjectFiles(outputDir)
                }

                if (objectFiles.isEmpty()) {
                    logger.warn("No object files to reload to the runtime.")
                    return@doLast
                }

                logger.lifecycle("Sending reload request for ${objectFiles.size} object file(s):")
                objectFiles.forEach { logger.lifecycle("\t- ${it.name}") }

                val tcpClient = ReloadClient(ext.serverPort.get())
                with(logger) {
                    tcpClient.issueReloadObjectsRequest(objectFiles)
                }
            }
        }
    }
}

private fun Executable.configureEnvVariables(ext: NativeHotReloadExtension) {
    runTaskProvider?.configure {
        environment(KONAN_HOT_RELOAD_PORT, ext.serverPort.map { it.toString() }.get())
        environment(KONAN_HOT_RELOAD_BOOT, ext.bootstrapFile.map { it.absolutePath }.get())
        environment(KONAN_ORC_RUNTIME_PATH, ext.orcRuntimeFile.map { it.absolutePath }.get())
    }
}