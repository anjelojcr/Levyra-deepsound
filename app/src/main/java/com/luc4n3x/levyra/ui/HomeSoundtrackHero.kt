package com.luc4n3x.levyra.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.luc4n3x.levyra.data.AppleArtistArtworkRepository
import com.luc4n3x.levyra.data.LevyraArtworkCache
import com.luc4n3x.levyra.data.SpotifyArtistArtworkRepository
import com.luc4n3x.levyra.data.locallibrary.LocalAlbumGroup
import com.luc4n3x.levyra.domain.AlbumHit
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.HomeCoverMode
import com.luc4n3x.levyra.domain.HomeCoverSource
import com.luc4n3x.levyra.domain.HomeSpotlightCandidate
import com.luc4n3x.levyra.domain.LevyraPersonalOrbit
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.Playlist
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.delay

private val homeSoundtrackArtistSeparators = listOf(",", " & ", " feat. ", " feat ", " featuring ", " x ")

internal fun homeSoundtrackPrimaryArtist(rawArtist: String): String {
    var value = rawArtist.trim()
    if (value.isBlank()) return value
    homeSoundtrackArtistSeparators.forEach { separator ->
        val index = value.indexOf(separator, ignoreCase = true)
        if (index > 0) value = value.substring(0, index).trim()
    }
    return value
}

internal data class HomeSpotlightHero(
    val candidate: HomeSpotlightCandidate,
    val artistArtworkUrl: String,
    val artists: List<String>,
    val companionArtworkUrls: List<String>
)

internal fun homeSoundtrackCompanions(
    tracks: List<Track>,
    artistPool: List<Triple<String, String, String>>,
    heroArtistName: String
): List<String> {
    val heroKey = heroArtistName.trim().lowercase(Locale.ROOT)
    val trackArtists = HomeSoundtrackArtistKeys.fromTracks(tracks)
    return artistPool.asSequence()
        .filter { artist -> homeArtistPortraitUrlEligible(artist.third) }
        .filter { artist -> homeSoundtrackPrimaryArtist(artist.first).lowercase(Locale.ROOT) != heroKey }
        .filter { artist -> trackArtists.containsArtist(artist.first, artist.second) }
        .distinctBy { artist -> homeSoundtrackPrimaryArtist(artist.first).lowercase(Locale.ROOT) }
        .map { artist -> artist.third.trim() }
        .take(HOME_HERO_COMPANION_LIMIT)
        .toList()
}

internal class HomeSoundtrackArtistKeys private constructor(
    private val browseIds: Set<String>,
    private val names: Set<String>
) {
    fun containsArtist(artistName: String, browseId: String): Boolean {
        if (artistName.isBlank()) return false
        if (browseId.isNotBlank() && browseId.lowercase(Locale.ROOT) in browseIds) return true
        return artistName.trim().lowercase(Locale.ROOT) in names
    }

    fun containsTrackArtist(track: Track): Boolean =
        track.artistBrowseIds.any { it.lowercase(Locale.ROOT) in browseIds } ||
            homeSoundtrackPrimaryArtist(track.artist).lowercase(Locale.ROOT) in names

    companion object {
        fun fromTracks(tracks: List<Track>): HomeSoundtrackArtistKeys {
            val browseIds = HashSet<String>()
            val names = HashSet<String>()
            tracks.forEach { track ->
                track.artistBrowseIds.forEach { browseIds += it.lowercase(Locale.ROOT) }
                names += homeSoundtrackPrimaryArtist(track.artist).lowercase(Locale.ROOT)
            }
            return HomeSoundtrackArtistKeys(browseIds, names)
        }

        fun fromPortraitPool(artistPool: List<Triple<String, String, String>>): HomeSoundtrackArtistKeys {
            val browseIds = HashSet<String>()
            val names = HashSet<String>()
            artistPool.forEach { (name, browseId, portraitUrl) ->
                if (name.isBlank() || !homeArtistPortraitUrlEligible(portraitUrl)) return@forEach
                if (browseId.isNotBlank()) browseIds += browseId.lowercase(Locale.ROOT)
                names += name.trim().lowercase(Locale.ROOT)
            }
            return HomeSoundtrackArtistKeys(browseIds, names)
        }
    }
}

