package com.luc4n3x.levyra.domain

enum class LevyraCanvasQuality {
    Auto,
    DataSaver,
    High;

    companion object {
        fun from(value: String): LevyraCanvasQuality =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Auto
    }
}

enum class LevyraCanvasSource {
    Auto,
    Community,
    Apple,
    Tidal;

    companion object {
        fun from(value: String): LevyraCanvasSource =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Auto
    }
}

enum class LevyraVisualPerformance {
    Full,
    Auto,
    Smooth;

    companion object {
        fun from(value: String): LevyraVisualPerformance =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Full
    }
}

enum class ArtworkCropMode(val storageId: String) {
    Center("center"),
    Smart("smart"),
    SmartNoZoom("smart_no_zoom");

    companion object {
        fun from(value: String?): ArtworkCropMode = entries.firstOrNull { it.storageId == value } ?: Center
    }
}

enum class LibrarySort {
    Recent,
    Title,
    Artist,
    Album,
    Duration;

    val defaultDirection: LibrarySortDirection
        get() = when (this) {
            Recent, Duration -> LibrarySortDirection.Descending
            Title, Artist, Album -> LibrarySortDirection.Ascending
        }

    companion object {
        fun from(value: String): LibrarySort =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Recent
    }
}

enum class LibrarySortDirection {
    Ascending,
    Descending;

    val inverted: LibrarySortDirection
        get() = if (this == Ascending) Descending else Ascending

    fun orient(comparison: Int): Int = if (this == Descending) -comparison else comparison

    companion object {
        fun from(value: String, fallback: LibrarySortDirection): LibrarySortDirection =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: fallback
    }
}

enum class PlayerVisualMode {
    Artwork,
    Cinema,
    CanvasImmersive,
    Expressive,
    Pulse,
    Stack,
    Folio,
    Flow,
    Ember;

    companion object {
        fun from(value: String): PlayerVisualMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: when (value.trim().lowercase()) {
                    "canvascard", "canvas_card", "card", "sleeve" -> Cinema
                    "canvas_immersive", "immersive" -> CanvasImmersive
                    "editorial" -> Expressive
                    "halo", "liner_notes", "linernotes", "liner notes" -> Stack
                    else -> Artwork
                }
    }
}

enum class PlayerColorMode {
    Dynamic,
    Theme,
    Custom;

    companion object {
        const val DEFAULT_ACCENT = 0xFF7C8CFF.toInt()

        fun from(value: String): PlayerColorMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Dynamic
    }
}

enum class PlayerBackgroundMode {
    Dynamic,
    Blur,
    Dark,
    PureBlack,
    Aurora,
    Gradient,
    ReactiveAura;

    companion object {
        fun from(value: String): PlayerBackgroundMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: when (value.trim().lowercase()) {
                    "adaptive", "dynamic" -> Dynamic
                    "blur" -> Blur
                    "dark" -> Dark
                    "pure_black", "pureblack", "black" -> PureBlack
                    "reactive_aura", "reactive-aura" -> ReactiveAura
                    else -> Dynamic
                }
    }
}

enum class ReactiveAuraPreset {
    Calm,
    Flow,
    Pulse;

    companion object {
        val Recommended: ReactiveAuraPreset = Flow

        fun from(value: String): ReactiveAuraPreset =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Recommended
    }
}

enum class PlayerDoubleTapAction {
    Seek,
    PlayPause,
    Favorite,
    Disabled;

    companion object {
        fun from(value: String): PlayerDoubleTapAction =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Seek
    }
}

enum class PlayerLongPressAction {
    Speed,
    Favorite,
    Queue,
    Lyrics,
    Disabled;

    companion object {
        fun from(value: String): PlayerLongPressAction =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Speed
    }
}

enum class PlayerVerticalSwipeAction {
    BrightnessAndVolume,
    Volume,
    Disabled;

    companion object {
        fun from(value: String): PlayerVerticalSwipeAction =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BrightnessAndVolume
    }
}

enum class LevyraSkin {
    Default,
    Nocturne78,
    Prism,
    Torque,
    Ivory,
    SpotifyStyle,
    AppleMusicStyle,
    YouTubeMusicStyle,
    QobuzStyle,
    Atelier,
    Mono;

