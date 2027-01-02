package com.luc4n3x.levyra.ui.settings

import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class FeatureGuideTest {
    @Test
    fun findToolsByPathVersionAndNameIgnoringPunctuationAndAccents() {
        val wifi = GuideLink("Reproducción adaptativa · Wi-Fi", "Dispositivo › Flow › Studio 4.0", GuideTarget.Studio, "4.0")
        val repair = GuideLink("Reparar metadatos", "Doctor de biblioteca", GuideTarget.Repair, "4.1")
        val guide = listOf(wifi, repair)
        assertEquals(guide, searchFeatures(guide, ""))
        assertEquals(listOf(wifi), searchFeatures(guide, "WIFI reproduccion"))
        assertEquals(listOf(wifi), searchFeatures(guide, "Flow"))
        assertEquals(listOf(repair), searchFeatures(guide + wifi.copy(version = "3.2.14"), "4.1"))
        assertEquals(listOf(repair), searchFeatures(guide, "doctor META"))
        assertEquals(emptyList<GuideLink>(), searchFeatures(guide, "zzz"))
        assertEquals(listOf(wifi), searchFeatures(guide, "wi fi"))
        val sound = GuideLink("Your Sound · Najčešći žanrovi", "Flow", GuideTarget.Sound, "3.3")
        assertTrue(searchFeatures(listOf(sound), "Sound DNA").isEmpty())
    }

    @Test
    fun guideExposesEverySwitchAndProviderInEachLanguage() {
        for (strings in LevyraStrings.all()) {
            val links = featureGuide(strings)
            assertTrue(strings.code, links.all { it.title.isNotBlank() && it.path.isNotBlank() })
            assertEquals(strings.code, StudioFeature.entries, links.mapNotNull { it.feature })
            assertEquals(strings.code, 6, searchFeatures(links, "4.2").size)
            assertEquals(strings.code, listOf(GuideTarget.PlayerPhoto, GuideTarget.DjSettings),
                searchFeatures(links, "4.5").map { it.target })
            assertEquals(strings.code, GuideTarget.DjSettings, searchFeatures(links, "4.7").single().target)
            assertEquals(strings.code, GuideTarget.DjSettings, searchFeatures(links, "4.6").single().target)
            assertEquals(strings.code, GuideTarget.Dj, searchFeatures(links, "AI DJ").first().target)
            for (name in listOf("Gemini", "Groq", "ChatGPT", "OpenAI", "DeepSeek", "OpenRouter")) {
                assertEquals(strings.code, GuideTarget.DjSettings, searchFeatures(links, name).single().target)
            }
            assertEquals(strings.code, GuideTarget.Boom, searchFeatures(links, "Sound DNA").single().target)
            for (key in listOf("djSwitchHelp", "djPrivacy", "djCurve", "djMemory", "djChooseLocal",
                "djSuggested", "djFirstReply", "djThinking", "djRememberChat", "djTaste", "djConversation",
                "djFloating", "djNewChat", "djTemporary", "djTemporaryHint", "djExpiry", "djSpaceHint",
                "djUnpin", "djSearchHint", "djShort", "djNormal", "djDetailed", "djLocalChat", "djLocalNetwork", "djLocalHelp", "djLocalLimit", "playerPhotoHelp",
                "playerPhotoPaused", "playerPhotoTransparency")) {
                assertTrue(strings.code, strings.value(key).isNotBlank() && strings.value(key) != key)
            }
        }
    }

    @Test
    fun playerToolsRequirePlaybackAndStorageGoesToDownloads() {
        for (target in listOf(GuideTarget.Player, GuideTarget.Lyrics, GuideTarget.Ambient)) {
            assertEquals(GuideTarget.Device, guideDestination(target, false))
            assertEquals(target, guideDestination(target, true))
        }
        assertEquals(GuideTarget.Offline, guideDestination(GuideTarget.Storage, false))
        assertEquals(GuideTarget.Offline, guideDestination(GuideTarget.Offline, true))
        assertEquals(GuideTarget.Device, guideDestination(GuideTarget.Recognize, true))
    }
}