internal fun homeSoundtrackArtists(tracks: List<Track>, heroTrack: Track): List<String> {
    return sequenceOf(heroTrack)
        .plus(tracks.asSequence())
        .map { homeSoundtrackPrimaryArtist(it.artist) }
        .filter(String::isNotBlank)
        .distinctBy { it.lowercase(Locale.ROOT) }
        .take(3)
        .toList()
}

internal fun homeArtistPortraitUrlEligible(url: String): Boolean {
    val clean = url.trim()
    if (!clean.startsWith("https://", ignoreCase = true)) return false
    if (LevyraPersonalOrbit.isVideoFrameArtworkUrl(clean)) return false
    val lower = clean.lowercase(Locale.ROOT)
    if (lower.contains("i.scdn.co/")) {
        return lower.contains("ab676161")
    }
    return true
}

internal fun homeArtistPortraitSourceRank(url: String): Int {
    val lower = url.trim().lowercase(Locale.ROOT)
    return when {
        lower.contains("mzstatic.com/") -> 0
        lower.contains("i.scdn.co/") && lower.contains("ab676161") -> 1
        lower.contains("googleusercontent.com/") || lower.contains("ggpht.com/") -> 2
        else -> 3
    }
}

internal fun highResolutionHomeArtistArtworkUrl(url: String): String {
    val upgraded = highResolutionPlayerArtworkUrl(url)
    if (!upgraded.contains("i.scdn.co/", ignoreCase = true)) return upgraded
    return upgraded
        .replace("ab67616100005174", "ab6761610000e5eb", ignoreCase = true)
        .replace("ab6761610000f178", "ab6761610000e5eb", ignoreCase = true)
}

private const val MAX_FAILED_HOME_COVER_KEYS = 64

internal sealed interface HomeCoverTarget {
    data class YoutubeMusic(val album: AlbumHit) : HomeCoverTarget
    data class SavedPlaylist(val playlistId: String) : HomeCoverTarget
    data class Album(val album: AlbumHit) : HomeCoverTarget
    data class Download(val download: DownloadedTrack) : HomeCoverTarget
    data class LocalAlbum(val tracks: List<Track>) : HomeCoverTarget
    data class SingleTrack(val track: Track) : HomeCoverTarget
}

internal data class HomeCoverArtworkItem(
    val key: String,
    val artworkUrl: String,
    val fallbackArtworkUrl: String,
    val label: String,
    val track: Track? = null,
    val target: HomeCoverTarget? = null
)

internal data class HomeCoverState(
    val hero: HomeSpotlightHero?,
    val fallbackArtworkUrl: String,
    val onRotate: (() -> Unit)?,
    val onArtworkFailed: (() -> Unit)?,
    val selectedTarget: HomeCoverTarget? = null
)

internal fun shouldResetFailedHomeCoverKeys(
    wasOffline: Boolean,
    isOffline: Boolean,
    failedKeys: Set<String>
): Boolean = wasOffline && !isOffline && failedKeys.isNotEmpty()

internal fun openHomeCoverTarget(
    target: HomeCoverTarget?,
    downloads: List<DownloadedTrack>,
    onOpenYoutubeMusic: ((AlbumHit) -> Unit)?,
    onOpenPlaylist: (String) -> Unit,
    onOpenAlbum: (AlbumHit) -> Unit,
    onPlayDownloaded: (DownloadedTrack, List<DownloadedTrack>) -> Unit,
    onPlayLocalTracks: (List<Track>, Track) -> Unit,
    onPlayTracks: (List<Track>, Track) -> Unit
): Boolean = when (target) {
    null -> false
    is HomeCoverTarget.YoutubeMusic -> {
        if (onOpenYoutubeMusic != null) onOpenYoutubeMusic(target.album) else onOpenAlbum(target.album)
        true
    }
    is HomeCoverTarget.SavedPlaylist -> {
        onOpenPlaylist(target.playlistId)
        true
    }
    is HomeCoverTarget.Album -> {
        onOpenAlbum(target.album)
        true
    }
    is HomeCoverTarget.Download -> {
        onPlayDownloaded(target.download, downloads)
        true
    }
    is HomeCoverTarget.LocalAlbum -> {
        val first = target.tracks.firstOrNull()
        if (first != null) {
            onPlayLocalTracks(target.tracks, first)
            true
        } else {
            false
        }
    }
    is HomeCoverTarget.SingleTrack -> {
        onPlayTracks(listOf(target.track), target.track)
        true
    }
}

