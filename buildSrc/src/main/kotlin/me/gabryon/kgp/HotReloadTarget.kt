@file:OptIn(ExperimentalPathApi::class)

package me.gabryon.kgp

import me.gabryon.kgp.NativeHotReloadEnvironmentVariables.KONAN_HOT_RELOAD_BOOT
import me.gabryon.kgp.NativeHotReloadEnvironmentVariables.KONAN_HOT_RELOAD_PORT
import me.gabryon.kgp.NativeHotReloadEnvironmentVariables.KONAN_ORC_RUNTIME_PATH
import me.gabryon.kgp.properties.KonanProperties
import me.gabryon.kgp.properties.OrcProvider
import me.gabryon.kgp.tasks.SendHotReloadRequestTask
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.KotlinNativeBinaryContainer
import org.jetbrains.kotlin.gradle.plugin.mpp.Executable
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink
import org.jetbrains.kotlin.konan.target.KonanTarget
import kotlin.io.path.absolutePathString
import kotlin.io.path.ExperimentalPathApi
import java.io.File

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

    val originalBaseName = existingFramework.baseName

    framework("host", listOf(DEBUG)) {
        baseName = originalBaseName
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
                add("-g")
                if (ext.debugRuntime.get()) {
                    add("-Xbinary=stripDebugInfoFromNativeLibs=false")
                    add("-Xruntime-logs=hotReloader=debug")
                    add("-Xverbose-phases=Linker")
                    add("-Xreport-perf")
                }
            }
        }
        if (extraTask != null) extraTask()
    }
}

private fun KotlinNativeBinaryContainer.configureGuestObjects(ext: NativeHotReloadExtension) {
    // Well, technically is not a static library but a set of object files, nevertheless...
    staticLib("guestIc", listOf(DEBUG)) {
        val binaryName = name
        val linkProvider = linkTaskProvider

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
                    add("-Xreport-perf")
                    add("-Xdump-perf=/tmp/guest-hr-perf-*.json")
                }
            }
        }

        val sendTask = project.tasks.register<SendHotReloadRequestTask>(
            "send${binaryName.replaceFirstChar { it.uppercase() }}HotReloadRequest",
        ) {
            onlyIf { project.gradle.startParameter.isContinuous }
            linkOutputDir.set(
                project.layout.dir(linkProvider.map { it.outputFile.get().parentFile })
            )
            serverPort.set(ext.serverPort)
        }

        linkTaskProvider.configure { finalizedBy(sendTask) }
    }
}

private fun Executable.configureEnvVariables(ext: NativeHotReloadExtension) {
    runTaskProvider?.configure {
        environment(KONAN_HOT_RELOAD_PORT, ext.serverPort.map { it.toString() }.get())
        environment(KONAN_HOT_RELOAD_BOOT, ext.bootstrapFile.map { it.absolutePath }.get())
        environment(KONAN_ORC_RUNTIME_PATH, ext.orcRuntimeFile.map { it.absolutePath }.get())
    }
}