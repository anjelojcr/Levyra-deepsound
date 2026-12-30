package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.domain.LevyraAmbientMode
import com.luc4n3x.levyra.domain.LevyraAmbientSettings
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupAmbientSettingsTest {

    @Test
    fun ambientSettingsRoundTripThroughBackupJson() {
        val settings = LevyraAmbientSettings(
            brightness = 0.72f,
            autoDim = false,
            autoDimAfterSeconds = 45,
            pixelShift = false,
            proximityBlackout = true,
            showLyrics = false,
            showCanvas = false,
            mode = LevyraAmbientMode.Spotlight,
            showClock = false,
            showTitle = false,
            showProgress = false,
            amoledBlack = false,
            immersive = true
        )

        val restored = backupAmbientSettingsFromJson(backupAmbientSettingsToJson(settings))

        assertEquals(settings, restored)
    }

    @Test
    fun nonFiniteBrightnessFallsBackToDefault() {
        val restored = backupAmbientSettingsFromJson(
            JSONObject().put("brightness", "NaN")
        )

        assertEquals(LevyraAmbientSettings().brightness, restored.brightness)
    }

    @Test
    fun legacyBackupsKeepImmersionAndGenreChangesOff() {
        val old = JSONObject().put("amoledBlack", false).put("autoMixEnabled", true)
        assertEquals(false, backupAmbientSettingsFromJson(old).immersive)
        val audio = backupAudioSettingsFromJson(old)
        assertEquals(false, audio.autoMixByGenre)
        assertEquals(true, audio.autoMixEnabled)
        val updated = backupAudioSettingsToJson(audio.copy(autoMixByGenre = true))
        assertEquals(true, backupAudioSettingsFromJson(updated).autoMixByGenre)
    }

    @Test
    fun missingAmbientSettingsUseCurrentDefaults() {
        assertEquals(LevyraAmbientSettings(), backupAmbientSettingsFromJson(null))
        assertEquals(LevyraAmbientSettings(), backupAmbientSettingsFromJson(JSONObject()))
    }
}
