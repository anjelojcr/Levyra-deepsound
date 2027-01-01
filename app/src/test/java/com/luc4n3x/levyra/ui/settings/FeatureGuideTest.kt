package com.luc4n3x.levyra.ui.settings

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
    }
}
