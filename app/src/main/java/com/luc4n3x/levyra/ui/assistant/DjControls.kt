package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import com.luc4n3x.levyra.feature.assistant.DjOptions
import com.luc4n3x.levyra.feature.assistant.acceptsModel
import com.luc4n3x.levyra.feature.assistant.defaultModel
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
    options: DjOptions,
    change: (DjOptions) -> Unit,
    model: String,
    models: List<String>,
    refresh: () -> Unit,
    use: (String) -> Unit,
    online: Boolean,
    choose: (AssistantAiProvider) -> Unit,
    configure: (Int, Boolean) -> Unit,
    save: (String) -> Unit,
    test: () -> Unit,
    delete: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    var key by remember(provider) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DjToggle(strings.value("djLearn"), options.learn, busy) { change(options.copy(learn = it)) }
        DjToggle(strings.value("djSurroundings"), options.surroundings, busy) { change(options.copy(surroundings = it)) }
        DjToggle(strings.value("djAnnounce"), options.announce, busy) { change(options.copy(announce = it)) }
        DjToggle(strings.value("djMemory"), memory, busy) { configure(budget, it) }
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
            Text(strings.value("djPrivacy"), color = LevyraMuted)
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
            DjModelPicker(provider, model, models, busy, online && key.isBlank(), refresh, use)
            if (hasKey) TextButton(test, enabled = !busy && online && key.isEmpty()) {
                Text(strings.value("networkTest") + " · " + provider.name)
            }
            Text(strings.value("djBudget") + " · " + usage, color = LevyraText)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 1, 5, 10, 25).forEach { mb ->
                    FilterChip(budget == mb, { configure(mb, memory) }, { Text("$mb MB") }, enabled = !busy)
                }
            }
        }
    }
}

@Composable
private fun DjToggle(label: String, checked: Boolean, busy: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, enabled = !busy, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(label, Modifier.weight(1f), color = LevyraText)
        Switch(checked, onCheckedChange = null, enabled = !busy)
    }
}

@Composable
private fun DjModelPicker(
    provider: AssistantAiProvider,
    model: String,
    models: List<String>,
    busy: Boolean,
    online: Boolean,
    refresh: () -> Unit,
    use: (String) -> Unit
) {
    val strings = LocalLevyraStrings.current
    var query by remember(provider, model) { mutableStateOf("") }
    val matches = remember(models, query) {
        models.asSequence().filter { it.contains(query.trim(), ignoreCase = true) }.take(8).toList()
    }
    Text(strings.value("djModel") + " · " + model, color = LevyraText)
    OutlinedTextField(
        query, { query = it.take(160) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
        label = { Text(strings.value("search") + " / ID") }
    )
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton(refresh, enabled = online && !busy) { Text(strings.value("update")) }
        TextButton({ use(query.trim()); query = "" }, enabled = !busy && provider.acceptsModel(query.trim())) {
            Text(strings.save)
        }
        TextButton({ use(provider.defaultModel) }, enabled = !busy && model != provider.defaultModel) {
            Text(strings.value("playerDeckDefaultBadge"))
        }
    }
    matches.forEach { id ->
        FilterChip(model == id, { use(id); query = "" }, { Text(id) }, enabled = !busy)
    }
}
