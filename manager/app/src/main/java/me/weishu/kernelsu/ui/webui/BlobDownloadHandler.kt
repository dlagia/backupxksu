package me.weishu.kernelsu.ui.webui

import android.util.Base64
import android.util.Log
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Handles blob downloads by spooling chunks to a temporary file, which is then
 * saved like any other download. One per WebUI: closing one must not drop the
 * downloads of another that is still open.
 */
class BlobDownloadHandler {
    private companion object {
        const val STALE_THRESHOLD_MS = 5 * 60 * 1000L
    }

    private val pendingDownloads = ConcurrentHashMap<String, PendingDownload>()
    @Volatile
    private var lastCleanupTime = System.currentTimeMillis()
    @Volatile
    private var closed = false

    class PendingDownload(
        val fileName: String,
        val tempFile: File,
        internal val outputStream: OutputStream,
        internal val createdAt: Long = System.currentTimeMillis(),
    )

    /** Register a new blob download session and return its id, or "" once the WebUI is gone. */
    fun registerBlobDownload(fileName: String, cacheDir: File): String {
        val downloadId = UUID.randomUUID().toString()
        val tempFile = File.createTempFile("ksu-blob-", ".download", cacheDir)
        pendingDownloads[downloadId] = PendingDownload(
            fileName = fileName,
            tempFile = tempFile,
            outputStream = tempFile.outputStream().buffered(64 * 1024),
        )
        if (closed) {
            closeDownload(downloadId)
            return ""
        }

        val now = System.currentTimeMillis()
        if (now - lastCleanupTime > STALE_THRESHOLD_MS) {
            lastCleanupTime = now
            cleanupStaleDownloads()
        }

        return downloadId
    }

    /** Write one base64 encoded chunk to the session. */
    fun writeChunk(downloadId: String, base64Chunk: String): Boolean {
        val download = pendingDownloads[downloadId] ?: return false
        return try {
            synchronized(download) {
                download.outputStream.write(Base64.decode(base64Chunk, Base64.DEFAULT))
            }
            true
        } catch (e: Exception) {
            Log.e("BlobDownloadHandler", "Failed to write chunk for $downloadId", e)
            closeDownload(downloadId)
            false
        }
    }

    /** End the session and hand its spooled file over to the caller, who deletes it. */
    fun completeDownload(downloadId: String): PendingDownload? {
        val download = pendingDownloads[downloadId] ?: return null
        return try {
            synchronized(download) {
                download.outputStream.close()
            }
            // destroy() or a cancel may have deleted the file by now
            download.takeIf { pendingDownloads.remove(downloadId, it) }
        } catch (e: Exception) {
            Log.e("BlobDownloadHandler", "Failed to complete download $downloadId", e)
            closeDownload(downloadId)
            null
        }
    }

    fun cancelDownload(downloadId: String) = closeDownload(downloadId)

    private fun closeDownload(downloadId: String) {
        val download = pendingDownloads.remove(downloadId) ?: return
        // serialize with in-flight chunk writes before closing the stream
        synchronized(download) {
            try {
                download.outputStream.close()
            } catch (error: IOException) {
                Log.w("BlobDownloadHandler", "Could not close temporary download", error)
            } finally {
                try {
                    if (!download.tempFile.delete()) Log.w("BlobDownloadHandler", "Could not delete temporary download")
                } catch (error: SecurityException) {
                    Log.w("BlobDownloadHandler", "Could not delete temporary download", error)
                }
            }
        }
    }

    private fun cleanupStaleDownloads() {
        val now = System.currentTimeMillis()
        val staleIds = pendingDownloads.entries
            .filter { now - it.value.createdAt > TimeUnit.MINUTES.toMillis(5) }
            .map { it.key }
        staleIds.forEach { downloadId ->
            Log.w("BlobDownloadHandler", "Cleaning up stale download: $downloadId")
            closeDownload(downloadId)
        }
    }

    fun destroy() {
        closed = true
        pendingDownloads.keys.toList().forEach(::closeDownload)
    }
}
