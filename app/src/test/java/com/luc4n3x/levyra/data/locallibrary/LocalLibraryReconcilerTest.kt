package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.domain.LyricsPhraseMatcher
import com.luc4n3x.levyra.domain.LyricsPhraseVersionKind
import com.luc4n3x.levyra.feature.recognition.RecognitionResult
import com.luc4n3x.levyra.player.LocalRecognitionClip
import java.util.Locale
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalLibraryReconcilerTest {
    @Test
    fun recognitionLimitsTheSampleAndConvertsStereoWithoutChangingTheSource() {
        val clip = LocalRecognitionClip()
        val pcm = FloatArray(48_000 * 2) { if (it % 2 == 0) 0.8f else -0.4f }
        clip.accept(pcm, 48_000, 48_000)
        assertEquals(null, clip.finish())
        repeat(15) { clip.accept(pcm, 48_000, 48_000) }
        val sample = requireNotNull(clip.finish())
        assertEquals(12_000L, sample.durationMs)
        assertEquals(12 * sample.sampleRateHz, sample.samples.size)
        assertTrue(sample.samples[sample.samples.size / 2] in 6540..6560)
        assertEquals(0.8f, pcm[0], 0.001f)
    }

    @Test
    fun audioRepairIsAnOverlayWithStableKeysAndPreservesUnrelatedTags() {
        val source = row(mediaId = 8, title = "Audio_001").copy(
            album = "", artist = "", composer = "Composer", comment = "Note",
            customTags = "REPLAYGAIN_TRACK_GAIN=-3 dB", discNumber = 3, trackNumber = 5
        )
        val suggestion = requireNotNull(source.suggestion(
            RecognitionResult("Sunset", "River", "Night", year = "2025", genre = "Jazz"), null
        ))
        val fixed = suggestion.project(source)
        assertTrue(source.needsRecognition())
        assertFalse(fixed.needsRecognition())
        assertEquals("Audio_001", source.title)
        assertEquals(source.identityKey, fixed.identityKey)
        assertEquals(source.contentUri, fixed.contentUri)
        assertEquals(source.contentFingerprint, fixed.contentFingerprint)
        assertEquals(source.toLocalTrack().id, fixed.toLocalTrack().id)
        assertEquals(source.customTags, fixed.customTags)
        assertEquals(2025, fixed.year)
        assertEquals("Jazz", fixed.genre)
        assertEquals(source.loadedTagEdits(), source.originalTags().edits(fixed))
        val catalog = buildLocalLibraryCatalog(listOf(fixed))
        assertEquals("Night", catalog.albums.single().title)
        assertEquals("River", catalog.artists.single().name)
        assertEquals("Sunset", catalog.playerArtistTracks(fixed.toLocalTrack(), "River").single().title)
    }

    @Test
    fun repairSnapshotSurvivesRestartAndRejectsChangedAndReplacedFiles() {
        val source = row(mediaId = 2)
        val proposed = source.originalTags().copy(title = "New title")
        val repair = Json.decodeFromString<LocalRepair>(Json.encodeToString(source.propose(proposed)))
        assertTrue(repair.matches(source))
        assertFalse(repair.matches(source.copy(available = false)))
        assertFalse(repair.matches(source.copy(contentUri = "content://different")))
        assertFalse(repair.matches(source.copy(sizeBytes = source.sizeBytes + 1)))
        assertFalse(repair.matches(source.copy(dateModifiedMs = source.dateModifiedMs + 1)))
        assertFalse(repair.matches(source.copy(artist = "Replacement")))
        val written = proposed.project(source).copy(sizeBytes = 500L)
        val saved = repair.writtenTo(written)
        assertTrue(saved.matches(written))
        assertFalse(saved.matches(written.copy(title = "Another edit")))
        assertFalse(saved.matches(written.copy(genre = "Another genre")))
        assertEquals(source.loadedTagEdits(), saved.original.edits(written))
    }

    @Test
    fun metadataFromAnotherEditionIsNeverUsedForAnExactTitleLookup() {
        val source = row(mediaId = 22).copy(album = "", year = 1998, genre = "Folk")
        val recognized = RecognitionResult("Sunset", "River", artworkUrl = "file:///not-an-image")
        val different = source.toLocalTrack().copy(title = "Sunset (Remix)", artist = "River", album = "Remixes")
        val tags = requireNotNull(source.suggestion(recognized, different))
        assertEquals("", tags.album)
        val conflict = different.copy(title = "Sunset", isrc = "B")
        assertEquals("", source.suggestion(recognized.copy(isrc = "A"), conflict)?.album)
        assertEquals("", source.suggestion(recognized.copy(isrc = "A"), different.copy(isrc = "A"))?.album)
        assertEquals("", tags.cover)
        assertEquals(1998, tags.year)
        assertEquals("Folk", tags.genre)
        assertEquals(null, source.suggestion(recognized.copy(artist = ""), null))
        assertEquals("Evening", source.suggestion(recognized, different.copy(title = "Sunset", album = "Evening"))?.album)
        assertEquals(LyricsPhraseVersionKind.REMIX, LyricsPhraseMatcher.versionKind(different.title))
        assertEquals(LyricsPhraseVersionKind.LIVE, LyricsPhraseMatcher.versionKind("Sunset (Live)"))
    }


    @Test
    fun playerDetailsUseTheExactDeviceGroupAndNeverGuessFromAnAlbumTitle() {
        val first = row(mediaId = 1)
        val second = row(mediaId = 2)
        val unrelated = row(mediaId = 3).copy(artist = "Other", artistKey = "other", albumKey = "other-album")
        val catalog = buildLocalLibraryCatalog(listOf(unrelated, second, first))
        val song = first.toLocalTrack()
        val expected = listOf(first.contentUri, second.contentUri)
        assertEquals(expected, catalog.playerAlbumTracks(song, " Album ").map { it.streamUrl })
        assertEquals(expected, catalog.playerArtistTracks(song, "artist").map { it.streamUrl })
        assertTrue(catalog.playerAlbumTracks(song, "Different").isEmpty())
        assertTrue(catalog.playerArtistTracks(song, "Other").isEmpty())
        val online = song.copy(streamUrl = "")
        assertTrue(catalog.playerAlbumTracks(online, song.album).isEmpty())
        assertTrue(catalog.playerArtistTracks(online, song.artist).isEmpty())
    }


    @Test
    fun newFilesAreInsertedAndUnchangedFilesAreNotRewrittenByQuickScan() {
        val existing = listOf(row(id = 1, mediaId = 10, title = "Kept"))
        val scanned = listOf(row(mediaId = 10, title = "Kept"), row(mediaId = 11, title = "Fresh"))

        val plan = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = false, now = 50L)

        assertEquals(listOf(11L), plan.inserts.map { it.mediaStoreId })
        assertTrue(plan.updates.isEmpty())
        assertTrue(plan.missingIds.isEmpty())
        assertTrue(plan.deleteIds.isEmpty())
    }

    @Test
    fun changedMetadataUpdatesTheExistingRowInPlace() {
        val existing = listOf(row(id = 7, mediaId = 10, title = "Old", modified = 1L))
        val scanned = listOf(row(mediaId = 10, title = "New", modified = 2L))

        val plan = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = false, now = 50L)

        assertEquals(1, plan.updates.size)
        assertEquals(7L, plan.updates.single().id)
        assertEquals("New", plan.updates.single().title)
        assertEquals(50L, plan.updates.single().lastSeenAt)
    }

    @Test
    fun quickScanMarksVanishedFilesMissingWhileFullScanDeletesThem() {
        val existing = listOf(row(id = 1, mediaId = 10), row(id = 2, mediaId = 11))
        val scanned = listOf(row(mediaId = 10))

        val quick = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = false, now = 9L)
        val full = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = true, now = 9L)

        assertEquals(listOf(2L), quick.missingIds)
        assertTrue(quick.deleteIds.isEmpty())
        assertEquals(listOf(2L), full.deleteIds)
        assertTrue(full.missingIds.isEmpty())
    }

    @Test
    fun filesOnAnUnmountedVolumeAreKeptAsUnavailableEvenOnFullScan() {
        val existing = listOf(row(id = 1, mediaId = 10), row(id = 2, mediaId = 20, volume = "1a2b-3c4d"))
        val scanned = listOf(row(mediaId = 10))

        val plan = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = true, now = 9L)

        assertEquals(listOf(2L), plan.missingIds)
        assertTrue(plan.deleteIds.isEmpty())
    }

    @Test
    fun reinsertedCardRestoresTheSameRows() {
        val existing = listOf(row(id = 2, mediaId = 20, volume = "1a2b-3c4d", available = false, missingSince = 5L))
        val scanned = listOf(row(mediaId = 20, volume = "1a2b-3c4d"))

        val plan = planLocalLibraryReconcile(
            existing,
            scanned,
            setOf("external_primary", "1a2b-3c4d"),
            fullScan = false,
            now = 9L
        )

        val restored = plan.updates.single()
        assertEquals(2L, restored.id)
        assertTrue(restored.available)
        assertEquals(0L, restored.missingSince)
        assertTrue(plan.inserts.isEmpty())
    }

    @Test
    fun movedFileKeepsItsRowWhenTheFingerprintIsUnique() {
        val existing = listOf(row(id = 3, mediaId = 30, title = "Song", size = 4_000_000L, path = "Music/Old/"))
        val scanned = listOf(row(mediaId = 31, title = "Song", size = 4_000_000L, path = "Music/New/"))

        val plan = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = true, now = 9L)

        assertEquals(1, plan.movedCount)
        assertTrue(plan.inserts.isEmpty())
        assertTrue(plan.deleteIds.isEmpty())
        val moved = plan.updates.single()
        assertEquals(3L, moved.id)
        assertEquals(31L, moved.mediaStoreId)
        assertEquals("Music/New/", moved.relativePath)
    }

    @Test
    fun aHiddenFileStillOnTheDeviceIsNotMovedToItsNewCopy() {
        val hidden = row(id = 3, mediaId = 30, title = "Song", size = 4_000_000L, path = "Music/Hidden/")
            .copy(levyraTrackId = "download")
        val copy = row(mediaId = 31, title = "Song", size = 4_000_000L, path = "Music/Copy/")

        val plan = planLocalLibraryReconcile(
            listOf(hidden),
            listOf(copy),
            setOf("external_primary"),
            fullScan = false,
            now = 9L,
            hidden = listOf(hidden)
        )

        assertEquals(0, plan.movedCount)
        assertEquals(listOf(3L), plan.missingIds)
        assertEquals("", plan.inserts.single().levyraTrackId)
    }

    @Test
    fun aHiddenCopyKeepsAMoveAmbiguous() {
        fun song(id: Long, mediaId: Long, path: String) =
            row(id = id, mediaId = mediaId, title = "Song", size = 4_000_000L, path = path)
        val deleted = song(id = 3, mediaId = 30, path = "Music/Old/").copy(levyraTrackId = "download")
        val indexedHidden = song(id = 4, mediaId = 31, path = "Music/Hidden/")
        val newHidden = song(id = 0, mediaId = 32, path = "Music/Hidden/")
        val copy = song(id = 0, mediaId = 33, path = "Music/Copy/")
        fun plan(existing: List<LocalMediaEntity>, hidden: LocalMediaEntity) = planLocalLibraryReconcile(
            existing, listOf(copy), setOf("external_primary"), fullScan = false, now = 9L, hidden = listOf(hidden)
        )

        listOf(
            plan(listOf(deleted, indexedHidden), indexedHidden),
            plan(listOf(deleted), newHidden)
        ).forEach { plan ->
            assertEquals(0, plan.movedCount)
            assertEquals(listOf(33L), plan.inserts.map { it.mediaStoreId })
            assertEquals("", plan.inserts.single().levyraTrackId)
        }
    }

    @Test
    fun aHiddenCopyOnAnotherVolumeDoesNotBlockAMove() {
        val old = row(id = 3, mediaId = 30, title = "Song", size = 4_000_000L, path = "Music/Old/")
            .copy(levyraTrackId = "download")
        val moved = row(mediaId = 31, title = "Song", size = 4_000_000L, path = "Music/New/")
        val hidden = row(mediaId = 32, title = "Song", size = 4_000_000L, path = "Music/Hidden/", volume = "1a2b-3c4d")

        val plan = planLocalLibraryReconcile(
            listOf(old), listOf(moved), setOf("external_primary", "1a2b-3c4d"),
            fullScan = true, now = 9L, hidden = listOf(hidden)
        )

        assertEquals(1, plan.movedCount)
        assertTrue(plan.deleteIds.isEmpty())
        assertEquals(3L, plan.updates.single().id)
        assertEquals("download", plan.updates.single().levyraTrackId)
    }

    @Test
    fun aFileMovedIntoAHiddenFolderIsNotPublished() {
        val old = row(id = 3, mediaId = 30, title = "Song", size = 4_000_000L, path = "Music/Old/")
        val hidden = row(mediaId = 31, title = "Song", size = 4_000_000L, path = "Music/Hidden/")

        val plan = planLocalLibraryReconcile(
            listOf(old), emptyList(), setOf("external_primary"), fullScan = false, now = 9L, hidden = listOf(hidden)
        )

        assertTrue(plan.inserts.isEmpty())
        assertTrue(plan.updates.isEmpty())
        assertEquals(listOf(3L), plan.missingIds)
    }

    @Test
    fun fullScanKeepsTheIdentityOfAHiddenFileUntilItIsRestored() {
        val file = row(id = 3, mediaId = 30, title = "Song")
        val known = file.copy(levyraTrackId = "download")
        val volumes = setOf("external_primary")

        val whileHidden = planLocalLibraryReconcile(
            listOf(known), emptyList(), volumes, fullScan = true, now = 9L, hidden = listOf(file)
        )
        assertTrue(whileHidden.deleteIds.isEmpty())
        assertEquals(listOf(3L), whileHidden.missingIds)

        val restored = planLocalLibraryReconcile(
            listOf(known.copy(available = false)), listOf(file.copy(id = 0L)), volumes, fullScan = false, now = 10L
        )
        assertEquals("download", restored.updates.single().levyraTrackId)
        assertTrue(restored.updates.single().available)
    }

    @Test
    fun ambiguousCopiesAreNotMergedIntoAMove() {
        val existing = listOf(row(id = 3, mediaId = 30, title = "Song", size = 4_000_000L))
        val scanned = listOf(
            row(mediaId = 31, title = "Song", size = 4_000_000L, path = "Music/A/"),
            row(mediaId = 32, title = "Song", size = 4_000_000L, path = "Music/B/")
        )

        val plan = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = true, now = 9L)

        assertEquals(0, plan.movedCount)
        assertEquals(2, plan.inserts.size)
        assertEquals(listOf(3L), plan.deleteIds)
    }

    @Test
    fun differentSongsWithTheSameSizeAreNeverTreatedAsAMove() {
        val existing = listOf(row(id = 3, mediaId = 30, title = "Intro", size = 4_000_000L))
        val scanned = listOf(row(mediaId = 31, title = "Outro", size = 4_000_000L))

        val plan = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = false, now = 9L)

        assertEquals(0, plan.movedCount)
        assertEquals(listOf(31L), plan.inserts.map { it.mediaStoreId })
        assertEquals(listOf(3L), plan.missingIds)
    }

    @Test
    fun levyraIdentityLearnedEarlierSurvivesARescan() {
        val existing = listOf(row(id = 4, mediaId = 40).copy(levyraTrackId = "yt-abc", isLevyraDownload = true))
        val scanned = listOf(row(mediaId = 40))

        val plan = planLocalLibraryReconcile(existing, scanned, setOf("external_primary"), fullScan = true, now = 9L)

        assertEquals("yt-abc", plan.updates.single().levyraTrackId)
        assertTrue(plan.updates.single().isLevyraDownload)
    }

    @Test
    fun duplicateCopiesPreferTheLevyraDownload() {
        val plain = row(id = 1, mediaId = 10, title = "Same", size = 5_000_000L, path = "Download/", modified = 99L)
        val levyra = row(id = 2, mediaId = 11, title = "Same", size = 5_000_000L, path = "Music/Levyra/", modified = 1L)
        val other = row(id = 3, mediaId = 12, title = "Other", size = 5_000_000L)

        val visible = preferredLocalCopies(listOf(plain, levyra, other))

        assertEquals(listOf(2L, 3L), visible.map { it.id })
    }

    @Test
    fun rowsWithoutFingerprintAreAlwaysVisible() {
        val unknown = row(id = 1, mediaId = 10).copy(contentFingerprint = "")
        val same = row(id = 2, mediaId = 11).copy(contentFingerprint = "")

        assertEquals(2, preferredLocalCopies(listOf(unknown, same)).size)
    }

    @Test
    fun excludedFoldersAlsoHideSubfolders() {
        val excluded = setOf("external_primary:recordings/")

        assertFalse(localFolderAllowed("external_primary:recordings/", excluded))
        assertFalse(localFolderAllowed("external_primary:recordings/2024/", excluded))
        assertTrue(localFolderAllowed("external_primary:music/", excluded))
    }

    @Test
    fun excludingTheStorageRootKeepsItsSubfolders() {
        val excluded = setOf(localFolderKey("external_primary", ""))

        assertFalse(localFolderAllowed("external_primary:", excluded))
        assertTrue(localFolderAllowed("external_primary:music/", excluded))
    }

    @Test
    fun namesFollowTheAlphabetOfTheLocale() {
        val sorted = listOf("Яр", "Їжак", "дах", "Ірис", "Євшан", "Авто", "Ґанок")
            .sortedWith(LocalNameOrder(Locale.forLanguageTag("uk")).by { it })

        assertEquals(listOf("Авто", "Ґанок", "дах", "Євшан", "Ірис", "Їжак", "Яр"), sorted)
    }

    @Test
    fun strongerScanRequestsWinWhileAScanIsRunning() {
        assertEquals(LocalScanMode.Full, strongerLocalScanMode(LocalScanMode.Quick, LocalScanMode.Full))
        assertEquals(
            LocalScanMode.RebuildLevyra,
            strongerLocalScanMode(LocalScanMode.RebuildLevyra, LocalScanMode.Quick)
        )
        assertEquals(LocalScanMode.Quick, strongerLocalScanMode(null, LocalScanMode.Quick))
    }

    @Test
    fun doctorRanksSimilarDurationsAndKeepsDifferentRecordingsSeparate() {
        val original = row(mediaId = 1, title = "One").copy(bitrate = 128000)
        val better = row(mediaId = 2, title = "One").copy(bitrate = 256000, durationMs = 202000)
        val other = row(mediaId = 3, title = "One").copy(durationMs = 205000)
        val group = analyzeLocalLibraryDoctor(listOf(original, other, better)).duplicates.single()
        assertEquals(better, group.best)
        assertEquals(listOf(original), group.redundant)
    }

    @Test
    fun doctorSuggestsOnlyUnambiguousAlbumsAlongsideMissingTitles() {
        val unknown = row(mediaId = 2, title = "Second").copy(title = "", album = "")
        val known = row(mediaId = 1)
        val repaired = analyzeLocalLibraryDoctor(listOf(unknown, known)).cleanupSuggestions.single()
        assertEquals("Second", repaired.suggestedTitle)
        assertEquals("Album", repaired.toTagEdits().album)
        val conflict = row(mediaId = 3).copy(album = "Other")
        val ambiguous = analyzeLocalLibraryDoctor(listOf(known, unknown, conflict)).cleanupSuggestions.single()
        assertEquals("", ambiguous.suggestedAlbum)
    }

    @Test
    fun genreGroupsPreserveTracksAcrossDifferentSpellings() {
        val catalog = buildLocalLibraryCatalog(listOf(
            row(mediaId = 1).copy(genre = "Folk"),
            row(mediaId = 2).copy(genre = "folk")
        ))
        assertEquals("genre:folk", catalog.genres.single().key)
        assertEquals(2, catalog.genres.single().tracks.size)
    }

    private fun row(
        id: Long = 0L,
        mediaId: Long,
        title: String = "Track $mediaId",
        size: Long = 3_000_000L + mediaId,
        path: String = "Music/",
        volume: String = "external_primary",
        modified: Long = 1L,
        available: Boolean = true,
        missingSince: Long = 0L
    ): LocalMediaEntity = ScannedLocalAudio(
        volumeName = volume,
        mediaStoreId = mediaId,
        contentUri = "content://media/$volume/audio/media/$mediaId",
        filePath = "",
        relativePath = path,
        displayName = "$title.mp3",
        title = title,
        artist = "Artist",
        album = "Album",
        albumArtist = "",
        genre = "",
        year = 0,
        trackField = 0,
        trackText = "",
        discText = "",
        durationMs = 200_000L,
        mimeType = "audio/mpeg",
        bitrate = 0,
        sizeBytes = size,
        dateAddedMs = 1L,
        dateModifiedMs = modified,
        albumId = 5L
    ).toLocalMediaEntity(levyraTrackId = "", now = 1L).copy(id = id, available = available, missingSince = missingSince)
}
