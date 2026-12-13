package com.luc4n3x.levyra.ui.lyrics

import com.luc4n3x.levyra.data.CUSTOM_LYRICS_PROVIDER

private val PROVIDER_SEPARATORS = arrayOf(" · ", " • ", " - ", " | ")
private const val PROVIDER_ALLOWED_PUNCTUATION = "+&.'-"
private val MULTI_SPACE = Regex(" {2,}")

internal fun lyricsProviderDisplayName(provider: String): String {
    val primary = provider.split(*PROVIDER_SEPARATORS).firstOrNull().orEmpty()
    val cleaned = buildString {
        var index = 0
        while (index < primary.length) {
            val codePoint = primary.codePointAt(index)
            if (Character.isLetterOrDigit(codePoint) ||
                codePoint == ' '.code ||
                (codePoint < Char.MAX_VALUE.code && codePoint.toChar() in PROVIDER_ALLOWED_PUNCTUATION)
            ) {
                appendCodePoint(codePoint)
            }
            index += Character.charCount(codePoint)
        }
    }
    return cleaned.trim().replace(MULTI_SPACE, " ")
}

internal fun lyricsSourceDisplayName(provider: String, customLabel: String): String = when (provider) {
    CUSTOM_LYRICS_PROVIDER -> customLabel
    com.luc4n3x.levyra.data.locallibrary.LOCAL_SIDECAR_LRC_PROVIDER -> "Local .lrc"
    else -> lyricsProviderDisplayName(provider)
}

internal fun lyricsShouldFollowActiveLine(
    autoScrollEnabled: Boolean,
    selectionMode: Boolean
): Boolean = autoScrollEnabled && !selectionMode
