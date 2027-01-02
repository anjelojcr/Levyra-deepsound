package com.luc4n3x.levyra.feature.assistant

import android.os.Debug
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DjLocalDeviceTest {
    @Test
    fun localReplyAndCancellation() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName.endsWith(".debug") && args.getString("testLocalDj") == "yes")
        val model = DjLocalModel(context)
        if (args.getString("downloadModel") == "yes") model.install {}
        assertEquals(DjLocalModel.State.Ready, model.state())
        if (args.getString("clearModelCache") == "yes") {
            model.clearCache()
            assertEquals(0L, model.cacheBytes())
            assertEquals(DjLocalModel.State.Ready, model.state())
        }
        model.enable(true)
        try {
            val start = SystemClock.elapsedRealtime()
            val baseline = Debug.getPss()
            var first = 0L
            var pss = 0L
            val prompt = "¿Qué es el ritmo en la música?"
            val reply = model.answer(prompt, "es", null) { partial ->
                if (first == 0L && partial.isNotBlank()) {
                    first = SystemClock.elapsedRealtime() - start
                    pss = Debug.getPss()
                }
            }
            val duration = SystemClock.elapsedRealtime() - start
            check(!reply.isNullOrBlank())
            println("DJ firstMs=$first totalMs=$duration beforeKiB=$baseline duringKiB=$pss afterKiB=${Debug.getPss()} response=$reply")
            assertTrue(reply.length > 12 && reply != prompt && first > 0L)
            val started = CompletableDeferred<Unit>()
            val job = launch {
                model.answer("Dame más ejemplos.", "es", prompt to reply) { started.complete(Unit) }
            }
            withTimeout(60_000) { started.await() }
            job.cancelAndJoin()
            assertTrue(job.isCancelled)
            val answer = model.answer("¿Qué es una melodía?", "es", null) {}
            assertTrue(!answer.isNullOrBlank() && answer != reply)
            println("DJ afterCancel=$answer")
            println("DJ cacheMiB=" + context.cacheDir.walk().filter(File::isFile).sumOf(File::length) / 1048576)
        } finally {
            model.enable(false)
        }
        assertEquals(DjLocalModel.State.Ready, model.state())
        if (args.getString("removeTestModel") == "yes") {
            model.remove()
            assertEquals(0L, model.cacheBytes())
            assertEquals(DjLocalModel.State.Missing, model.state())
        }
    }
}
