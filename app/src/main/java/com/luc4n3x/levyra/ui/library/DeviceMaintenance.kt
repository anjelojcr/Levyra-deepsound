package com.luc4n3x.levyra.ui.library

import android.app.Activity
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.data.LevyraVaultOperationMutex
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository
import com.luc4n3x.levyra.data.locallibrary.LocalScanMode
import com.luc4n3x.levyra.data.locallibrary.TrashedAudio
import com.luc4n3x.levyra.data.locallibrary.trashedAudio
import com.luc4n3x.levyra.data.locallibrary.unreadableAudio
import com.luc4n3x.levyra.player.offline.ExpiredPart
import com.luc4n3x.levyra.player.offline.OfflineAudioStore
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
internal fun DeviceMaintenance(idle: Boolean) {
    val strings = LocalLevyraStrings.current
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf("") }
    var trash by remember { mutableStateOf<List<TrashedAudio>>(emptyList()) }
    var issues by remember { mutableStateOf<List<String>>(emptyList()) }
    var limit by remember { mutableStateOf(20) }
    var parts by remember { mutableStateOf<List<ExpiredPart>>(emptyList()) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.data?.hasExtra(ActivityResultContracts.StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION) == true) {
            status = strings.value("operationFailed")
        } else if (it.resultCode == Activity.RESULT_OK) {
            LocalLibraryRepository.get(context).requestScan(LocalScanMode.Full, force = true)
            trash = emptyList()
            status = strings.done
        }
    }

    fun runCheck(action: suspend () -> Unit) {
        if (job != null) return
        status = ""
        issues = emptyList()
        trash = emptyList()
        limit = 20
        job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status = strings.value("operationFailed")
            } finally {
                job = null
            }
        }
        job?.start()
    }

    if (job != null) {
        TextButton(onClick = { job?.cancel() }) { Text(strings.cancel) }
    } else {
        TextButton(onClick = {
            runCheck {
                issues = withContext(Dispatchers.IO) {
                    unreadableAudio(context, LocalLibraryRepository.get(context).readAvailableMedia())
                }
                status = strings.value("unreadableAudio") + " · " + issues.size
            }
        }) { Text(strings.value("downloadVerifyFile")) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            TextButton(onClick = {
                runCheck {
                    trash = withContext(Dispatchers.IO) { trashedAudio(context) }
                    status = strings.value("restoreAudio") + " · " + trash.size
                }
            }) { Text(strings.value("restoreAudio")) }
        }
        TextButton(enabled = idle, onClick = {
            runCheck {
                parts = withContext(Dispatchers.IO) {
                    LevyraVaultOperationMutex.withLock { OfflineAudioStore(context.filesDir).expiredParts() }
                }
                status = strings.value("expiredParts") + " · " + parts.size
            }
        }) { Text(strings.value("expiredParts")) }
    }
    if (status.isNotEmpty()) Text(status)
    issues.take(limit).forEach { Text(it) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        trash.take(limit).forEach { audio ->
            TextButton(onClick = {
                runCheck {
                    val request = withContext(Dispatchers.IO) {
                        MediaStore.createTrashRequest(context.contentResolver, listOf(audio.uri), false)
                    }
                    restore.launch(IntentSenderRequest.Builder(request.intentSender).build())
                }
            }) { Text(strings.value("restoreAudio") + " · " + audio.name) }
        }
    }
    if (issues.size > limit || trash.size > limit) {
        TextButton(onClick = { limit += 20 }) { Text("+20") }
    }
    if (parts.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { parts = emptyList() },
            title = { Text(strings.value("expiredParts")) },
            text = { Text(strings.delete + " · " + parts.size + " · " + parts.sumOf { it.bytes } / 1024 + " KiB") },
            dismissButton = { TextButton(onClick = { parts = emptyList() }) { Text(strings.cancel) } },
            confirmButton = {
                TextButton(enabled = idle, onClick = {
                    val approved = parts
                    parts = emptyList()
                    runCheck {
                        withContext(Dispatchers.IO) {
                            LevyraVaultOperationMutex.withLock { OfflineAudioStore(context.filesDir).removeExpiredParts(approved) }
                        }
                        status = strings.done
                    }
                }) { Text(strings.delete) }
            }
        )
    }
}
