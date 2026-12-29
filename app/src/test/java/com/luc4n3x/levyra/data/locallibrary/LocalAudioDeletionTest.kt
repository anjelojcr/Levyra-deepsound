package com.luc4n3x.levyra.data.locallibrary

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAudioDeletionTest {
    @Test fun acceptsOnlyTheSelectedAudioItemOnItsVolume() {
        assertTrue(isLocalAudioDeleteUri("content://media/external_primary/audio/media/12", "external_primary", 12))
        assertTrue(isLocalAudioDeleteUri("content://media/external/audio/media/12", "external", 12))
        assertTrue(isLocalAudioDeleteUri("content://media/1234-abcd/audio/media/12", "1234-abcd", 12))
        assertFalse(isLocalAudioDeleteUri("content://media/external/audio/media/13", "external", 12))
        assertFalse(isLocalAudioDeleteUri("content://media/external/audio/media/12", "external_primary", 12))
    }

    @Test fun rejectsCollectionsNonAudioProvidersAndUriOverrides() {
        listOf(
            "content://media/external/audio/media",
            "content://media/external/video/media/12",
            "content://downloads/external/audio/media/12",
            "content://media/external/audio/media/12?selection=all",
            "content://media/external/audio/media/12#fragment",
            "content://user@media/external/audio/media/12",
            "content://media:80/external/audio/media/12",
            "content://media/external/audio/media/%31%32",
            "content://media/external/audio/media/../12",
            "file:///storage/emulated/0/Music/song.mp3",
            "https://media/external/audio/media/12",
            "not a uri"
        ).forEach { assertFalse(it, isLocalAudioDeleteUri(it, "external", 12)) }
        assertFalse(isLocalAudioDeleteUri("content://media/external/audio/media/0", "external", 0))
    }
}
