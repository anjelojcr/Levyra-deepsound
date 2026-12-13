package com.luc4n3x.levyra.ui.i18n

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
    val photoFailed: String
)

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
    photoFailed = value("homeCoverPhotoFailed")
)
