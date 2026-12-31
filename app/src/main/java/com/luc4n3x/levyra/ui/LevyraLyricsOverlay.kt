@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.ui.components.LevyraMediaTitle
import com.luc4n3x.levyra.ui.theme.*
import com.luc4n3x.levyra.ui.components.LevyraLoadingIndicator
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.runtime.key
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import com.luc4n3x.levyra.ui.lyrics.LYRICS_SHARE_MAX_LINES
import com.luc4n3x.levyra.ui.lyrics.lyricsSourceDisplayName
import com.luc4n3x.levyra.ui.lyrics.AddCustomLyricsButton
import com.luc4n3x.levyra.ui.lyrics.CustomLyricsEditorSheet
import com.luc4n3x.levyra.data.CUSTOM_LYRICS_PROVIDER
import com.luc4n3x.levyra.ui.lyrics.lyricsShouldFollowActiveLine
import com.luc4n3x.levyra.ui.lyrics.LyricsShareSheet
import com.luc4n3x.levyra.ui.lyrics.LyricsShareSnapshot
import com.luc4n3x.levyra.ui.lyrics.isLyricsShareSelectable
import com.luc4n3x.levyra.ui.lyrics.lyricsShareSelectedLines
import com.luc4n3x.levyra.ui.lyrics.lyricsShareSnapshot
import com.luc4n3x.levyra.ui.lyrics.toggleLyricsShareSelection
import com.luc4n3x.levyra.ui.lyrics.rememberLyricsAudioOutputRoute
import com.luc4n3x.levyra.ui.lyrics.activeLyricsInstrumentalGap
import com.luc4n3x.levyra.ui.lyrics.activeLyricIndex
import com.luc4n3x.levyra.ui.lyrics.LyricsSyncQuickBar
import com.luc4n3x.levyra.ui.lyrics.LyricsSyncSheet
import com.luc4n3x.levyra.ui.lyrics.calibratedLyricsTrackOffset
import com.luc4n3x.levyra.ui.lyrics.lyricsOffsetIsolated
import com.luc4n3x.levyra.ui.i18n.lyricsSyncCopy
import com.luc4n3x.levyra.ui.lyrics.lyricsOffsetPosition
import com.luc4n3x.levyra.ui.lyrics.lyricsInstrumentalGaps
import com.luc4n3x.levyra.ui.lyrics.LyricsAmbientBackdrop
import com.luc4n3x.levyra.ui.lyrics.rememberLyricsPlaybackClock
import com.luc4n3x.levyra.ui.lyrics.LYRICS_LANDSCAPE_CHROME_HEIGHT_DP
import com.luc4n3x.levyra.ui.lyrics.LYRICS_LANDSCAPE_PANE_GAP_DP
import com.luc4n3x.levyra.ui.lyrics.LyricsImmersiveSystemBars
import com.luc4n3x.levyra.ui.lyrics.LyricsLandscapeArtworkPane
import com.luc4n3x.levyra.ui.lyrics.LyricsLandscapeBackdrop
import com.luc4n3x.levyra.ui.lyrics.LyricsLandscapeChromeScrim
import com.luc4n3x.levyra.ui.lyrics.lyricsLandscapeLayoutActive
import com.luc4n3x.levyra.ui.lyrics.lyricsLandscapeMetrics
import com.luc4n3x.levyra.ui.theme.LevyraMotion
import com.luc4n3x.levyra.ui.player.*
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.ViewCompact
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.domain.LyricLine
import com.luc4n3x.levyra.domain.LyricSection
import com.luc4n3x.levyra.domain.LyricSectionType
import com.luc4n3x.levyra.domain.LyricVocalRole
import com.luc4n3x.levyra.domain.LyricsTranslationState
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraViolet
import com.luc4n3x.levyra.ui.theme.LevyraHapticAction
import com.luc4n3x.levyra.domain.LevyraLyricsStudioSettings
import com.luc4n3x.levyra.domain.LyricsLineSpacing
import com.luc4n3x.levyra.domain.LyricsBackgroundMode
import com.luc4n3x.levyra.ui.theme.LocalLevyraHaptics
import com.luc4n3x.levyra.ui.theme.LocalLevyraVisualCapabilities
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsOverlay(
    state: LevyraUiState,
    onTranslation: (Boolean) -> Unit,
    onLoadVersions: () -> Unit,
    onSelectVersion: (com.luc4n3x.levyra.data.LyricsRepository.LyricsVersion) -> Unit,
    onAutomatic: () -> Unit,
    customLyricsDraft: com.luc4n3x.levyra.viewmodel.CustomLyricsDraft?,
    onOpenCustomLyrics: () -> Unit,
    onSaveCustomLyrics: (String) -> Unit,
    onDeleteCustomLyrics: () -> Unit,
    onDismissCustomLyrics: () -> Unit,
    onAdjustTrackOffset: (String, Long) -> Unit,
    onSetTrackOffset: (String, Long) -> Unit,
    onAdjustLatencyOffset: (String?, Boolean, Long) -> Unit,
    onClearLatencyOffset: (String) -> Unit,
    onSeekToMs: (Long) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenLyricsStudio: () -> Unit = {},
    onUpdateLyricsStudio: (com.luc4n3x.levyra.domain.LevyraLyricsStudioSettings) -> Unit = {},
    onSeekFraction: (Float) -> Unit = {},
    onClose: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    val track = state.currentTrack
    val localLrcSaver = com.luc4n3x.levyra.ui.lyrics.rememberLocalLrcSaver(state)
    val appleLyrics = state.lyricsStudioSettings.usesAppleMusicLyrics(appleLyricsSkin)
    val overlayConfiguration = LocalConfiguration.current
    val landscapeLayout = !appleLyrics && lyricsLandscapeLayoutActive(overlayConfiguration)
    val landscapeMetrics = if (landscapeLayout) {
        lyricsLandscapeMetrics(
            widthDp = overlayConfiguration.screenWidthDp.toFloat(),
            heightDp = overlayConfiguration.screenHeightDp.toFloat()
        )
    } else {
        null
    }
    LyricsImmersiveSystemBars(active = landscapeLayout)
    val accentStart = if (track != null) Color(track.accentStart) else LevyraCyan
    val accentEnd = if (track != null) Color(track.accentEnd) else LevyraViolet
    val listState = rememberLazyListState()
    val haptics = LocalLevyraHaptics.current
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    val latencyProfiles = state.lyricsLatencyProfiles
    val audioOutputRoute = rememberLyricsAudioOutputRoute()
    val latencyOffsetMs = latencyProfiles.resolve(
        routeKey = audioOutputRoute?.stableKey,
        bluetooth = audioOutputRoute?.bluetooth == true
    )
    val trackLyricsOffsetMs = latencyProfiles.trackOffsetMs(track?.id)
    val lyricsOffsetMs = latencyOffsetMs + trackLyricsOffsetMs
    var viewMode by remember(track?.id) { mutableStateOf(LyricsViewMode.CINEMA) }
    var showRomanization by rememberSaveable { mutableStateOf(true) }
    val showTranslation = state.lyricsTranslationEnabled
    val translationContext = LocalContext.current
    var awaitingTranslationLanguage by rememberSaveable { mutableStateOf(false) }
    var translationSettingsUnavailable by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (awaitingTranslationLanguage) {
            awaitingTranslationLanguage = false
            if (state.lyricsTranslationEnabled) onTranslation(true)
        }
    }
    val feedbackState = when {
        !translationSettingsUnavailable -> state.lyricsTranslationState
        state.lyricsTranslationState == LyricsTranslationState.MODEL_DOWNLOAD_REQUIRED ||
            state.lyricsTranslationState == LyricsTranslationState.MODEL_DOWNLOADING -> LyricsTranslationState.UNAVAILABLE
        else -> state.lyricsTranslationState
    }
    val translationFeedback = if (showTranslation) lyricsTranslationFeedback(strings, feedbackState) else null
    val onTranslationFeedback: () -> Unit = {
        when (feedbackState) {
            LyricsTranslationState.PENDING -> Unit
            LyricsTranslationState.MODEL_DOWNLOAD_REQUIRED,
            LyricsTranslationState.MODEL_DOWNLOADING -> {
                awaitingTranslationLanguage = openTranslationLanguageSettings(translationContext)
                translationSettingsUnavailable = !awaitingTranslationLanguage
            }
            else -> onTranslation(true)
        }
    }
    var showSecondaryVoices by remember(track?.id) { mutableStateOf(true) }
    var autoScrollEnabled by remember(track?.id) { mutableStateOf(true) }
    val lyricsAnimationsEnabled = LocalAnimationsEnabled.current
    var lyricsFocusMode by remember(track?.id) { mutableStateOf(lyricsAnimationsEnabled) }
    var userScrollGeneration by remember { mutableIntStateOf(0) }
    var showLyricsOptions by remember(track?.id) { mutableStateOf(false) }
    var initialLyricsPositioned by remember(track?.id) { mutableStateOf(false) }
    var selectionMode by remember(track?.id) { mutableStateOf(false) }
    var selectedRange by remember(track?.id) { mutableStateOf<IntRange?>(null) }
    var shareSnapshot by remember(track?.id) { mutableStateOf<LyricsShareSnapshot?>(null) }
    var showVersions by remember(track?.id) { mutableStateOf(false) }
    val customLyricsActive = state.lyricsProvider == CUSTOM_LYRICS_PROVIDER
    var calibrateMode by remember(track?.id) { mutableStateOf(false) }
    var showSyncBar by rememberSaveable { mutableStateOf(false) }
    var showSyncSheet by remember(track?.id) { mutableStateOf(false) }
    val studio by com.luc4n3x.levyra.domain.ListeningStudio.options.collectAsStateWithLifecycle()
    val estimateWords = state.lyricsSynced && (state.lyricsStudioSettings.progressiveKaraokeEnabled ||
        com.luc4n3x.levyra.domain.StudioFeature.Cinema in studio)
    val visibleLyrics = remember(state.lyrics, showSecondaryVoices, estimateWords) {
        val voices = if (showSecondaryVoices) {
            state.lyrics
        } else {
            state.lyrics.filter { line -> line.role == LyricVocalRole.MAIN }
        }
        if (estimateWords) com.luc4n3x.levyra.ui.lyrics.lyricsWithEstimatedWords(voices) else voices
    }
    LaunchedEffect(state.lyrics, showSecondaryVoices) {
        selectedRange = null
        selectionMode = false
    }
    val selectedLines = remember(visibleLyrics, selectedRange) {
        lyricsShareSelectedLines(selectedRange, visibleLyrics)
    }
    fun selectedLyricsText(): String = selectedLines.joinToString("\n") { line ->
        buildString {
            append(line.text)
            if (showTranslation && line.translated.isNotBlank()) append("\n").append(line.translated)
        }
    }
    val syncedLyrics = state.lyricsSynced
    val lyricsClock = rememberLyricsPlaybackClock(
        trackKey = track?.id.orEmpty(),
        reportedPositionMs = state.positionMs,
        isPlaying = state.isPlaying,
        speed = state.audioSettings.playbackSpeed,
        smoothingEnabled = syncedLyrics && lyricsAnimationsEnabled
    )
    val currentLyricsOffsetMs by rememberUpdatedState(lyricsOffsetMs)
    val lyricsPositionProvider: () -> Long = remember(lyricsClock) {
        { lyricsOffsetPosition(lyricsClock.positionMs, currentLyricsOffsetMs) }
    }
    val backgroundLineIndices = remember(visibleLyrics) {
        visibleLyrics.withIndex()
            .filter { (_, line) -> line.role == LyricVocalRole.BACKGROUND }
            .map { (index, _) -> index }
    }
    val timedActiveIndex = remember(visibleLyrics, syncedLyrics, lyricsPositionProvider) {
        derivedStateOf {
            if (syncedLyrics) activeLyricIndex(lyricsPositionProvider(), visibleLyrics) else -1
        }
    }.value
    val canShareLyrics = remember(visibleLyrics) { visibleLyrics.any(::isLyricsShareSelectable) }
    fun toggleShareMode() {
        selectionMode = !selectionMode
        if (selectionMode) {
            calibrateMode = false
            selectedRange = timedActiveIndex
                .takeIf { syncedLyrics && it >= 0 }
                ?.let { toggleLyricsShareSelection(null, it, visibleLyrics) }
        } else {
            selectedRange = null
        }
    }
    fun onLyricLineClick(index: Int, line: LyricLine) {
        if (selectionMode) {
            selectedRange = toggleLyricsShareSelection(selectedRange, index, visibleLyrics)
            haptics.perform(LevyraHapticAction.TrackSwipe)
        } else if (calibrateMode && state.lyricsSynced) {
            track?.id?.let { trackId ->
                onSetTrackOffset(trackId, calibratedLyricsTrackOffset(lyricsClock.positionMs, line.startMs, latencyOffsetMs))
            }
            calibrateMode = false
            haptics.perform(LevyraHapticAction.TrackSwipe)
        } else if (state.lyricsSynced) {
            onSeekToMs((line.startMs + lyricsOffsetMs).coerceAtLeast(0L))
        }
    }
    fun onLyricLineLongClick(index: Int, line: LyricLine) {
        if (isLyricsShareSelectable(line)) {
            selectionMode = true
            calibrateMode = false
            selectedRange = toggleLyricsShareSelection(selectedRange, index, visibleLyrics)
            haptics.perform(LevyraHapticAction.TrackSwipe)
        }
    }
    val backgroundActiveIndex = remember(visibleLyrics, backgroundLineIndices, syncedLyrics, lyricsPositionProvider) {
        derivedStateOf {
            if (!syncedLyrics || backgroundLineIndices.isEmpty()) {
                -1
            } else {
                val position = lyricsPositionProvider()
                backgroundLineIndices.firstOrNull { index ->
                    val line = visibleLyrics[index]
                    position >= line.startMs && position <= line.endMs
                } ?: -1
            }
        }
    }.value
    val instrumentalGaps = remember(visibleLyrics, syncedLyrics) {
        lyricsInstrumentalGaps(visibleLyrics, syncedLyrics)
    }
    val instrumentalGap = remember(instrumentalGaps, lyricsPositionProvider) {
        derivedStateOf { activeLyricsInstrumentalGap(lyricsPositionProvider(), instrumentalGaps) }
    }.value
    val lyricsStartIndex = 3
    val hasRomanization = state.lyrics.any { it.romanized.isNotBlank() || it.words.any { word -> word.romanized.isNotBlank() } }
    val hasMultipleVoices = state.lyrics.any { it.role != LyricVocalRole.MAIN }
    val sectionStarts = remember(state.lyricsSections, visibleLyrics) {
        val mapped = LinkedHashMap<Int, LyricSection>()
        state.lyricsSections.forEach { section ->
            val exactIndex = visibleLyrics.indexOfFirst { line ->
                line.role != LyricVocalRole.BACKGROUND && line.startMs >= section.startMs
            }
            val fallbackIndex = visibleLyrics.indexOfLast { line ->
                line.role != LyricVocalRole.BACKGROUND && line.startMs <= section.startMs
            }
            val index = if (exactIndex >= 0) exactIndex else fallbackIndex
            if (index >= 0 && mapped[index] == null) mapped[index] = section
        }
        mapped
    }
    val activeSection = remember(state.lyricsSections, lyricsPositionProvider) {
        derivedStateOf {
            val position = lyricsPositionProvider()
            state.lyricsSections.lastOrNull { section -> position >= section.startMs }
        }
    }.value
    val chorusPhrase = state.intelligenceSummary.repeatedPhrases.firstOrNull()
    val chorusIndex = remember(visibleLyrics, chorusPhrase, state.lyricsSections) {
        val sectionStart = state.lyricsSections.firstOrNull { it.type == LyricSectionType.CHORUS }?.startMs
        if (sectionStart != null) {
            visibleLyrics.indexOfFirst { line -> line.role != LyricVocalRole.BACKGROUND && line.startMs >= sectionStart }
        } else if (chorusPhrase.isNullOrBlank()) {
            -1
        } else {
            visibleLyrics.indexOfFirst { line -> line.text.contains(chorusPhrase, ignoreCase = true) }
        }
    }
    var requestedLyricIndex by remember { mutableStateOf<Int?>(null) }
    var showIntelligenceDialog by remember(track?.id) { mutableStateOf(false) }
    val anchorFraction = when (viewMode) {
        LyricsViewMode.CINEMA -> 0.36f
        LyricsViewMode.PAGE -> 0.42f
        LyricsViewMode.COMPACT -> 0.50f
    }

    val userScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    autoScrollEnabled = false
                    userScrollGeneration++
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                userScrollGeneration++
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(userScrollGeneration, listState.isScrollInProgress, selectionMode) {
        if (!autoScrollEnabled && !listState.isScrollInProgress && !selectionMode) {
            delay(LYRICS_AUTO_SCROLL_RESUME_MS)
            autoScrollEnabled = true
        }
    }

    val scrollFocusIndex = instrumentalGap?.nextLineIndex ?: timedActiveIndex

    val followActiveLine = lyricsShouldFollowActiveLine(autoScrollEnabled, selectionMode)

    LaunchedEffect(scrollFocusIndex, lyricsStartIndex, followActiveLine, viewMode, visibleLyrics.size, landscapeLayout, appleLyrics) {
        if (scrollFocusIndex >= 0 && followActiveLine && !appleLyrics) {
            runCatching {
                val targetIndex = lyricsStartIndex + scrollFocusIndex
                val targetVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == targetIndex }
                centerLyricsItem(
                    listState = listState,
                    index = targetIndex,
                    animate = lyricsAnimationsEnabled && initialLyricsPositioned && targetVisible,
                    anchorFraction = anchorFraction
                )
                initialLyricsPositioned = true
            }
        }
    }

    LaunchedEffect(requestedLyricIndex, lyricsStartIndex, viewMode) {
        val requested = requestedLyricIndex ?: return@LaunchedEffect
        runCatching {
            centerLyricsItem(
                listState = listState,
                index = lyricsStartIndex + requested,
                animate = lyricsAnimationsEnabled,
                anchorFraction = anchorFraction
            )
        }
        requestedLyricIndex = null
    }

    val lyricsActionRow: @Composable (Modifier, Boolean) -> Unit = { rowModifier, includeClose ->
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (translationFeedback != null && visibleLyrics.isNotEmpty()) {
                    LyricsTranslationStatus(
                        label = translationFeedback,
                        working = state.lyricsTranslationState == LyricsTranslationState.PENDING,
                        onClick = onTranslationFeedback
                    )
                } else if (visibleLyrics.isNotEmpty() && viewMode != LyricsViewMode.COMPACT) {
                    LyricsSyncStatus(
                        synced = state.lyricsSynced,
                        syncedLabel = strings.lyricsSyncedStatus,
                        unsyncedLabel = strings.lyricsUnsyncedStatus
                    )
                } else if (activeSection != null) {
                    Text(
                        text = lyricSectionLabel(strings, activeSection),
                        color = accentEnd.copy(alpha = 0.90f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.7.sp,
                        maxLines = 1
                    )
                }
            }
            if (canShareLyrics) {
                CircleIconButton(
                    icon = Icons.Rounded.Share,
                    tint = if (selectionMode) LevyraCyan else Color.White,
                    background = if (selectionMode) LevyraCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
                    onClick = { toggleShareMode() },
                    contentDescription = strings.shareLyrics
                )
            }
            if (state.lyricsSynced && track != null) {
                val syncActive = showSyncBar || trackLyricsOffsetMs != 0L
                CircleIconButton(
                    icon = Icons.Rounded.Timer,
                    tint = if (syncActive) LevyraCyan else Color.White,
                    background = if (syncActive) LevyraCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
                    onClick = { showSyncBar = !showSyncBar },
                    contentDescription = lyricsSyncCopy(strings.code).title
                )
            }
            CircleIconButton(
                icon = Icons.Rounded.Tune,
                tint = if (calibrateMode) LevyraCyan else Color.White,
                background = if (calibrateMode) LevyraCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
                onClick = { showLyricsOptions = true },
                contentDescription = strings.options
            )
            if (includeClose) {
                CircleIconButton(
                    icon = Icons.Rounded.Close,
                    tint = Color.White,
                    background = Color.White.copy(alpha = 0.13f),
                    onClick = onClose,
                    contentDescription = strings.closeLyrics
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .consumeOverlayTouches()
    ) {
        val studioSettings = when {
            com.luc4n3x.levyra.domain.StudioFeature.Black in studio || com.luc4n3x.levyra.domain.StudioFeature.Travel in studio ->
                state.lyricsStudioSettings.copy(backgroundMode = LyricsBackgroundMode.AMOLED, blurEnabled = false)
            com.luc4n3x.levyra.domain.StudioFeature.Cinema in studio ->
                state.lyricsStudioSettings.copy(
                    backgroundMode = LyricsBackgroundMode.CINEMATIC,
                    glowEffect = com.luc4n3x.levyra.domain.LyricsGlowEffect.SUBTLE,
                    inactiveScale = 0.88f,
                    inactiveOpacity = 0.38f,
                    progressiveKaraokeEnabled = true
                )
            else -> state.lyricsStudioSettings
        }
        val lyricsDepthBlur = lyricsAnimationsEnabled &&
            studioSettings.blurEnabled &&
            LocalLevyraVisualCapabilities.current.heavyBlur
        if (appleLyrics) {
            AppleLyricsOverlayScreen(
                state = state,
                lines = visibleLyrics,
                position = lyricsPositionProvider,
                showTranslation = showTranslation,
                showSecondaryVoices = showSecondaryVoices,
                animations = lyricsAnimationsEnabled,
                heavyBlur = LocalLevyraVisualCapabilities.current.heavyBlur,
                selectionMode = selectionMode,
                selectedRange = selectedRange,
                onLineClick = { index, line -> onLyricLineClick(index, line) },
                onLineLongClick = { index, line -> onLyricLineLongClick(index, line) },
                onSeekFraction = onSeekFraction,
                onPrevious = onPrevious,
                onTogglePlay = onTogglePlay,
                onNext = onNext,
                onTranslation = onTranslation,
                onOptions = { showLyricsOptions = true },
                onClose = onClose
            )
        } else if (LevyraIsAtelier && track != null) {
            AtelierLyricsScreen(
                state, track, visibleLyrics, lyricsPositionProvider, lyricsAnimationsEnabled, ::onLyricLineClick, onTogglePlay,
                { showLyricsOptions = true }, onClose, selectionMode, selectedRange, ::onLyricLineLongClick,
                if (canShareLyrics) ::toggleShareMode else null
            )
        } else if (LevyraIsQobuz && track != null) {
            QobuzLyricsScreen(state, track, visibleLyrics, lyricsPositionProvider, lyricsAnimationsEnabled, ::onLyricLineClick, onTogglePlay, onOpenCustomLyrics, { onTranslation(!showTranslation) }, onClose) {
                LyricsTranslationNotice(translationFeedback, visibleLyrics.isNotEmpty(), state.lyricsTranslationState == LyricsTranslationState.PENDING, onTranslationFeedback)
            }
        } else if (LevyraIsSpotify && studioSettings.spotifyLyricsApplies() && track != null) {
            SpotifyLyricsOverlayScreen(
                state, track, visibleLyrics, lyricsPositionProvider, selectionMode, selectedRange, lyricsAnimationsEnabled,
                ::onLyricLineClick, onSeekFraction, onTogglePlay, if (canShareLyrics) ::toggleShareMode else null,
                { showLyricsOptions = true }, onClose
            )
        } else {
        if (studioSettings.spotifyLyricsApplies()) {
            SpotifyLyricsBackdrop(track)
        } else if (landscapeLayout && studioSettings.backgroundMode !in setOf(
                LyricsBackgroundMode.AMOLED, LyricsBackgroundMode.SOLID, LyricsBackgroundMode.GRADIENT
            )) {
            LyricsLandscapeBackdrop(
                track = track,
                accentStart = accentStart,
                accentEnd = accentEnd,
                artworkAlpha = lyricsBackdropAlpha(lyricsFocusMode, cinema = true)
            )
        } else if (studioSettings.backgroundMode == LyricsBackgroundMode.AMOLED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        } else if (studioSettings.backgroundMode == LyricsBackgroundMode.SOLID) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF16161A))
            )
        } else if (studioSettings.backgroundMode == LyricsBackgroundMode.GRADIENT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accentStart.copy(alpha = 0.35f),
                                Color(0xFF0F0F14),
                                Color(0xFF0A0A0E)
                            )
                        )
                    )
            )
        } else if (lyricsAmbientSkinActive() && studioSettings.backgroundMode == LyricsBackgroundMode.ORIGINAL) {
            LyricsAmbientBackdrop(
                artworkUrl = track?.let { it.largeThumbnailUrl.ifBlank { it.thumbnailUrl } },
                trackKey = track?.id.orEmpty(),
                accentStart = accentStart,
                accentEnd = accentEnd,
                motionEnabled = lyricsAnimationsEnabled &&
                    LocalLevyraVisualCapabilities.current.decorativeMotion &&
                    state.isPlaying
            )
        } else {
            LevyraBackground()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(
                            alpha = when {
                                studioSettings.backgroundMode == LyricsBackgroundMode.BLURRED_ARTWORK -> 0.55f
                                studioSettings.backgroundMode == LyricsBackgroundMode.CINEMATIC -> 0.60f
                                viewMode == LyricsViewMode.CINEMA -> 0.68f
                                viewMode == LyricsViewMode.PAGE -> 0.76f
                                else -> 0.86f
                            }
                        )
                    )
            )
            if (viewMode == LyricsViewMode.CINEMA || studioSettings.backgroundMode == LyricsBackgroundMode.BLURRED_ARTWORK || studioSettings.backgroundMode == LyricsBackgroundMode.CINEMATIC) {
                val backdropAlpha = lyricsBackdropAlpha(lyricsFocusMode, cinema = true)
                if (track != null && backdropAlpha > 0f) {
                    val backdropContext = LocalContext.current
                    val backdropRequest = remember(backdropContext, track.id, track.largeThumbnailUrl, track.thumbnailUrl) {
                        ImageRequest.Builder(backdropContext)
                            .data(track.largeThumbnailUrl.ifBlank { track.thumbnailUrl })
                            .size(LYRICS_BACKDROP_DECODE_PX, LYRICS_BACKDROP_DECODE_PX)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = backdropRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = backdropAlpha
                                scaleX = 1.22f
                                scaleY = 1.22f
                            }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.62f),
                                        Color.Black.copy(alpha = 0.40f),
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(accentStart.copy(alpha = 0.12f), Color.Transparent),
                                radius = 1_250f
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
            }
        }

        if (landscapeMetrics != null) {
            LyricsLandscapeArtworkPane(
                track = track,
                fallbackTitle = strings.lyrics,
                artworkSize = landscapeMetrics.artworkSizeDp.dp,
                motionArtwork = state.motionArtwork,
                motionEnabled = state.animationsEnabled && state.motionArtworkEnabled && !state.isVideoMode,
                isPlaying = state.isPlaying,
                canvasQuality = state.interfaceSettings.canvasQuality,
                accent = accentStart,
                animationsEnabled = lyricsAnimationsEnabled,
                onPrevious = onPrevious,
                onTogglePlay = onTogglePlay,
                onNext = onNext,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                    .width(landscapeMetrics.artworkPaneWidthDp.dp)
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (landscapeMetrics != null) {
                        Modifier
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            .padding(start = landscapeMetrics.artworkPaneWidthDp.dp)
                    } else {
                        Modifier.statusBarsPadding()
                    }
                )
                .nestedScroll(userScrollConnection),
            contentPadding = when {
                landscapeMetrics != null -> PaddingValues(
                    start = LYRICS_LANDSCAPE_PANE_GAP_DP.dp,
                    end = 28.dp,
                    top = LYRICS_LANDSCAPE_CHROME_HEIGHT_DP.dp,
                    bottom = 120.dp
                )
                else -> PaddingValues(
                    start = if (viewMode == LyricsViewMode.COMPACT) 18.dp else 22.dp,
                    end = if (viewMode == LyricsViewMode.COMPACT) 18.dp else 22.dp,
                    top = if (viewMode == LyricsViewMode.COMPACT) 8.dp else 14.dp,
                    bottom = if (viewMode == LyricsViewMode.COMPACT) 96.dp else 150.dp
                )
            },
            verticalArrangement = Arrangement.spacedBy(
                when (viewMode) {
                    LyricsViewMode.CINEMA -> 14.dp
                    LyricsViewMode.PAGE -> 11.dp
                    LyricsViewMode.COMPACT -> 6.dp
                } + studioSettings.lineSpacing.spacingDp - LyricsLineSpacing.STANDARD.spacingDp
            )
        ) {
            item {
                if (!landscapeLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (viewMode == LyricsViewMode.COMPACT) 9.dp else 12.dp)
                    ) {
                        if (track != null) {
                            AsyncImage(
                                model = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(
                                        when (viewMode) {
                                            LyricsViewMode.CINEMA -> 62.dp
                                            LyricsViewMode.PAGE -> 52.dp
                                            LyricsViewMode.COMPACT -> 44.dp
                                        }
                                    )
                                    .clip(RoundedCornerShape(if (viewMode == LyricsViewMode.COMPACT) 12.dp else 16.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            LevyraMediaTitle(
                                text = track?.title ?: strings.lyrics, explicit = track?.explicit == true,
                                color = Color.White,
                                fontSize = when (viewMode) {
                                    LyricsViewMode.CINEMA -> 23.sp
                                    LyricsViewMode.PAGE -> 21.sp
                                    LyricsViewMode.COMPACT -> 18.sp
                                },
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track?.artist.orEmpty(),
                                color = Color.White.copy(alpha = 0.67f),
                                fontSize = if (viewMode == LyricsViewMode.COMPACT) 12.sp else 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CircleIconButton(
                            icon = Icons.Rounded.Close,
                            tint = Color.White,
                            background = Color.White.copy(alpha = 0.13f),
                            onClick = onClose,
                            contentDescription = strings.closeLyrics
                        )
                    }
                }
            }
            item {
                if (!landscapeLayout) lyricsActionRow(Modifier.fillMaxWidth(), false)
            }
            item {
                Spacer(
                    modifier = Modifier.height(
                        when {
                            landscapeLayout -> 4.dp
                            viewMode == LyricsViewMode.CINEMA -> 30.dp
                            viewMode == LyricsViewMode.PAGE -> 6.dp
                            else -> 2.dp
                        }
                    )
                )
            }
            if (visibleLyrics.isEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.lyricsLoading) {
                            LevyraLoadingIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                        Text(
                            text = if (state.lyricsLoading) strings.searchingLyrics else strings.lyricsUnavailable,
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (!state.lyricsLoading && track != null) {
                    item {
                        AddCustomLyricsButton(onClick = onOpenCustomLyrics, modifier = Modifier.padding(top = 18.dp))
                    }
                }
            } else {
                itemsIndexed(
                    items = visibleLyrics,
                    key = { index, line -> "${line.startMs}-${line.role.name}-$index" },
                    contentType = { _, _ -> "LevyraApp-visibleLyrics" }
                ) { index, line ->
                    val selected = selectedRange?.contains(index) == true && isLyricsShareSelectable(line)
                    val timedActive = syncedLyrics && (index == timedActiveIndex || index == backgroundActiveIndex)
                    val lineInstrumentalGap = instrumentalGap?.takeIf { it.nextLineIndex == index }
                    KaraokeLyricLine(
                        line = line,
                        positionProvider = lyricsPositionProvider,
                        instrumentalGap = lineInstrumentalGap,
                        isActive = timedActive,
                        isPrimaryActive = index == timedActiveIndex,
                        synced = state.lyricsSynced,
                        viewMode = viewMode,
                        distanceFromActive = when {
                            !followActiveLine -> 0
                            lineInstrumentalGap != null -> 0
                            timedActiveIndex >= 0 -> kotlin.math.abs(index - timedActiveIndex)
                            else -> 0
                        },
                        focusMode = lyricsFocusMode,
                        layoutWidthDp = landscapeMetrics?.lyricsPaneWidthDp?.toInt(),
                        blurEnabled = lyricsDepthBlur,
                        animationsEnabled = lyricsAnimationsEnabled,
                        sectionLabel = sectionStarts[index]?.let { lyricSectionLabel(strings, it) },
                        showRomanization = showRomanization,
                        showTranslation = showTranslation,
                        accentEnd = accentEnd,
                        selectionMode = selectionMode,
                        selected = selected,
                        selectable = isLyricsShareSelectable(line),
                        studioSettings = studioSettings,
                        onClick = {
                            if (selectionMode) {
                                selectedRange = toggleLyricsShareSelection(selectedRange, index, visibleLyrics)
                                haptics.perform(LevyraHapticAction.TrackSwipe)
                            } else if (calibrateMode && state.lyricsSynced) {
                                track?.id?.let { trackId ->
                                    onSetTrackOffset(
                                        trackId,
                                        calibratedLyricsTrackOffset(lyricsClock.positionMs, line.startMs, latencyOffsetMs)
                                    )
                                }
                                calibrateMode = false
                                haptics.perform(LevyraHapticAction.TrackSwipe)
                                autoScrollEnabled = true
                            } else if (state.lyricsSynced) {
                                onSeekToMs((line.startMs + lyricsOffsetMs).coerceAtLeast(0L))
                                autoScrollEnabled = true
                            }
                        },
                        onLongClick = {
                            if (isLyricsShareSelectable(line)) {
                                selectionMode = true
                                calibrateMode = false
                                selectedRange = toggleLyricsShareSelection(selectedRange, index, visibleLyrics)
                                haptics.perform(LevyraHapticAction.TrackSwipe)
                            }
                        }
                    )
                }
            }
        }
        if (landscapeMetrics != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    .width(landscapeMetrics.lyricsPaneWidthDp.dp)
                    .height((LYRICS_LANDSCAPE_CHROME_HEIGHT_DP + 18).dp)
            ) {
                LyricsLandscapeChromeScrim(modifier = Modifier.matchParentSize())
                lyricsActionRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = LYRICS_LANDSCAPE_PANE_GAP_DP.dp, end = 20.dp, top = 8.dp),
                    true
                )
            }
        }
        }
        AnimatedVisibility(
            visible = showSyncBar && state.lyricsSynced && track != null && !selectionMode,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = landscapeMetrics?.artworkPaneWidthDp?.dp ?: 0.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            LyricsSyncQuickBar(
                offsetMs = trackLyricsOffsetMs,
                accent = LevyraCyan,
                onAdjust = { delta -> track?.id?.let { trackId -> onAdjustTrackOffset(trackId, delta) } },
                onReset = { track?.id?.let { trackId -> onSetTrackOffset(trackId, 0L) } },
                onOpenAdvanced = { showSyncSheet = true }
            )
        }
        AnimatedVisibility(
            visible = selectionMode,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = landscapeMetrics?.artworkPaneWidthDp?.dp ?: 0.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            LyricsShareBar(
                selectedCount = selectedLines.size,
                maxCount = LYRICS_SHARE_MAX_LINES,
                canContinue = selectedLines.isNotEmpty() && !state.lyricsLoading,
                accent = accentEnd,
                onCopy = {
                    val text = selectedLyricsText()
                    clipboardScope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("lyrics", text)))
                    }
                },
                onCancel = {
                    selectedRange = null
                    selectionMode = false
                },
                onContinue = { shareSnapshot = lyricsShareSnapshot(track, selectedLines) }
            )
        }
    }

    if (showIntelligenceDialog) {
        LyricsIntelligenceDialog(
            summary = state.intelligenceSummary,
            onDismiss = { showIntelligenceDialog = false },
            onJumpToChorus = if (chorusIndex >= 0) {
                {
                    showIntelligenceDialog = false
                    requestedLyricIndex = chorusIndex
                    val chorusStartMs = visibleLyrics.getOrNull(chorusIndex)?.startMs ?: 0L
                    if (state.lyricsSynced) onSeekToMs((chorusStartMs + lyricsOffsetMs).coerceAtLeast(0L))
                }
            } else {
                null
            }
        )
    }
    if (showLyricsOptions && appleLyrics) {
        AppleLyricsOverlayOptions(
            state = state,
            lines = visibleLyrics,
            hasRomanization = hasRomanization,
            hasMultipleVoices = hasMultipleVoices,
            showSecondaryVoices = showSecondaryVoices,
            canShareLyrics = canShareLyrics,
            canSaveLocalLrc = localLrcSaver.available,
            saveLocalLrcLabel = localLrcSaver.label,
            trackOffsetMs = trackLyricsOffsetMs,
            capabilities = LocalLevyraVisualCapabilities.current,
            onTranslation = onTranslation,
            onUpdateStudio = onUpdateLyricsStudio,
            onSecondaryVoices = { showSecondaryVoices = it },
            onAction = { action ->
                showLyricsOptions = false
                when (action) {
                    AppleLyricsOverlayAction.CHANGE_LYRICS -> {
                        showVersions = true
                        onLoadVersions()
                    }
                    AppleLyricsOverlayAction.CUSTOM_LYRICS -> onOpenCustomLyrics()
                    AppleLyricsOverlayAction.SAVE_LOCAL_LRC -> localLrcSaver.onSave()
                    AppleLyricsOverlayAction.SHARE -> toggleShareMode()
                    AppleLyricsOverlayAction.SYNC -> showSyncSheet = true
                    AppleLyricsOverlayAction.CALIBRATE -> {
                        calibrateMode = !calibrateMode
                        if (calibrateMode) {
                            selectionMode = false
                            selectedRange = null
                        }
                    }
                    AppleLyricsOverlayAction.ANALYSIS -> showIntelligenceDialog = true
                    AppleLyricsOverlayAction.STUDIO -> onOpenLyricsStudio()
                }
            },
            onDismiss = { showLyricsOptions = false }
        )
    } else if (showLyricsOptions) {
        ModalBottomSheet(
            onDismissRequest = { showLyricsOptions = false },
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
            )
        ) {
            Text(
                text = strings.options,
                color = LevyraText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            lyricsSourceDisplayName(state.lyricsProvider, strings.customLyrics).takeIf(String::isNotBlank)?.let { source ->
                Text(
                    text = "${strings.lyricsSource} · $source",
                    color = LevyraMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp)
                )
            }
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val modeLabel = when (viewMode) {
                    LyricsViewMode.CINEMA -> strings.lyricsCinema
                    LyricsViewMode.PAGE -> strings.lyricsPage
                    LyricsViewMode.COMPACT -> strings.lyricsCompact
                }
                val modeIcon = when (viewMode) {
                    LyricsViewMode.CINEMA -> Icons.Rounded.GraphicEq
                    LyricsViewMode.PAGE -> Icons.AutoMirrored.Rounded.Subject
                    LyricsViewMode.COMPACT -> Icons.Rounded.ViewCompact
                }
                LyricsControlChip(
                    label = modeLabel,
                    selected = true,
                    icon = modeIcon,
                    onClick = {
                        viewMode = when (viewMode) {
                            LyricsViewMode.CINEMA -> LyricsViewMode.PAGE
                            LyricsViewMode.PAGE -> LyricsViewMode.COMPACT
                            LyricsViewMode.COMPACT -> LyricsViewMode.CINEMA
                        }
                        initialLyricsPositioned = false
                    }
                )
                LyricsControlChip(
                    label = strings.lyricsStudio,
                    selected = false,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        showLyricsOptions = false
                        onOpenLyricsStudio()
                    }
                )
                LyricsControlChip(
                    label = appleLyricsStyleChipLabel(strings.code),
                    selected = false,
                    icon = Icons.Rounded.FormatQuote,
                    onClick = {
                        showLyricsOptions = false
                        onUpdateLyricsStudio(state.lyricsStudioSettings.withAppleMusicViewer(true, appleLyricsSkin))
                    }
                )
                LyricsControlChip(
                    label = strings.lyricsFocus,
                    selected = lyricsFocusMode,
                    icon = Icons.Rounded.Visibility,
                    onClick = { lyricsFocusMode = !lyricsFocusMode }
                )
                val translationTarget = LevyraLanguageCatalog.displayName(state.languageCode)
                val translationLabel = when (state.lyricsTranslationState) {
                    LyricsTranslationState.ON_DEVICE -> "${strings.automaticTranslation} · $translationTarget · ${strings.offline}"
                    LyricsTranslationState.MODEL_DOWNLOAD_REQUIRED -> "${strings.automaticTranslation} · ${strings.download}"
                    LyricsTranslationState.MODEL_DOWNLOADING -> "${strings.automaticTranslation} · ${strings.updateDownloading}"
                    LyricsTranslationState.ONLINE -> "${strings.automaticTranslation} · $translationTarget · Google Translate"
                    LyricsTranslationState.UNAVAILABLE,
                    LyricsTranslationState.FAILED,
                    LyricsTranslationState.DISABLED,
                    LyricsTranslationState.PENDING,
                    LyricsTranslationState.PROVIDER,
                    LyricsTranslationState.SAME_LANGUAGE -> "${strings.automaticTranslation} · $translationTarget"
                }
                LyricsControlChip(
                    label = translationLabel,
                    selected = state.lyricsTranslationEnabled,
                    icon = Icons.Rounded.Translate,
                    onClick = { onTranslation(!state.lyricsTranslationEnabled) }
                )
                if (track != null) {
                    LyricsControlChip(
                        label = if (customLyricsActive) strings.customLyrics else strings.addCustomLyrics,
                        selected = customLyricsActive,
                        icon = Icons.Rounded.EditNote,
                        onClick = {
                            showLyricsOptions = false
                            onOpenCustomLyrics()
                        }
                    )
                }
                if (localLrcSaver.available) {
                    LyricsControlChip(
                        label = localLrcSaver.label,
                        selected = false,
                        icon = Icons.Rounded.SaveAlt,
                        onClick = {
                            showLyricsOptions = false
                            localLrcSaver.onSave()
                        }
                    )
                }
                if (!customLyricsActive) {
                    LyricsControlChip(
                        label = strings.changeLyrics,
                        selected = state.lyricsManualSelection,
                        icon = Icons.Rounded.LibraryMusic,
                        onClick = {
                            showLyricsOptions = false
                            showVersions = true
                            onLoadVersions()
                        }
                    )
                }
                if (state.lyricsSynced) {
                    LyricsControlChip(
                        label = strings.lyricsCalibrate,
                        selected = calibrateMode,
                        icon = Icons.Rounded.Schedule,
                        onClick = {
                            calibrateMode = !calibrateMode
                            if (calibrateMode) {
                                selectionMode = false
                                selectedRange = null
                                showLyricsOptions = false
                            }
                        }
                    )
                }
                if (hasRomanization) {
                    LyricsControlChip(
                        label = strings.lyricsRomanization,
                        selected = showRomanization,
                        icon = Icons.Rounded.Language,
                        onClick = { showRomanization = !showRomanization }
                    )
                }
                if (hasMultipleVoices) {
                    LyricsControlChip(
                        label = strings.lyricsDuet,
                        selected = showSecondaryVoices,
                        icon = Icons.Rounded.GraphicEq,
                        onClick = { showSecondaryVoices = !showSecondaryVoices }
                    )
                }
                if (state.intelligenceSummary.available) {
                    LyricsControlChip(
                        label = strings.lyricsAnalysis,
                        selected = false,
                        icon = Icons.Rounded.Insights,
                        onClick = {
                            showLyricsOptions = false
                            showIntelligenceDialog = true
                        }
                    )
                }
                if (state.lyricsSynced && track != null) {
                    LyricsControlChip(
                        label = "${lyricsSyncCopy(strings.code).title} · ${lyricsOffsetIsolated(trackLyricsOffsetMs)}",
                        selected = trackLyricsOffsetMs != 0L,
                        icon = Icons.Rounded.Timer,
                        onClick = {
                            showLyricsOptions = false
                            showSyncSheet = true
                        }
                    )
                }
            }
        }
    }
    if (showSyncSheet && track != null) {
        val bluetoothRoute = audioOutputRoute?.takeIf { route -> route.bluetooth && route.stableKey != null }
        val deviceProfileKey = bluetoothRoute?.stableKey?.takeIf(latencyProfiles.deviceOffsetsMs::containsKey)
        LyricsSyncSheet(
            trackOffsetMs = trackLyricsOffsetMs,
            latencyOffsetMs = latencyOffsetMs,
            latencyDeviceName = bluetoothRoute?.displayName?.ifBlank { strings.connected },
            latencyResettable = latencyOffsetMs != 0L,
            onAdjustTrack = { delta -> onAdjustTrackOffset(track.id, delta) },
            onSetTrack = { value -> onSetTrackOffset(track.id, value) },
            onAdjustLatency = { delta ->
                onAdjustLatencyOffset(audioOutputRoute?.stableKey, audioOutputRoute?.bluetooth == true, delta)
            },
            onResetLatency = {
                if (deviceProfileKey != null && latencyProfiles.globalOffsetMs == 0L) {
                    onClearLatencyOffset(deviceProfileKey)
                } else {
                    onAdjustLatencyOffset(audioOutputRoute?.stableKey, audioOutputRoute?.bluetooth == true, -latencyOffsetMs)
                }
            },
            onDismiss = { showSyncSheet = false }
        )
    }
    shareSnapshot?.let { snapshot ->
        LyricsShareSheet(
            snapshot = snapshot,
            onDismiss = { shareSnapshot = null }
        )
    }
    customLyricsDraft?.let { draft ->
        CustomLyricsEditorSheet(
            draft = draft,
            onSave = onSaveCustomLyrics,
            onRestoreOriginal = onDeleteCustomLyrics,
            onDismiss = onDismissCustomLyrics
        )
    }
    if (showVersions) {
        LyricsVersionDialog(
            versions = state.lyricsVersions,
            loading = state.lyricsVersionsLoading,
            strings = strings,
            onAutomatic = {
                showVersions = false
                onAutomatic()
            },
            onSelect = { version ->
                showVersions = false
                onSelectVersion(version)
            },
            onDismiss = { showVersions = false }
        )
    }
}

