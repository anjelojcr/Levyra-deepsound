package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.feature.assistant.AssistantAiProvider
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.forkInnovationsCopy
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText

@Composable
internal fun DjControls(
    provider: AssistantAiProvider,
    hasKey: Boolean,
    budget: Int,
    memory: Boolean,
    usage: String,
    busy: Boolean,
    choose: (AssistantAiProvider) -> Unit,
    configure: (Int, Boolean) -> Unit,
    save: (String) -> Unit,
    test: () -> Unit,
    delete: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    var key by remember(provider) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.value("djPrivacy"), color = LevyraMuted)
        AssistantAiProvider.entries.chunked(2).forEach { providers ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                providers.forEach { option ->
                    FilterChip(provider == option, { choose(option) }, {
                        Text(if (option == AssistantAiProvider.Offline) strings.value("offline") else option.name)
                    }, modifier = Modifier.weight(1f), enabled = !busy)
                }
            }
        }
        if (provider != AssistantAiProvider.Offline) {
            Text(provider.displayName, color = LevyraText)
            OutlinedTextField(
                key, { key = it.take(512) },
                modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                label = { Text(strings.forkInnovationsCopy().assistantApiKeyLabel) },
                placeholder = { Text(if (hasKey) "••••••••" else provider.name) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button({ save(key.trim()); key = "" }, enabled = !busy && key.isNotBlank()) { Text(strings.save) }
                if (hasKey) TextButton(delete, enabled = !busy) { Text(strings.delete) }
            }
            if (hasKey) TextButton(test, enabled = !busy && budget > 0 && key.isEmpty()) {
                Text(strings.value("networkTest") + " · " + provider.name)
            }
        }
        Text(strings.value("djBudget") + " · " + usage, color = LevyraText)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 1, 5, 10, 25).forEach { mb ->
                FilterChip(budget == mb, { configure(mb, memory) }, { Text("$mb MB") }, enabled = !busy)
            }
        }
        FilterChip(memory, { configure(budget, !memory) }, {
            Text(strings.value("djMemory") + " · " + strings.value(if (memory) "lyricsProviderEnabled" else "lyricsProviderDisabled"))
        }, enabled = !busy)
    }
}
