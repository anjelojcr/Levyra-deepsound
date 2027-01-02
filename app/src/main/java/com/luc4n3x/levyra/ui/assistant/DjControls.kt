package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import com.luc4n3x.levyra.feature.assistant.DjOptions
import com.luc4n3x.levyra.feature.assistant.DjCloudOptions
import com.luc4n3x.levyra.feature.assistant.DjModel
import com.luc4n3x.levyra.feature.assistant.DjLocalModel
import com.luc4n3x.levyra.feature.assistant.DJ_MODEL_NAME
import com.luc4n3x.levyra.feature.assistant.DJ_MODEL_BYTES
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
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
internal fun DjLocalPanel(
    state: DjLocalModel.State,
    offline: Boolean,
    busy: Boolean,
    progress: Int?,
    selectOffline: () -> Unit,
    download: () -> Unit,
    toggle: (Boolean) -> Unit,
    remove: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    val title = strings.value("djLocalChat")
    val size = "${DJ_MODEL_BYTES / 1_000_000} MB"
    val installed = state != DjLocalModel.State.Missing
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (installed && offline) {
            DjToggle(title, state == DjLocalModel.State.Active, busy, toggle)
        } else Text(title, color = LevyraText)
        Text("$DJ_MODEL_NAME · $size + " + strings.value("storageCache") + " ≈ 340 MB", color = LevyraMuted)
        Text(strings.value("djLocalHelp"), color = LevyraMuted)
        when {
            !offline -> TextButton(selectOffline, enabled = !busy) { Text(strings.value("offline")) }
            !installed && LocalModePolicy.isEnabled() -> Text(strings.value("djLocalNetwork"), color = LevyraMuted)
            !installed -> Button(download, enabled = !busy) {
                Text(strings.value("download") + " · " + (progress?.let { "$it%" } ?: size))
            }
        }
        if (installed) TextButton(remove, enabled = !busy) {
            Text(strings.value("remove") + " · " + DJ_MODEL_NAME + " · " + size)
        }
    }
}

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
    models: List<DjModel>,
    cloud: DjCloudOptions,
    saveCloud: (DjCloudOptions) -> Unit,
    providersWithKeys: Set<AssistantAiProvider>,
    refresh: () -> Unit,
    use: (String) -> Unit,
    online: Boolean,
    choose: (AssistantAiProvider) -> Unit,
    configure: (Int, Boolean) -> Unit,
    save: (String) -> Unit,
    test: (String) -> Unit,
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
            DjToggle(strings.value("djAutoModels"), cloud.autoLoad, busy) { saveCloud(cloud.copy(autoLoad = it)) }
            DjToggle("Chat · " + strings.value("insightsHistory") + " (3) → " + provider.name, cloud.conversation, busy) {
                saveCloud(cloud.copy(conversation = it))
            }
            DjModelPicker(provider, model, models, cloud, saveCloud, busy, online && key.isBlank(), refresh, use, test)
            val backups = providersWithKeys - provider
            if (backups.isNotEmpty() || cloud.backup != AssistantAiProvider.Offline) {
                Text(strings.value("djSendBackup"), color = LevyraMuted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (backup in listOf(AssistantAiProvider.Offline) + backups) {
                        FilterChip(cloud.backup == backup, { saveCloud(cloud.copy(backup = backup)) }, {
                            Text(if (backup == AssistantAiProvider.Offline) strings.value("lyricsProviderDisabled") else backup.name)
                        }, enabled = !busy)
                    }
                }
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
internal fun DjToggle(label: String, checked: Boolean, busy: Boolean, onChange: (Boolean) -> Unit) {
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
    models: List<DjModel>,
    cloud: DjCloudOptions,
    saveCloud: (DjCloudOptions) -> Unit,
    busy: Boolean,
    online: Boolean,
    refresh: () -> Unit,
    use: (String) -> Unit,
    test: (String) -> Unit
) {
    val strings = LocalLevyraStrings.current
    var chat by remember(provider) { mutableStateOf(false) }
    var onlyFree by remember(provider) { mutableStateOf(false) }
    var onlyStars by remember(provider) { mutableStateOf(false) }
    val selected = if (chat) cloud.chat.ifBlank { model } else model
    var query by remember(provider, selected, chat) { mutableStateOf("") }
    val matches = remember(models, query, cloud.favorites, onlyFree, onlyStars) {
        val all = models + cloud.favorites.filter { id -> models.none { it.id == id } }.map { DjModel(it) }
        all.asSequence().filter { it.id.contains(query.trim(), ignoreCase = true) }
            .filter { !onlyFree || it.rate?.free == true }
            .filter { !onlyStars || it.id in cloud.favorites }
            .sortedByDescending { it.id in cloud.favorites }.take(8).toList()
    }
    fun choose(id: String) {
        if (chat) saveCloud(cloud.copy(chat = id)) else use(id)
        query = ""
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!chat, { chat = false }, { Text("Mix Studio") }, enabled = !busy)
        FilterChip(chat, { chat = true }, { Text("Chat") }, enabled = !busy)
    }
    Text(strings.value("djModel") + " · " + selected, color = LevyraText)
    if (selected in cloud.tested) Text(strings.value("networkTestSuccess"), color = LevyraText)
    OutlinedTextField(
        query, { query = it.take(160) }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
        label = { Text(strings.value("search") + " / ID") }
    )
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton(refresh, enabled = online && !busy) { Text(strings.value("update")) }
        TextButton({ choose(query.trim()) }, enabled = !busy && provider.acceptsModel(query.trim())) { Text(strings.save) }
        TextButton({ choose(if (chat) "" else provider.defaultModel) },
            enabled = !busy && if (chat) cloud.chat.isNotEmpty() else model != provider.defaultModel) {
            Text(strings.value("playerDeckDefaultBadge"))
        }
    }
    val starred = selected in cloud.favorites
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(starred, {
            val stars = if (starred) cloud.favorites - selected else cloud.favorites + selected
            saveCloud(cloud.copy(favorites = stars))
        }, { Text(strings.value(if (starred) "removeFromFavorites" else "addToFavorites")) },
            enabled = !busy && selected.isNotBlank() && (starred || cloud.favorites.size < 50))
        FilterChip(onlyStars, { onlyStars = !onlyStars }, { Text(strings.value("favorites")) })
        if (onlyFree || models.any { it.rate?.free == true }) {
            FilterChip(onlyFree, { onlyFree = !onlyFree }, { Text("0 USD") })
        }
    }
    if (matches.isEmpty() && (onlyStars || onlyFree || query.isNotBlank())) {
        Text(strings.value("recognitionNoMatch"), color = LevyraMuted)
    }
    for (entry in matches) {
        FilterChip(selected == entry.id, { choose(entry.id) }, {
            Text(buildString {
                if (entry.id in cloud.favorites) append("★ ")
                append(entry.id)
                if (entry.rate?.free == true) append(" · 0 USD")
                if (entry.id in cloud.tested) append(" ✓")
            })
        }, enabled = !busy)
    }
    TextButton({ test(selected) }, enabled = !busy && online) {
        Text(strings.value("networkTest") + " · " + provider.name)
    }
}
