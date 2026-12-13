package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.data.homeCoverSampleSize
import com.luc4n3x.levyra.domain.HomeCoverMode
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun yourMusicPrefersCurrentTrackAndFallsBackToPool() {
        val current = track("now")
        val pool = listOf(track("fav"), track("local", "levyra-local-art://1"))
        assertEquals(current, selectHomeCoverTrack(current, pool, HomeCoverMode.YourMusic, rotationSeed = 5))
        assertEquals(pool.first(), selectHomeCoverTrack(track("noart", ""), pool, HomeCoverMode.YourMusic, rotationSeed = 5))
        assertNull(selectHomeCoverTrack(null, listOf(track("empty", "")), HomeCoverMode.YourMusic, rotationSeed = 0))
    }

    @Test
    fun autoRotateCyclesDeterministicallyAcrossDistinctArtworkPool() {
        val a = track("a")
        val b = track("b")
        val c = track("c", "levyra-local-art://3")
        val pool = buildHomeCoverMusicPool(
            recentListens = listOf(a),
            favorites = listOf(a, b),
            localSongs = listOf(c, track("blank", "")),
            spotlightTracks = listOf(b)
        )
        assertEquals(listOf(a, b, c), pool)
        assertEquals(a, selectHomeCoverTrack(null, pool, HomeCoverMode.AutoRotate, rotationSeed = 0))
        assertEquals(b, selectHomeCoverTrack(null, pool, HomeCoverMode.AutoRotate, rotationSeed = 1))
        assertEquals(c, selectHomeCoverTrack(null, pool, HomeCoverMode.AutoRotate, rotationSeed = 2))
        assertEquals(a, selectHomeCoverTrack(null, pool, HomeCoverMode.AutoRotate, rotationSeed = 3))
        assertEquals(c, selectHomeCoverTrack(null, pool, HomeCoverMode.AutoRotate, rotationSeed = -1))
    }

    @Test
    fun homeCoverSamplingKeepsLongEdgeBounded() {
        assertEquals(1, homeCoverSampleSize(1000, 800, 1280))
        assertEquals(2, homeCoverSampleSize(3000, 2000, 1280))
        assertEquals(4, homeCoverSampleSize(6000, 4000, 1280))
    }
}
