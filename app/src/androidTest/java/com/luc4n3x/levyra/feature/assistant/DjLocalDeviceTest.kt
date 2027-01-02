package com.luc4n3x.levyra.feature.assistant

import android.content.Context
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
        val original = model.options()
        if (args.getString("checkUpgrade") == "yes") {
            assertEquals(DjLocalOptions(), original)
            assertEquals(DjLocalModel.State.Ready, model.state())
        }
        if (args.getString("downloadModel") == "yes") model.install {}
        assertEquals(DjLocalModel.State.Ready, model.state())
        if (args.getString("clearModelCache") == "yes") {
            val unfinished = File(context.noBackupFilesDir, DjSize.Medium.fileName + ".part")
            check(unfinished.createNewFile())
            unfinished.writeText("cancelled")
            assertTrue(model.cacheBytes() >= unfinished.length())
            model.clearCache()
            assertTrue(!unfinished.exists())
            assertEquals(0L, model.cacheBytes())
            assertEquals(DjLocalModel.State.Ready, model.state())
        }
        model.configure(model.options().copy(selected = DjSize.Light, active = true))
        try {
            val start = SystemClock.elapsedRealtime()
            val baseline = Debug.getPss()
            var first = 0L
            var pss = 0L
            val prompt = "¿Qué es el ritmo en la música?"
            val reply = model.answer(prompt, "es", DjDiary()) { partial ->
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
                model.answer("Dame más ejemplos.", "es", DjDiary().append(prompt, reply)) { started.complete(Unit) }
            }
            withTimeout(60_000) { started.await() }
            job.cancelAndJoin()
            assertTrue(job.isCancelled)
            val answer = model.answer("¿Qué es una melodía?", "es", DjDiary()) {}
            assertTrue(!answer.isNullOrBlank() && answer != reply)
            println("DJ afterCancel=$answer")
            println("DJ cacheMiB=" + context.cacheDir.walk().filter(File::isFile).sumOf(File::length) / 1048576)
        } finally {
            model.configure(original.copy(active = false))
        }
        assertEquals(DjLocalModel.State.Ready, model.state())
        if (args.getString("removeTestModel") == "yes") {
            model.remove()
            assertEquals(0L, model.cacheBytes())
            assertEquals(DjLocalModel.State.Missing, model.state())
        }
    }

    @Test
    fun selectedModelRepliesOffline() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName.endsWith(".debug") && args.getString("testSize") != null)
        val size = DjSize.valueOf(args.getString("testSize")!!)
        val model = DjLocalModel(context)
        val original = model.options()
        println("DJ device=" + model.report().hardware)
        if (args.getString("downloadModel") == "yes") model.install(size) { if (it % 10 == 0) println("DJ progress=$it") }
        val options = original.copy(selected = size, active = true, think = args.getString("think") == "yes",
            length = DjLength.valueOf(args.getString("length") ?: "Short"))
        try {
            model.configure(options)
            assertEquals(options, DjLocalModel(context).options())
            assertEquals(DjLocalModel.State.Active, model.state(size))
            val start = SystemClock.elapsedRealtime()
            var first = 0L
            var pss = 0L
            val prompt = "¿Qué es el ritmo en la música?"
            val diary = if (args.getString("history") == "yes") {
                DjDiary(taste = "jazz").append("¿Qué es el jazz?", "Un género con mucha improvisación.")
            } else DjDiary()
            val answer = model.answer(prompt, "es", diary) {
                if (first == 0L && it.isNotBlank()) {
                    first = SystemClock.elapsedRealtime() - start
                    pss = Debug.getPss()
                }
            }
            check(!answer.isNullOrBlank())
            println("DJ size=$size firstMs=$first totalMs=${SystemClock.elapsedRealtime() - start} duringKiB=$pss response=$answer")
            assertTrue(answer.length > 12 && answer != prompt && first > 0L)
            assertTrue(!answer.contains("think>"))
            assertTrue(model.report().firstMs.getValue(size) > 0L)
        } finally {
            model.configure(original)
        }
        if (args.getString("removeTestModel") == "yes") {
            model.remove(size)
            assertEquals(DjLocalModel.State.Missing, model.state(size))
            assertEquals(0L, model.cacheBytes(size))
            assertTrue(DjSize.Light in model.report().installed)
        }
    }

    @Test
    fun diaryPersistsAndClearsOnlyTestData() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.packageName.endsWith(".debug"))
        val store = DjDiaryStore(context)
        val original = store.load()
        val model = DjLocalModel(context)
        val settings = model.options()
        var diary = DjDiary(taste = "jazz", mix = DjPlan(minutes = 60, genre = "jazz"))
        repeat(12) {
            diary = diary.append("¿Qué ritmo me recomiendas para la sesión ${it + 1}?",
                "Empieza con un ritmo suave, sube la energía poco a poco y termina con una canción tranquila.")
        }
        try {
            model.configure(settings.copy(remember = true))
            store.save(diary)
            assertTrue(DjLocalModel(context).options().remember)
            assertEquals(diary, DjDiaryStore(context).read())
            val preferences = context.getSharedPreferences("levyra_external_credentials", Context.MODE_PRIVATE)
            val encrypted = checkNotNull(preferences.getString("djLocalDiaryV1", null))
            assertTrue(!encrypted.contains("jazz"))
            store.save(diary.append("Privado", "Temporal"), temporary = true)
            assertEquals(encrypted, preferences.getString("djLocalDiaryV1", null))
            assertEquals(diary, store.read())
            println("DJ diaryTurns=${diary.turns.size} storedBytes=${encrypted.toByteArray().size}")
            store.save(DjDiary())
            assertEquals(DjDiary(), DjDiaryStore(context).read())
        } finally {
            store.load { original }
            model.configure(settings)
        }
    }
}
