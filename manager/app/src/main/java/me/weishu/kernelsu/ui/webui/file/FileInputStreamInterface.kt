package me.weishu.kernelsu.ui.webui.file

import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import com.topjohnwu.superuser.io.SuFileInputStream
import java.io.BufferedInputStream
import java.io.InputStream

class FileInputStreamInterface(private val io: KsuIO) {
    @JavascriptInterface
    fun open(path: String): String = runCatching {
        if (!io.canOpenStream()) {
            Log.w(TAG, "FileInputStream open rejected: too many open streams")
            return ""
        }
        io.track(io.openInputStreams, ManagedInputStream(SuFileInputStream.open(path)))
    }.onFailure { Log.e(TAG, "FileInputStream open failed", it) }.getOrElse { "" }

    @JavascriptInterface
    fun read(id: String): String = runCatching {
        val stream = io.openInputStreams[id] ?: return ""
        stream.readBase64()
    }.onFailure { Log.e(TAG, "FileInputStream read failed", it) }.getOrElse { "" }

    @JavascriptInterface
    fun read(id: String, maxBytes: Int): String = runCatching {
        val stream = io.openInputStreams[id] ?: return ""
        stream.readBase64(maxBytes)
    }.onFailure { Log.e(TAG, "FileInputStream read(maxBytes) failed", it) }.getOrElse { "" }

    @JavascriptInterface
    fun available(id: String): Int = runCatching {
        val stream = io.openInputStreams[id] ?: return 0
        stream.available()
    }.getOrDefault(0)

    @JavascriptInterface
    fun close(id: String): Boolean {
        val stream = io.openInputStreams.remove(id) ?: return false
        return runCatching {
            stream.close()
            true
        }.getOrElse {
            Log.e(TAG, "FileInputStream close failed", it)
            false
        }
    }

    fun closeAll() {
        while (true) {
            val entry = io.openInputStreams.entries.firstOrNull() ?: break
            val id = entry.key
            val stream = entry.value
            if (!io.openInputStreams.remove(id, stream)) {
                continue
            }
            runCatching {
                stream.close()
            }.onFailure { Log.e(TAG, "closeAll failed for $id", it) }
        }
    }
}

internal class ManagedInputStream(
    inputStream: InputStream,
    private val defaultChunkSize: Int = DEFAULT_CHUNK_SIZE,
    private val maxChunkSize: Int = MAX_CHUNK_SIZE,
) : AutoCloseable {
    private val stream = BufferedInputStream(inputStream, maxChunkSize)
    private var buffer = ByteArray(defaultChunkSize)

    @Synchronized
    fun readBase64(maxBytes: Int = defaultChunkSize): String {
        val requestedSize = maxBytes.coerceIn(1, maxChunkSize)
        if (buffer.size < requestedSize) {
            buffer = ByteArray(requestedSize)
        }
        val bytesRead = stream.read(buffer, 0, requestedSize)
        return if (bytesRead > 0) {
            Base64.encodeToString(buffer, 0, bytesRead, Base64.NO_WRAP)
        } else {
            ""
        }
    }

    @Synchronized
    fun available(): Int = stream.available()

    @Synchronized
    override fun close() {
        stream.close()
    }

    companion object {
        const val DEFAULT_CHUNK_SIZE = 8 * 1024
        const val MAX_CHUNK_SIZE = 64 * 1024
    }
}
