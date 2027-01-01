package com.luc4n3x.levyra.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.data.locallibrary.RepairAction
import com.luc4n3x.levyra.data.locallibrary.RepairTags
import com.luc4n3x.levyra.data.locallibrary.isSafeTagEditorFormat
import com.luc4n3x.levyra.domain.LyricsPhraseMatcher
import com.luc4n3x.levyra.domain.LyricsPhraseVersionKind
import com.luc4n3x.levyra.feature.recognition.LevyraRecognitionCenter
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.RepairIssue
import com.luc4n3x.levyra.viewmodel.RepairLookup
import com.luc4n3x.levyra.viewmodel.RepairReview

@Composable
internal fun RepairReviewPanel(
    review: RepairReview,
    localOnly: Boolean,
    onLookup: (RepairLookup) -> Unit,
    onChange: (RepairAction) -> Unit,
    onNavigate: ((RepairTags, Boolean) -> Unit)?
) {
    val strings = LocalLevyraStrings.current
    val row = review.row
    val repair = review.repair
    Text(row.displayName, style = MaterialTheme.typography.labelLarge)
    Text(listOf(row.title, row.artist, row.album, row.year.takeIf { it > 0 }?.toString().orEmpty(), row.genre)
        .filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
    if (repair != null) {
        val tags = repair.proposed
        val edition = when (LyricsPhraseMatcher.versionKind(tags.title, tags.artist)) {
            LyricsPhraseVersionKind.ORIGINAL -> strings.value("shareLyricsTextOriginal")
            LyricsPhraseVersionKind.LIVE -> strings.value("repairLive")
            LyricsPhraseVersionKind.REMIX -> strings.value("repairRemix")
            LyricsPhraseVersionKind.COVER -> strings.value("repairCover")
            LyricsPhraseVersionKind.KARAOKE -> strings.value("repairKaraoke")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tags.cover.isNotBlank() && !localOnly) {
                AsyncImage(
                    model = tags.cover,
                    contentDescription = strings.localTagArtwork,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tags.title, style = MaterialTheme.typography.titleLarge)
                Text(tags.artist, color = MaterialTheme.colorScheme.primary)
                Text(tags.album.ifBlank { strings.value("localUnknownAlbum") })
                Text(listOf(edition, tags.year.takeIf { it > 0 }?.toString().orEmpty(), tags.genre)
                    .filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (review.applied) {
            Text(if (repair.written) strings.localTagSaved else strings.value("repairSaved"))
            if (!repair.written && row.isSafeTagEditorFormat()) {
                OutlinedButton({ onChange(RepairAction.Write) }, Modifier.fillMaxWidth()) {
                    Text(strings.value("downloadEmbedMetadata"))
                }
            }
            TextButton({ onChange(RepairAction.Undo) }, Modifier.fillMaxWidth()) {
                Text(strings.value("playlistStudioUndo"))
            }
        } else {
            Button({ onChange(RepairAction.Apply) }, Modifier.fillMaxWidth()) { Text(strings.value("repairApp")) }
        }
        if (onNavigate != null && !localOnly) {
            if (tags.album.isNotBlank()) {
                TextButton({ onNavigate(tags, true) }, Modifier.fillMaxWidth()) { Text(strings.openAlbum) }
            }
            TextButton({ onNavigate(tags, false) }, Modifier.fillMaxWidth()) { Text(strings.openArtist) }
        }
    }
    review.issue?.let {
        Text(when (it) {
            RepairIssue.Missing -> strings.localTagFileMissing
            RepairIssue.NoMatch -> strings.value("recognitionNoMatch")
            RepairIssue.Unavailable -> strings.value("recognitionUnavailable")
            RepairIssue.Failed -> strings.value("recognitionFailed")
        }, color = MaterialTheme.colorScheme.error)
    }
    if (review.applied || review.issue == RepairIssue.Missing) return
    if (localOnly) {
        Text(strings.value("offline"))
        return
    }
    Text(strings.value("repairFingerprint"), style = MaterialTheme.typography.bodySmall)
    FilledTonalButton(
        { onLookup(if (repair == null) RepairLookup.Fingerprint else RepairLookup.Retry) },
        Modifier.fillMaxWidth()
    ) {
        Text(if (repair == null && review.issue == null) strings.value("recognizeMusic") else strings.value("autoEqCatalogRetry"))
    }
    if (LevyraRecognitionCenter.isFallbackConfigured && (review.issue != null || repair != null)) {
        OutlinedButton({ onLookup(RepairLookup.Audio) }, Modifier.fillMaxWidth()) {
            Text(strings.value("repairSample"))
        }
    }
}
