package me.weishu.kernelsu.ui.webui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.coroutines.CoroutineContext

/**
 * Gives [resource] to its owner on [context], the thread that also disposes the owner.
 * Creating a root shell cannot be cancelled, so the owner may be gone by now: close it then.
 */
internal suspend fun <T : Closeable> handOver(resource: T, context: CoroutineContext, assign: (T) -> Unit) {
    try {
        withContext(context) { assign(resource) }
    } catch (e: CancellationException) {
        runCatching { resource.close() }
        throw e
    }
}

/** Resources that end with their owner. One added after [closeAll] is closed at once. */
internal class OwnedResources<T : Closeable> {
    private val items = mutableSetOf<T>()
    private var closed = false

    fun add(item: T): Boolean {
        synchronized(items) {
            if (!closed) return items.add(item)
        }
        runCatching { item.close() }
        return false
    }

    fun remove(item: T) {
        synchronized(items) { items.remove(item) }
    }

    fun closeAll() {
        val open = synchronized(items) {
            closed = true
            items.toList().also { items.clear() }
        }
        open.forEach { runCatching { it.close() } }
    }
}