    companion object {
        fun from(value: String): LevyraSkin = entries.firstOrNull { it.name == value } ?: Default
    }
}

val LevyraSkin.supportsDockMorph: Boolean
    get() = when (this) {
        LevyraSkin.Default, LevyraSkin.Nocturne78, LevyraSkin.Prism, LevyraSkin.Torque, LevyraSkin.Ivory, LevyraSkin.Mono -> true
        LevyraSkin.SpotifyStyle, LevyraSkin.AppleMusicStyle, LevyraSkin.YouTubeMusicStyle, LevyraSkin.QobuzStyle, LevyraSkin.Atelier -> false
    }

enum class DockScrollEffect(val storageId: String) {
    Tide("tide"),
    Merge("merge"),
    Off("off");

    companion object {
        fun from(value: String?): DockScrollEffect = entries.firstOrNull { it.storageId == value } ?: Tide
    }
}

fun LevyraInterfaceSettings.effectiveDockScrollEffect(navigation: NavStyle = NavStyle.Original): DockScrollEffect = when {
    !skin.supportsDockMorph -> DockScrollEffect.Tide
    navigation == NavStyle.LiquidCapsule -> DockScrollEffect.Merge
    dockScrollEffect == DockScrollEffect.Merge && !navigation.supportsDockMorph -> DockScrollEffect.Tide
    else -> dockScrollEffect
}

enum class HomeCoverMode(val storageId: String) {
    YourMusic("your_music"),
    AutoRotate("auto_rotate"),
    Custom("custom"),
    Original("original");

    companion object {
        fun from(value: String?): HomeCoverMode =
            entries.firstOrNull { it.storageId.equals(value?.trim(), ignoreCase = true) || it.name.equals(value?.trim(), ignoreCase = true) }
                ?: YourMusic
    }
}

fun LevyraInterfaceSettings.dockMorphActive(navigation: NavStyle = NavStyle.Original): Boolean =
    effectiveDockScrollEffect(navigation) == DockScrollEffect.Merge

