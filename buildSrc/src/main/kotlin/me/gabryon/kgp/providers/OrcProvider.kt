package me.gabryon.kgp.properties

import org.jetbrains.kotlin.konan.target.KonanTarget
import java.nio.file.Path

interface OrcProvider {
    companion object {
        fun create(konanProperties: KonanProperties, konanTarget: KonanTarget): OrcProvider {
            // TODO: handle different targets :)
            return DarwinProvider(konanProperties, konanTarget)
        }
    }

    val orcRuntimePath: Path

    val hasOrcRuntime: Boolean

    val supportsJitLink: Boolean
}