internal fun trackArtworkCandidate(track: Track): String =
    track.largeThumbnailUrl.trim().ifBlank { track.thumbnailUrl.trim() }

internal fun trackArtworkFallback(track: Track): String =
    track.thumbnailUrl.trim().ifBlank { track.largeThumbnailUrl.trim() }

internal fun homeHeroArtworkCandidates(
    url: String,
    fallbackUrl: String = "",
    highRes: Boolean = true
): List<String> = buildList {
    val cleanUrl = url.trim()
    val cleanFallback = fallbackUrl.trim()
    if (cleanUrl.isNotBlank()) {
        add(if (highRes) LevyraArtworkCache.large(cleanUrl) else LevyraArtworkCache.small(cleanUrl))
        add(cleanUrl)
    }
    if (cleanFallback.isNotBlank()) {
        add(if (highRes) LevyraArtworkCache.large(cleanFallback) else LevyraArtworkCache.small(cleanFallback))
        add(cleanFallback)
    }
}.distinct()

internal fun buildHomeCoverCollectionPool(
    youtubeMusicAlbums: List<AlbumHit>,
    playlists: List<Playlist>,
    homeAlbums: List<AlbumHit>,
    downloads: List<DownloadedTrack>,
    favorites: List<Track>,
    localAlbums: List<LocalAlbumGroup>,
    spotlightTracks: List<Track>,
    enabledSources: Set<HomeCoverSource> = HomeCoverSource.ALL
): List<HomeCoverArtworkItem> {
    val activeSources = enabledSources.ifEmpty { HomeCoverSource.ALL }
    val seenArtwork = HashSet<String>()
    val result = ArrayList<HomeCoverArtworkItem>()

    fun addItem(
        key: String,
        rawPrimary: String,
        rawFallback: String,
        label: String,
        track: Track? = null,
        target: HomeCoverTarget? = null
    ) {
        val primary = rawPrimary.trim()
        val fallback = rawFallback.trim().ifBlank { primary }
        if (primary.isBlank()) return
        val dedupeKey = fallback.lowercase(Locale.ROOT)
        if (!seenArtwork.add(dedupeKey)) return
        result += HomeCoverArtworkItem(
            key = key,
            artworkUrl = highResolutionHomeArtistArtworkUrl(primary),
            fallbackArtworkUrl = fallback,
            label = label.trim(),
            track = track,
            target = target
        )
    }

    if (HomeCoverSource.YoutubeMusic in activeSources) {
        youtubeMusicAlbums.forEach { album ->
            val art = album.thumbnailUrl.trim()
            if (art.isNotBlank()) {
                val label = album.artist.takeIf { it.isNotBlank() } ?: album.title
                addItem(
                    key = "ytm:${album.browseId.ifBlank { album.title }}",
                    rawPrimary = art,
                    rawFallback = art,
                    label = label,
                    target = HomeCoverTarget.YoutubeMusic(album)
                )
            }
        }
    }

    if (HomeCoverSource.Playlists in activeSources) {
        playlists.forEach { playlist ->
            val directCover = playlist.coverUrl.trim()
            if (directCover.isNotBlank()) {
                addItem(
                    key = "playlist:${playlist.id}",
                    rawPrimary = directCover,
                    rawFallback = directCover,
                    label = playlist.name,
                    target = HomeCoverTarget.SavedPlaylist(playlist.id)
                )
            }
            playlist.albums.forEach { entry ->
                val art = entry.artworkUrl.trim()
                if (art.isNotBlank()) {
                    addItem(
                        key = "pl-album:${playlist.id}:${entry.entryId.ifBlank { entry.album.title }}",
                        rawPrimary = art,
                        rawFallback = art,
                        label = entry.album.artist.ifBlank { entry.album.title },
                        target = HomeCoverTarget.Album(entry.album)
                    )
                }
            }
            playlist.tracks.firstOrNull { trackArtworkCandidate(it).isNotBlank() }?.let { track ->
                addItem(
                    key = "pl-track:${playlist.id}:${track.id}",
                    rawPrimary = trackArtworkCandidate(track),
                    rawFallback = trackArtworkFallback(track),
                    label = playlist.name.ifBlank { homeSoundtrackPrimaryArtist(track.artist) },
                    track = track,
                    target = HomeCoverTarget.SavedPlaylist(playlist.id)
                )
            }
        }
    }

    if (HomeCoverSource.Albums in activeSources) {
        homeAlbums.forEach { album ->
            val art = album.thumbnailUrl.trim()
            if (art.isNotBlank()) {
                addItem(
                    key = "album:${album.browseId.ifBlank { album.title }}",
                    rawPrimary = art,
                    rawFallback = art,
                    label = album.artist.ifBlank { album.title },
                    target = HomeCoverTarget.Album(album)
                )
            }
        }
    }

    if (HomeCoverSource.Downloads in activeSources) {
        downloads.forEach { download ->
            val art = download.artworkUrl.trim()
            if (art.isNotBlank()) {
                addItem(
                    key = "dl:${download.trackId.ifBlank { download.id.toString() }}",
                    rawPrimary = art,
                    rawFallback = art,
                    label = homeSoundtrackPrimaryArtist(download.artist).ifBlank { download.title },
                    target = HomeCoverTarget.Download(download)
                )
            }
        }
    }

    if (HomeCoverSource.Favorites in activeSources) {
        favorites.forEach { track ->
            val primary = trackArtworkCandidate(track)
            if (primary.isNotBlank()) {
                addItem(
                    key = "fav:${track.id}",
                    rawPrimary = primary,
                    rawFallback = trackArtworkFallback(track),
                    label = homeSoundtrackPrimaryArtist(track.artist).ifBlank { track.title },
                    track = track,
                    target = HomeCoverTarget.SingleTrack(track)
                )
            }
        }
    }

    if (HomeCoverSource.LocalAlbums in activeSources) {
        localAlbums.forEach { album ->
            val art = album.artworkModel.trim()
            if (art.isNotBlank()) {
                addItem(
                    key = "local-album:${album.key}",
                    rawPrimary = art,
                    rawFallback = art,
                    label = homeSoundtrackPrimaryArtist(album.artist).ifBlank { album.title },
                    track = album.tracks.firstOrNull(),
                    target = HomeCoverTarget.LocalAlbum(album.tracks)
                )
            }
        }
    }

    if (result.isEmpty()) {
        spotlightTracks.forEach { track ->
            val primary = trackArtworkCandidate(track)
            if (primary.isNotBlank()) {
                addItem(
                    key = "spot:${track.id}",
                    rawPrimary = primary,
                    rawFallback = trackArtworkFallback(track),
                    label = homeSoundtrackPrimaryArtist(track.artist).ifBlank { track.title },
                    track = track,
                    target = HomeCoverTarget.SingleTrack(track)
                )
            }
        }
    }

    return result
}

