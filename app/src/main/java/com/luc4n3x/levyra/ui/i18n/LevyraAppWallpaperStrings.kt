package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.AppWallpaperPreset

internal data class LevyraAppWallpaperCopy(
    val title: String,
    val subtitle: String,
    val presetNone: String,
    val presetAnimeNeon: String,
    val presetAnimeSky: String,
    val presetAurora: String,
    val presetTwilight: String,
    val presetCustom: String,
    val pickGallery: String,
    val dimTitle: String,
    val dimSubtitle: String,
    val blurTitle: String,
    val blurSubtitle: String,
    val blurOff: String,
    val failedMessage: String,
    val autoRotateTitle: String,
    val autoRotateSubtitle: String,
    val previewLabel: String
) {
    fun presetLabel(preset: AppWallpaperPreset): String = when (preset) {
        AppWallpaperPreset.None -> presetNone
        AppWallpaperPreset.AnimeNeon -> presetAnimeNeon
        AppWallpaperPreset.AnimeSky -> presetAnimeSky
        AppWallpaperPreset.LandscapeAurora -> presetAurora
        AppWallpaperPreset.LandscapeTwilight -> presetTwilight
        AppWallpaperPreset.Custom -> presetCustom
    }
}

internal fun LevyraStrings.appWallpaperCopy(): LevyraAppWallpaperCopy = LevyraAppWallpaperCopy(
    title = value("appWallpaperTitle"),
    subtitle = value("appWallpaperSubtitle"),
    presetNone = value("appWallpaperNone"),
    presetAnimeNeon = value("appWallpaperAnimeNeon"),
    presetAnimeSky = value("appWallpaperAnimeSky"),
    presetAurora = value("appWallpaperAurora"),
    presetTwilight = value("appWallpaperTwilight"),
    presetCustom = value("appWallpaperCustom"),
    pickGallery = value("appWallpaperPickGallery"),
    dimTitle = value("appWallpaperDimTitle"),
    dimSubtitle = value("appWallpaperDimSubtitle"),
    blurTitle = value("appWallpaperBlurTitle"),
    blurSubtitle = value("appWallpaperBlurSubtitle"),
    blurOff = value("appWallpaperBlurOff"),
    failedMessage = value("appWallpaperFailed"),
    autoRotateTitle = value("appWallpaperAutoRotateTitle"),
    autoRotateSubtitle = value("appWallpaperAutoRotateSubtitle"),
    previewLabel = value("appWallpaperPreviewLabel")
)
