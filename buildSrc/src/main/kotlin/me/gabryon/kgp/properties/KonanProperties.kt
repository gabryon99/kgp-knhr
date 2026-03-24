package me.gabryon.kgp.properties

import java.io.File
import java.util.Properties

class KonanProperties(private val konanHome: File) {

    private val properties: Properties by lazy {
        val propsFile = konanHome.resolve("konan/konan.properties")
        require(propsFile.exists()) { "konan.properties not found at $propsFile" }
        Properties().apply { propsFile.reader().use { load(it) } }
    }

    val llvmHome: File
        get() {
            val target = currentKonanTarget
            val key = "llvm.$target.dev"
            val dirName = requireNotNull(properties.getProperty(key)) {
                "Property '$key' not found in konan.properties"
            }
            return konanDataDir.resolve("dependencies/$dirName")
        }

    val llvmVersion: Int by lazy {
        Regex("llvm-([0-9]+)-.*").find(llvmHome.name)?.groupValues[1]?.toInt() ?:
            error("Cannot determine LLVM version")
    }

    companion object {

        private val currentOs: String =
            System.getProperty("os.name").lowercase()

        private val currentArch: String =
            System.getProperty("os.arch").lowercase()

        private val osName by lazy {
            when {
                "mac" in currentOs || "darwin" in currentOs -> "macos"
                "linux" in currentOs -> "linux"
                "windows" in currentOs -> "mingw"
                else -> error("Unsupported OS: $currentOs")
            }
        }

        private val archName by lazy {
            when {
                currentArch == "aarch64" || currentArch == "arm64" -> "aarch64"
                "amd64" in currentArch || "x86_64" in currentArch -> "x86_64"
                else -> error("Unsupported arch: $currentArch")
            }
        }

        private val currentPlatform by lazy {
            "$osName-$archName"
        }

        private val currentKonanTarget: String by lazy {
            "${osName}_${archName.toPropertyStandards()}"
        }

        private fun String.toPropertyStandards(): String = when {
            this == "aarch64" || this == "arm64" -> "arm64"
            else -> error("Unsupported yet.")
        }

        val konanDataDir: File by lazy {
            File(
                System.getenv("KONAN_DATA_DIR")
                    ?: "${System.getProperty("user.home")}/.konan"
            )
        }

        fun forVersion(version: String): KonanProperties {
            val platform = currentPlatform
            val distDir = konanDataDir.resolve("kotlin-native-prebuilt-$platform-$version")
            require(distDir.exists()) { "Kotlin/Native distribution not found at $distDir" }
            return KonanProperties(distDir)
        }
    }
}