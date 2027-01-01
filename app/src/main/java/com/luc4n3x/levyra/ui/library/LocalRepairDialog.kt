package com.luc4n3x.levyra.ui.library

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.locallibrary.LocalRepair
import com.luc4n3x.levyra.data.locallibrary.LocalTagWriteResult
import com.luc4n3x.levyra.data.locallibrary.RepairAction
import com.luc4n3x.levyra.data.locallibrary.RepairTags
import com.luc4n3x.levyra.data.locallibrary.needsRecognition
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.LocalRepairCoordinator
import com.luc4n3x.levyra.viewmodel.RepairIssue
import com.luc4n3x.levyra.viewmodel.RepairLookup
import com.luc4n3x.levyra.viewmodel.RepairReview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class RepairWrite(val repair: LocalRepair, val action: RepairAction, val retry: Boolean = false)

@Composable
internal fun LocalRepairDialog(
    coordinator: LocalRepairCoordinator,
    rows: Collection<LocalMediaEntity>,
    single: Boolean,
    onDismiss: () -> Unit,
    onNavigate: ((RepairTags, Boolean) -> Unit)? = null
) {
    val strings = LocalLevyraStrings.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val localOnly by LocalModePolicy.enabled.collectAsStateWithLifecycle()
    val sources = remember { rows }
    val reviews = remember { mutableStateListOf<RepairReview>() }
    var selected by remember { mutableStateOf(if (single) 0 else -1) }
    var scanAll by remember { mutableStateOf<Boolean?>(null) }
    var total by remember { mutableStateOf<Int?>(null) }
    var lookup by remember { mutableStateOf(if (single) RepairLookup.Stored else null) }
    var confirmation by remember { mutableStateOf<RepairWrite?>(null) }
    var write by remember { mutableStateOf<RepairWrite?>(null) }
    var waiting by remember { mutableStateOf<RepairWrite?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val saving = write != null || waiting != null
    val running = lookup != null || scanAll != null
    val review = reviews.getOrNull(selected)

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { response ->
        val pending = waiting
        waiting = null
        if (response.resultCode == Activity.RESULT_OK) write = pending?.copy(retry = true)
        else error = strings.localTagPermissionDenied
    }
    LaunchedEffect(write) {
        val request = write ?: return@LaunchedEffect
        error = null
        when (val result = coordinator.change(request.repair, request.action)) {
            is LocalTagWriteResult.Success -> {
                reviews[selected] = coordinator.lookup(result.media, RepairLookup.Stored, strings.code)
            }
            is LocalTagWriteResult.PermissionRequired -> {
                if (request.retry) error = strings.localTagPermissionDenied
                else {
                    waiting = request
                    try {
                        permission.launch(IntentSenderRequest.Builder(result.intentSender).build())
                    } catch (_: android.content.ActivityNotFoundException) {
                        waiting = null
                        error = strings.localTagPermissionDenied
                    }
                }
            }
            LocalTagWriteResult.WriteDenied -> error = strings.localTagPermissionDenied
            LocalTagWriteResult.UnsupportedFormat -> error = strings.localTagUnsupported
            LocalTagWriteResult.FileTooLarge -> error = strings.localTagTooLarge
            LocalTagWriteResult.FileUnavailable -> error = strings.localTagFileMissing
            LocalTagWriteResult.InsufficientSpace -> error = strings.localTagNoSpace
            else -> error = strings.localTagWriteFailed
        }
        write = null
    }
    LaunchedEffect(lookup, scanAll, lifecycle, localOnly) {
        val mode = lookup
        val all = scanAll
        if (mode == null && all == null) return@LaunchedEffect
        error = null
        if (localOnly && mode != RepairLookup.Stored) {
            scanAll = null
            lookup = null
            return@LaunchedEffect
        }
        if (mode != RepairLookup.Stored && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            scanAll = null
            lookup = null
            return@LaunchedEffect
        }
        val stop = launch {
            if (mode == RepairLookup.Stored) return@launch
            lifecycle.currentStateFlow.first { !it.isAtLeast(Lifecycle.State.STARTED) }
            scanAll = null
            lookup = null
        }
        try {
            if (mode != null) {
                val row = review?.row ?: sources.first()
                val next = coordinator.lookup(row, mode, strings.code)
                if (reviews.isEmpty()) reviews.add(next)
                else reviews[selected] = if (next.issue != null && review?.repair != null) review.copy(issue = next.issue) else next
                lookup = null
            } else {
                reviews.clear()
                val targets = withContext(Dispatchers.Default) {
                    sources.filter { it.available && (all == true || it.needsRecognition()) }
                }
                total = targets.size
                for ((index, row) in targets.withIndex()) {
                    if (index != 0) delay(450L)
                    reviews.add(coordinator.lookup(row, RepairLookup.Fingerprint, strings.code))
                }
                scanAll = null
            }
        } finally {
            stop.cancel()
        }
    }

    fun back() {
        if (saving) return
        if (running) {
            lookup = null
            scanAll = null
            if (single && review == null) onDismiss()
        } else if (!single && selected >= 0) {
            error = null
            selected = -1
        } else onDismiss()
    }

    AlertDialog(
        onDismissRequest = ::back,
        title = { Text(strings.value("repairTitle")) },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 510.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (saving || running) item {
                    Text(if (saving) strings.localTagSaving else strings.value("recognitionProcessing"))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (selected < 0) {
                    if (!running && !localOnly) item {
                        Text(strings.value("repairFingerprint"), style = MaterialTheme.typography.bodySmall)
                        Button({ scanAll = false }, Modifier.fillMaxWidth()) { Text(strings.value("repairMissing")) }
                        FilledTonalButton({ scanAll = true }, Modifier.fillMaxWidth()) { Text(strings.value("localScanFull")) }
                    }
                    if (localOnly) item { Text(strings.offline) }
                    total?.let { count -> item { Text("${reviews.size} / $count") } }
                    itemsIndexed(reviews, key = { _, entry -> entry.row.identityKey }) { index, entry ->
                        Column(
                            Modifier.fillMaxWidth().clickable(role = Role.Button, enabled = !running) { selected = index }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(entry.row.displayName, style = MaterialTheme.typography.labelMedium)
                            val tags = entry.repair?.proposed
                            Text(when {
                                tags != null -> "${tags.title} · ${tags.artist}"
                                entry.issue == RepairIssue.NoMatch -> strings.value("recognitionNoMatch")
                                else -> strings.value("recognitionFailed")
                            }, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                } else if (!running && !saving && review != null) {
                    error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RepairReviewPanel(
                                review, localOnly,
                                onLookup = { lookup = it },
                                onChange = { action ->
                                    val repair = requireNotNull(review.repair)
                                    val pending = RepairWrite(repair, action)
                                    if (action == RepairAction.Write || repair.written) confirmation = pending
                                    else write = pending
                                },
                                onNavigate = onNavigate
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(::back, enabled = !saving) {
                Text(when {
                    running -> strings.cancel
                    !single && selected >= 0 -> strings.back
                    else -> strings.close
                })
            }
        }
    )
    confirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(strings.localTagEditorTitle) },
            text = {
                val fields = if (pending.action == RepairAction.Undo) pending.repair.original else pending.repair.proposed
                Text(strings.localTagEditorSubtitle + "\n\n" + listOf(
                    fields.title, fields.artist, fields.album, fields.albumArtist, fields.genre,
                    fields.year.takeIf { it > 0 }?.toString().orEmpty()
                ).filter(String::isNotBlank).joinToString(" · "))
            },
            confirmButton = {
                TextButton({ confirmation = null; write = pending }) {
                    Text(if (pending.action == RepairAction.Undo) strings.value("playlistStudioUndo") else strings.localTagSave)
                }
            },
            dismissButton = { TextButton({ confirmation = null }) { Text(strings.cancel) } }
        )
    }
}
