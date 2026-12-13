package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.HomeCoverSource

internal data class LevyraHomeCoverCopy(
    val startTabTitle: String,
    val startTabSubtitle: String,
    val title: String,
    val subtitle: String,
    val modeYourMusic: String,
    val modeAutoRotate: String,
    val modeCustom: String,
    val modeOriginal: String,
    val pickPhoto: String,
    val removePhoto: String,
    val customArtistLabel: String,
    val customArtistHint: String,
    val rotateAction: String,
    val intervalTitle: String,
    val intervalSubtitle: String,
    val intervalManual: String,
    val intervalSecondsTemplate: String,
    val showRotateButtonTitle: String,
    val showRotateButtonSubtitle: String,
    val sourcesTitle: String,
    val sourcesSubtitle: String,
    val sourceYoutubeMusic: String,
    val sourcePlaylists: String,
    val sourceAlbums: String,
    val sourceDownloads: String,
    val sourceFavorites: String,
    val sourceLocal: String,
    val photoFailed: String
) {
    fun formatInterval(seconds: Int): String =
        if (seconds <= 0) intervalManual else String.format(intervalSecondsTemplate, seconds)

    fun sourceLabel(source: HomeCoverSource): String = when (source) {
        HomeCoverSource.YoutubeMusic -> sourceYoutubeMusic
        HomeCoverSource.Playlists -> sourcePlaylists
        HomeCoverSource.Albums -> sourceAlbums
        HomeCoverSource.Downloads -> sourceDownloads
        HomeCoverSource.Favorites -> sourceFavorites
        HomeCoverSource.LocalAlbums -> sourceLocal
    }
}

internal fun LevyraStrings.homeCoverCopy(): LevyraHomeCoverCopy = LevyraHomeCoverCopy(
    startTabTitle = value("startTabTitle"),
    startTabSubtitle = value("startTabSubtitle"),
    title = value("homeCoverTitle"),
    subtitle = value("homeCoverSubtitle"),
    modeYourMusic = value("homeCoverModeYourMusic"),
    modeAutoRotate = value("homeCoverModeAutoRotate"),
    modeCustom = value("homeCoverModeCustom"),
    modeOriginal = value("homeCoverModeOriginal"),
    pickPhoto = value("homeCoverPickPhoto"),
    removePhoto = value("homeCoverRemovePhoto"),
    customArtistLabel = value("homeCoverCustomArtistLabel"),
    customArtistHint = value("homeCoverCustomArtistHint"),
    rotateAction = value("homeCoverRotateAction"),
    intervalTitle = value("homeCoverIntervalTitle"),
    intervalSubtitle = value("homeCoverIntervalSubtitle"),
    intervalManual = value("homeCoverIntervalManual"),
    intervalSecondsTemplate = value("homeCoverIntervalSeconds"),
    showRotateButtonTitle = value("homeCoverShowRotateTitle"),
    showRotateButtonSubtitle = value("homeCoverShowRotateSubtitle"),
    sourcesTitle = value("homeCoverSourcesTitle"),
    sourcesSubtitle = value("homeCoverSourcesSubtitle"),
    sourceYoutubeMusic = value("homeCoverSourceYtm"),
    sourcePlaylists = value("homeCoverSourcePlaylists"),
    sourceAlbums = value("homeCoverSourceAlbums"),
    sourceDownloads = value("homeCoverSourceDownloads"),
    sourceFavorites = value("homeCoverSourceFavorites"),
    sourceLocal = value("homeCoverSourceLocal"),
    photoFailed = value("homeCoverPhotoFailed")
)
