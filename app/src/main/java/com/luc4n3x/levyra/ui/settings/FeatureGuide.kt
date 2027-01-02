package com.luc4n3x.levyra.ui.settings

import com.luc4n3x.levyra.data.locallibrary.localGroupKey
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.ui.assistant.DjTool
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.WidgetStudioText
import com.luc4n3x.levyra.ui.i18n.widgetStudioCopy
import com.luc4n3x.levyra.ui.player.studioFeatureLabel

internal enum class GuideTarget {
    PlayerPhoto,
    Studio, Boom, Schedule, Dj, DjSettings, DjWorkbench, Flow, Doctor, Storage, Device, Player, Offline, Repair, Recognize, Theme, Widget, Mix, Sound, Ambient, Power, Adaptive, Lyrics, Audio
}

internal data class GuideLink(val title: String, val path: String, val target: GuideTarget, val version: String, val feature: StudioFeature? = null, val keywords: String = "", val tool: DjTool? = null) {
    val index = guideSearchKey("$title $path $version $keywords")
}

private fun guideSearchKey(text: String) =
    localGroupKey(text.replace("-", "").replace("‑", "")).replace("wi fi", "wifi")

internal fun searchFeatures(entries: List<GuideLink>, query: String): List<GuideLink> {
    val trimmed = query.trim()
    if (trimmed.isNotEmpty() && trimmed.all { it.isDigit() || it == '.' } && trimmed.contains('.')) {
        return entries.filter { it.version.startsWith(trimmed) }
    }
    val words = guideSearchKey(query).split(' ').filter(String::isNotEmpty)
    return if (words.isEmpty()) entries else entries.filter { entry -> words.all { it in entry.index } }
}

internal fun guideRows(entries: List<GuideLink>, query: String): List<GuideLink> {
    val matches = searchFeatures(entries, query)
    if (query.isNotBlank()) return matches
    val shown = mutableSetOf<GuideTarget>()
    return matches.filter { link ->
        when (link.target) {
            GuideTarget.Dj, GuideTarget.DjSettings -> shown.add(link.target)
            else -> true
        }
    }
}

