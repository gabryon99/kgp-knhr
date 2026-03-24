package me.gabryon.kgp

import me.gabryon.kgp.properties.KonanProperties
import me.gabryon.kgp.properties.OrcProvider
import org.gradle.api.Project
import org.gradle.api.provider.Property
import java.io.File

private const val KONAN_HOT_RELOAD_PORT_DEFAULT: Int = 5565

internal object NativeHotReloadEnvironmentVariables {
    const val KONAN_ORC_RUNTIME_PATH: String = "KONAN_ORC_RUNTIME_PATH"
    const val KONAN_HOT_RELOAD_BOOT: String = "KONAN_HOT_RELOAD_BOOT"
    const val KONAN_HOT_RELOAD_PORT: String = "KONAN_HOT_RELOAD_PORT"
}

interface NativeHotReloadExtension {

    /**
     * Path to the compiled LLVM infrastructure, used mainly for debugging purposes.
     */
    val llvmHome: Property<File>

    /**
     * Internal flag used to show runtime logs.
     */
    val debugRuntime: Property<Boolean>

    /**
     * Where incremental compilation object files are stored.
     */
    val objetFilesCache: Property<File>

    /**
     * The Kotlin/Native runtime will listen to incoming reload requests by exposing this TCP port.
     */
    val serverPort: Property<Int>

    /**
     * Guest code used by the host application to launch the main executable.
     */
    val bootstrapFile: Property<File>

    /**
     * On-Request-Compilation runtime archive file, shipped with LLVM distributions.
     */
    val orcRuntimeFile: Property<File>
}

context(project: Project)
internal fun NativeHotReloadExtension.setupConventions(konanProperties: KonanProperties, orcProvider: OrcProvider) {
    llvmHome.convention(konanProperties.llvmHome)
    debugRuntime.convention(false)
    serverPort.convention(KONAN_HOT_RELOAD_PORT_DEFAULT)
    objetFilesCache.convention(project.rootDir.resolve(".hr-cache"))
    bootstrapFile.convention(project.rootDir.resolve("")) // TODO: default bootstrap
    orcRuntimeFile.convention(orcProvider.orcRuntimePath.toFile())
}

internal fun NativeHotReloadExtension.validateProperties() {
    require(orcRuntimeFile.get().exists()) {
        """
            |The ORC Runtime archive does not exists, please check your LLVM installation folder.
            |${'\t'}at: ${orcRuntimeFile.get().absolutePath}
        """.trimMargin()
    }
    require(serverPort.get() in 0 .. 65535) {
        "Invalid TCP port, it should be in range [0, 65535]."
    }
}