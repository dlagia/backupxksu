package me.weishu.kernelsu.ui.webui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.Closeable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class OwnedResourcesTest {

    private class FakeShell : Closeable {
        @Volatile
        var closed = 0

        override fun close() {
            closed++
        }
    }

    // The WebUI is closed while the root shell is still starting.
    @Test
    fun closesShellThatStartsAfterItsScreenIsGone() {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { main ->
            runBlocking {
                val shell = FakeShell()
                var owner: FakeShell? = null
                val starting = CountDownLatch(1)
                val disposed = CountDownLatch(1)
                val job = launch(Dispatchers.IO) {
                    starting.countDown()
                    disposed.await()
                    handOver(shell, main) { owner = it }
                }
                starting.await()
                withContext(main) {
                    job.cancel()
                    owner?.close()
                    owner = null
                }
                disposed.countDown()
                job.join()
                assertNull(owner)
                assertEquals(1, shell.closed)
            }
        }
    }

    @Test
    fun handsOpenShellToLiveScreen() {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { main ->
            runBlocking {
                val shell = FakeShell()
                var owner: FakeShell? = null
                launch(Dispatchers.IO) { handOver(shell, main) { owner = it } }.join()
                assertSame(shell, owner)
                assertEquals(0, shell.closed)
            }
        }
    }

    // spawn() finishes creating its shell after destroy().
    @Test
    fun closesShellAddedAfterCloseAll() {
        val shells = OwnedResources<FakeShell>()
        val running = FakeShell()
        val finished = FakeShell()
        assertTrue(shells.add(running))
        assertTrue(shells.add(finished))
        shells.remove(finished)
        shells.closeAll()
        val late = FakeShell()
        assertFalse(shells.add(late))
        assertEquals(1, running.closed)
        assertEquals(0, finished.closed)
        assertEquals(1, late.closed)
    }
}