internal fun featureGuide(strings: LevyraStrings): List<GuideLink> = buildList {
    val device = strings.value("navDevice")
    val doctor = "$device › " + strings.value("doctorTitle")
    val player = strings.value("player")
    val more = "$player › ⋮"
    val flow = "$device › Flow"
    val studio = "$flow › Studio 4.0"
    val offline = strings.value("offline")
    val settings = strings.value("settings")
    val design = "$settings › " + strings.value("design")
    val repair = strings.value("repairTitle")
    fun entry(title: String, path: String, target: GuideTarget, version: String, keywords: String = "") {
        add(GuideLink(title, path, target, version, keywords = keywords))
    }
    val dj = strings.value("assistantTitle")
    entry("AI DJ · Mix Studio", "$more › $dj", GuideTarget.Dj, "4.2")
    entry(strings.playerBackground + " · " + strings.value("appWallpaperCustom"),
        "$settings › $player", GuideTarget.PlayerPhoto, "4.5", strings.value("playerPhotoHelp"))
    entry(strings.value("djFloating") + " · " + strings.value("djTemporary"), "$dj › $settings",
        GuideTarget.DjSettings, "4.7", strings.value("insightsHistory") + " · " + strings.value("download"))
    entry(strings.value("djModel") + " · " + strings.value("djConversation"), "$dj › $settings › $offline",
        GuideTarget.DjSettings, "4.6", strings.value("djThinking") + " · " + strings.value("djRememberChat") + " · Qwen3")
    entry(strings.value("djLocalChat"), "$dj › $settings › $offline", GuideTarget.DjSettings, "4.5",
        strings.value("djLocalHelp") + " Qwen3")
    for (tool in DjTool.entries) {
        val label = strings.value(tool.label)
        val title = if (tool == DjTool.Daily) strings.value("playlists") + " · " + label else label
        add(GuideLink(title, "$more › $dj", GuideTarget.DjWorkbench, "4.4", tool = tool))
    }
    entry(strings.value("djLiveLearn"), "$dj › $settings", GuideTarget.DjSettings, "4.4",
        listOf("djAutoModels", "djSendBackup", "djModel", "djLearn", "djSurroundings", "djAnnounce")
            .joinToString(" ") { strings.value(it) })
    entry(
        "$dj · " + strings.value("djModel") + " · " + strings.value("voice"), "$more › $dj › $settings",
        GuideTarget.DjSettings, "4.3", listOf("djLearn", "djSurroundings", "djAnnounce").joinToString(" ") { strings.value(it) }
    )
    entry(strings.value("equalizer") + " · A/B · 5 × 4", "$studio › BOOM", GuideTarget.Boom, "4.3", strings.value("djCompare"))
    entry(strings.value("djCurve") + " · BPM", dj, GuideTarget.Dj, "4.2")
    entry(strings.value("voice") + " · " + strings.value("djLive"), dj, GuideTarget.Dj, "4.2")
    entry(strings.value("djPreview") + " · " + strings.value("flowForgotten"), dj, GuideTarget.Dj, "4.2")
    entry("OpenAI · ChatGPT · Gemini · Groq · DeepSeek · OpenRouter · $offline", "$dj › $settings › " + strings.value("djModel"), GuideTarget.DjSettings, "4.2")
    entry(strings.value("djBudget") + " · " + strings.value("djMemory"), "$dj › $settings", GuideTarget.DjSettings, "4.2")
    entry(strings.value("recognizeMusic"), "$device › $more", GuideTarget.Recognize, "4.1")
    entry(repair, doctor, GuideTarget.Repair, "4.1")
    entry(strings.value("repairMissing"), "$doctor › $repair", GuideTarget.Repair, "4.1")
    entry(strings.value("localTagArtwork") + " · " + strings.value("playlistStudioUndo"), "$more › " + strings.value("recognizeMusic"), GuideTarget.Recognize, "4.1")
    entry("BOOM · 200% · Sound DNA", studio, GuideTarget.Boom, "4.0")
    entry(strings.value("equalizer") + " · 20 · " + strings.value("dynamics"), "$studio › BOOM", GuideTarget.Boom, "4.0")
    entry(strings.value("audioFingerprint"), flow, GuideTarget.Flow, "4.0")
    entry(strings.openAlbum + " · " + strings.openArtist, more, GuideTarget.Player, "4.0")
    entry(strings.value("downloads") + " · Wi-Fi", "$studio › " + strings.value("scheduleHint"), GuideTarget.Schedule, "4.0")
    for (feature in StudioFeature.entries) {
        val version = when (feature) {
            StudioFeature.Stage, StudioFeature.Floating, StudioFeature.InvertSwipe, StudioFeature.Stability,
            StudioFeature.MatchLocal -> "4.0"
            else -> "3.9"
        }
        add(GuideLink(studioFeatureLabel(feature, strings), studio, GuideTarget.Studio, version, feature))
    }
    entry("Flow · 15–120 min · " + strings.value("collectionDiscovery"), device, GuideTarget.Flow, "4.0")
    entry(strings.value("whyThisTrack") + " · " + strings.value("timeCapsule"), flow, GuideTarget.Flow, "3.9")
    entry("A/B · " + strings.value("playerDeck"), studio, GuideTarget.Studio, "3.9")
    entry(strings.value("downloadSkipDuplicates"), strings.value("saveOffline"), GuideTarget.Offline, "3.9")
    entry(strings.value("flowDescription") + " · " + strings.value("flowForgotten"), flow, GuideTarget.Flow, "3.5")
    entry(strings.value("flowInfinite") + " · " + strings.value("pulseWeek"), flow, GuideTarget.Flow, "3.5")
    entry(strings.value("playerDeck") + " · " + strings.value("playerBackground"), player, GuideTarget.Player, "3.5")
    entry(strings.value("themeStudio") + " · JSON", design, GuideTarget.Theme, "3.5")
    entry(strings.widgetStudioCopy[WidgetStudioText.Title], design, GuideTarget.Widget, "3.5")
    entry(strings.value("shareLyrics") + " · AMOLED", "$player › " + strings.value("lyrics"), GuideTarget.Lyrics, "3.5")
    entry(strings.value("featureProfiles") + " · " + strings.value("equalizer"), "$settings › " + strings.value("audioEngine"), GuideTarget.Audio, "3.5")
    entry(strings.value("saveToDevice") + " · " + strings.value("selectAll"), offline, GuideTarget.Offline, "3.3.2")
    entry(strings.value("doctorDuplicatesTitle") + " · " + strings.value("doctorCleanTagsTitle"), doctor, GuideTarget.Doctor, "3.3.2")
    entry(strings.value("doctorBatchLrcTitle"), doctor, GuideTarget.Doctor, "3.3.2")
    entry(strings.value("genres") + " · " + strings.value("unreadableAudio"), device, GuideTarget.Device, "3.3.2")
    entry(strings.value("audioTrash"), "$device › ⋮", GuideTarget.Device, "3.3.2")
    entry(strings.value("expiredParts"), offline, GuideTarget.Storage, "3.3.2")
    entry(strings.value("ambientSettingsTitle"), more, GuideTarget.Ambient, "3.3")
    entry("AutoMix · " + strings.value("genres"), more, GuideTarget.Mix, "3.3")
    entry(strings.value("yourSound") + " · " + strings.value("insightsTopGenres"), flow, GuideTarget.Sound, "3.3")
    entry("Flow · " + strings.value("mixForYou"), "$device / $offline", GuideTarget.Flow, "3.2.15")
    entry(strings.value("smartPowerSaving"), design, GuideTarget.Power, "3.2.14")
    entry(strings.value("adaptiveLocalPlayback"), design, GuideTarget.Adaptive, "3.2.14")
    entry(strings.value("storagePanel") + " · " + strings.value("storageCache") + " · Wi-Fi", offline, GuideTarget.Storage, "3.2.14")
    entry(strings.value("featureViews"), "$device › " + strings.value("songs"), GuideTarget.Device, "3.2.13")
    entry(strings.value("songs") + " · " + strings.value("selectAll") + " · " + strings.value("audioQuality"), device, GuideTarget.Device, "3.2.13")
    entry(strings.value("localPinFolder"), "$device › " + strings.value("localFolders"), GuideTarget.Device, "3.2.13")
    entry(strings.value("momentsAction") + " · A–B", more, GuideTarget.Player, "3.2.13")
    entry(strings.value("localDeleteFile") + " · " + strings.localTagEditorTitle, "$device › ⋮", GuideTarget.Device, "3.2.13")
    entry(strings.value("saveToDevice"), "$offline › ⋮", GuideTarget.Offline, "3.2.13")
}

internal fun guideDestination(target: GuideTarget, hasTrack: Boolean): GuideTarget = when (target) {
    GuideTarget.Ambient, GuideTarget.Player, GuideTarget.Lyrics -> if (hasTrack) target else GuideTarget.Device
    GuideTarget.Storage, GuideTarget.Offline -> GuideTarget.Offline
    else -> GuideTarget.Device
}