private const val LYRICS_AUTO_SCROLL_RESUME_MS = 3_500L
private const val LYRICS_BACKDROP_DECODE_PX = 96

private suspend fun centerLyricsItem(
    listState: LazyListState,
    index: Int,
    animate: Boolean,
    anchorFraction: Float
) {
    if (index < 0) return
    var itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (itemInfo == null) {
        val layoutInfo = listState.layoutInfo
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        val desiredOffset = if (viewportHeight > 0) {
            -(viewportHeight * anchorFraction.coerceIn(0.25f, 0.70f)).toInt()
        } else {
            0
        }
        listState.scrollToItem(index, scrollOffset = desiredOffset)
        withFrameNanos { }
        itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    }
    val item = itemInfo ?: return
    val layoutInfo = listState.layoutInfo
    val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
    if (viewportHeight <= 0) return
    val desiredCenter = layoutInfo.viewportStartOffset + viewportHeight * anchorFraction.coerceIn(0.25f, 0.70f)
    val currentCenter = item.offset + item.size / 2f
    val delta = currentCenter - desiredCenter
    val hysteresis = maxOf(8f, viewportHeight * 0.018f)
    if (kotlin.math.abs(delta) <= hysteresis) return
    if (animate && kotlin.math.abs(delta) <= viewportHeight * 0.55f) {
        listState.animateScrollBy(
            value = delta,
            animationSpec = LevyraMotion.spatial.spec()
        )
    } else {
        listState.scrollBy(delta)
    }
}