internal fun selectHomeCoverArtwork(
    currentTrack: Track?,
    collectionPool: List<HomeCoverArtworkItem>,
    mode: HomeCoverMode,
    rotationSeed: Int,
    failedKeys: Set<String> = emptySet()
): HomeCoverArtworkItem? {
    val availablePool = collectionPool.filterNot { it.key in failedKeys }
    return when (mode) {
        HomeCoverMode.AutoRotate -> {
            if (availablePool.isEmpty()) return null
            availablePool[Math.floorMod(rotationSeed, availablePool.size)]
        }
        else -> {
            val currentPrimary = currentTrack?.let(::trackArtworkCandidate).orEmpty()
            val currentKey = currentTrack?.let { "now:${it.id}" }.orEmpty()
            if (currentTrack != null && currentPrimary.isNotBlank() && currentKey !in failedKeys) {
                HomeCoverArtworkItem(
                    key = currentKey,
                    artworkUrl = highResolutionHomeArtistArtworkUrl(currentPrimary),
                    fallbackArtworkUrl = trackArtworkFallback(currentTrack),
                    label = homeSoundtrackPrimaryArtist(currentTrack.artist).ifBlank { currentTrack.title },
                    track = currentTrack
                )
            } else {
                availablePool.firstOrNull()
            }
        }
    }
}

