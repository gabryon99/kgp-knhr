package me.gabryon.kgp.tasks

import me.gabryon.kgp.watcher.ManifestReader
import me.gabryon.kgp.watcher.ReloadClient
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.TaskAction
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

abstract class SendHotReloadRequestTask : DefaultTask() {

    @get:InputDirectory
    abstract val linkOutputDir: DirectoryProperty

    @get:Input
    abstract val serverPort: Property<Int>

    @TaskAction
    fun send() {
        val outputPath = linkOutputDir.get().asFile.toPath()
        val manifest = outputPath.listDirectoryEntries("*.knhr_manifest").firstOrNull()
            ?: run { logger.warn("No manifest at $outputPath"); return }

        val objectFiles = with(logger) {
            ManifestReader(manifest).readObjectFiles(outputPath)
        }
        if (objectFiles.isEmpty()) { logger.warn("No object files to reload."); return }

        logger.lifecycle("Sending reload for ${objectFiles.size} object file(s):")
        objectFiles.forEach { logger.lifecycle("\t- ${it.name}") }

        with(logger) { ReloadClient(serverPort.get()).issueReloadObjectsRequest(objectFiles) }
    }

}