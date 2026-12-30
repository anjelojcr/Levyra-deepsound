package com.luc4n3x.levyra.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.offline.canSaveOfflineAudio
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.viewmodel.LevyraViewModel

internal val LocalDeviceCopies = compositionLocalOf<DeviceCopies?> { null }

internal class DeviceCopies(
    private val downloads: List<DownloadedTrack>,
    private val save: (DownloadedTrack) -> Unit
) {
    private val byTrackId = downloads.asReversed().associateBy { it.trackId }

    fun actionForTrack(track: Track): (() -> Unit)? {
        val download = when {
            track.streamUrl.startsWith("file:") -> downloads.firstOrNull { it.uri == track.streamUrl }
            track.streamUrl.startsWith("content:") || track.id.isBlank() -> null
            else -> byTrackId[track.id]
        }
        return actionFor(download)
    }

    fun actionFor(download: DownloadedTrack?): (() -> Unit)? {
        if (download == null || download.sizeBytes <= 0 || !canSaveOfflineAudio(download.uri)) return null
        return { save(download) }
    }
}

@Composable
internal fun rememberDeviceCopies(
    viewModel: LevyraViewModel,
    downloads: List<DownloadedTrack>,
    strings: LevyraStrings
): DeviceCopies {
    val pendingCopies by viewModel.pendingDeviceCopies.collectAsStateWithLifecycle()
    val duplicate = pendingCopies.firstOrNull()
    if (duplicate != null) {
        val cancel = { viewModel.confirmDeviceCopy(duplicate, false) }
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text(strings.saveToDevice) },
            text = { Text(duplicate.title + "\n\n" + strings.value("duplicateDeviceCopy")) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmDeviceCopy(duplicate, true) }) { Text(strings.saveToDevice) }
            },
            dismissButton = { TextButton(onClick = cancel) { Text(strings.cancel) } }
        )
    }
    val context = LocalContext.current
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingId by rememberSaveable { mutableStateOf(0L) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = downloads.firstOrNull { it.id == pendingId && it.uri == pendingUri }
        pendingUri = null
        if (granted && target != null) viewModel.saveToDevice(target)
        else Toast.makeText(context, strings.saveToDeviceFailed, Toast.LENGTH_LONG).show()
    }
    return remember(viewModel, downloads, context) {
        DeviceCopies(downloads) { download ->
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                if (pendingUri == null) {
                    pendingUri = download.uri
                    pendingId = download.id
                    permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            } else viewModel.saveToDevice(download)
        }
    }
}

@Composable
internal fun rememberBatchDeviceSave(
    selected: List<DownloadedTrack>,
    strings: LevyraStrings,
    onSave: (List<DownloadedTrack>) -> Unit
): () -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<List<DownloadedTrack>>(emptyList()) }
    var requesting by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        requesting = false
        if (granted && pending.isNotEmpty()) onSave(pending)
        else Toast.makeText(context, strings.saveToDeviceFailed, Toast.LENGTH_LONG).show()
        pending = emptyList()
    }
    if (pending.isNotEmpty() && !requesting) {
        AlertDialog(
            onDismissRequest = { pending = emptyList() },
            title = { Text(strings.saveToDevice) },
            text = { Text(strings.formatTrackCount(pending.size) + "\n" + strings.value("downloadSkipDuplicates")) },
            confirmButton = {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                    ) {
                        requesting = true
                        permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        onSave(pending)
                        pending = emptyList()
                    }
                }) { Text(strings.saveToDevice) }
            },
            dismissButton = { TextButton(onClick = { pending = emptyList() }) { Text(strings.cancel) } }
        )
    }
    return {
        pending = selected.filter { it.sizeBytes > 0 && canSaveOfflineAudio(it.uri) }
        if (pending.isEmpty()) Toast.makeText(context, strings.saveToDeviceFailed, Toast.LENGTH_LONG).show()
    }
}
