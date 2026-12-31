package me.weishu.kernelsu.ui.screen.executemoduleaction

import android.os.Environment
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.repository.ModuleRepositoryImpl
import me.weishu.kernelsu.ui.util.FlashResult
import me.weishu.kernelsu.ui.util.runModuleAction
import me.weishu.kernelsu.ui.viewmodel.CommandOutputViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExecuteModuleActionEffect(
    moduleId: String,
    output: CommandOutputViewModel,
    fromShortcut: Boolean,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val noModule = stringResource(R.string.no_such_module)
    val moduleUnavailable = stringResource(R.string.module_unavailable)
    val moduleActionSuccess = stringResource(R.string.module_action_success)
    var started by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (started) {
            // The process died meanwhile: there is no output left to show.
            if (!output.started) onExit()
            return@LaunchedEffect
        }
        val repo = ModuleRepositoryImpl()
        val modules = repo.getModules().getOrDefault(emptyList())
        val moduleInfo = modules.find { info -> info.id == moduleId }
        if (moduleInfo == null) {
            Toast.makeText(context, noModule.format(moduleId), Toast.LENGTH_SHORT).show()
            onExit()
            return@LaunchedEffect
        }
        if (!moduleInfo.hasActionScript) {
            onExit()
            return@LaunchedEffect
        }
        if (!moduleInfo.enabled || moduleInfo.update || moduleInfo.remove) {
            Toast.makeText(context, moduleUnavailable.format(moduleInfo.name), Toast.LENGTH_SHORT).show()
            onExit()
            return@LaunchedEffect
        }
        started = true
        output.start { onStdout, onStderr ->
            FlashResult(if (runModuleAction(moduleId, onStdout, onStderr)) 0 else 1, "", false)
        }
    }

    // Always auto disable from shortcuts
    LaunchedEffect(output.result) {
        val result = output.result
        if (result != null && fromShortcut) {
            if (result.code == 0) Toast.makeText(context, moduleActionSuccess, Toast.LENGTH_SHORT).show()
            onExit()
        }
    }
}

fun saveLog(
    logContent: StringBuilder,
    scope: CoroutineScope,
    fileNamePrefix: String = "KernelSU_module_action_log",
    showMessage: (String) -> Unit
): () -> Unit {
    return {
        scope.launch {
            val format = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault())
            val date = format.format(Date())
            val file = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "${fileNamePrefix}_${date}.log"
            )
            val content = logContent.toString()
            val message = withContext(Dispatchers.IO) {
                runCatching { file.writeText(content) }
                    .onFailure { file.delete() }
                    .fold({ "Log saved to ${file.absolutePath}" }, { "Failed to save log: ${it.message}" })
            }
            showMessage(message)
        }
    }
}
