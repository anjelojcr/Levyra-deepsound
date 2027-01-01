package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.luc4n3x.levyra.player.BoomProfile
import com.luc4n3x.levyra.player.boomFrequencies
import com.luc4n3x.levyra.player.guidedBands
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings

@Composable
internal fun GuidedEqualizer(
    initial: BoomProfile,
    preview: (BoomProfile) -> Unit,
    finish: (BoomProfile) -> Unit
) {
    val strings = LocalLevyraStrings.current
    var step by remember(initial) { mutableIntStateOf(0) }
    var choices by remember(initial) { mutableStateOf(List(5) { 0 }) }
    val profile = remember(initial, choices) { initial.guidedBands(choices) }
    LaunchedEffect(profile) { preview(profile.copy(percent = 100, automatic = false)) }
    AlertDialog(
        onDismissRequest = { finish(initial) },
        title = { Text("Sound DNA · ${step + 1}/5") },
        text = {
            Column {
                Text(strings.value("djCompare"))
                Text("${boomFrequencies[step * 4]} – ${boomFrequencies[step * 4 + 3]} Hz")
                Row {
                    for (delta in listOf(-2, 0, 2)) {
                        FilterChip(choices[step] == delta, {
                            choices = choices.toMutableList().apply { set(step, delta) }
                        }, { Text(when (delta) { -2 -> "A −2"; 2 -> "B +2"; else -> "0 dB" }) })
                    }
                }
                Text(choices.joinToString("  ·  ") { if (it > 0) "+$it" else "$it" } + " dB")
            }
        },
        confirmButton = {
            Button({ if (step == 4) finish(profile) else step++ }) {
                Text(if (step == 4) strings.value("done") + " · ${initial.percent}%" else strings.value("next"))
            }
        },
        dismissButton = { TextButton({ finish(initial) }) { Text(strings.value("cancel")) } }
    )
}
