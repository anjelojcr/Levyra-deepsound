package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.feature.assistant.DJ_TASTE_LIMIT
import com.luc4n3x.levyra.feature.assistant.DjDiary
import com.luc4n3x.levyra.feature.assistant.DjLength
import com.luc4n3x.levyra.feature.assistant.DjLocalOptions
import com.luc4n3x.levyra.feature.assistant.DjReport
import com.luc4n3x.levyra.feature.assistant.DjSize
import com.luc4n3x.levyra.feature.assistant.MIB
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText

@Composable
internal fun DjLocalPanel(
    settings: DjLocalOptions,
    report: DjReport?,
    diary: DjDiary,
    hasHistory: Boolean,
    offline: Boolean,
    busy: Boolean,
    progress: Int?,
    selectOffline: () -> Unit,
    refresh: () -> Unit,
    download: (DjSize) -> Unit,
    cancel: () -> Unit,
    change: ((DjLocalOptions) -> DjLocalOptions) -> Unit,
    save: (DjDiary) -> Unit,
    remove: (DjSize) -> Unit
) {
    val strings = LocalLevyraStrings.current
    val title = strings.value("djLocalChat")
    var preview by remember(settings.selected) { mutableStateOf(settings.selected) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var taste by remember(diary.taste) { mutableStateOf(diary.taste) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = LevyraText)
        Text(strings.value("djLocalHelp"), color = LevyraMuted)
        if (!offline) {
            TextButton(selectOffline, enabled = !busy) { Text(strings.value("offline")) }
            return@Column
        }
        if (report == null) return@Column
        val device = report.hardware
        val suggested = device.recommend(report.installed, report.firstMs)
        val installed = preview in report.installed
        val active = settings.active && settings.selected == preview
        val space = device.storage >= preview.downloadReserve
        val size = "${preview.bytes / 1_000_000} MB"
        val capable = device.total >= preview.minimumRam * MIB
        val ready = device.ready && device.fits(preview)
        Text("${device.processor} · CPU ×${device.cores} · GLES ${device.graphics shr 16} · " +
            "RAM ${device.available / MIB}/${device.total / MIB} MiB", color = LevyraMuted)
        Text(strings.value("storagePanel") + " · ${device.storage / 1_000_000} MB" +
            (if (device.battery >= 0) " · 🔋 ${device.battery}%" else "") +
            (if (device.thermal >= 0) " · 🌡 ${device.thermal}/6" else ""), color = LevyraMuted)
        Text(strings.value("djSuggested") + " · " + suggested.label, color = LevyraText)
        TextButton(refresh, enabled = !busy) { Text(strings.value("update")) }
        for (entry in DjSize.entries) {
            FilterChip(
                selected = preview == entry,
                onClick = { preview = entry },
                enabled = !busy,
                label = {
                    Text(entry.label + " · ${entry.bytes / 1_000_000} MB" +
                        (if (entry in report.installed) " ✓" else "") +
                        (if (entry == settings.selected && settings.active) " · " + strings.value("djLocalChat") else ""))
                }
            )
        }
        Text("RAM ≥ ${preview.freeRam}/${preview.minimumRam} MiB · " +
            strings.value("storageCache") + " ≈ $size", color = LevyraMuted)
        val first = report.firstMs[preview] ?: 0
        if (first > 0) Text(strings.value("djFirstReply") + " · $first ms", color = LevyraMuted)
        if (!ready) Text(strings.value("djLocalLimit"), color = LevyraMuted)
        when {
            progress != null -> TextButton(cancel) { Text(strings.value("cancelDownload") + " · $progress%") }
            installed -> {
                DjToggle(title + " · " + preview.label, active, busy || !active && !ready) { enabled ->
                    change { it.copy(selected = preview, active = enabled) }
                }
                TextButton({ confirm = "remove" }, enabled = !busy) {
                    Text(strings.value("remove") + " · " + preview.label + " · " + size)
                }
            }
            LocalModePolicy.isEnabled() -> Text(strings.value("djLocalNetwork"), color = LevyraMuted)
            else -> {
                Text(strings.value("storagePanel") + " ≥ ${preview.downloadReserve / 1_000_000 + 1} MB", color = LevyraMuted)
                Button({ download(preview) }, enabled = !busy && capable && space && ready) {
                    Text(strings.value("download") + " · " + size)
                }
            }
        }
        if (preview == DjSize.Medium) {
            DjToggle(strings.value("djThinking"), settings.think, busy) { enabled ->
                change { it.copy(think = enabled) }
            }
        } else if (preview.thinking(false)) Text(strings.value("djThinking") + " ✓", color = LevyraMuted)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (length in DjLength.entries) {
                FilterChip(settings.length == length, { change { it.copy(length = length) } },
                    label = { Text(strings.value(length.key)) }, enabled = !busy)
            }
        }
        DjToggle(strings.value("djRememberChat"), settings.remember, busy) { enabled ->
            if (enabled || !hasHistory && diary == DjDiary()) change { it.copy(remember = enabled) } else confirm = "disable"
        }
        if (settings.remember) {
            OutlinedTextField(taste, { taste = it.take(DJ_TASTE_LIMIT) }, Modifier.fillMaxWidth(),
                enabled = !busy, maxLines = 3, label = { Text(strings.value("djTaste")) })
            if (taste != diary.taste) TextButton({ save(diary.copy(taste = taste.trim())) }, enabled = !busy) {
                Text(strings.value("save"))
            }
        }
        if (diary.turns.isNotEmpty()) TextButton({ confirm = "clear" }, enabled = !busy) {
            Text(strings.value("clear") + " · " + strings.value("djConversation"))
        }
    }
    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(strings.value(if (action == "remove") "remove" else "clear")) },
            text = { Text(when (action) {
                "remove" -> preview.label
                "disable" -> strings.value("insightsHistory") + " · " + strings.value("djTaste")
                else -> strings.value("djConversation")
            }) },
            confirmButton = {
                TextButton({
                    confirm = null
                    when (action) {
                        "remove" -> remove(preview)
                        "disable" -> change { it.copy(remember = false) }
                        else -> save(DjDiary(taste = diary.taste))
                    }
                }, enabled = !busy) { Text(strings.value(if (action == "remove") "remove" else "clear")) }
            },
            dismissButton = { TextButton({ confirm = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
internal fun DjRecentTurns(diary: DjDiary, current: Pair<String, String>?) {
    val strings = LocalLevyraStrings.current
    var open by remember { mutableStateOf(false) }
    val history = if (current != null && diary.turns.lastOrNull() == current) diary.turns.dropLast(1) else diary.turns
    if (history.isEmpty()) return
    TextButton({ open = !open }) {
        Text(strings.value("djConversation") + " · ${history.size} " + if (open) "▴" else "▾")
    }
    if (open) for ((prompt, answer) in history) {
        Text(prompt, color = LevyraText)
        Text(answer, color = LevyraMuted)
    }
}
