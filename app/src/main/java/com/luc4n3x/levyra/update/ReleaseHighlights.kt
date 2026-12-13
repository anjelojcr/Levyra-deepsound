package com.luc4n3x.levyra.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val RELEASE_HIGHLIGHTS_MARKER = "<!-- levyra-highlights"
private const val RELEASE_HIGHLIGHTS_END = "-->"
private const val RELEASE_HIGHLIGHTS_MAX_ITEMS = 6
private const val RELEASE_HIGHLIGHT_MAX_LENGTH = 240
private val MARKDOWN_LINK_PATTERN = Regex("""\[([^\]]+)]\([^)]+\)""")
private val MARKDOWN_BULLET_PATTERN = Regex("""^\s*[-*•]\s+(.+)$""")
private val TECHNICAL_BULLET_PREFIXES = listOf("sha-256", "sha256", "commit:", "apk firmado", "checksum")

internal fun releaseNoteHighlights(releaseNotes: String): Map<String, List<String>> {
    val start = releaseNotes.indexOf(RELEASE_HIGHLIGHTS_MARKER)
    if (start >= 0) {
        val end = releaseNotes.indexOf(RELEASE_HIGHLIGHTS_END, start + RELEASE_HIGHLIGHTS_MARKER.length)
        if (end < 0) return emptyMap()
        val payload = releaseNotes.substring(start + RELEASE_HIGHLIGHTS_MARKER.length, end)
        val root = runCatching { Json.parseToJsonElement(payload) as? JsonObject }.getOrNull() ?: return emptyMap()
        return root.mapNotNull { (code, value) ->
            val items = (value as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.trim() }
                .filter { it.isNotEmpty() && it.length <= RELEASE_HIGHLIGHT_MAX_LENGTH }
                .take(RELEASE_HIGHLIGHTS_MAX_ITEMS)
            items.takeIf { it.isNotEmpty() }?.let { code to it }
        }.toMap()
    }
    val bullets = parseMarkdownReleaseBullets(releaseNotes)
    return if (bullets.isEmpty()) emptyMap() else mapOf("en" to bullets)
}

private fun parseMarkdownReleaseBullets(releaseNotes: String): List<String> {
    if (releaseNotes.isBlank()) return emptyList()
    val items = ArrayList<String>(RELEASE_HIGHLIGHTS_MAX_ITEMS)
    for (rawLine in releaseNotes.lineSequence()) {
        val match = MARKDOWN_BULLET_PATTERN.matchEntire(rawLine) ?: continue
        val cleaned = cleanMarkdownBullet(match.groupValues[1])
        if (cleaned.isEmpty()) continue
        val lower = cleaned.lowercase()
        if (TECHNICAL_BULLET_PREFIXES.any { lower.startsWith(it) }) continue
        val truncated = if (cleaned.length <= RELEASE_HIGHLIGHT_MAX_LENGTH) {
            cleaned
        } else {
            cleaned.take(RELEASE_HIGHLIGHT_MAX_LENGTH - 1).trimEnd() + "…"
        }
        items += truncated
        if (items.size >= RELEASE_HIGHLIGHTS_MAX_ITEMS) break
    }
    return items
}

private fun cleanMarkdownBullet(raw: String): String =
    raw.replace(MARKDOWN_LINK_PATTERN, "$1")
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .replace(Regex("""\s+"""), " ")
        .trim()
