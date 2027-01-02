package com.luc4n3x.levyra.data

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerPhotoTest {
    @Test
    fun oldWallpaperAndPlayerSettingsDoNotEnableAPhoto() {
        val old = preferencesOf(
            stringPreferencesKey("ui_app_wallpaper_path") to "background.jpg",
            intPreferencesKey("ui_app_wallpaper_blur") to 5,
            stringPreferencesKey("ui_player_background") to "Aurora"
        )
        assertEquals(PlayerPhoto(), playerPhoto(old))
    }

    @Test
    fun keepsIndependentControlsAndClampsRestoredValues() {
        fun restored(id: Long, blur: Int, light: Int, fade: Int) = playerPhoto(preferencesOf(
            longPreferencesKey("player_photo_id") to id,
            intPreferencesKey("player_photo_blur") to blur,
            intPreferencesKey("player_photo_brightness") to light,
            intPreferencesKey("player_photo_transparency") to fade
        ))
        val photo = restored(42, 8, 120, 75)
        assertEquals(42L, photo.id)
        assertEquals(8, photo.blurDp)
        assertEquals(1.2f, photo.light, 0.0001f)
        assertEquals(0.25f, photo.opacity, 0.0001f)
        assertEquals(PlayerPhoto(0L, 32, 150, 0), restored(-42, 42, 201, -1))
        assertEquals(0f, restored(42, 0, 100, 100).opacity, 0f)
    }
}
