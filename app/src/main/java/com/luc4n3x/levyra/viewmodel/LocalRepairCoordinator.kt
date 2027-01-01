package com.luc4n3x.levyra.viewmodel

import android.content.Context
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.locallibrary.LocalRepair
import com.luc4n3x.levyra.data.locallibrary.LocalTagWriteResult
import com.luc4n3x.levyra.data.locallibrary.RepairAction
import com.luc4n3x.levyra.data.locallibrary.propose
import com.luc4n3x.levyra.data.locallibrary.suggestion
import com.luc4n3x.levyra.data.locallibrary.toLocalTrack
import com.luc4n3x.levyra.data.locallibrary.withRepairCover
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.recognition.LevyraRecognitionCenter
import com.luc4n3x.levyra.feature.recognition.RecognitionCatalogMatcher
import com.luc4n3x.levyra.feature.recognition.RecognitionOutcome
import com.luc4n3x.levyra.player.LocalSound
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

internal enum class RepairLookup { Stored, Fingerprint, Retry, Audio }
internal enum class RepairIssue { Missing, NoMatch, Unavailable, Failed }
internal data class RepairReview(
    val row: LocalMediaEntity,
    val repair: LocalRepair? = null,
    val applied: Boolean = false,
    val issue: RepairIssue? = null
)

internal class LocalRepairCoordinator(
    private val context: Context,
    private val library: LocalLibraryRepository,
    private val matcher: RecognitionCatalogMatcher,
    private val onEdited: (Track, Boolean) -> Unit
) {
    suspend fun lookup(source: LocalMediaEntity, mode: RepairLookup, language: String): RepairReview =
        withContext(Dispatchers.IO) {
            try {
                val row = library.repairSource(source.identityKey)
                if (row == null || row.contentUri != source.contentUri || row.sizeBytes != source.sizeBytes ||
                    row.dateModifiedMs != source.dateModifiedMs) {
                    return@withContext RepairReview(source, issue = RepairIssue.Missing)
                }
                library.repairs.applied(row)?.let { return@withContext RepairReview(row, it, applied = true) }
                if (mode == RepairLookup.Stored || mode == RepairLookup.Fingerprint) {
                    library.repairs.cached(row)?.let { return@withContext RepairReview(row, it) }
                }
                if (mode == RepairLookup.Stored) return@withContext RepairReview(row)
                if (LocalModePolicy.isEnabled()) return@withContext RepairReview(row, issue = RepairIssue.Unavailable)
                val provider = LevyraRecognitionCenter.fileProvider(mode == RepairLookup.Audio)
                    ?: return@withContext RepairReview(row, issue = RepairIssue.Unavailable)
                val clip = LocalSound.recognitionClip(context, row.toLocalTrack())
                    ?: return@withContext RepairReview(row, issue = RepairIssue.Failed)
                currentCoroutineContext().ensureActive()
                if (LocalModePolicy.isEnabled()) return@withContext RepairReview(row, issue = RepairIssue.Unavailable)
                val outcome = withTimeoutOrNull(15_000L) { provider.identify(clip) }
                if (outcome !is RecognitionOutcome.Match) {
                    return@withContext RepairReview(row, issue = if (outcome == RecognitionOutcome.NoMatch) {
                        RepairIssue.NoMatch
                    } else RepairIssue.Unavailable)
                }
                val found = outcome.result
                val catalog = if (!LocalModePolicy.isEnabled() &&
                    (found.album.isBlank() || found.year.isBlank() || found.artworkUrl.isBlank() || found.genre.isBlank())) {
                    withTimeoutOrNull(7_000L) { matcher.match(found, language) }
                } else null
                val suggested = row.suggestion(found, catalog)
                    ?: return@withContext RepairReview(row, issue = RepairIssue.NoMatch)
                currentCoroutineContext().ensureActive()
                val repair = row.propose(suggested)
                library.repairs.remember(repair)
                RepairReview(row, repair)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Timber.w("Device recognition failed (%s)", failure.javaClass.simpleName)
                RepairReview(source, issue = RepairIssue.Failed)
            }
        }

    suspend fun change(repair: LocalRepair, action: RepairAction): LocalTagWriteResult {
        return try {
            val result = library.changeRepair(repair, action)
            if (result is LocalTagWriteResult.Success) {
                val cover = repair.proposed.cover.takeUnless { action == RepairAction.Undo }
                val track = result.media.toLocalTrack().withRepairCover(cover)
                onEdited(track, !cover.isNullOrEmpty())
            }
            result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Timber.w("Device metadata change failed (%s)", failure.javaClass.simpleName)
            LocalTagWriteResult.Failed
        }
    }
}