private fun lyricSectionLabel(strings: LevyraStrings, section: LyricSection): String {
    val base = when (section.type) {
        LyricSectionType.INTRO -> strings.lyricsSectionIntro
        LyricSectionType.VERSE -> strings.lyricsSectionVerse
        LyricSectionType.PRE_CHORUS -> strings.lyricsSectionPreChorus
        LyricSectionType.CHORUS -> strings.lyricsSectionChorus
        LyricSectionType.BRIDGE -> strings.lyricsSectionBridge
        LyricSectionType.INSTRUMENTAL -> strings.lyricsSectionInstrumental
        LyricSectionType.OUTRO -> strings.lyricsSectionOutro
    }
    return if (section.ordinal > 1 && section.type in setOf(LyricSectionType.VERSE, LyricSectionType.CHORUS, LyricSectionType.BRIDGE)) {
        "$base ${section.ordinal}"
    } else {
        base
    }
}

@Composable
private fun LyricsControlChip(
    label: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) LevyraCyan.copy(alpha = 0.18f) else LevyraText.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, if (selected) LevyraCyan.copy(alpha = 0.40f) else LevyraText.copy(alpha = 0.14f)),
        shape = CircleShape,
        modifier = Modifier.pressable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) LevyraCyan else LevyraMuted,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                color = if (selected) LevyraText else LevyraMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}


