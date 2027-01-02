package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.feature.assistant.DjShelf
import com.luc4n3x.levyra.feature.assistant.DjThread
import com.luc4n3x.levyra.feature.assistant.djExpiryOptions
import com.luc4n3x.levyra.feature.assistant.djStorageOptions
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun DjChatBar(
    temporary: Boolean,
    busy: Boolean,
    start: (Boolean) -> Unit,
    history: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip({ start(false) }, { Text("+ " + strings.value("djNewChat")) }, enabled = !busy)
        FilterChip(temporary, { start(!temporary) }, { Text(strings.value("djTemporary")) }, enabled = !busy)
        AssistChip(history, { Text(strings.value("insightsHistory")) }, enabled = !busy)
    }
    if (temporary) Text(strings.value("djTemporaryHint"), color = LevyraCyan)
}

@Composable
internal fun DjHistoryDialog(
    shelf: DjShelf,
    busy: Boolean,
    saving: Boolean,
    edit: ((DjShelf) -> DjShelf) -> Unit,
    resume: (String) -> Unit,
    settings: () -> Unit,
    close: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    var rename by remember { mutableStateOf<DjThread?>(null) }
    var deletion by remember { mutableStateOf<DjThread?>(null) }
    var policy by remember { mutableStateOf<DjShelf?>(null) }
    val today = LocalDate.now()
    val formatter = remember(strings.code) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag(strings.code))
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(strings.value("insightsHistory") + " · AI DJ") },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                item {
                    if (!saving) {
                        Text(strings.value("djRememberChat"))
                        TextButton(settings, enabled = !busy) { Text(strings.value("settings")) }
                    } else {
                        Text(strings.value("djExpiry"))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (days in djExpiryOptions) {
                                val label = when (days) {
                                    1 -> "24 h"
                                    7 -> strings.value("dnaPeriodWeek")
                                    30 -> strings.value("dnaPeriodMonth")
                                    else -> strings.value("dnaPeriodAll")
                                }
                                FilterChip(shelf.days == days, {
                                    if (days > 0 && shelf.chats.isNotEmpty()) policy = shelf.copy(days = days)
                                    else edit { it.copy(days = days) }
                                }, { Text(label) }, enabled = !busy)
                            }
                        }
                        Text(strings.value("storagePanel") + " · " + shelf.storedBytes + " B")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (size in djStorageOptions) {
                                FilterChip(shelf.limitKiB == size, {
                                    if (size * 1024 < shelf.storedBytes) policy = shelf.copy(limitKiB = size)
                                    else edit { it.copy(limitKiB = size) }
                                }, { Text("$size KiB") }, enabled = !busy)
                            }
                        }
                        Text(strings.value("djSpaceHint"))
                    }
                }
                if (saving && shelf.chats.isEmpty()) item { Text(strings.value("relayLibraryEmpty"), Modifier.padding(vertical = 16.dp)) }
                items(if (saving) shelf.chats else emptyList(), key = { it.id }) { chat ->
                    val day = Instant.ofEpochMilli(chat.updated).atZone(ZoneId.systemDefault()).toLocalDate()
                    val date = when (day) {
                        today -> strings.value("insightsToday")
                        today.minusDays(1) -> strings.value("insightsYesterday")
                        else -> formatter.format(day)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable(enabled = !busy) { resume(chat.id) }.padding(vertical = 14.dp)) {
                            Text(chat.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(date + " · " + chat.diary.turns.size)
                        }
                        IconButton({
                            edit { book -> book.copy(chats = book.chats.map {
                                if (it.id == chat.id) it.copy(pinned = !it.pinned) else it
                            }) }
                        }, enabled = !busy) {
                            Icon(Icons.Rounded.PushPin, (if (chat.pinned) strings.value("djUnpin") else strings.value("djPin")) +
                                " · " + chat.title, tint = if (chat.pinned) LevyraCyan else LevyraMuted)
                        }
                        IconButton({ rename = chat }, enabled = !busy) {
                            Icon(Icons.Rounded.Edit, strings.value("queueSpaceRename") + " · " + chat.title)
                        }
                        IconButton({ deletion = chat }, enabled = !busy) {
                            Icon(Icons.Rounded.Delete, strings.delete + " · " + chat.title)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text(strings.close) } }
    )
    rename?.let { chat ->
        var title by remember(chat.id) { mutableStateOf(chat.title) }
        AlertDialog(
            onDismissRequest = { rename = null },
            title = { Text(strings.value("queueSpaceRename")) },
            text = { OutlinedTextField(title, { title = it.take(60) }, singleLine = true) },
            confirmButton = {
                TextButton({
                    edit { book -> book.copy(chats = book.chats.map { if (it.id == chat.id) it.copy(title = title.trim()) else it }) }
                    rename = null
                }, enabled = title.isNotBlank() && !busy) { Text(strings.save) }
            },
            dismissButton = { TextButton({ rename = null }) { Text(strings.cancel) } }
        )
    }
    if (deletion != null || policy != null) {
        fun cancel() { deletion = null; policy = null }
        AlertDialog(
            onDismissRequest = { cancel() },
            title = { Text(strings.value("insightsHistory")) },
            text = { Text(deletion?.title ?: strings.value("djSpaceHint")) },
            confirmButton = {
                TextButton({
                    val target = deletion
                    val limits = policy
                    if (target != null) edit { it.remove(target.id) }
                    else if (limits != null) edit { it.copy(days = limits.days, limitKiB = limits.limitKiB) }
                    cancel()
                }, enabled = !busy) { Text(if (deletion != null) strings.delete else strings.save) }
            },
            dismissButton = { TextButton({ cancel() }) { Text(strings.cancel) } }
        )
    }
}
