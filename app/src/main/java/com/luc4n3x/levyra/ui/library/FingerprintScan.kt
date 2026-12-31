package com.luc4n3x.levyra.ui.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.TwinScan
import com.luc4n3x.levyra.player.scanAudioTwins
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
internal fun FingerprintScan(tracks: List<Track>) {
    val strings = LocalLevyraStrings.current
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var running by remember(tracks) { mutableStateOf(false) }
    var report by remember(tracks) { mutableStateOf<TwinScan?>(null) }
    var failed by remember(tracks) { mutableStateOf(false) }
    TextButton({ running = !running }) {
        Text(if (running) strings.value("cancel") else strings.value("audioFingerprint"))
    }
    LaunchedEffect(running, tracks, lifecycle) {
        if (!running) return@LaunchedEffect
        failed = false
        report = null
        val stop = launch {
            lifecycle.currentStateFlow.first { !it.isAtLeast(Lifecycle.State.STARTED) }
            running = false
        }
        try {
            scanAudioTwins(context, tracks) { report = it }
            running = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
            running = false
        } finally {
            stop.cancel()
        }
    }
    if (failed) Text(strings.value("localScanFailed"))
    report?.let { scan ->
        Text(strings.value("doctorDuplicatesTitle") + " · ${scan.pairs.size}   (${scan.checked}/${scan.total})")
        if (scan.unreadable > 0) Text(strings.value("unreadableAudio") + " · " + scan.unreadable)
        scan.pairs.forEach { match ->
            Text("${match.first.title} · ${match.first.artist}  ≈ ${match.firstKbps ?: "?"} kbps", style = MaterialTheme.typography.labelLarge)
            Text("${match.second.title} · ${match.second.artist}  ≈ ${match.secondKbps ?: "?"} kbps", style = MaterialTheme.typography.bodySmall)
        }
    }
}