@Composable
internal fun HomeHeroArtwork(
    url: String,
    fallbackUrl: String = "",
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale,
    highRes: Boolean = true,
    alignment: Alignment = Alignment.Center,
    onLoadFailed: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val candidates = remember(url, fallbackUrl, highRes) {
        homeHeroArtworkCandidates(url, fallbackUrl, highRes)
    }
    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    var settledUrl by remember { mutableStateOf("") }
    var lastFailedCandidates by remember { mutableStateOf<List<String>?>(null) }
    val activeUrl = candidates.getOrNull(candidateIndex).orEmpty()
    val animated = LocalAnimationsEnabled.current
    val request = remember(context, activeUrl, animated) {
        if (activeUrl.isBlank()) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(activeUrl)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .crossfade(if (animated) 350 else 0)
                .build()
        }
    }
    Box(modifier = modifier) {
        if (settledUrl.isNotBlank() && settledUrl != activeUrl) {
            val settledRequest = remember(context, settledUrl) {
                ImageRequest.Builder(context)
                    .data(settledUrl)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = settledRequest,
                contentDescription = null,
                contentScale = contentScale,
                alignment = alignment,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = contentScale,
                alignment = alignment,
                onSuccess = { settledUrl = activeUrl },
                onError = {
                    if (candidateIndex + 1 < candidates.size) {
                        candidateIndex += 1
                    } else if (lastFailedCandidates != candidates) {
                        lastFailedCandidates = candidates
                        onLoadFailed?.invoke()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun rememberHomeCover(
    hero: HomeSpotlightHero?,
    state: LevyraUiState,
    spotlightTracks: List<Track>,
    youtubeMusicAlbums: List<AlbumHit>,
    searchSongs: suspend (String, Int) -> List<Track>
): HomeCoverState {
    val context = LocalContext.current
    val settings = state.interfaceSettings
    val mode = settings.homeCoverMode
    var rotationSeed by rememberSaveable { mutableIntStateOf(Random.nextInt(0, 100_000)) }
    var failedKeys by remember(mode) { mutableStateOf<Set<String>>(emptySet()) }
    var wasOffline by remember { mutableStateOf(state.isDeviceOffline) }
    LaunchedEffect(state.isDeviceOffline) {
        if (shouldResetFailedHomeCoverKeys(wasOffline, state.isDeviceOffline, failedKeys)) {
            failedKeys = emptySet()
        }
        wasOffline = state.isDeviceOffline
    }
    val localAlbums = state.localLibrary.catalog.albums
    val collectionPool = remember(
        youtubeMusicAlbums,
        state.playlists,
        state.homeAlbums,
        state.downloads,
        state.favorites,
        localAlbums,
        spotlightTracks,
        settings.homeCoverSources,
        mode
    ) {
        buildHomeCoverCollectionPool(
            youtubeMusicAlbums = youtubeMusicAlbums,
            playlists = state.playlists,
            homeAlbums = state.homeAlbums,
            downloads = state.downloads,
            favorites = state.favorites,
            localAlbums = localAlbums,
            spotlightTracks = spotlightTracks,
            enabledSources = if (mode == HomeCoverMode.AutoRotate) settings.homeCoverSources else HomeCoverSource.ALL
        )
    }
    val customPhotoUri = remember(mode, settings.homeCoverPhotoPath, settings.homeCoverPhotoVersion) {
        if (mode == HomeCoverMode.Custom) resolveCustomHomeCoverPhotoUri(settings.homeCoverPhotoPath) else null
    }
    val customArtist = remember(mode, customPhotoUri, settings.homeCoverCustomArtist) {
        if (mode == HomeCoverMode.Custom && customPhotoUri == null) settings.homeCoverCustomArtist.trim() else ""
    }
    val needsRemoteArtistPortrait = mode == HomeCoverMode.Original || customArtist.isNotEmpty()
    val remoteHero = rememberHomeHeroPortrait(
        hero = hero,
        searchSongs = searchSongs,
        enabled = needsRemoteArtistPortrait,
        overrideArtistName = customArtist.ifBlank { null }
    )
    val chosenItem = remember(
        mode,
        customPhotoUri,
        customArtist,
        if (mode == HomeCoverMode.AutoRotate) null else state.currentTrack,
        collectionPool,
        rotationSeed,
        failedKeys
    ) {
        if (mode == HomeCoverMode.Original || customPhotoUri != null || customArtist.isNotEmpty()) {
            null
        } else {
            selectHomeCoverArtwork(
                currentTrack = if (mode == HomeCoverMode.AutoRotate) null else state.currentTrack,
                collectionPool = collectionPool,
                mode = mode,
                rotationSeed = rotationSeed,
                failedKeys = failedKeys
            )
        }
    }
    val nextRotateItem = remember(mode, collectionPool, rotationSeed, failedKeys) {
        if (mode != HomeCoverMode.AutoRotate) {
            null
        } else {
            selectHomeCoverArtwork(
                currentTrack = null,
                collectionPool = collectionPool,
                mode = HomeCoverMode.AutoRotate,
                rotationSeed = rotationSeed + 1,
                failedKeys = failedKeys
            )
        }
    }
    LaunchedEffect(context, nextRotateItem?.artworkUrl) {
        val prefetchUrl = nextRotateItem?.artworkUrl?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val prefetch = ImageRequest.Builder(context)
            .data(LevyraArtworkCache.large(prefetchUrl))
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
        SingletonImageLoader.get(context).enqueue(prefetch)
    }
    val resolvedHero = remember(hero, remoteHero, mode, customPhotoUri, customArtist, chosenItem) {
        when {
            hero == null -> null
            mode == HomeCoverMode.Original -> remoteHero
            mode == HomeCoverMode.Custom && customPhotoUri != null -> hero.copy(artistArtworkUrl = customPhotoUri)
            mode == HomeCoverMode.Custom && customArtist.isNotEmpty() -> remoteHero
            chosenItem == null -> hero
            mode == HomeCoverMode.AutoRotate -> hero.copy(
                artistArtworkUrl = chosenItem.artworkUrl,
                artists = listOfNotNull(chosenItem.label.takeIf { it.isNotBlank() }).ifEmpty { hero.artists }
            )
            else -> hero.copy(
                candidate = chosenItem.track?.let { hero.candidate.copy(track = it) } ?: hero.candidate,
                artistArtworkUrl = chosenItem.artworkUrl,
                artists = listOfNotNull(chosenItem.label.takeIf { it.isNotBlank() }).ifEmpty { hero.artists }
            )
        }
    }
    val availableCount = remember(collectionPool, failedKeys) {
        collectionPool.count { it.key !in failedKeys }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val rotateSeconds = settings.homeCoverRotateSeconds
    LaunchedEffect(mode, rotateSeconds, availableCount, state.selectedTab, rotationSeed, lifecycleOwner) {
        if (mode != HomeCoverMode.AutoRotate || rotateSeconds <= 0 || availableCount <= 1 || state.selectedTab != LevyraTab.Home) {
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(rotateSeconds * 1_000L)
            rotationSeed += 1
        }
    }
    val onRotate: (() -> Unit)? = if (mode == HomeCoverMode.AutoRotate && settings.homeCoverShowRotateButton && availableCount > 1) {
        { rotationSeed += 1 }
    } else {
        null
    }
    val onArtworkFailed: (() -> Unit)? = chosenItem?.let { current ->
        {
            if (current.key !in failedKeys && failedKeys.size < MAX_FAILED_HOME_COVER_KEYS) {
                failedKeys = failedKeys + current.key
            }
        }
    }
    return HomeCoverState(
        hero = resolvedHero,
        fallbackArtworkUrl = chosenItem?.fallbackArtworkUrl.orEmpty(),
        onRotate = onRotate,
        onArtworkFailed = onArtworkFailed,
        selectedTarget = if (mode == HomeCoverMode.AutoRotate) chosenItem?.target else null
    )
}

@Composable
internal fun rememberHomeHeroPortrait(
    hero: HomeSpotlightHero?,
    searchSongs: suspend (String, Int) -> List<Track>,
    enabled: Boolean = true,
    overrideArtistName: String? = null
): HomeSpotlightHero? {
    val context = LocalContext.current
    val spotifyRepository = remember(context) { SpotifyArtistArtworkRepository.get(context) }
    val appleRepository = remember(context) { AppleArtistArtworkRepository.get(context) }
    val languageCode = LocalLevyraStrings.current.code
    val artistName = remember(enabled, languageCode, overrideArtistName) {
        if (!enabled) {
            ""
        } else {
            overrideArtistName?.trim()?.takeIf { it.isNotBlank() }
                ?: HomeSoundtrackPortraits.artistForDay(languageCode, java.time.LocalDate.now().toEpochDay())
        }
    }
    val qobuzPortraitPage = remember(artistName) { HomeSoundtrackPortraits.qobuzPortraitPage(artistName) }
    val tidalArtistId = remember(artistName) { HomeSoundtrackPortraits.tidalArtistId(artistName) }
    val fixedPortrait = remember(artistName) { HomeSoundtrackPortraits.fixedPortrait(artistName) }
    var externalPortraitUrl by rememberSaveable(artistName) {
        mutableStateOf(
            if (artistName.isBlank()) {
                ""
            } else {
                fixedPortrait ?: appleRepository.cachedArtistPortrait(artistName)
                    .takeIf { it.isNotBlank() && tidalArtistId == null }
                    ?.let(::highResolutionHomeArtistArtworkUrl)
                    .orEmpty()
            }
        )
    }
    var portraitLookupComplete by rememberSaveable(artistName) {
        mutableStateOf(
            !enabled || artistName.isBlank() || fixedPortrait != null ||
                (externalPortraitUrl.isNotBlank() && qobuzPortraitPage == null && tidalArtistId == null)
        )
    }
    LaunchedEffect(enabled, artistName, spotifyRepository, appleRepository) {
        if (!enabled || artistName.isBlank() || portraitLookupComplete) return@LaunchedEffect
        val tidalPortrait = tidalArtistId
            ?.let { id -> com.luc4n3x.levyra.data.ArtistPortraitFallbackRepository.get(context).tidalArtistPortrait(artistName, id) }
            .orEmpty()
        val qobuzPortrait = qobuzPortraitPage
            ?.let { page -> com.luc4n3x.levyra.data.qobuz.QobuzEditorialRepository.get(context).artistPortrait(page) }
            .orEmpty()
        val portrait = tidalPortrait
            .ifBlank { qobuzPortrait }
            .ifBlank { externalPortraitUrl }
            .ifBlank { appleRepository.resolveArtistPortrait(artistName) }
            .ifBlank { spotifyRepository.resolveArtistPortrait(artistName) }
        externalPortraitUrl = portrait.takeIf(String::isNotBlank)
            ?.let(::highResolutionHomeArtistArtworkUrl)
            .orEmpty()
        portraitLookupComplete = true
    }
    val leadArtist = remember(artistName) { homeSoundtrackPrimaryArtist(artistName) }
    var leadTrack by remember(artistName) { mutableStateOf(if (artistName.isBlank()) null else homeSoundtrackLeadTracks[artistName]) }
    var leadLookupComplete by remember(artistName, enabled) { mutableStateOf(!enabled || artistName.isBlank() || leadTrack != null) }
    LaunchedEffect(enabled, artistName) {
        if (!enabled || artistName.isBlank() || leadLookupComplete) return@LaunchedEffect
        leadTrack = searchSongs(artistName, HOME_SOUNDTRACK_LEAD_SEARCH_LIMIT)
            .firstOrNull { track -> homeSoundtrackMatchesArtist(track, leadArtist, "") }
            ?.also { track -> homeSoundtrackLeadTracks[artistName] = track }
        leadLookupComplete = true
    }
    val lead = leadTrack
    return remember(enabled, hero, externalPortraitUrl, portraitLookupComplete, lead, leadLookupComplete) {
        when {
            !enabled -> hero
            hero == null -> null
            !portraitLookupComplete && externalPortraitUrl.isBlank() || !leadLookupComplete ->
                hero.copy(artistArtworkUrl = "", artists = emptyList())
            externalPortraitUrl.isBlank() || lead == null -> hero
            else -> {
                val heroTrack = hero.candidate.track
                val track = if (homeSoundtrackMatchesArtist(heroTrack, leadArtist, "")) heroTrack else lead
                hero.copy(
                    candidate = hero.candidate.copy(track = track),
                    artistArtworkUrl = externalPortraitUrl,
                    artists = listOf(artistName)
                )
            }
        }
    }
}

private val homeSoundtrackLeadTracks = java.util.concurrent.ConcurrentHashMap<String, Track>()
private const val HOME_SOUNDTRACK_LEAD_SEARCH_LIMIT = 10

internal fun homeSoundtrackQueue(tracks: List<Track>, lead: Track): List<Track> =
    if (tracks.any { it.id == lead.id }) tracks else listOf(lead) + tracks

internal fun homeSoundtrackMatchesArtist(track: Track, artistName: String, browseId: String): Boolean {
    if (artistName.isBlank()) return false
    if (browseId.isNotBlank() && track.artistBrowseIds.any { it.equals(browseId, ignoreCase = true) }) return true
    val primary = homeSoundtrackPrimaryArtist(track.artist)
    return primary.equals(artistName.trim(), ignoreCase = true)
}
