package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.data.locallibrary.useOfflineLibrary
import com.luc4n3x.levyra.player.limitBackgroundPrefetch
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalFolderGroup
import com.luc4n3x.levyra.data.locallibrary.analyzeLocalLibraryDoctor
import com.luc4n3x.levyra.data.locallibrary.cleanDirtyTrackMetadata
import com.luc4n3x.levyra.domain.AppWallpaperPreset
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.resolveAppWallpaperActive
import com.luc4n3x.levyra.ui.resolveEffectiveWallpaperPreset
import com.luc4n3x.levyra.domain.queuePrefetchAllowed
import com.luc4n3x.levyra.ui.youtubemusic.YoutubeMusicTrackSort
import com.luc4n3x.levyra.ui.youtubemusic.filterAndSortYoutubeMusicTracks
import com.luc4n3x.levyra.feature.assistant.AssistantAction
import com.luc4n3x.levyra.feature.assistant.AssistantLibraryContext
import com.luc4n3x.levyra.feature.assistant.parseAiAssistantJsonReply
import com.luc4n3x.levyra.feature.assistant.parseOfflineAssistantCommand
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForkInnovationsTest {
    private fun track(id: String, title: String = "Song $id", artist: String = "Artist $id", streamUrl: String = ""): Track =
        Track(
            id = id,
            title = title,
            artist = artist,
            album = "Album $id",
            durationMs = 200_000L,
            streamUrl = streamUrl,
            videoUrl = "",
            thumbnailUrl = "",
            largeThumbnailUrl = "",
            source = "test",
            moodTags = emptySet(),
            energy = 50,
            vocal = 50,
            replayScore = 50,
            cacheScore = 0,
            accentStart = 0,
            accentEnd = 0
        )

    private fun localEntity(
        id: Long,
        title: String,
        artist: String,
        displayName: String,
        mimeType: String = "audio/mpeg",
        bitrate: Int = 192_000,
        sizeBytes: Long = 5_000_000L
    ): LocalMediaEntity = LocalMediaEntity(
        id = id,
        identityKey = "k-$id",
        contentUri = "content://media/external/audio/media/$id",
        volumeName = "external_primary",
        mediaStoreId = id,
        filePath = "/storage/emulated/0/Music/$displayName",
        relativePath = "Music/",
        displayName = displayName,
        folderKey = "music/",
        folderName = "Music",
        title = title,
        artist = artist,
        album = "Album",
        albumArtist = artist,
        genre = "Rock",
        composer = "",
        lyricist = "",
        comment = "",
        copyright = "",
        customTags = "",
        fullTagSearchText = "",
        year = 2025,
        trackNumber = 1,
        discNumber = 1,
        durationMs = 200_000L,
        mimeType = mimeType,
        bitrate = bitrate,
        sizeBytes = sizeBytes,
        dateAddedMs = id * 1000L,
        dateModifiedMs = id * 1000L,
        albumId = id,
        albumKey = "a-$id",
        artistKey = "ar-$id",
        contentFingerprint = "fp-$id",
        levyraTrackId = "",
        isLevyraDownload = false,
        available = true,
        missingSince = 0L,
        lastSeenAt = 1L
    )

    @Test
    fun momentsAndNotesSerializeRoundTripAndEnforceLoopBounds() {
        val m1 = TrackMoment("m1", "t1", "Solo", 62_000L, 95_000L, 100L)
        val m2 = TrackMoment("m2", "t1", "Drop", 12_000L, null, 200L)
        val note = MusicMemoryNote("t1", "Song 1", "Viaje dic 2026", 300L)
        val original = MomentsAndNotesSnapshot(listOf(m1, m2), mapOf("t1" to note))

        val restored = parseMomentsAndNotes(serializeMomentsAndNotes(original))
        assertEquals(2, restored.moments.size)
        assertEquals("Solo", restored.momentsFor("t1")[1].label)
        assertEquals(95_000L, restored.momentsFor("t1")[1].endMs)
        assertEquals("Viaje dic 2026", restored.noteFor("t1")?.note)

        assertEquals("01:02", formatMomentTimestamp(62_000L))
        assertFalse(shouldLoopMomentBack(94_999L, m1))
        assertTrue(shouldLoopMomentBack(95_000L, m1))
        assertFalse(shouldLoopMomentBack(99_000L, m2))
    }

    @Test
    fun contextDjPrefersMatchingRouteAndFallsBackToTimeBucket() {
        val tRock = track("r1", "Track 1", "Soda Stereo")
        val tPop = track("p1", "Track 2", "Daft Punk")
        val entries = listOf(
            ContextDjEntry(ContextTimeBucket.Night, ContextAudioRoute.Bluetooth, "daft punk", "Daft Punk", 5, 200L),
            ContextDjEntry(ContextTimeBucket.Night, ContextAudioRoute.Speaker, "soda stereo", "Soda Stereo", 2, 100L)
        )
        val btPick = resolveContextDjPick(entries, ContextTimeBucket.Night, ContextAudioRoute.Bluetooth, listOf(tRock, tPop))
        assertEquals("Daft Punk", btPick?.artistLabel)
        val wiredFallback = resolveContextDjPick(entries, ContextTimeBucket.Night, ContextAudioRoute.Wired, listOf(tRock, tPop))
        assertEquals("Daft Punk", wiredFallback?.artistLabel)
        assertEquals(ContextTimeBucket.Morning, ContextTimeBucket.forHour(8))
        assertEquals(ContextTimeBucket.Night, ContextTimeBucket.forHour(23))
    }

    @Test
    fun doctorCleansDirtyMetadataAndRanksLosslessDuplicatesFirst() {
        val (title1, artist1) = cleanDirtyTrackMetadata("01_Quevedo_-_Columbia_(Official_Video)_[320kbps]", "<unknown>")
        assertEquals("Columbia", title1)
        assertEquals("Quevedo", artist1)

        val mp3Low = localEntity(1L, "Instant Crush", "Daft Punk", "crush.mp3", "audio/mpeg", 128_000, 3_000_000L)
        val flacBest = localEntity(2L, "Instant Crush (Official Audio)", "Daft Punk", "crush.flac", "audio/flac", 950_000, 28_000_000L)
        val report = analyzeLocalLibraryDoctor(listOf(mp3Low, flacBest))
        assertEquals(1, report.duplicates.size)
        assertEquals(flacBest.id, report.duplicates.first().best.id)
        assertEquals(listOf(mp3Low.id), report.duplicates.first().redundant.map { it.id })
        assertEquals(1, report.cleanupSuggestions.size)
        assertEquals("Instant Crush", report.cleanupSuggestions.first().suggestedTitle)
    }

    @Test
    fun offlineAndAiAssistantParseCommandsAndStructuredActions() {
        val rockTrack = track("local:1", "Musica Ligera", "Soda Stereo", "content://media/1")
        val favTrack = track("fav-1", "One More Time", "Daft Punk")
        val folder = LocalFolderGroup("music/rock", "Rock", "/Music/Rock", "primary", 200_000L, listOf(rockTrack))
        val ctx = AssistantLibraryContext(
            currentTrack = favTrack,
            currentLyrics = emptyList(),
            localSongs = listOf(rockTrack),
            localMediaByUri = emptyMap(),
            localFolders = listOf(folder),
            favorites = listOf(favTrack),
            recentListens = emptyList(),
            languageCode = "es"
        )

        val sleep = parseOfflineAssistantCommand("duerme en 25 min", ctx)
        assertEquals(AssistantAction.SetSleepTimer(25), sleep?.action)

        val lite = parseOfflineAssistantCommand("activa modo ultra ligero", ctx)
        assertEquals(AssistantAction.SetUltraLite(true), lite?.action)

        val folderCmd = parseOfflineAssistantCommand("pon carpeta Rock en aleatorio", ctx)
        assertTrue(folderCmd?.action is AssistantAction.PlayTracks)
        assertTrue((folderCmd?.action as AssistantAction.PlayTracks).shuffle)

        val aiJson = """{"reply":"Te armé una mezcla rápida.","action":"create_playlist","playlist_name":"Noche","track_ids":["local:1","fav-1"]}"""
        val aiOutcome = parseAiAssistantJsonReply(aiJson, listOf(rockTrack, favTrack))
        assertTrue(aiOutcome.usedAi)
        assertTrue(aiOutcome.action is AssistantAction.CreatePlaylist)
        val created = aiOutcome.action as AssistantAction.CreatePlaylist
        assertEquals("Noche", created.name)
        assertEquals(listOf("local:1", "fav-1"), created.tracks.map { it.id })
    }

    @Test
    fun adaptiveOptionsAreOptInAndSurviveBackup() {
        val legacy = backupInterfaceSettingsFromJson(JSONObject())
        assertFalse(legacy.adaptiveLocalPlayback)
        assertFalse(legacy.smartPowerSaving)
        val updated = legacy.copy(smartPowerSaving = true, adaptiveLocalPlayback = true)
        val restored = backupInterfaceSettingsFromJson(backupInterfaceSettingsToJson(updated))
        assertTrue(restored.smartPowerSaving)
        assertTrue(restored.adaptiveLocalPlayback)
        assertEquals(legacy, restored.copy(smartPowerSaving = false, adaptiveLocalPlayback = false))
    }

    @Test
    fun savingRespectsChargingAndNetworkFallbackRequiresConsent() {
        assertFalse(limitBackgroundPrefetch(false, false, true))
        assertFalse(limitBackgroundPrefetch(true, true, false))
        assertTrue(limitBackgroundPrefetch(true, false, false))
        assertTrue(limitBackgroundPrefetch(true, true, true))
        assertFalse(useOfflineLibrary(false, false, true))
        assertFalse(useOfflineLibrary(true, true, false))
        assertTrue(useOfflineLibrary(true, false, false))
        assertTrue(useOfflineLibrary(true, true, true))
    }

    @Test
    fun ultraLiteAndCacheLimitBackupRoundTripAndNormalize() {
        val settings = LevyraInterfaceSettings(ultraLiteMode = true, cacheLimitMb = 512)
        val restored = backupInterfaceSettingsFromJson(backupInterfaceSettingsToJson(settings))
        assertTrue(restored.ultraLiteMode)
        assertEquals(512, restored.cacheLimitMb)

        val legacy = backupInterfaceSettingsFromJson(JSONObject())
        assertFalse(legacy.ultraLiteMode)
        assertEquals(0, legacy.cacheLimitMb)
        assertEquals(64, LevyraInterfaceSettings.normalizeCacheLimitMb(10))
        assertEquals(2048, LevyraInterfaceSettings.normalizeCacheLimitMb(9999))
        assertNotNull(LevyraCacheBudgetManager.formatMegabytes(5 * 1024 * 1024L))
    }

    @Test
    fun appWallpaperPresetBackupRoundTripsAndNormalizesBounds() {
        val configured = LevyraInterfaceSettings(
            appWallpaperPreset = AppWallpaperPreset.AnimeNeon,
            appWallpaperDimPercent = 95,
            appWallpaperBlurDp = 30
        ).normalized()
        assertEquals(85, configured.appWallpaperDimPercent)
        assertEquals(20, configured.appWallpaperBlurDp)
        assertTrue(resolveAppWallpaperActive(configured))

        val restored = backupInterfaceSettingsFromJson(backupInterfaceSettingsToJson(configured))
        assertEquals(AppWallpaperPreset.AnimeNeon, restored.appWallpaperPreset)
        assertEquals(85, restored.appWallpaperDimPercent)
        assertEquals(20, restored.appWallpaperBlurDp)

        val legacy = backupInterfaceSettingsFromJson(JSONObject())
        assertEquals(AppWallpaperPreset.None, legacy.appWallpaperPreset)
        assertEquals(LevyraInterfaceSettings.DEFAULT_APP_WALLPAPER_DIM_PERCENT, legacy.appWallpaperDimPercent)
        assertEquals(0, legacy.appWallpaperBlurDp)
        assertFalse(resolveAppWallpaperActive(legacy))
        assertFalse(resolveAppWallpaperActive(LevyraInterfaceSettings(appWallpaperPreset = AppWallpaperPreset.Custom, appWallpaperPath = "")))
        assertEquals(AppWallpaperPreset.LandscapeAurora, AppWallpaperPreset.from("landscape_aurora"))
        assertEquals(AppWallpaperPreset.None, AppWallpaperPreset.from("bogus"))
    }

    @Test
    fun youtubeMusicTrackFilterAndSortHandleQueriesAndOrders() {
        val list = listOf(
            track("1", "Zebra", "Beta"),
            track("2", "Alpha", "Gamma"),
            track("3", "Middle", "Alpha")
        )
        assertEquals(listOf("1", "2", "3"), filterAndSortYoutubeMusicTracks(list, "  ", YoutubeMusicTrackSort.Original).map { it.id })
        assertEquals(listOf("2", "3", "1"), filterAndSortYoutubeMusicTracks(list, "", YoutubeMusicTrackSort.Title).map { it.id })
        assertEquals(listOf("3", "1", "2"), filterAndSortYoutubeMusicTracks(list, "", YoutubeMusicTrackSort.Artist).map { it.id })
        assertEquals(listOf("3", "2", "1"), filterAndSortYoutubeMusicTracks(list, "", YoutubeMusicTrackSort.Reversed).map { it.id })
        assertEquals(listOf("2", "3"), filterAndSortYoutubeMusicTracks(list, "alp", YoutubeMusicTrackSort.Title).map { it.id })
    }

    @Test
    fun wallpaperAutoRotateAndPreloadWifiOnlyRespectDefaultsAndBounds() {
        val rotating = LevyraInterfaceSettings(appWallpaperAutoRotate = true)
        assertTrue(resolveAppWallpaperActive(rotating))
        val dayPreset = resolveEffectiveWallpaperPreset(rotating, dayOfYear = 10, hourOfDay = 12)
        val nightPreset = resolveEffectiveWallpaperPreset(rotating, dayOfYear = 10, hourOfDay = 22)
        assertTrue(dayPreset != nightPreset)
        assertTrue(dayPreset != AppWallpaperPreset.None && dayPreset != AppWallpaperPreset.Custom)
        val custom = LevyraInterfaceSettings(appWallpaperPreset = AppWallpaperPreset.Custom, appWallpaperAutoRotate = true)
        assertEquals(AppWallpaperPreset.Custom, resolveEffectiveWallpaperPreset(custom, dayOfYear = 10, hourOfDay = 12))
        assertTrue(backupInterfaceSettingsFromJson(backupInterfaceSettingsToJson(rotating)).appWallpaperAutoRotate)

        val wifiOnly = com.luc4n3x.levyra.domain.LevyraAudioSettings(preloadNextTrack = true, preloadNextTrackWifiOnly = true)
        assertTrue(queuePrefetchAllowed(wifiOnly, unmetered = true))
        assertFalse(queuePrefetchAllowed(wifiOnly, unmetered = false))
        val defaultAudio = com.luc4n3x.levyra.domain.LevyraAudioSettings()
        assertTrue(queuePrefetchAllowed(defaultAudio, unmetered = false))
    }
}
