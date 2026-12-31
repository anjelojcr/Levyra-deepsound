package com.luc4n3x.levyra.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.domain.ListeningStudio
import com.luc4n3x.levyra.domain.SpectrumVisualizerStyle
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.visualizer.SpectrumEngine
import com.luc4n3x.levyra.ui.CoverImage
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.lyrics.rememberLyricsAudioOutputRoute
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import com.luc4n3x.levyra.viewmodel.PlayerViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun LiveStageEntry(viewModel: PlayerViewModel, state: LevyraUiState, modifier: Modifier) {
    val studio by ListeningStudio.options.collectAsStateWithLifecycle()
    if (StudioFeature.Stage !in studio) return
    val track = state.currentTrack ?: return
    val strings = LocalLevyraStrings.current
    var show by remember { mutableStateOf(false) }
    var driving by remember { mutableStateOf(false) }
    var style by remember { mutableStateOf(SpectrumVisualizerStyle.ANALYZER) }
    TextButton({ show = true }, modifier.statusBarsPadding()) { Text("Live 3D") }
    if (!show) return
    val dynamic = !driving && StudioFeature.Travel !in studio && StudioFeature.Black !in studio && state.animationsEnabled
    val accent = Color(track.accentStart).copy(alpha = 1f)
    val inverted = StudioFeature.InvertSwipe in studio
    val route = rememberLyricsAudioOutputRoute()
    val latency = state.lyricsLatencyProfiles.resolve(route?.stableKey, route?.bluetooth == true)
    Dialog({ show = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { show = false }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (dynamic) {
                val frame = SpectrumEngine.frame.collectAsStateWithLifecycle()
                val secondary = Color(track.accentEnd).copy(alpha = 1f)
                Canvas(Modifier.fillMaxSize()) {
                    val bars = frame.value?.bars
                    val bass = bars?.firstOrNull() ?: 0f
                    val mid = bars?.getOrNull(bars.size / 2) ?: 0f
                    drawRect(Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.66f), Color.Transparent),
                        Offset(size.width * (0.16f + mid * 0.5f), size.height * 0.24f),
                        size.maxDimension * (0.48f + bass * 0.3f)
                    ))
                    drawRect(Brush.radialGradient(
                        listOf(secondary.copy(alpha = 0.56f), Color.Transparent),
                        Offset(size.width * 0.89f, size.height * (0.85f - bass * 0.32f)), size.maxDimension * 0.7f
                    ))
                }
            }
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ show = false }) { Text(strings.value("close"), color = Color.White) }
                    Spacer(Modifier.weight(1f))
                    FilterChip(driving, { driving = !driving }, label = {
                        Text(strings.value("driveMode"), color = if (driving) MaterialTheme.colorScheme.onSecondaryContainer else Color.White)
                    })
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f).pointerInput(inverted) {
                        var distance = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { distance = 0f },
                            onDragEnd = {
                                if (abs(distance) > 72.dp.toPx()) {
                                    if ((distance < 0f) != inverted) viewModel.next() else viewModel.previous()
                                }
                            }
                        ) { change, amount -> change.consume(); distance += amount }
                    },
                    contentAlignment = Alignment.Center
                ) {
                    if (!driving) {
                        val frame = if (dynamic) SpectrumEngine.frame.collectAsStateWithLifecycle() else null
                        CoverImage(track, Modifier.fillMaxSize(0.81f).aspectRatio(1f, true).graphicsLayer {
                            val level = frame?.value?.bars?.firstOrNull() ?: 0f
                            cameraDistance = density * 18f
                            rotationY = if (dynamic) -11f + 20f * level else 0f
                            rotationX = level * 8f
                            scaleX = 0.96f + level * 0.04f
                            scaleY = scaleX
                        }.clip(RoundedCornerShape(28.dp)), highRes = true)
                    } else {
                        Text(track.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (!driving) {
                    Text(track.title, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(track.artist, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!driving && StudioFeature.Travel !in studio) {
                    SpectrumVisualizer(style, latency, Color.White, strings.value("equalizer"),
                        Modifier.fillMaxWidth().weight(0.56f).clickable {
                            style = when (style) {
                                SpectrumVisualizerStyle.ANALYZER -> SpectrumVisualizerStyle.SPECTROGRAM
                                SpectrumVisualizerStyle.SPECTROGRAM -> SpectrumVisualizerStyle.MIRROR
                                else -> SpectrumVisualizerStyle.ANALYZER
                            }
                        })
                }
                LiveControls(state.isPlaying, driving, viewModel::togglePlay, viewModel::previous, viewModel::next)
                if (!driving) Row {
                    BoomEntry()
                    TextButton({ show = false; viewModel.openLyrics() }) { Text(strings.value("lyrics"), color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun LiveControls(playing: Boolean, driving: Boolean, toggle: () -> Unit, previous: () -> Unit, next: () -> Unit) {
    val strings = LocalLevyraStrings.current
    val size = if (driving) 80.dp else 48.dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        IconButton(previous, Modifier.size(size)) {
            Icon(Icons.Rounded.SkipPrevious, strings.value("previous"), Modifier.fillMaxSize(.75f), tint = Color.White)
        }
        FilledIconButton(toggle, Modifier.size(size)) {
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, strings.value(if (playing) "pause" else "play"), Modifier.fillMaxSize(.75f))
        }
        IconButton(next, Modifier.size(size)) {
            Icon(Icons.Rounded.SkipNext, strings.value("next"), Modifier.fillMaxSize(.75f), tint = Color.White)
        }
    }
}

@Composable
internal fun FloatingTransport(
    track: Track,
    playing: Boolean,
    open: () -> Unit,
    toggle: () -> Unit,
    previous: () -> Unit,
    next: () -> Unit
) {
    val studio by ListeningStudio.options.collectAsStateWithLifecycle()
    if (StudioFeature.Floating !in studio) return
    var location by remember { mutableStateOf<Offset?>(null) }
    var compact by remember { mutableStateOf(false) }
    var hidden by remember(track.id) { mutableStateOf(false) }
    if (hidden) return
    val bounds = remember { intArrayOf(0, 0, 0, 0) }
    val provider = remember(location, compact) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize
            ): IntOffset {
                bounds[0] = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                bounds[1] = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                bounds[2] = (location?.x?.roundToInt() ?: bounds[0]).coerceIn(0, bounds[0])
                bounds[3] = (location?.y?.roundToInt() ?: (bounds[1] / 2)).coerceIn(0, bounds[1])
                return IntOffset(bounds[2], bounds[3])
            }
        }
    }
    Popup(popupPositionProvider = provider) {
        Surface(shape = RoundedCornerShape(32.dp), color = Color(0xff19191f), shadowElevation = 8.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverImage(track, Modifier.size(52.dp).clip(CircleShape).pointerInput(Unit) {
                    detectDragGestures { change, delta ->
                        change.consume()
                        location = Offset((bounds[2] + delta.x).coerceIn(0f, bounds[0].toFloat()), (bounds[3] + delta.y).coerceIn(0f, bounds[1].toFloat()))
                    }
                }.clickable { open() })
                if (!compact) LiveControls(playing, false, toggle, previous, next)
                TextButton({ compact = !compact }) { Text(if (compact) "+" else "−", color = Color.White) }
                if (!compact) TextButton({ hidden = true }) { Text("×", color = Color.White) }
            }
        }
    }
}
