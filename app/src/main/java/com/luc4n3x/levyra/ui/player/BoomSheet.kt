package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.luc4n3x.levyra.feature.audio.LevyraAudioOutputRepository
import com.luc4n3x.levyra.player.Boom
import com.luc4n3x.levyra.player.BoomProfile
import com.luc4n3x.levyra.player.boomFrequencies
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun BoomEntry() {
    val current by Boom.session.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current
    var open by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Button({ open = true }) { Text("BOOM · Sound DNA") }
        if (current.active != null) TextButton({ Boom.stop() }) { Text(strings.value("audioEfficiencyOff")) }
    }
    if (!open) return
    BoomDialog { open = false }
}

@Composable
internal fun BoomDialog(close: () -> Unit) {
    val current by Boom.session.collectAsStateWithLifecycle()
    val strings = LocalLevyraStrings.current
    val output = current.output
    if (output == null) {
        AlertDialog(
            onDismissRequest = { close() },
            title = { Text("BOOM") },
            text = { Text(strings.value("ambientNothingPlaying")) },
            confirmButton = { TextButton({ close() }) { Text(strings.value("close")) } }
        )
        return
    }
    val route by LevyraAudioOutputRepository.state.collectAsStateWithLifecycle()
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var draft by remember(output) { mutableStateOf(BoomProfile()) }
    var loaded by remember(output) { mutableStateOf(false) }
    var failed by remember(output) { mutableStateOf(false) }
    var busy by remember(output) { mutableStateOf(false) }
    var accepted by remember(output) { mutableStateOf(false) }
    var warning by remember(output) { mutableStateOf(false) }
    var bands by remember { mutableStateOf(false) }
    var guided by remember(output) { mutableStateOf(false) }
    var audition by remember(output) { mutableIntStateOf(-1) }
    val before = remember(output) { current.active }
    var committed by remember(output) { mutableStateOf(false) }
    LaunchedEffect(output) {
        draft = before ?: Boom.load(context, output)
        loaded = true
    }
    DisposableEffect(output) {
        onDispose {
            if (!committed && accepted) Boom.activate(output, before)
        }
    }
    fun update(profile: BoomProfile) {
        draft = profile
        if (accepted) Boom.activate(output, profile)
    }
    if (warning) {
        AlertDialog(
            onDismissRequest = { warning = false; guided = false; audition = -1 },
            title = { Text("BOOM · 200%") },
            text = { Text(strings.value("boomWarning")) },
            confirmButton = {
                Button(onClick = {
                    warning = false
                    accepted = true
                    if (!guided) update(if (audition >= 0) draft.copy(percent = 100) else draft)
                }) { Text(strings.value("autoEqApply")) }
            },
            dismissButton = { TextButton({ warning = false; audition = -1; guided = false }) { Text(strings.value("cancel")) } }
        )
        return
    }
    if (guided && accepted) {
        GuidedEqualizer(draft, { Boom.activate(output, it) }) {
            guided = false
            update(it)
        }
        return
    }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text("BOOM · " + route.active?.displayName.orEmpty()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!loaded) return@Column
                if (accepted || current.active != null) {
                    BoomMeter()
                    Button(onClick = {
                        committed = true
                        Boom.stop()
                        close()
                    }) { Text("BOOM · " + strings.value("audioEfficiencyOff")) }
                }
                if (!accepted) {
                    Text(strings.value("boomWarning"), style = MaterialTheme.typography.bodySmall)
                    Button({ warning = true }) { Text("BOOM · " + strings.value("autoEqApply")) }
                }
                BoomSlider(strings.value("volume"), draft.percent, 100..200, "%") { update(draft.copy(percent = it)) }
                FilterChip(draft.automatic, { update(draft.copy(automatic = !draft.automatic)) },
                    label = { Text(strings.value("audioEfficiencyAutomatic") + " · " + strings.value("volume")) })
                val labels = listOf(strings.value("bassBoost"), strings.value("voice"), "12 kHz", strings.value("audioSectionSpatial"))
                if (audition < 0) {
                    Button({
                        guided = true
                        if (!accepted) warning = true
                    }, enabled = !busy) { Text(strings.value("equalizer") + " · A/B · 5 × 4") }
                    TextButton({ audition = 0; if (!accepted) warning = true else update(draft.copy(percent = 100)) }) {
                        Text("Sound DNA · A/B")
                    }
                } else {
                    Text("Sound DNA  ${audition + 1}/4 · " + labels[audition], style = MaterialTheme.typography.titleMedium)
                    Row {
                        listOf(-1, 0, 1).forEach { side ->
                            TextButton({
                                update(when (audition) {
                                    0 -> draft.copy(bass = side * 3)
                                    1 -> draft.copy(voice = side * 3)
                                    2 -> draft.copy(air = side * 3)
                                    else -> draft.copy(width = side * 40)
                                })
                            }) { Text(when (side) { -1 -> "A −"; 1 -> "B +"; else -> "0" }) }
                        }
                    }
                    TextButton({ audition = if (audition < 3) audition + 1 else -1 }) {
                        Text(strings.value(if (audition == 3) "done" else "next"))
                    }
                }
                BoomSlider(labels[0], draft.bass, -3..3, " dB") { update(draft.copy(bass = it)) }
                BoomSlider(labels[1], draft.voice, -3..3, " dB") { update(draft.copy(voice = it)) }
                BoomSlider(labels[2], draft.air, -3..3, " dB") { update(draft.copy(air = it)) }
                BoomSlider(labels[3], draft.width, -50..50, "%") { update(draft.copy(width = it)) }
                BoomSlider("L ↔ R", draft.balance, -100..100, "") { update(draft.copy(balance = it)) }
                BoomSlider(strings.value("dynamics"), draft.compression, 0..100, "%") { update(draft.copy(compression = it)) }
                TextButton({ bands = !bands }) { Text(strings.value("equalizer") + " · 20 " + if (bands) "−" else "+") }
                if (bands) boomFrequencies.forEachIndexed { index, hz ->
                    BoomSlider("$hz Hz", draft.bands[index], -6..6, " dB") { value ->
                        update(draft.copy(bands = draft.bands.toMutableList().apply { set(index, value) }))
                    }
                }
                TextButton({ update(BoomProfile()) }) { Text(strings.value("audioResetEqualizer")) }
                if (failed) Text(strings.value("operationFailed"), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!accepted) warning = true else {
                        busy = true
                        val saved = draft
                        scope.launch {
                            if (Boom.save(context, output, saved)) {
                                committed = true
                                Boom.activate(output, saved)
                                close()
                            } else failed = true
                            busy = false
                        }
                    }
                },
                enabled = loaded && !busy
            ) { Text(strings.value(if (accepted) "save" else "autoEqApply")) }
        },
        dismissButton = { TextButton({ close() }, enabled = !busy) { Text(strings.value("cancel")) } }
    )
}

@Composable
private fun BoomMeter() {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var meter by remember { mutableStateOf("") }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val cut = (Boom.reduction * 100).roundToInt()
                meter = "${(Boom.gain * 100).roundToInt()}%  ·  " + if (cut > 0) "⚠ −$cut%" else "✓"
                delay(200)
            }
        }
    }
    Text(meter + " " + LocalLevyraStrings.current.value("truePeakLimiter"))
}

@Composable
private fun BoomSlider(label: String, value: Int, range: IntRange, suffix: String, change: (Int) -> Unit) {
    Text("$label · $value$suffix", style = MaterialTheme.typography.labelLarge)
    Slider(
        value = value.toFloat(),
        onValueChange = { change(it.roundToInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = if (range.last - range.first <= 12) range.last - range.first - 1 else 0,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }
    )
}