data class LevyraInterfaceSettings(
    val compactHome: Boolean = false,
    val showPersonalOrbit: Boolean = true,
    val showResonance: Boolean = true,
    val showNewReleases: Boolean = true,
    val releaseNotificationsEnabled: Boolean = false,
    val showAlbumsForYou: Boolean = true,
    val showTrendingArtists: Boolean = true,
    val showCharts: Boolean = true,
    val fontPreset: LevyraFontPreset = LevyraFontPreset.Outfit,
    val playerGesturesEnabled: Boolean = true,
    val swipeTrackChangeEnabled: Boolean = true,
    val dockScrollEffect: DockScrollEffect = DockScrollEffect.Tide,
    val doubleTapAction: PlayerDoubleTapAction = PlayerDoubleTapAction.Seek,
    val doubleTapSeekSeconds: Int = 10,
    val longPressAction: PlayerLongPressAction = PlayerLongPressAction.Speed,
    val longPressSpeed: Float = 2f,
    val verticalSwipeAction: PlayerVerticalSwipeAction = PlayerVerticalSwipeAction.BrightnessAndVolume,
    val canvasQuality: LevyraCanvasQuality = LevyraCanvasQuality.Auto,
    val canvasSource: LevyraCanvasSource = LevyraCanvasSource.Auto,
    val visualPerformance: LevyraVisualPerformance = LevyraVisualPerformance.Full,
    val artworkCrop: ArtworkCropMode = ArtworkCropMode.Center,
    val liquidGlassEnabled: Boolean = true,
    val glassBlur: Int = DEFAULT_GLASS_LEVEL,
    val glassTransparency: Int = DEFAULT_GLASS_LEVEL,
    val glassTint: Int = DEFAULT_GLASS_LEVEL,
    val glassLook: Int = DEFAULT_GLASS_LEVEL,
    val glassRefraction: Boolean = true,
    val motionArtworkWifiOnly: Boolean = false,
    val enhanceVideoMetadata: Boolean = false,
    val keepScreenOnWhilePlaying: Boolean = false,
    val pureBlack: Boolean = false,
    val startupAnimation: Boolean = true,
    val animationSpeed: Float = DEFAULT_ANIMATION_SPEED,
    val listEntrance: ListEntranceStyle = ListEntranceStyle.Default,
    val listEntranceOnlyFirst: Boolean = false,
    val tvMode: LevyraTvMode = LevyraTvMode.Auto,
    val hapticFeedback: Boolean = true,
    val immersive: LevyraImmersiveSettings = LevyraImmersiveSettings(),
    val floatingNav: LevyraFloatingNavSettings = LevyraFloatingNavSettings(),
    val musicVideoPreference: MusicVideoPlaybackPreference = MusicVideoPlaybackPreference.Automatic,
    val lastMusicVideoMode: Boolean = false,
    val playerFocusEnabled: Boolean = false,
    val playerVisualMode: PlayerVisualMode = PlayerVisualMode.Flow,
    val playerBackground: PlayerBackgroundMode = PlayerBackgroundMode.Dynamic,
    val reactiveAuraPreset: ReactiveAuraPreset = ReactiveAuraPreset.Recommended,
    val reactiveAuraIntensity: Int = DEFAULT_REACTIVE_AURA_INTENSITY,
    val playerVolumeBar: Boolean = true,
    val playerColorMode: PlayerColorMode = PlayerColorMode.Dynamic,
    val playerColorAccent: Int = PlayerColorMode.DEFAULT_ACCENT,
    val librarySort: LibrarySort = LibrarySort.Recent,
    val librarySortDirection: LibrarySortDirection = LibrarySort.Recent.defaultDirection,
    val skin: LevyraSkin = LevyraSkin.Default,
    val prism: PrismSettings = PrismSettings(),
    val torque: TorqueSettings = TorqueSettings(),
    val ivory: IvorySettings = IvorySettings(),
    val startTab: LevyraTab = LevyraTab.Home,
    val homeCoverMode: HomeCoverMode = HomeCoverMode.YourMusic,
    val homeCoverRotateSeconds: Int = DEFAULT_HOME_COVER_ROTATE_SECONDS,
    val homeCoverShowRotateButton: Boolean = true,
    val homeCoverSources: Set<HomeCoverSource> = HomeCoverSource.ALL,
    val homeCoverCustomArtist: String = "",
    val homeCoverPhotoPath: String = "",
    val homeCoverPhotoVersion: Long = 0L,
    val pinnedLocalFolders: Set<String> = emptySet(),
    val ultraLiteMode: Boolean = false,
    val smartPowerSaving: Boolean = false,
    val adaptiveLocalPlayback: Boolean = false,
    val cacheLimitMb: Int = 0,
    val appWallpaperPreset: AppWallpaperPreset = AppWallpaperPreset.None,
    val appWallpaperPath: String = "",
    val appWallpaperVersion: Long = 0L,
    val appWallpaperDimPercent: Int = DEFAULT_APP_WALLPAPER_DIM_PERCENT,
    val appWallpaperBlurDp: Int = 0,
    val appWallpaperAutoRotate: Boolean = false
) {
    fun normalized(): LevyraInterfaceSettings = copy(
        doubleTapSeekSeconds = doubleTapSeekSeconds.coerceIn(5, 30),
        longPressSpeed = longPressSpeed.coerceIn(1.25f, 3f),
        animationSpeed = normalizeAnimationSpeed(animationSpeed),
        glassBlur = glassBlur.coerceIn(0, 100),
        glassTransparency = glassTransparency.coerceIn(0, 100),
        glassTint = glassTint.coerceIn(0, 100),
        glassLook = glassLook.coerceIn(0, 100),
        reactiveAuraIntensity = reactiveAuraIntensity.coerceIn(0, 100),
        playerColorAccent = playerColorAccent or 0xFF000000.toInt(),
        floatingNav = floatingNav.normalized(),
        startTab = startTab.takeIf { it in NavDestinations.defaultOrder } ?: LevyraTab.Home,
        homeCoverRotateSeconds = normalizeHomeCoverRotateSeconds(homeCoverRotateSeconds),
        homeCoverSources = homeCoverSources.ifEmpty { HomeCoverSource.ALL },
        homeCoverCustomArtist = homeCoverCustomArtist.trim().take(80),
        homeCoverPhotoPath = homeCoverPhotoPath.trim(),
        homeCoverPhotoVersion = homeCoverPhotoVersion.coerceAtLeast(0L),
        pinnedLocalFolders = pinnedLocalFolders.asSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .take(MAX_PINNED_LOCAL_FOLDERS)
            .toSet(),
        cacheLimitMb = normalizeCacheLimitMb(cacheLimitMb),
        appWallpaperPath = appWallpaperPath.trim(),
        appWallpaperVersion = appWallpaperVersion.coerceAtLeast(0L),
        appWallpaperDimPercent = appWallpaperDimPercent.coerceIn(15, 85),
        appWallpaperBlurDp = appWallpaperBlurDp.coerceIn(0, 20)
    )

    companion object {
        const val DEFAULT_GLASS_LEVEL = 50
        const val DEFAULT_REACTIVE_AURA_INTENSITY = 50
        const val DEFAULT_HOME_COVER_ROTATE_SECONDS = 10
        const val DEFAULT_APP_WALLPAPER_DIM_PERCENT = 55
        const val MAX_PINNED_LOCAL_FOLDERS = 16
        val HOME_COVER_ROTATE_OPTIONS: List<Int> = listOf(5, 10, 15, 30, 60, 0)
        val CACHE_LIMIT_MB_OPTIONS: List<Int> = listOf(0, 128, 256, 512, 1024)
        val APP_WALLPAPER_DIM_OPTIONS: List<Int> = listOf(25, 40, 55, 70, 85)
        val APP_WALLPAPER_BLUR_OPTIONS: List<Int> = listOf(0, 4, 10, 18)

        fun normalizeHomeCoverRotateSeconds(value: Int): Int = when {
            value <= 0 -> 0
            value in HOME_COVER_ROTATE_OPTIONS -> value
            else -> value.coerceIn(5, 300)
        }

        fun normalizeCacheLimitMb(value: Int): Int = when {
            value <= 0 -> 0
            value in CACHE_LIMIT_MB_OPTIONS -> value
            else -> value.coerceIn(64, 2048)
        }
    }
}

