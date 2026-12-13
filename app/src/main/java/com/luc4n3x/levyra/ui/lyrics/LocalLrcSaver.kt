package com.luc4n3x.levyra.ui.lyrics

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.locallibrary.LOCAL_SIDECAR_LRC_PROVIDER
import com.luc4n3x.levyra.data.locallibrary.LocalSidecarLrcWriteResult
import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import com.luc4n3x.levyra.data.locallibrary.localMediaIdentityKey
import com.luc4n3x.levyra.data.locallibrary.saveLocalSidecarLrc
import com.luc4n3x.levyra.data.locallibrary.writeLocalLrcToUri
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.localLrcSaveCopy
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import kotlinx.coroutines.launch

internal data class LocalLrcSaverHandle(
    val available: Boolean,
    val label: String,
    val onSave: () -> Unit
)

@Composable
internal fun rememberLocalLrcSaver(state: LevyraUiState): LocalLrcSaverHandle {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = strings.localLrcSaveCopy()
    val scope = rememberCoroutineScope()
    var pendingPickerName by remember { mutableStateOf("") }
    var pendingPickerContent by remember { mutableStateOf<String?>(null) }

    val createLrcLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val content = pendingPickerContent
        val fileName = pendingPickerName.ifBlank { "lyrics.lrc" }
        pendingPickerContent = null
        pendingPickerName = ""
        if (uri == null || content.isNullOrBlank()) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = writeLocalLrcToUri(context, uri, content)
            val message = if (saved) copy.formatSaved(fileName) else copy.failedMessage
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val track = state.currentTrack
    val isLocalTrack = track != null && (isLocalPlaybackUri(track.streamUrl) || localMediaIdentityKey(track) != null)
    val available = isLocalTrack &&
        state.lyrics.isNotEmpty() &&
        state.lyricsProvider != LOCAL_SIDECAR_LRC_PROVIDER

    return LocalLrcSaverHandle(
        available = available,
        label = copy.actionLabel,
        onSave = {
            if (!available || track == null) return@LocalLrcSaverHandle
            scope.launch {
                val dao = LevyraDatabase.get(context).localMediaDao()
                when (val result = saveLocalSidecarLrc(context, dao, track, state.lyrics, state.lyricsSynced)) {
                    is LocalSidecarLrcWriteResult.Saved ->
                        Toast.makeText(context, copy.formatSaved(result.fileName), Toast.LENGTH_SHORT).show()
                    is LocalSidecarLrcWriteResult.NeedsPicker -> {
                        pendingPickerName = result.suggestedFileName
                        pendingPickerContent = result.content
                        createLrcLauncher.launch(result.suggestedFileName)
                    }
                    else ->
                        Toast.makeText(context, copy.failedMessage, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )
}
