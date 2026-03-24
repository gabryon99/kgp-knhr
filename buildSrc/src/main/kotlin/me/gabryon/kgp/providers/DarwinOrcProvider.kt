package me.gabryon.kgp.properties

import org.jetbrains.kotlin.konan.target.KonanTarget
import java.nio.file.Path
import kotlin.io.path.exists

enum class DarwinTarget(val runtimeFileName: String) {
    MacOs("liborc_rt_osx.a"),
    Ios("liborc_rt_ios.a"),
    IosSimulator("liborc_rt_iossim.a"),
}

internal class DarwinProvider internal constructor(
    private val konanProperties: KonanProperties,
    private val konanTarget: KonanTarget
) : OrcProvider {

    private val darwinTarget: DarwinTarget by lazy {
        when (konanTarget) {
            is KonanTarget.MACOS_ARM64, is KonanTarget.MACOS_X64 -> DarwinTarget.MacOs
            is KonanTarget.IOS_ARM64 -> DarwinTarget.Ios
            is KonanTarget.IOS_X64, is KonanTarget.IOS_SIMULATOR_ARM64 -> DarwinTarget.IosSimulator
            else -> error("Unsupported Darwin target for $konanTarget")
        }
    }

    override val orcRuntimePath: Path by lazy {
        Path.of("${konanProperties.llvmHome}/lib/clang/${konanProperties.llvmVersion}/lib/darwin/${darwinTarget.runtimeFileName}")
    }

    override val hasOrcRuntime: Boolean
        get() = orcRuntimePath.exists()

    override val supportsJitLink: Boolean by lazy {
        Path.of("${konanProperties.llvmHome}/lib/libLLVMJITLink.a").exists()
    }
}