internal const val LYRICS_HORIZONTAL_GUTTER_DP = 48
internal const val LYRICS_ACTIVE_LINE_SCALE = 1.025f
internal const val LYRICS_COMPACT_ACTIVE_LINE_SCALE = 1.018f

private fun lyricsAmbientSkinActive(): Boolean =
    !LevyraIsIvory && !LevyraIsSpotify && !LevyraIsAppleMusic && !LevyraIsYouTubeMusic



private const val LIVE_TRANSLATE_SETTINGS_ACTION = "com.android.settings.action.live_translate"

private fun openTranslationLanguageSettings(context: Context): Boolean = runCatching {
    context.startActivity(Intent(LIVE_TRANSLATE_SETTINGS_ACTION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}.isSuccess

private fun lyricsTranslationFeedback(strings: LevyraStrings, state: LyricsTranslationState): String? = when (state) {
    LyricsTranslationState.PENDING -> strings.lyricsTranslationWorking
    LyricsTranslationState.MODEL_DOWNLOAD_REQUIRED -> strings.lyricsTranslationDownloadRequired
    LyricsTranslationState.MODEL_DOWNLOADING -> strings.lyricsTranslationDownloading
    LyricsTranslationState.UNAVAILABLE -> strings.lyricsTranslationUnavailable
    LyricsTranslationState.FAILED -> strings.lyricsTranslationFailed
    LyricsTranslationState.DISABLED,
    LyricsTranslationState.PROVIDER,
    LyricsTranslationState.ON_DEVICE,
    LyricsTranslationState.ONLINE,
    LyricsTranslationState.SAME_LANGUAGE -> null
}

@Composable
private fun LyricsSyncStatus(synced: Boolean, syncedLabel: String, unsyncedLabel: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(if (synced) LevyraCyan else Color.White.copy(alpha = 0.40f), CircleShape)
        )
        Text(
            text = if (synced) syncedLabel else unsyncedLabel,
            color = Color.White.copy(alpha = 0.66f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LevyraBackground() {
    if (LocalAppWallpaperActive.current) return
    if (LevyraIsNocturne) {
        Box(Modifier.fillMaxSize().background(LevyraBlack))
        return
    }
    val isLight = LevyraIsLight

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                if (size.minDimension <= 0f) {
                    onDrawBehind {}
                } else if (isLight) {
                    val backgroundBrush = Brush.verticalGradient(
                        listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFF8FAFF),
                            Color(0xFFF2F5FB)
                        )
                    )
                    val haloCenter = androidx.compose.ui.geometry.Offset(width * 0.16f, -height * 0.02f)
                    val haloRadius = width * 1.10f
                    val haloBrush = Brush.radialGradient(
                        colors = listOf(
                            LevyraNavigationBlue.copy(alpha = 0.10f),
                            LevyraNavigationBlue.copy(alpha = 0.03f),
                            Color.Transparent
                        ),
                        center = haloCenter,
                        radius = haloRadius
                    )
                    val violetCenter = androidx.compose.ui.geometry.Offset(width * 1.02f, height * 0.16f)
                    val violetRadius = width * 0.82f
                    val violetBrush = Brush.radialGradient(
                        colors = listOf(
                            LevyraHomeGlowViolet.copy(alpha = 0.07f),
                            LevyraHomeGlowViolet.copy(alpha = 0.02f),
                            Color.Transparent
                        ),
                        center = violetCenter,
                        radius = violetRadius
                    )
                    onDrawBehind {
                        drawRect(backgroundBrush)
                        drawCircle(brush = haloBrush, radius = haloRadius, center = haloCenter)
                        drawCircle(brush = violetBrush, radius = violetRadius, center = violetCenter)
                    }
                } else {
                    val backgroundBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF0B0C10),
                            0.16f to Color(0xFF05060A),
                            0.34f to Color(0xFF000000),
                            1f to Color(0xFF000000)
                        )
                    )
                    val washCenter = androidx.compose.ui.geometry.Offset(width * 0.24f, -height * 0.10f)
                    val washRadius = width * 1.30f
                    val washBrush = Brush.radialGradient(
                        colors = listOf(
                            LevyraNavigationBlue.copy(alpha = 0.13f),
                            LevyraNavigationBlue.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = washCenter,
                        radius = washRadius
                    )
                    val fadeTop = height * 0.18f
                    val bottomFadeBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.85f),
                            Color.Black
                        ),
                        startY = fadeTop,
                        endY = height * 0.46f
                    )
                    val fadeSize = androidx.compose.ui.geometry.Size(width, height - fadeTop)
                    onDrawBehind {
                        drawRect(backgroundBrush)
                        drawCircle(brush = washBrush, radius = washRadius, center = washCenter)
                        drawRect(
                            brush = bottomFadeBrush,
                            topLeft = androidx.compose.ui.geometry.Offset(0f, fadeTop),
                            size = fadeSize
                        )
                    }
                }
            }
    )
}
