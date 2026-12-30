package com.luc4n3x.levyra.ui.ambient

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.data.ArtworkPalette
import com.luc4n3x.levyra.data.ArtworkPaletteCache
import com.luc4n3x.levyra.domain.LevyraAmbientSettings
import com.luc4n3x.levyra.domain.SpectrumVisualizerStyle
import com.luc4n3x.levyra.ui.SettingsToggle
import com.luc4n3x.levyra.ui.artwork.rememberArtworkPalette
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.SpectrumText
import com.luc4n3x.levyra.ui.i18n.spectrumCopy
import com.luc4n3x.levyra.ui.lyrics.rememberLyricsAudioOutputRoute
import com.luc4n3x.levyra.ui.player.ReactiveAuraBackdrop
import com.luc4n3x.levyra.ui.player.ReactiveAuraStyle
import com.luc4n3x.levyra.ui.player.SpectrumVisualizer

@Composable
internal fun AmbientImmersionToggle(settings: LevyraAmbientSettings, onChange: (LevyraAmbientSettings) -> Unit) {
    val strings = LocalLevyraStrings.current
    SettingsToggle(
        icon = Icons.Rounded.GraphicEq,
        title = strings.immersiveSection,
        subtitle = strings.value("ambientImmersion"),
        checked = settings.immersive,
        onCheckedChange = { onChange(settings.copy(immersive = it)) }
    )
}

@Composable
internal fun AmbientImmersion(state: AmbientUiState, palette: AmbientPalette) {
    val fallback = remember(state.accentStart, state.accentEnd, palette) {
        if (state.hasAccent) ArtworkPalette(state.accentStart, state.accentEnd)
        else ArtworkPalette(palette.accent.toArgb(), palette.glow.toArgb())
    }
    val paletteKey = remember(state.trackId, state.thumbnailUrl, state.largeThumbnailUrl) {
        ArtworkPaletteCache.key(state.trackId, state.thumbnailUrl, state.largeThumbnailUrl)
    }
    val art by rememberArtworkPalette(paletteKey, state.artworkUrl, fallback, retainPreviousUntilLoaded = true)
    val primary = animateColorAsState(Color(art.start), tween(750), label = "ambient-primary")
    val secondary = animateColorAsState(Color(art.end), tween(750), label = "ambient-secondary")
    if (!state.settings.amoledBlack) {
        ReactiveAuraBackdrop(
            primary = primary,
            secondary = secondary,
            base = rememberUpdatedState(palette.background),
            isPlaying = state.isPlaying,
            animationsEnabled = true,
            style = ReactiveAuraStyle.Default,
            focusY = 0.36f,
            modifier = Modifier.fillMaxSize()
        )
    }
    val route = rememberLyricsAudioOutputRoute()
    Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        SpectrumVisualizer(
            style = SpectrumVisualizerStyle.CURVE,
            outputLatencyOffsetMs = state.latencyProfiles.resolve(route?.stableKey, route?.bluetooth == true),
            accent = Color(art.start),
            description = LocalLevyraStrings.current.spectrumCopy[SpectrumText.Accessibility],
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(24.dp)
        )
    }
}

@Composable
internal fun AmbientLine(line: String, animate: Boolean, content: @Composable (String) -> Unit) {
    if (animate) {
        AnimatedContent(
            targetState = line,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 4 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 4 })
            },
            label = "ambient-line"
        ) { content(it) }
    } else {
        content(line)
    }
}
