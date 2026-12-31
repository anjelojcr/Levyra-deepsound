package com.luc4n3x.levyra.ui.download

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.artistCatalogCopy
import com.luc4n3x.levyra.viewmodel.LevyraViewModel

@Composable
internal fun BatchDownloadCancelHost(viewModel: LevyraViewModel) {
    val review by viewModel.downloadReview.collectAsStateWithLifecycle()
    review?.let { check ->
        val copy = LocalLevyraStrings.current
        AlertDialog(
            onDismissRequest = { viewModel.resolveDownloadReview(null) },
            icon = { Icon(Icons.Rounded.DownloadForOffline, contentDescription = null) },
            title = { Text(copy.value("doctorDuplicatesTitle")) },
            text = {
                Text(buildString {
                    fun group(label: String, tracks: List<com.luc4n3x.levyra.domain.Track>) {
                        if (tracks.isEmpty()) return
                        appendLine("$label · ${tracks.size}")
                        tracks.take(2).forEach { appendLine("${it.title.take(46)} · ${it.artist.take(32)}") }
                        if (tracks.size > 2) appendLine("+${tracks.size - 2}")
                    }
                    group(copy.alreadyOffline, check.saved)
                    group(copy.downloadInProgress, check.active)
                    group("≈ " + copy.value("doctorDuplicatesTitle"), check.similar)
                    if (check.repeated > 0) appendLine("${copy.value("repeat")} · ${check.repeated}")
                    if (check.fresh.isNotEmpty()) append("${copy.value("download")} · ${check.fresh.size}")
                }.trim(), modifier = Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = {
                if (check.fresh.isNotEmpty()) {
                    TextButton({ viewModel.resolveDownloadReview(true) }) {
                        Text(copy.value("downloadSkipDuplicates") + " · " + check.fresh.size)
                    }
                }
                if (check.allowed.size > check.fresh.size) {
                    TextButton({ viewModel.resolveDownloadReview(false) }) {
                        Text(copy.value("download") + " · " + check.allowed.size)
                    }
                }
            },
            dismissButton = {
                TextButton({ viewModel.resolveDownloadReview(null) }) {
                    Text(copy.value(if (check.allowed.isEmpty()) "close" else "cancel"))
                }
            }
        )
        return
    }
    val pending by viewModel.pendingBatchCancel.collectAsStateWithLifecycle()
    val batch = pending ?: return
    val strings = LocalLevyraStrings.current
    val copy = remember(strings) { strings.artistCatalogCopy() }
    AlertDialog(
        onDismissRequest = viewModel::dismissBatchCancel,
        icon = { Icon(Icons.Rounded.DownloadForOffline, contentDescription = null) },
        title = { Text(copy.cancelDownloadTitle) },
        text = { Text("${batch.title} · ${batch.completed}/${batch.total}\n\n${copy.cancelDownloadBody}") },
        confirmButton = {
            TextButton(onClick = viewModel::confirmBatchCancel) { Text(copy.cancelDownload) }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissBatchCancel) { Text(copy.keepDownloading) }
        }
    )
}