enum class AppWallpaperPreset(val storageId: String) {
    None("none"),
    AnimeNeon("anime_neon"),
    AnimeSky("anime_sky"),
    LandscapeAurora("landscape_aurora"),
    LandscapeTwilight("landscape_twilight"),
    Custom("custom");

    companion object {
        fun from(value: String?): AppWallpaperPreset =
            entries.firstOrNull { it.storageId.equals(value?.trim(), ignoreCase = true) } ?: None
    }
}

enum class HomeCoverSource(val storageId: String) {
    YoutubeMusic("ytm"),
    Playlists("playlists"),
    Albums("albums"),
    Downloads("downloads"),
    Favorites("favorites"),
    LocalAlbums("local");

    companion object {
        val ALL: Set<HomeCoverSource> = entries.toSet()

        fun parseStorage(raw: String?): Set<HomeCoverSource> {
            val tokens = raw?.split(',')?.map(String::trim)?.filter(String::isNotEmpty).orEmpty()
            if (tokens.isEmpty()) return ALL
            val parsed = tokens.mapNotNull { token ->
                entries.firstOrNull { it.storageId.equals(token, ignoreCase = true) }
            }.toSet()
            return parsed.ifEmpty { ALL }
        }

        fun encodeStorage(sources: Set<HomeCoverSource>): String =
            entries.filter { it in sources }.ifEmpty { entries }.joinToString(",") { it.storageId }
    }
}

enum class LevyraDownloadPreset {
    Automatic,
    HighQuality,
    DataSaver;

    companion object {
        fun from(value: String): LevyraDownloadPreset = entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Automatic
    }
}

enum class LevyraDownloadFolderMode {
    Flat,
    Artist,
    ArtistAlbum;

    companion object {
        fun from(value: String): LevyraDownloadFolderMode = entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ArtistAlbum
    }
}

enum class LevyraDownloadDestination {
    Private,
    Public;

