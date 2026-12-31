package me.weishu.kernelsu.ui.webui

import me.weishu.kernelsu.ui.webui.file.KsuIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.OutputStream

/** Two modules can have their WebUI open at once, each in its own task. */
class WebUIOwnershipTest {

    @get:Rule
    val cache = TemporaryFolder()

    private class FakeStream : OutputStream() {
        var closed = 0

        override fun write(b: Int) = Unit

        override fun close() {
            closed++
        }
    }

    @Test
    fun closingOneWebUiKeepsFilesOfTheOther() {
        val first = KsuIO()
        val second = KsuIO()
        val firstStream = FakeStream()
        val secondStream = FakeStream()
        assertNotEquals("", first.track(first.openOutputStreams, firstStream))
        val id = second.track(second.openOutputStreams, secondStream)
        first.destroy()
        assertEquals(1, firstStream.closed)
        assertEquals(0, secondStream.closed)
        assertTrue(second.FileOutputStream().flush(id))
    }

    // open() finishes on the bridge thread after destroy().
    @Test
    fun closesFileOpenedAfterDestroy() {
        val io = KsuIO()
        io.destroy()
        val late = FakeStream()
        assertEquals("", io.track(io.openOutputStreams, late))
        assertEquals(1, late.closed)
        assertTrue(io.openOutputStreams.isEmpty())
    }

    @Test
    fun closingOneWebUiKeepsDownloadsOfTheOther() {
        val first = BlobDownloadHandler()
        val second = BlobDownloadHandler()
        first.registerBlobDownload("a", cache.root)
        val id = second.registerBlobDownload("b", cache.root)
        first.destroy()
        assertEquals(1, cache.root.list()!!.size)
        val done = second.completeDownload(id)
        assertEquals("b", done?.fileName)
        assertNull(second.completeDownload(id))
        second.destroy()
        // The save that took the file over is still reading it
        assertTrue(done!!.tempFile.exists())
        assertEquals("", first.registerBlobDownload("late", cache.root))
        assertEquals(1, cache.root.list()!!.size)
    }
}
