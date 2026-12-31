package me.weishu.kernelsu.ui.webui.file

import android.webkit.JavascriptInterface
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

const val TAG = "KsuIO"

/** One per WebUI: closing one must not close the files of another that is still open. */
class KsuIO {
    private companion object {
        const val KSU_IO_VERSION = 1
        const val MAX_OPEN_STREAMS = 50
    }

    @Volatile
    private var closed = false

    internal val openInputStreams = ConcurrentHashMap<String, ManagedInputStream>()
    internal val openOutputStreams = ConcurrentHashMap<String, OutputStream>()

    private val fileOutputStream = FileOutputStreamInterface(this)
    private val fileInputStream = FileInputStreamInterface(this)
    private val randomAccessFile = RandomAccessFileInterface(this)

    @JavascriptInterface
    fun version(): Int = KSU_IO_VERSION

    @JavascriptInterface
    fun File(path: String): FileInterface = FileInterface(this, path)

    @JavascriptInterface
    fun FileInputStream(): FileInputStreamInterface = fileInputStream

    @JavascriptInterface
    fun FileOutputStream(): FileOutputStreamInterface = fileOutputStream

    @JavascriptInterface
    fun RandomAccessFile(): RandomAccessFileInterface = randomAccessFile

    /**
     * Check if we can open a new stream without exceeding resource limits.
     * Returns true if under limit, false otherwise.
     */
    internal fun canOpenStream(): Boolean {
        return openInputStreams.size + openOutputStreams.size < MAX_OPEN_STREAMS
    }

    /** Adds [stream] to [open] and returns its id, or closes it and returns "" once the WebUI is gone. */
    internal fun <T : AutoCloseable> track(open: ConcurrentHashMap<String, T>, stream: T): String {
        val id = UUID.randomUUID().toString()
        open[id] = stream
        if (!closed) return id
        if (open.remove(id, stream)) stream.close()
        return ""
    }

    fun destroy() {
        closed = true
        fileInputStream.closeAll()
        fileOutputStream.closeAll()
        randomAccessFile.closeAll()
    }
}
