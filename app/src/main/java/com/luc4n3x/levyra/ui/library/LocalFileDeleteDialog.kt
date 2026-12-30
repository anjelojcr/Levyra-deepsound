package com.luc4n3x.levyra.ui.library

import android.Manifest
import android.app.Activity
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun rememberLocalFileDeleteHandler(viewModel: LibraryViewModel): (Track) -> Unit {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { LocalLibraryRepository.get(context.applicationContext) }
    var pending by remember { mutableStateOf<LocalMediaEntity?>(null) }
    var systemUri by rememberSaveable { mutableStateOf<String?>(null) }
    var trashRequest by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun runDeletion(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                systemUri = null
                failed = true
            } finally {
                busy = false
            }
        }
    }

    fun delete(toTrash: Boolean = false, askSystem: ((IntentSender) -> Unit)? = null) {
        val target = pending
        if (target == null) {
            failed = true
            return
        }
        runDeletion {
            trashRequest = toTrash
            val sender = repository.deleteAudio(target, toTrash)
            if (sender == null) pending = null else {
                systemUri = target.contentUri
                checkNotNull(askSystem).invoke(sender)
            }
        }
    }

    fun resumeAfterPermission(uri: String?) {
        if (pending != null && pending?.contentUri == uri) {
            delete()
        } else {
            pending = uri?.let { viewModel.state.value.localLibrary.catalog.mediaByUri[it] }
            failed = pending == null
        }
    }

    val systemDelete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        val uri = systemUri
        systemUri = null
        if (it.resultCode != Activity.RESULT_OK || uri == null) {
            pending = null
            failed = it.data?.hasExtra(ActivityResultContracts.StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION) == true
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pending = null
            if (trashRequest) {
                repository.requestScan(com.luc4n3x.levyra.data.locallibrary.LocalScanMode.Full, force = true)
            } else runDeletion { repository.audioDeleted(uri) }
        } else {
            resumeAfterPermission(uri)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val uri = systemUri
        systemUri = null
        if (granted) resumeAfterPermission(uri) else failed = true
    }

    val target = pending
    if ((target != null || failed) && systemUri == null) {
        val cancel = { pending = null; failed = false }
        AlertDialog(
            onDismissRequest = { if (!busy) cancel() },
            title = { Text(strings.localDeleteFile) },
            text = {
                if (failed) Text(strings.localDeleteFailed)
                else if (target != null) {
                    val path = target.filePath.ifBlank { target.relativePath + target.displayName }
                    Text(path + "\n\n" + strings.localDeleteFile + " · " + strings.localDeleteWarning)
                }
            },
            confirmButton = {
                if (!failed && target != null) TextButton(enabled = !busy, onClick = {
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    ) {
                        systemUri = target.contentUri
                        permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        delete { systemDelete.launch(IntentSenderRequest.Builder(it).build()) }
                    }
                }) { Text(strings.delete) }
            },
            dismissButton = {
                if (!failed && target != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    TextButton(enabled = !busy, onClick = {
                        delete(toTrash = true) { systemDelete.launch(IntentSenderRequest.Builder(it).build()) }
                    }) { Text(strings.value("audioTrash")) }
                }
                TextButton(enabled = !busy, onClick = cancel) { Text(strings.cancel) }
            }
        )
    }
    return remember(viewModel) {
        { track ->
            if (pending == null && systemUri == null && !busy) {
                pending = viewModel.state.value.localLibrary.catalog.mediaByUri[track.streamUrl]
                failed = pending == null
            }
        }
    }
}
