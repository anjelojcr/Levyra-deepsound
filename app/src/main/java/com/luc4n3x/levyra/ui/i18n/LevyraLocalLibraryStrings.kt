package com.luc4n3x.levyra.ui.i18n

internal val localLibraryKeys = setOf(
    "localOnDevice",
    "localOnDeviceSubtitle",
    "localFolders",
    "localScanQuick",
    "localScanFull",
    "localRebuildLevyra",
    "localScanning",
    "localScanUpToDate",
    "localScanSummary",
    "localEmpty",
    "localPermissionRequired",
    "localGrantPermission",
    "localUnknownArtist",
    "localUnknownAlbum",
    "localHideFolder",
    "localShowFolder",
    "localFileUnavailable",
    "localDuplicatesHidden"
)

internal fun localScanFailedLocalization(code: String): String =
    LevyraL10n.app(code)["core_local_scan_failed"]

internal fun localLibraryLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, localLibraryKeys)

internal fun localLibraryLocalizationCodes(): Set<String> = supportedLocalizationCodes()

internal data class LevyraLocalM3uCopy(
    val actionLabel: String,
    val successTemplate: String,
    val noMatchesTemplate: String,
    val emptyMessage: String,
    val tooLargeMessage: String,
    val failedMessage: String
) {
    fun formatSuccess(name: String, matched: Int, total: Int): String =
        String.format(successTemplate, name, matched, total)

    fun formatNoMatches(total: Int): String =
        String.format(noMatchesTemplate, total)
}

internal fun LevyraStrings.localM3uCopy(): LevyraLocalM3uCopy = LevyraLocalM3uCopy(
    actionLabel = value("localImportM3u"),
    successTemplate = value("localImportM3uSuccess"),
    noMatchesTemplate = value("localImportM3uNoMatches"),
    emptyMessage = value("localImportM3uEmpty"),
    tooLargeMessage = value("localImportM3uTooLarge"),
    failedMessage = value("localImportM3uFailed")
)

internal data class LevyraLocalLrcSaveCopy(
    val actionLabel: String,
    val savedTemplate: String,
    val failedMessage: String
) {
    fun formatSaved(fileName: String): String = String.format(savedTemplate, fileName)
}

internal fun LevyraStrings.localLrcSaveCopy(): LevyraLocalLrcSaveCopy = LevyraLocalLrcSaveCopy(
    actionLabel = value("localLrcSaveAction"),
    savedTemplate = value("localLrcSaved"),
    failedMessage = value("localLrcSaveFailed")
)

internal fun LevyraStrings.localPinFolderLabel(): String = value("localPinFolder")

internal fun LevyraStrings.localUnpinFolderLabel(): String = value("localUnpinFolder")
