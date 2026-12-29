package me.weishu.kernelsu.ui.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

class CopyPickedTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun rejectsFileTheProviderCannotOpen() {
        val target = File(tmp.root, "boot.img")
        assertThrows(IOException::class.java) { copyPicked(null, target) }
        assertFalse(target.exists())
    }

    @Test
    fun deletesPartialCopyAndClosesSource() {
        val target = File(tmp.root, "boot.img")
        var closed = false
        val broken = object : InputStream() {
            private var left = 3

            override fun read(): Int = if (left-- > 0) 1 else throw IOException("provider died")

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                b[off] = read().toByte()
                return 1
            }

            override fun close() {
                closed = true
            }
        }
        val error = assertThrows(IOException::class.java) { copyPicked(broken, target) }
        assertEquals("provider died", error.message)
        assertTrue(closed)
        assertFalse(target.exists())
    }

    @Test
    fun copiesWholeFile() {
        val data = ByteArray(100_000) { it.toByte() }
        val target = File(tmp.root, "boot.img")
        assertEquals(target, copyPicked(data.inputStream(), target))
        assertArrayEquals(data, target.readBytes())
    }
}
