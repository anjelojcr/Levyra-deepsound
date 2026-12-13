package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.data.backupInterfaceSettingsFromJson
import com.luc4n3x.levyra.data.backupInterfaceSettingsToJson
import com.luc4n3x.levyra.data.homeCoverSampleSize
import com.luc4n3x.levyra.data.locallibrary.LocalAlbumGroup
import com.luc4n3x.levyra.data.locallibrary.LocalFolderGroup
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.HomeCoverMode
import com.luc4n3x.levyra.domain.HomeCoverSource
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.library.orderFoldersWithPinnedFirst
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCoverSettingsTest {
    private fun track(id: String, art: String = "https://example.com/$id.jpg"): Track =
        Track(
            id = id,
            title = "Title $id",
            artist = "Artist $id",
            album = "Album $id",
            durationMs = 180_000L,
            streamUrl = "",
            videoUrl = "",
            thumbnailUrl = art,
            largeThumbnailUrl = art,
            source = "test",
            moodTags = emptySet(),
            energy = 50,
            vocal = 50,
            replayScore = 50,
            cacheScore = 0,
            accentStart = 0,
            accentEnd = 0
        )

    private fun album(id: String, art: String = "https://example.com/album-$id.jpg"): AlbumHit =
        AlbumHit(
            title = "Album $id",
            artist = "Artist $id",
            year = "2026",
            thumbnailUrl = art,
            query = "Album $id",
            browseId = id
        )

    @Test
    fun homeCoverModeParsesStorageIdsAndFallsBackToYourMusic() {
        assertEquals(HomeCoverMode.YourMusic, HomeCoverMode.from("your_music"))
        assertEquals(HomeCoverMode.AutoRotate, HomeCoverMode.from("auto_rotate"))
        assertEquals(HomeCoverMode.Custom, HomeCoverMode.from("custom"))
        assertEquals(HomeCoverMode.Original, HomeCoverMode.from("original"))
        assertEquals(HomeCoverMode.YourMusic, HomeCoverMode.from("unknown"))
        assertEquals(HomeCoverMode.YourMusic, HomeCoverMode.from(null))
    }

    @Test
    fun interfaceSettingsNormalizeStartTabAndCustomArtist() {
        val valid = LevyraInterfaceSettings(
            startTab = LevyraTab.Device,
            homeCoverCustomArtist = "  Linkin Park  "
        ).normalized()
        assertEquals(LevyraTab.Device, valid.startTab)
        assertEquals("Linkin Park", valid.homeCoverCustomArtist)

        val invalid = LevyraInterfaceSettings(startTab = LevyraTab.Player).normalized()
        assertEquals(LevyraTab.Home, invalid.startTab)
    }

    @Test
    fun collectionPoolPullsFromYoutubeMusicPlaylistsAlbumsDownloadsFavoritesAndLocalAlbums() {
        val ytm = album("ytm-pl", "https://lh3.googleusercontent.com/ytm=w226-h226")
        val playlist = Playlist(
            id = "pl-1",
            name = "My Mix",
            coverUrl = "https://example.com/pl-cover.jpg",
            tracks = listOf(track("t1", "https://example.com/t1.jpg")),
            createdAt = 1L,
            updatedAt = 2L
        )
        val savedAlbum = album("alb-1", "https://example.com/saved-album.jpg")
        val download = DownloadedTrack(
            id = 1L,
            trackId = "dl-1",
            title = "Saved Song",
            artist = "Saved Artist",
            album = "Saved Album",
            durationMs = 180_000L,
            fileName = "saved.m4a",
            uri = "content://downloads/1",
            mimeType = "audio/mp4",
            embeddedMetadata = true,
            savedAt = 10L,
            artworkUrl = "https://example.com/dl-cover.jpg"
        )
        val favorite = track("fav-1", "https://example.com/fav.jpg")
        val localAlbum = LocalAlbumGroup(
            key = "local-1",
            title = "Device Album",
            artist = "Local Artist",
            year = "2025",
            artworkModel = "levyra-local-art://album-1",
            durationMs = 200_000L,
            tracks = listOf(track("loc-1", "levyra-local-art://album-1"))
        )

        val pool = buildHomeCoverCollectionPool(
            youtubeMusicAlbums = listOf(ytm),
            playlists = listOf(playlist),
            homeAlbums = listOf(savedAlbum),
            downloads = listOf(download),
            favorites = listOf(favorite),
            localAlbums = listOf(localAlbum),
            spotlightTracks = listOf(track("spot-1", "https://example.com/spot.jpg"))
        )

        assertEquals(
            listOf("ytm:ytm-pl", "playlist:pl-1", "pl-track:pl-1:t1", "album:alb-1", "dl:dl-1", "fav:fav-1", "local-album:local-1"),
            pool.map { it.key }
        )
    }

    @Test
    fun autoRotateStaysIndependentOfCurrentTrackAndSkipsFailedCovers() {
        val pool = buildHomeCoverCollectionPool(
            youtubeMusicAlbums = listOf(album("ytm-1"), album("ytm-2")),
            playlists = emptyList(),
            homeAlbums = listOf(album("alb-3")),
            downloads = emptyList(),
            favorites = emptyList(),
            localAlbums = emptyList(),
            spotlightTracks = emptyList()
        )
        val playingA = track("playing-a", "https://example.com/playing-a.jpg")
        val playingB = track("playing-b", "https://example.com/playing-b.jpg")

        val pickWhilePlayingA = selectHomeCoverArtwork(playingA, pool, HomeCoverMode.AutoRotate, rotationSeed = 0)
        val pickWhilePlayingB = selectHomeCoverArtwork(playingB, pool, HomeCoverMode.AutoRotate, rotationSeed = 0)
        assertEquals(pickWhilePlayingA, pickWhilePlayingB)
        assertEquals("ytm:ytm-1", pickWhilePlayingA?.key)

        val afterFailure = selectHomeCoverArtwork(
            currentTrack = playingA,
            collectionPool = pool,
            mode = HomeCoverMode.AutoRotate,
            rotationSeed = 0,
            failedKeys = setOf("ytm:ytm-1")
        )
        assertEquals("ytm:ytm-2", afterFailure?.key)

        val allFailed = selectHomeCoverArtwork(
            currentTrack = playingA,
            collectionPool = pool,
            mode = HomeCoverMode.AutoRotate,
            rotationSeed = 0,
            failedKeys = pool.mapTo(HashSet()) { it.key }
        )
        assertNull(allFailed)
    }

    @Test
    fun yourMusicPrefersCurrentTrackAndFallsBackWhenCurrentFails() {
        val current = track("now")
        val pool = buildHomeCoverCollectionPool(
            youtubeMusicAlbums = listOf(album("ytm-1")),
            playlists = emptyList(),
            homeAlbums = emptyList(),
            downloads = emptyList(),
            favorites = emptyList(),
            localAlbums = emptyList(),
            spotlightTracks = emptyList()
        )
        assertEquals("now:now", selectHomeCoverArtwork(current, pool, HomeCoverMode.YourMusic, rotationSeed = 0)?.key)
        assertEquals(
            "ytm:ytm-1",
            selectHomeCoverArtwork(current, pool, HomeCoverMode.YourMusic, rotationSeed = 0, failedKeys = setOf("now:now"))?.key
        )
    }

    @Test
    fun heroArtworkCandidatesDeduplicateAndKeepRawFallback() {
        val candidates = homeHeroArtworkCandidates(
            url = "https://lh3.googleusercontent.com/abc=w1200-h1200",
            fallbackUrl = "https://lh3.googleusercontent.com/abc=w226-h226",
            highRes = true
        )
        assertTrue(candidates.size >= 2)
        assertTrue(candidates.last().contains("w226-h226"))
    }

    @Test
    fun homeCoverSamplingKeepsLongEdgeBounded() {
        assertEquals(1, homeCoverSampleSize(1000, 800, 1280))
        assertEquals(2, homeCoverSampleSize(3000, 2000, 1280))
        assertEquals(4, homeCoverSampleSize(6000, 4000, 1280))
    }

    @Test
    fun rotateIntervalNormalizesSafelyAndDefaultsToTenSeconds() {
        assertEquals(10, LevyraInterfaceSettings().homeCoverRotateSeconds)
        assertEquals(0, LevyraInterfaceSettings.normalizeHomeCoverRotateSeconds(0))
        assertEquals(0, LevyraInterfaceSettings.normalizeHomeCoverRotateSeconds(-5))
        assertEquals(5, LevyraInterfaceSettings.normalizeHomeCoverRotateSeconds(2))
        assertEquals(15, LevyraInterfaceSettings.normalizeHomeCoverRotateSeconds(15))
        assertEquals(60, LevyraInterfaceSettings.normalizeHomeCoverRotateSeconds(60))
        assertEquals(300, LevyraInterfaceSettings.normalizeHomeCoverRotateSeconds(999))
    }

    @Test
    fun failedCoverKeysResetOnlyWhenReconnectingFromOffline() {
        val failed = setOf("ytm:a")
        assertTrue(shouldResetFailedHomeCoverKeys(wasOffline = true, isOffline = false, failedKeys = failed))
        assertFalse(shouldResetFailedHomeCoverKeys(wasOffline = false, isOffline = false, failedKeys = failed))
        assertFalse(shouldResetFailedHomeCoverKeys(wasOffline = true, isOffline = true, failedKeys = failed))
        assertFalse(shouldResetFailedHomeCoverKeys(wasOffline = true, isOffline = false, failedKeys = emptySet()))
    }

    @Test
    fun collectionPoolPopulatesActionTargetsAndDispatchesOpenActions() {
        val ytm = album("ytm-1")
        val savedPl = Playlist(
            id = "pl-42",
            name = "Roadtrip",
            coverUrl = "https://example.com/pl42.jpg",
            tracks = emptyList(),
            createdAt = 1L,
            updatedAt = 2L
        )
        val homeAlb = album("home-1")
        val dl = DownloadedTrack(
            id = 7L,
            trackId = "dl-7",
            title = "Offline Song",
            artist = "Artist DL",
            album = "DL Album",
            durationMs = 200_000L,
            fileName = "song.m4a",
            uri = "content://downloads/7",
            mimeType = "audio/mp4",
            embeddedMetadata = true,
            savedAt = 1L,
            artworkUrl = "https://example.com/dl7.jpg"
        )
        val fav = track("fav-1")
        val localTrack = track("local:1", "levyra-local-art://1")
        val localAlb = LocalAlbumGroup(
            key = "local-alb-1",
            title = "Local Album",
            artist = "Local Artist",
            year = "2025",
            artworkModel = "levyra-local-art://1",
            durationMs = 180_000L,
            tracks = listOf(localTrack)
        )

        val pool = buildHomeCoverCollectionPool(
            youtubeMusicAlbums = listOf(ytm),
            playlists = listOf(savedPl),
            homeAlbums = listOf(homeAlb),
            downloads = listOf(dl),
            favorites = listOf(fav),
            localAlbums = listOf(localAlb),
            spotlightTracks = emptyList()
        )
        val opened = ArrayList<String>()
        pool.forEach { item ->
            assertTrue(
                openHomeCoverTarget(
                    target = item.target,
                    downloads = listOf(dl),
                    onOpenYoutubeMusic = { opened += "ytm:${it.browseId}" },
                    onOpenPlaylist = { opened += "pl:$it" },
                    onOpenAlbum = { opened += "alb:${it.browseId}" },
                    onPlayDownloaded = { chosen, _ -> opened += "dl:${chosen.trackId}" },
                    onPlayLocalTracks = { tracks, first -> opened += "local:${tracks.size}:${first.id}" },
                    onPlayTracks = { _, first -> opened += "track:${first.id}" }
                )
            )
        }
        assertEquals(
            listOf("ytm:ytm-1", "pl:pl-42", "alb:home-1", "dl:dl-7", "track:fav-1", "local:1:local:1"),
            opened
        )
        assertFalse(
            openHomeCoverTarget(
                target = null,
                downloads = emptyList(),
                onOpenYoutubeMusic = null,
                onOpenPlaylist = {},
                onOpenAlbum = {},
                onPlayDownloaded = { _, _ -> },
                onPlayLocalTracks = { _, _ -> },
                onPlayTracks = { _, _ -> }
            )
        )
    }

    @Test
    fun backupRoundTripsStartTabAndHomeCoverSettingsAndDefaultsLegacyBackups() {
        val configured = LevyraInterfaceSettings(
            startTab = LevyraTab.Device,
            homeCoverMode = HomeCoverMode.AutoRotate,
            homeCoverRotateSeconds = 30,
            homeCoverShowRotateButton = false,
            homeCoverSources = setOf(HomeCoverSource.YoutubeMusic, HomeCoverSource.Playlists),
            homeCoverCustomArtist = "Daft Punk",
            pinnedLocalFolders = setOf("music/rock", "music/gym")
        )
        val json = backupInterfaceSettingsToJson(configured)
        val restored = backupInterfaceSettingsFromJson(json)
        assertEquals(LevyraTab.Device, restored.startTab)
        assertEquals(HomeCoverMode.AutoRotate, restored.homeCoverMode)
        assertEquals(30, restored.homeCoverRotateSeconds)
        assertFalse(restored.homeCoverShowRotateButton)
        assertEquals(setOf(HomeCoverSource.YoutubeMusic, HomeCoverSource.Playlists), restored.homeCoverSources)
        assertEquals("Daft Punk", restored.homeCoverCustomArtist)
        assertEquals(setOf("music/rock", "music/gym"), restored.pinnedLocalFolders)

        val legacy = backupInterfaceSettingsFromJson(JSONObject())
        assertEquals(LevyraTab.Home, legacy.startTab)
        assertEquals(HomeCoverMode.YourMusic, legacy.homeCoverMode)
        assertEquals(LevyraInterfaceSettings.DEFAULT_HOME_COVER_ROTATE_SECONDS, legacy.homeCoverRotateSeconds)
        assertTrue(legacy.homeCoverShowRotateButton)
        assertEquals(HomeCoverSource.ALL, legacy.homeCoverSources)
        assertEquals("", legacy.homeCoverCustomArtist)
        assertTrue(legacy.pinnedLocalFolders.isEmpty())
    }

    @Test
    fun collectionPoolFiltersBySelectedHomeCoverSources() {
        val pool = buildHomeCoverCollectionPool(
            youtubeMusicAlbums = listOf(album("ytm-1")),
            playlists = listOf(Playlist("pl-1", "Mix", "https://example.com/pl.jpg", emptyList(), 1L, 1L)),
            homeAlbums = listOf(album("home-1")),
            downloads = emptyList(),
            favorites = listOf(track("fav-1")),
            localAlbums = emptyList(),
            spotlightTracks = emptyList(),
            enabledSources = setOf(HomeCoverSource.Playlists)
        )
        assertEquals(listOf("playlist:pl-1"), pool.map { it.key })
        assertEquals(HomeCoverSource.ALL, HomeCoverSource.parseStorage(""))
        assertEquals(HomeCoverSource.ALL, HomeCoverSource.parseStorage("invalid"))
        assertEquals(
            setOf(HomeCoverSource.YoutubeMusic, HomeCoverSource.LocalAlbums),
            HomeCoverSource.parseStorage(HomeCoverSource.encodeStorage(setOf(HomeCoverSource.YoutubeMusic, HomeCoverSource.LocalAlbums)))
        )
    }

    @Test
    fun pinnedFoldersSortAheadOfUnpinnedFoldersPreservingOrder() {
        val folders = listOf(
            LocalFolderGroup("f1", "Alpha", "/Alpha", "primary", 10L, emptyList()),
            LocalFolderGroup("f2", "Beta", "/Beta", "primary", 10L, emptyList()),
            LocalFolderGroup("f3", "Gamma", "/Gamma", "primary", 10L, emptyList())
        )
        val ordered = orderFoldersWithPinnedFirst(folders, setOf("f3", "f1"))
        assertEquals(listOf("f1", "f3", "f2"), ordered.map { it.key })
    }
}
