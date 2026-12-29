package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.core.localmusic.LocalFolder
import com.luc4n3x.levyra.desktop.core.localmusic.LocalTrack
import com.luc4n3x.levyra.desktop.core.localmusic.deleteLocalAudioFile
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun rememberLocalFileDeleteHandler(folders: List<LocalFolder>, onRescan: (Boolean) -> Unit): (LocalTrack) -> Unit {
    val language = LocalStrings.current.languageCode
    val strings = remember(language) { LevyraStrings.forCode(language) }
    val currentRescan by rememberUpdatedState(onRescan)
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<LocalTrack?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    pending?.let { track ->
        AlertDialog(
            onDismissRequest = { if (!busy) pending = null },
            title = { Text(strings.localDeleteFile) },
            text = { Text(track.path + "\n\n" + (if (failed) strings.localDeleteFailed else strings.localDeleteWarning)) },
            confirmButton = {
                if (!failed) TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { deleteLocalAudioFile(track, folders) }
                            pending = null
                            currentRescan(false)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { pending = null }) { Text(strings.cancel) }
            }
        )
    }
    return remember {
        { track -> if (pending == null) { pending = track; failed = false } }
    }
}
