package com.luc4n3x.levyra.ui

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.feature.assistant.DjDiary
import com.luc4n3x.levyra.feature.assistant.DjLength
import com.luc4n3x.levyra.feature.assistant.DjLocalModel
import com.luc4n3x.levyra.feature.assistant.DjLocalOptions
import com.luc4n3x.levyra.feature.assistant.DjSize
import com.luc4n3x.levyra.ui.assistant.DjLocalPanel
import com.luc4n3x.levyra.ui.assistant.DjRecentTurns
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DjLocalPanelDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val strings = LevyraStrings.forCode("es")

    private fun root(view: View): ViewRootForTest? {
        if (view is ViewRootForTest) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) root(view.getChildAt(index))?.let { return it }
        }
        return null
    }

    private fun SemanticsNode.withText(label: String): SemanticsNode? {
        if (config.getOrNull(SemanticsProperties.Text)?.any { it.text.startsWith(label) } == true) return this
        return children.firstNotNullOfOrNull { it.withText(label) }
    }

    private fun ActivityScenario<MainActivity>.findLabel(label: String, click: Boolean = false) {
        val deadline = SystemClock.uptimeMillis() + 8000
        var matched = false
        while (!matched && SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            onActivity { host ->
                val node = root(host.window.decorView)?.semanticsOwner?.rootSemanticsNode?.withText(label)
                if (node != null) {
                    matched = !click || node.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true
                }
            }
            if (!matched) SystemClock.sleep(50)
        }
        assertTrue(label, matched)
    }

    @Test
    fun previewDoesNotSwitchActiveModelAndChatCanReopen() {
        val app = instrumentation.targetContext
        assumeTrue(app.packageName.endsWith(".debug") && InstrumentationRegistry.getArguments().getString("testLocalUi") == "yes")
        val report = runBlocking { DjLocalModel(app).report() }
        check(DjSize.Light in report.installed && DjSize.Medium in report.installed)
        var settings by mutableStateOf(DjLocalOptions(active = true))
        val diary = DjDiary().append("¿Qué es el ritmo?", "El pulso de la canción.")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.setContent {
                    MaterialTheme {
                        CompositionLocalProvider(LocalLevyraStrings provides strings) {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                DjLocalPanel(
                                    settings, report, diary, hasHistory = true, offline = true, busy = false, progress = null,
                                    selectOffline = { error("Already offline") },
                                    refresh = { error("Unexpected refresh") },
                                    download = { error("Unexpected download") },
                                    cancel = { error("Unexpected cancellation") },
                                    change = { edit -> settings = edit(settings) },
                                    save = { error("Unexpected diary change") },
                                    remove = { error("Unexpected removal") }
                                )
                                DjRecentTurns(diary, null)
                            }
                        }
                    }
                }
            }
            scenario.findLabel(DjSize.Medium.label, click = true)
            scenario.findLabel(strings.value("djThinking"))
            assertEquals(DjSize.Light, settings.selected)
            assertTrue(settings.active)
            scenario.findLabel(strings.value("djThinking"), click = true)
            scenario.findLabel(strings.value("djDetailed"), click = true)
            scenario.findLabel(strings.value("djRememberChat"), click = true)
            scenario.findLabel(strings.value("djTaste"))
            assertTrue(settings.think && settings.remember)
            assertEquals(DjLength.Detailed, settings.length)
            scenario.findLabel(strings.value("djConversation"), click = true)
            scenario.findLabel("El pulso de la canción.")
        }
    }
}
