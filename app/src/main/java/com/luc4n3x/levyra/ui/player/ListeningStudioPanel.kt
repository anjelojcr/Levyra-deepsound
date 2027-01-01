package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.luc4n3x.levyra.domain.ListeningStudio
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.domain.StudioOptions
import com.luc4n3x.levyra.domain.TransportKey
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import java.time.LocalTime
import kotlinx.coroutines.delay

@Composable
internal fun rememberStudioNight(options: StudioOptions): Boolean {
    if (StudioFeature.Clock !in options) return false
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(options.darkAt(LocalTime.now().hour), lifecycle, options) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = LocalTime.now()
                value = options.darkAt(now.hour)
                delay((3600L - now.toSecondOfDay() % 3600) * 1000)
            }
        }
    }.value
}

@Composable
internal fun StudioEntry() {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("Studio 4.0") }
    if (open) StudioDialog { open = false }
}

internal fun studioFeatureLabel(
    feature: StudioFeature,
    strings: com.luc4n3x.levyra.ui.i18n.LevyraStrings
): String = when (feature) {
    StudioFeature.Analysis -> strings.value("waveform") + " · BPM"
    StudioFeature.AutoDj -> "AutoMix · DJ"
    StudioFeature.SmartEq -> strings.value("equalizer") + " · Auto"
    StudioFeature.Normalize -> strings.value("normalizationShort")
    StudioFeature.PeakGuard -> strings.value("truePeakLimiter")
    StudioFeature.Reactive -> strings.value("playerBackgroundReactiveAura")
    StudioFeature.Cinema -> strings.value("lyricsStyleCinematic")
    StudioFeature.Black -> "AMOLED · " + strings.value("pureBlack")
    StudioFeature.Clock -> strings.value("theme") + " · " + strings.value("daypartNight")
    StudioFeature.Travel -> strings.value("travelMode")
    StudioFeature.Predict -> strings.value("predictivePreload")
    StudioFeature.Stage -> "Live 3D · " + strings.value("driveMode")
    StudioFeature.Floating -> strings.value("floatingPlayer")
    StudioFeature.InvertSwipe -> "Live · ⇆ " + strings.value("advancedGestures")
    StudioFeature.Stability -> strings.value("adaptiveLocalPlayback") + " · Wi-Fi"
    StudioFeature.MatchLocal -> strings.value("localMatch")
}

@Composable
internal fun StudioDialog(focus: StudioFeature? = null, title: String = "Studio 4.0", onClose: () -> Unit) {
    val strings = LocalLevyraStrings.current
    val saved by ListeningStudio.options.collectAsStateWithLifecycle()
    var draft by remember(saved) { mutableStateOf(saved) }
    val original by ListeningStudio.original.collectAsStateWithLifecycle()
    DisposableEffect(Unit) { onDispose { ListeningStudio.original.value = false } }
    AlertDialog(
        onDismissRequest = { onClose() },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(strings.value("djSwitchHelp"), style = MaterialTheme.typography.bodyMedium)
                if (focus == null) {
                    BoomEntry()
                    DownloadScheduleEntry()
                }
                if (focus == null && saved.enabled.any { it == StudioFeature.SmartEq || it == StudioFeature.Normalize || it == StudioFeature.PeakGuard }) {
                    TextButton(onClick = { ListeningStudio.original.value = !original }) {
                        Text(if (original) "A ● / B ○ Studio" else "A ○ / B ● Studio")
                    }
                }
                (focus?.let { listOf(it) } ?: StudioFeature.entries).forEach { feature ->
                    val label = studioFeatureLabel(feature, strings)
                    val active = feature in draft
                    Row(
                        Modifier.fillMaxWidth().toggleable(active, role = Role.Switch) {
                            draft = draft.copy(enabled = if (it) draft.enabled + feature else draft.enabled - feature)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            Text(strings.value(if (active) "lyricsProviderEnabled" else "lyricsProviderDisabled"),
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            Text(studioExplanation(feature, strings), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(active, onCheckedChange = null)
                    }
                    if (feature == StudioFeature.Clock && active) {
                        Row {
                            TextButton(onClick = { draft = draft.copy(nightHour = (draft.nightHour + 1) % 24) }) {
                                Text(strings.value("daypartNight") + " " + draft.nightHour + ":00")
                            }
                            TextButton(onClick = { draft = draft.copy(dayHour = (draft.dayHour + 1) % 24) }) {
                                Text(strings.value("daypartMorning") + " " + draft.dayHour + ":00")
                            }
                        }
                    }
                }
                if (focus != null) return@Column
                Text(strings.value("playerDeck"), style = MaterialTheme.typography.titleMedium)
                draft.controls.forEachIndexed { index, key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.value(key.name.lowercase()), Modifier.weight(1f))
                        if (key != TransportKey.Play) {
                            Checkbox(key !in draft.hidden, {
                                draft = draft.copy(hidden = if (it) draft.hidden - key else draft.hidden + key)
                            })
                        }
                        TextButton({ draft = draft.move(index, -1) }, enabled = index > 0) { Text("↑") }
                        TextButton({ draft = draft.move(index, 1) }, enabled = index < draft.controls.lastIndex) { Text("↓") }
                    }
                }
                val runtime = Runtime.getRuntime()
                val used = (runtime.totalMemory() - runtime.freeMemory()) / 1048576
                Text("RAM · JVM $used / ${runtime.maxMemory() / 1048576} MiB")
                Text("RAM · NDK ${android.os.Debug.getNativeHeapAllocatedSize() / 1048576} MiB")
            }
        },
        confirmButton = {
            TextButton(
                onClick = { ListeningStudio.save(draft); onClose() },
                enabled = StudioFeature.Clock !in draft || draft.dayHour != draft.nightHour
            ) { Text(strings.value("save")) }
        },
        dismissButton = { TextButton({ onClose() }) { Text(strings.value("cancel")) } }
    )
}

private fun studioExplanation(
    feature: StudioFeature,
    strings: com.luc4n3x.levyra.ui.i18n.LevyraStrings
): String = with(strings) {
    when (feature) {
        StudioFeature.Analysis -> value("navDevice") + " · " + value("waveform") + " · " + value("djCurve")
        StudioFeature.AutoDj -> value("crossfade") + " · BPM"
        StudioFeature.SmartEq -> value("equalizerSubtitle")
        StudioFeature.Normalize -> value("replayGain")
        StudioFeature.PeakGuard -> value("truePeakLimiterSubtitle")
        StudioFeature.Reactive -> value("playerBackground") + " · " + value("reactiveAuraIntensity")
        StudioFeature.Cinema -> value("lyricsStyleCinematicDesc")
        StudioFeature.Black -> value("pureBlackSubtitle")
        StudioFeature.Clock -> value("daypartMorning") + " / " + value("daypartNight")
        StudioFeature.Travel -> value("smartPowerSaving") + " · RAM"
        StudioFeature.Predict -> value("next") + " · " + value("preloadWifiOnlyTitle")
        StudioFeature.Stage -> value("player") + " · Live 3D"
        StudioFeature.Floating -> value("player") + " · " + value("floatingPlayer")
        StudioFeature.InvertSwipe -> value("playerGestureHorizontalSwipeSubtitle") + " ⇆"
        StudioFeature.Stability -> value("adaptiveLocalPlaybackSummary")
        StudioFeature.MatchLocal -> value("adaptiveLocalPlaybackSummary")
    }
}
