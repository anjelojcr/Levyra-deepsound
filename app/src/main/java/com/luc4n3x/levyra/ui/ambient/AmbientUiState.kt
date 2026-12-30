package com.luc4n3x.levyra.ui.ambient

import androidx.compose.runtime.Immutable
import com.luc4n3x.levyra.domain.LevyraAmbientSettings
import com.luc4n3x.levyra.domain.LevyraCanvasQuality
import com.luc4n3x.levyra.feature.motion.MotionArtwork

@Immutable
internal data class AmbientUiState(
    val hasTrack: Boolean = false,
    val trackId: String = "",
    val thumbnailUrl: String = "",
    val largeThumbnailUrl: String = "",
    val immersiveMotion: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val artworkUrl: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lyricLine: String = "",
    val latencyProfiles: com.luc4n3x.levyra.data.LyricsLatencyProfiles = com.luc4n3x.levyra.data.LyricsLatencyProfiles(),
    val motionArtwork: MotionArtwork? = null,
    val animationsEnabled: Boolean = true,
    val accentStart: Int = 0,
    val accentEnd: Int = 0,
    val canvasQuality: LevyraCanvasQuality = LevyraCanvasQuality.Auto,
    val settings: LevyraAmbientSettings = LevyraAmbientSettings()
) {
    val hasAccent: Boolean get() = accentStart != 0 && accentEnd != 0
}
