package me.gabryon.kgp.watcher

import org.gradle.api.logging.Logger
import java.io.OutputStream
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import kotlin.io.path.absolutePathString

class ReloadClient(
    private val tcpSeverPort: Int,
) {
    companion object {
        private const val LOOPBACK: String = "127.0.0.1"
    }

    private fun OutputStream.writeLowerEndianU32(value: Int) {
        // It'd be nice to re-use a buffer instead of allocating a new one every time
        write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array())
    }

    context(logger: Logger)
    fun issueReloadObjectsRequest(objectFiles: Collection<Path>) {
        try {
            Socket(LOOPBACK, tcpSeverPort).use { sock ->
                val out = sock.getOutputStream()
                out.writeLowerEndianU32(objectFiles.size)
                for (path in objectFiles) {
                    val pathBytes = path.absolutePathString().toByteArray(Charsets.UTF_8)
                    out.writeLowerEndianU32(pathBytes.size)
                    out.write(pathBytes)
                }
                out.flush()
            }
            logger.lifecycle("Reload request sent to TCP port: $tcpSeverPort")
        } catch (e: java.net.ConnectException) {
            logger.warn("Could not connect to hot reload server on port $tcpSeverPort. Make sure the main host executable is running.")
        }
    }
}