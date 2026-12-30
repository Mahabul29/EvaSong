package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.EvaGlassSheet
import com.example.ui.theme.EvaOrange
import com.example.ui.theme.EvaTextPrimary
import com.example.ui.theme.EvaTextSecondary
import com.example.util.AppUpdater
import com.example.util.UpdateInfo
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** request = 0 checks silently on launch; each higher value is a manual check from Settings. */
@Composable
fun UpdateChecker(request: Int, onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(request) {
        val manual = request > 0
        if (!manual) delay(2500L) // let the splash finish first
        try {
            val found = AppUpdater.check()
            if (found != null) {
                if (found != update) apk = null
                update = found
            } else if (manual) {
                onMessage(context.getString(R.string.update_none))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (manual) onMessage(context.getString(R.string.update_check_failed))
        }
    }

    val info = update ?: return

    fun install(file: File) {
        try {
            if (!AppUpdater.install(context, file)) {
                onMessage(context.getString(R.string.update_allow))
            }
        } catch (e: Exception) {
            onMessage(context.getString(R.string.update_download_failed))
        }
    }

    AlertDialog(
        onDismissRequest = { if (progress == null) update = null },
        containerColor = EvaGlassSheet,
        titleContentColor = EvaTextPrimary,
        textContentColor = EvaTextSecondary,
        title = { Text(stringResource(R.string.update_title)) },
        text = {
            Column {
                Text(stringResource(R.string.update_body, info.versionName))
                if (info.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(info.notes)
                }
                progress?.let { percent ->
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(stringResource(R.string.update_downloading, percent))
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = EvaOrange
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = progress == null,
                onClick = {
                    val ready = apk
                    if (ready != null && ready.exists()) {
                        install(ready)
                    } else {
                        progress = 0
                        job = scope.launch {
                            try {
                                val file = AppUpdater.download(context, info) { progress = it }
                                apk = file
                                install(file)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                onMessage(context.getString(R.string.update_download_failed))
                            } finally {
                                progress = null
                            }
                        }
                    }
                }
            ) {
                Text(
                    text = stringResource(
                        if (apk != null) R.string.update_install else R.string.update_now
                    ),
                    color = EvaOrange
                )
            }
        },
        dismissButton = {
            TextButton(onClick = {
                job?.cancel()
                update = null
            }) {
                Text(stringResource(R.string.update_later), color = EvaTextSecondary)
            }
        }
    )
}
