package com.luc4n3x.levyra.ui.library

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.data.LyricsRepository
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.BatchLrcProgress
import com.luc4n3x.levyra.data.locallibrary.LocalTagCleanupSuggestion
import com.luc4n3x.levyra.data.locallibrary.LocalTagEdits
import com.luc4n3x.levyra.data.locallibrary.LocalTagWriteResult
import com.luc4n3x.levyra.data.locallibrary.analyzeLocalLibraryDoctor
import com.luc4n3x.levyra.data.locallibrary.batchFetchAndSaveLocalLrc
import com.luc4n3x.levyra.data.locallibrary.isSafeTagEditorFormat
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.forkInnovationsCopy
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraPanelSoft
import com.luc4n3x.levyra.ui.theme.LevyraText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalLibraryDoctorSheet(
    repairs: com.luc4n3x.levyra.viewmodel.LocalRepairCoordinator,
    idle: Boolean,
    mediaByUri: Map<String, LocalMediaEntity>,
    songs: List<Track>,
    onApplyCleanup: (LocalMediaEntity, LocalTagEdits, (LocalTagWriteResult) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = strings.forkInnovationsCopy()
    val scope = rememberCoroutineScope()
    var readFailed by remember(mediaByUri) { mutableStateOf(false) }
    val report by androidx.compose.runtime.produceState(
        com.luc4n3x.levyra.data.locallibrary.LocalDoctorReport(), mediaByUri
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val rows = try {
                com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository.get(context.applicationContext).readAvailableMedia()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                readFailed = true
                mediaByUri.values.toList()
            }
            analyzeLocalLibraryDoctor(rows)
        }
    }
    var repairOpen by remember { mutableStateOf(false) }
    if (repairOpen) {
        LocalRepairDialog(repairs, mediaByUri.values, single = false, onDismiss = { repairOpen = false })
    }
    var reportLimit by remember { mutableStateOf(15) }
    var editFailed by remember { mutableStateOf(false) }
    var appliedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchLrc by remember { mutableStateOf(BatchLrcProgress()) }
    var batchJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose { batchJob?.cancel() }
    }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.MedicalServices, contentDescription = null, tint = LevyraCyan)
                Column(modifier = Modifier.weight(1f)) {
                    Text(copy.doctorTitle, color = LevyraText, fontSize = 19.sp, fontWeight = FontWeight.Black)
                    Text(
                        copy.formatDoctorSummary(report.duplicates.size, report.cleanupSuggestions.size, report.totalLocalCount),
                        color = LevyraMuted,
                        fontSize = 12.sp
                    )
                }
            }

            FilledTonalButton(
                onClick = { repairOpen = true },
                enabled = mediaByUri.isNotEmpty() && batchJob?.isActive != true,
                modifier = Modifier.fillMaxWidth()
            ) { Text(strings.value("repairTitle")) }

            Surface(
                color = LevyraPanelSoft,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(20.dp))
                        Text(copy.doctorBatchLrcTitle, color = LevyraText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Text(copy.doctorBatchLrcSubtitle, color = LevyraMuted, fontSize = 12.sp)
                    if (batchLrc.running && batchLrc.total > 0) {
                        LinearProgressIndicator(
                            progress = { batchLrc.processed.toFloat() / batchLrc.total.toFloat() },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "${batchLrc.processed}/${batchLrc.total} · ${copy.formatBatchLrcResult(batchLrc.saved, batchLrc.alreadyPresent)}",
                            color = LevyraMuted,
                            fontSize = 12.sp
                        )
                    } else if (batchLrc.finished) {
                        Text(
                            copy.formatBatchLrcResult(batchLrc.saved, batchLrc.alreadyPresent),
                            color = LevyraCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (batchLrc.running) {
                            OutlinedButton(
                                onClick = {
                                    batchJob?.cancel()
                                    batchLrc = batchLrc.copy(running = false)
                                },
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.cancel)
                            }
                        } else {
                            Button(
                                onClick = {
                                    batchJob?.cancel()
                                    batchJob = scope.launch {
                                        val dao = LevyraDatabase.get(context).localMediaDao()
                                        val repo = LyricsRepository(context)
                                        batchFetchAndSaveLocalLrc(
                                            context = context,
                                            localMediaDao = dao,
                                            lyricsRepository = repo,
                                            tracks = songs,
                                            languageCode = strings.code,
                                            onProgress = { batchLrc = it }
                                        )
                                    }
                                },
                                enabled = songs.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Text(copy.doctorBatchLrcAction)
                            }
                        }
                    }
                }
            }

            if (readFailed || editFailed) Text(strings.value("operationFailed"))
            DeviceMaintenance(idle)
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(18.dp))
                Text(
                    "${copy.doctorCleanTagsTitle} (${report.cleanupSuggestions.size})",
                    color = LevyraText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            if (report.cleanupSuggestions.isEmpty()) {
                Text(copy.doctorNoIssues, color = LevyraMuted, fontSize = 13.sp)
            } else {
                report.cleanupSuggestions.take(reportLimit).forEach { suggestion ->
                    DoctorCleanupRow(
                        suggestion = suggestion,
                        applied = suggestion.media.identityKey in appliedKeys,
                        editable = suggestion.media.isSafeTagEditorFormat(),
                        actionLabel = copy.doctorFixAction,
                        onApply = {
                            onApplyCleanup(suggestion.media, suggestion.toTagEdits()) { result ->
                                editFailed = result !is LocalTagWriteResult.Success
                                if (!editFailed) {
                                    appliedKeys = appliedKeys + suggestion.media.identityKey
                                }
                            }
                        }
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Text(
                "${copy.doctorDuplicatesTitle} (${report.duplicates.size})",
                color = LevyraText,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            if (report.duplicates.isEmpty()) {
                Text(copy.doctorNoDuplicates, color = LevyraMuted, fontSize = 13.sp)
            } else {
                report.duplicates.take(reportLimit).forEach { group ->
                    Surface(
                        color = LevyraPanelSoft,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${group.best.title} — ${group.best.artist}",
                                color = LevyraText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${copy.doctorKeepBest}: ${group.best.displayName} · ${qualityComparison(group.best)}",
                                color = LevyraCyan,
                                fontSize = 11.5.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            group.redundant.forEach { dup ->
                                Text(
                                    text = "• ${dup.folderName}/${dup.displayName} · ${qualityComparison(dup)}",
                                    color = LevyraMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            if (reportLimit < maxOf(report.duplicates.size, report.cleanupSuggestions.size)) {
                OutlinedButton(onClick = { reportLimit += 15 }) { Text("+15") }
            }
            Spacer(Modifier.heightIn(min = 12.dp))
        }
    }
}

@Composable
private fun DoctorCleanupRow(
    suggestion: LocalTagCleanupSuggestion,
    applied: Boolean,
    editable: Boolean,
    actionLabel: String,
    onApply: () -> Unit
) {
    Surface(
        color = LevyraPanelSoft,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = suggestion.media.title,
                    color = LevyraMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(suggestion.suggestedTitle, suggestion.suggestedArtist, suggestion.suggestedAlbum).filter { it.isNotBlank() }.joinToString(" · "),
                    color = LevyraText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (applied) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(20.dp))
            } else if (editable) {
                FilledTonalButton(onClick = onApply, modifier = Modifier.heightIn(min = 40.dp)) {
                    Text(actionLabel, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun qualityComparison(row: LocalMediaEntity): String = buildList {
    add(row.displayName.substringAfterLast('.', row.mimeType).uppercase())
    if (row.bitrate > 0) add("${row.bitrate / 1000} kbps")
    if (row.durationMs > 0) add(android.text.format.DateUtils.formatElapsedTime(row.durationMs / 1000L))
    if (row.sizeBytes > 0) add("${row.sizeBytes / 1024} KiB")
}.joinToString(" · ")