    companion object {
        fun from(value: String, destinationTreeUri: String): LevyraDownloadDestination =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
                ?: if (destinationTreeUri.isNotBlank()) Public else Private
    }
}

data class LevyraDownloadSettings(
    val wifiOnly: Boolean = false,
    val chargingOnly: Boolean = false,
    val resumable: Boolean = true,
    val maxConcurrentDownloads: Int = 2,
    val preset: LevyraDownloadPreset = LevyraDownloadPreset.Automatic,
    val destination: LevyraDownloadDestination = LevyraDownloadDestination.Private,
    val folderMode: LevyraDownloadFolderMode = LevyraDownloadFolderMode.ArtistAlbum,
    val destinationTreeUri: String = "",
    val maxRateKbps: Int = 0,
    val embedMetadata: Boolean = true,
    val embedArtwork: Boolean = true,
    val verifyFile: Boolean = true,
    val skipExisting: Boolean = true
) {
    fun normalized(): LevyraDownloadSettings = copy(
        maxConcurrentDownloads = maxConcurrentDownloads.coerceIn(1, 4),
        destinationTreeUri = destinationTreeUri.trim(),
        maxRateKbps = maxRateKbps.takeIf { it in setOf(0, 512, 1024, 2048, 4096, 8192) } ?: 0
    )

    val effectiveRateKbps: Int
        get() = maxRateKbps.coerceAtLeast(0)

    val maxParallelFragments: Int
        get() = when (preset) {
            LevyraDownloadPreset.HighQuality -> 24
            LevyraDownloadPreset.Automatic -> 20
            LevyraDownloadPreset.DataSaver -> 16
        }

    val resolverAudioQuality: String?
        get() = when (preset) {
            LevyraDownloadPreset.HighQuality -> "High"
            LevyraDownloadPreset.DataSaver -> "Low"
            LevyraDownloadPreset.Automatic -> null
        }

    val storedPresetKey: String
        get() = preset.name

    fun storedQualityKey(automaticQuality: String = "Auto"): String {
        return resolverAudioQuality ?: automaticQuality.trim().ifBlank { "Auto" }
    }
}

enum class LevyraBackupFrequency(val intervalDays: Long) {
    Daily(1L),
    EveryThreeDays(3L),
    Weekly(7L),
    Fortnightly(14L),
    Monthly(30L);

    companion object {
        fun from(value: String): LevyraBackupFrequency = entries.firstOrNull {
            it.name.equals(value, ignoreCase = true)
        } ?: Weekly
    }
}

data class LevyraBackupSettings(
    val enabled: Boolean = false,
    val frequency: LevyraBackupFrequency = LevyraBackupFrequency.Weekly,
    val retentionCount: Int = 5,
    val chargingOnly: Boolean = true,
    val preUpdate: Boolean = true
) {
    fun normalized(): LevyraBackupSettings = copy(retentionCount = retentionCount.coerceIn(1, 12))
}

enum class LevyraVaultStatus { Idle, Running, Completed, Error }

data class VaultSyncFileState(
    val uri: String? = null,
    val displayName: String = "",
    val lastWriteAtMs: Long = 0L,
    val writesEnabled: Boolean = false,
    val accessLost: Boolean = false
)

enum class VaultSyncFileAction { Create, UseExisting, UpdateNow, Restore, Unlink }

internal fun LevyraDownloadSettings.shouldSkipExistingDownload(
    trackId: String,
    downloadedTrackIds: Set<String>
): Boolean {
    return skipExisting && trackId.isNotBlank() && trackId in downloadedTrackIds
}

data class LevyraIntelligenceSummary(
    val overview: String = "",
    val mood: String = "",
    val themes: List<String> = emptyList(),
    val repeatedPhrases: List<String> = emptyList(),
    val lexicalDensity: Int = 0,
    val lineCount: Int = 0,
    val wordCount: Int = 0,
    val localOnly: Boolean = true
) {
    val available: Boolean
        get() = overview.isNotBlank() || themes.isNotEmpty() || repeatedPhrases.isNotEmpty()
}

data class OfflineDownloadTask(
    val taskKey: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val state: String,
    val progress: Int,
    val error: String,
    val ownership: DownloadOwnership = DownloadOwnership.MANUAL
)
