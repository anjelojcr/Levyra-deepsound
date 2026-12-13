package com.luc4n3x.levyra.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.data.AppleArtistArtworkRepository
import com.luc4n3x.levyra.data.SpotifyArtistArtworkRepository
import com.luc4n3x.levyra.domain.HomeCoverMode
import com.luc4n3x.levyra.domain.HomeSpotlightCandidate
import com.luc4n3x.levyra.domain.LevyraPersonalOrbit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import com.luc4n3x.levyra.viewmodel.completedScanSongs
import java.util.Locale
import kotlin.random.Random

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

internal data class HomeCoverState(
    val hero: HomeSpotlightHero?,
    val onRotate: (() -> Unit)?
)

internal fun trackArtworkCandidate(track: Track): String =
    track.largeThumbnailUrl.trim().ifBlank { track.thumbnailUrl.trim() }

internal fun buildHomeCoverMusicPool(
    recentListens: List<Track>,
    favorites: List<Track>,
    localSongs: List<Track>?,
    spotlightTracks: List<Track>
): List<Track> = buildList {
    addAll(recentListens)
    addAll(favorites)
    if (!localSongs.isNullOrEmpty()) addAll(localSongs)
    addAll(spotlightTracks)
}
    .filter { trackArtworkCandidate(it).isNotBlank() }
    .distinctBy { it.id.ifBlank { "${it.title}|${it.artist}" } }

internal fun selectHomeCoverTrack(
    currentTrack: Track?,
    musicPool: List<Track>,
    mode: HomeCoverMode,
    rotationSeed: Int
): Track? {
    val withArtwork = buildList {
        if (currentTrack != null && trackArtworkCandidate(currentTrack).isNotBlank()) add(currentTrack)
        addAll(musicPool.filter { trackArtworkCandidate(it).isNotBlank() })
    }.distinctBy { it.id.ifBlank { "${it.title}|${it.artist}" } }
    if (withArtwork.isEmpty()) return null
    return when (mode) {
        HomeCoverMode.AutoRotate -> withArtwork[Math.floorMod(rotationSeed, withArtwork.size)]
        else -> withArtwork.first()
    }
}

@Composable
internal fun rememberHomeCover(
    hero: HomeSpotlightHero?,
    state: LevyraUiState,
    spotlightTracks: List<Track>,
    searchSongs: suspend (String, Int) -> List<Track>
): HomeCoverState {
    val settings = state.interfaceSettings
    val mode = settings.homeCoverMode
    var rotationSeed by rememberSaveable { mutableIntStateOf(Random.nextInt(0, 100_000)) }
    val localSongs = remember(state.localLibrary) { state.localLibrary.completedScanSongs() }
    val musicPool = remember(state.recentListens, state.favorites, localSongs, spotlightTracks) {
        buildHomeCoverMusicPool(state.recentListens, state.favorites, localSongs, spotlightTracks)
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
    val resolvedHero = remember(
        hero,
        remoteHero,
        mode,
        customPhotoUri,
        customArtist,
        state.currentTrack,
        musicPool,
        rotationSeed
    ) {
        when {
            hero == null -> null
            mode == HomeCoverMode.Original -> remoteHero
            mode == HomeCoverMode.Custom && customPhotoUri != null -> hero.copy(artistArtworkUrl = customPhotoUri)
            mode == HomeCoverMode.Custom && customArtist.isNotEmpty() -> remoteHero
            else -> {
                val chosen = selectHomeCoverTrack(state.currentTrack, musicPool, mode, rotationSeed)
                if (chosen == null) {
                    hero
                } else {
                    val artwork = highResolutionHomeArtistArtworkUrl(trackArtworkCandidate(chosen))
                    val primaryArtist = homeSoundtrackPrimaryArtist(chosen.artist).takeIf { it.isNotBlank() }
                    hero.copy(
                        candidate = hero.candidate.copy(track = chosen),
                        artistArtworkUrl = artwork,
                        artists = listOfNotNull(primaryArtist).ifEmpty { hero.artists }
                    )
                }
            }
        }
    }
    val onRotate: (() -> Unit)? = if (mode == HomeCoverMode.AutoRotate && musicPool.size > 1) {
        { rotationSeed += 1 }
    } else {
        null
    }
    return HomeCoverState(resolvedHero, onRotate)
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
