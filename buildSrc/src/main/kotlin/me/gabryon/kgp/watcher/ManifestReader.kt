@file:OptIn(ExperimentalPathApi::class)

package me.gabryon.kgp.watcher

import org.gradle.api.logging.Logger
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileAttribute
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.absolutePathString
import kotlin.io.path.createDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readLines

class ManifestReader(
    private val manifestPath: Path
) {

    private val tempObjectDir = Files.createTempDirectory("reload-tmp")

    private fun Path.extractStaticArchiveAt(path: Path) {
        ProcessBuilder("ar", "x", this.absolutePathString())
            .directory(path.toFile())
            .inheritIO()
            .start()
            .waitFor()
    }

    /**
     * Returns a collection of filenames pointing to the created object files.
     */
    context(logger: Logger)
    fun readObjectFiles(outputDirectory: Path): Collection<Path> {
        if (!manifestPath.exists()) {
            return buildSet {
                addAll(outputDirectory.listDirectoryEntries("*.o"))
            }
        }

        // Remove previous lefotovers from previous session
        tempObjectDir.deleteRecursively()

        return buildSet {
            val archives = manifestPath.readLines().filter { it.isNotBlank() }.map { Path.of(it) }
            archives.forEach { logger.info("Found archive at: ${it.absolutePathString()}") }

            for (archivePath in archives) {
                if (!archivePath.exists()) {
                    logger.warn("Static library not found at path: $archivePath")
                    continue
                }

                val subfolder = archivePath.parent.resolve(archivePath.nameWithoutExtension)
                runCatching {
                    subfolder.createDirectory()
                }
                archivePath.extractStaticArchiveAt(subfolder)

                // Add to the collection only the object files
                addAll(subfolder.listDirectoryEntries("*.o"))
            }
        }
    }

}