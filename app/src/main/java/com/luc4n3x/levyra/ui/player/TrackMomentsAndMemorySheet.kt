package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.data.MAX_MEMORY_NOTE_CHARS
import com.luc4n3x.levyra.data.MAX_MOMENT_LABEL_CHARS
import com.luc4n3x.levyra.data.MIN_LOOP_SPAN_MS
import com.luc4n3x.levyra.data.MusicMemoryNote
import com.luc4n3x.levyra.data.TrackMoment
import com.luc4n3x.levyra.data.formatMomentTimestamp
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.forkInnovationsCopy
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraPanelSoft
import com.luc4n3x.levyra.ui.theme.LevyraText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackMomentsAndMemorySheet(
    track: Track,
    positionMs: Long,
    moments: List<TrackMoment>,
    activeLoopMomentId: String?,
    existingNote: MusicMemoryNote?,
    onAddMoment: (label: String, startMs: Long, endMs: Long?) -> Unit,
    onJumpMoment: (TrackMoment) -> Unit,
    onToggleLoopMoment: (TrackMoment) -> Unit,
    onDeleteMoment: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    val copy = strings.forkInnovationsCopy()
    var pendingStartMs by remember(track.id) { mutableStateOf<Long?>(null) }
    var momentLabel by remember(track.id) { mutableStateOf("") }
    var noteDraft by remember(track.id, existingNote?.note) { mutableStateOf(existingNote?.note.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LevyraPanel
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = copy.momentsTitle,
                color = LevyraText,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "${track.title} · ${formatMomentTimestamp(positionMs)}",
                color = LevyraMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            OutlinedTextField(
                value = momentLabel,
                onValueChange = { momentLabel = it.take(MAX_MOMENT_LABEL_CHARS) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(copy.momentLabelHint) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pendingStartMs == null) {
                    FilledTonalButton(
                        onClick = { pendingStartMs = positionMs.coerceAtLeast(0L) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(copy.markLoopStart, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = {
                            onAddMoment(momentLabel, positionMs.coerceAtLeast(0L), null)
                            momentLabel = ""
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(copy.saveMomentNow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    val start = pendingStartMs ?: 0L
                    val canClose = positionMs >= start + MIN_LOOP_SPAN_MS
                    Button(
                        onClick = {
                            val end = if (canClose) positionMs else start + 10_000L
                            onAddMoment(momentLabel, start, end)
                            pendingStartMs = null
                            momentLabel = ""
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            "${copy.markLoopEnd} (${formatMomentTimestamp(start)} → ${formatMomentTimestamp(if (canClose) positionMs else start + 10_000L)})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { pendingStartMs = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (moments.isEmpty()) {
                Text(copy.momentsEmpty, color = LevyraMuted, fontSize = 13.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    moments.forEach { moment ->
                        val loopActive = moment.id == activeLoopMomentId
                        Surface(
                            color = if (loopActive) LevyraCyan.copy(alpha = 0.14f) else LevyraPanelSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (loopActive) LevyraCyan.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.08f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJumpMoment(moment) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = LevyraCyan)
                                Column(modifier = Modifier.weight(1f)) {
                                    val timeRange = if (moment.endMs != null) {
                                        "${formatMomentTimestamp(moment.startMs)} – ${formatMomentTimestamp(moment.endMs)}"
                                    } else {
                                        formatMomentTimestamp(moment.startMs)
                                    }
                                    Text(
                                        text = moment.label.ifBlank { timeRange },
                                        color = LevyraText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (moment.label.isNotBlank()) {
                                        Text(text = timeRange, color = LevyraMuted, fontSize = 12.sp)
                                    }
                                }
                                if (moment.isLoopable) {
                                    IconButton(onClick = { onToggleLoopMoment(moment) }) {
                                        Icon(
                                            Icons.Rounded.Repeat,
                                            contentDescription = copy.toggleAbLoop,
                                            tint = if (loopActive) LevyraCyan else LevyraMuted
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteMoment(moment.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = strings.delete,
                                        tint = LevyraMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.EditNote, contentDescription = null, tint = LevyraCyan)
                Text(
                    text = copy.memoryTitle,
                    color = LevyraText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it.take(MAX_MEMORY_NOTE_CHARS) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                placeholder = { Text(copy.memoryHint) }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingNote != null) {
                    OutlinedButton(
                        onClick = {
                            noteDraft = ""
                            onSaveNote("")
                        },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(strings.delete)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Button(
                    onClick = { onSaveNote(noteDraft) },
                    enabled = noteDraft.trim() != existingNote?.note.orEmpty(),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(strings.save, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.heightIn(min = 12.dp))
        }
    }
}

@Composable
internal fun ActiveLoopAndMemoryStrip(
    activeLoop: TrackMoment?,
    memoryNote: MusicMemoryNote?,
    onClearLoop: () -> Unit,
    onOpenSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeLoop == null && memoryNote == null) return
    val copy = LocalLevyraStrings.current.forkInnovationsCopy()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (activeLoop != null && activeLoop.endMs != null) {
            Surface(
                color = LevyraCyan.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, LevyraCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSheet)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Repeat, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = "${copy.loopActivePrefix} ${formatMomentTimestamp(activeLoop.startMs)} – ${formatMomentTimestamp(activeLoop.endMs)}",
                        color = LevyraText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearLoop, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = copy.clearAbLoop, tint = LevyraText, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        if (memoryNote != null) {
            Surface(
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSheet)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = memoryNote.note,
                        color = LevyraText.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
