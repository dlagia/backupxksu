package me.weishu.kernelsu.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.util.FlashResult

/**
 * Output of a flash or a module action. These cannot be stopped, so a run has to outlive the
 * activity being recreated (rotation, dark mode) instead of being lost or started twice.
 *
 * shortcut: one instance per visit, kept until the activity finishes; scope it to the route if
 * navigation ever provides per-entry ViewModel stores.
 */
class CommandOutputViewModel : ViewModel() {

    var text by mutableStateOf("")
        private set

    /** Null until the command ends. */
    var result by mutableStateOf<FlashResult?>(null)
        private set

    /** Full stdout + stderr, for "save log". Main thread only. */
    val logContent = StringBuilder()

    var started = false
        private set

    fun start(command: (onStdout: (String) -> Unit, onStderr: (String) -> Unit) -> FlashResult) {
        if (started) return
        started = true
        viewModelScope.launch {
            result = withContext(Dispatchers.IO) {
                try {
                    command(::onStdout, ::onStderr)
                } catch (e: Exception) {
                    val message = "! ${e.message ?: e}"
                    onStderr(message)
                    FlashResult(1, message, false)
                }
            }
        }
    }

    // Called from the main thread for shell output and from the worker for our own messages.
    private fun onStdout(line: String) {
        viewModelScope.launch {
            val tempText = "$line\n"
            text = if (tempText.startsWith("\u001b[H\u001b[J")) { // clear command
                tempText.substring(6)
            } else {
                text + tempText
            }
            logContent.append(tempText)
        }
    }

    private fun onStderr(line: String) {
        viewModelScope.launch { logContent.append(line).append('\n') }
    }
}
