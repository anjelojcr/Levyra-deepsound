package com.luc4n3x.levyra.ui.player

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.luc4n3x.levyra.MainActivity
import com.luc4n3x.levyra.data.PlayerPhotoStore
import com.luc4n3x.levyra.ui.theme.LevyraTheme
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayerPhotoDeviceTest {
    @Test
    fun galleryCopySurvivesSourceRemovalAndRestoresTheOriginalPlayer() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val store = PlayerPhotoStore(app)
        assumeTrue(app.packageName.endsWith(".debug") && store.settings.first().id == 0L)
        val source = File(app.cacheDir, "share/story/test-player.jpg")
        source.parentFile!!.mkdirs()
        val image = Bitmap.createBitmap(240, 480, Bitmap.Config.ARGB_8888)
        image.eraseColor(Color.RED)
        source.outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
        image.recycle()
        try {
            val uri = FileProvider.getUriForFile(app, app.packageName + ".share-files", source)
            store.choose(uri)
            val chosen = store.settings.first()
            val copy = checkNotNull(store.file(chosen.id))
            check(source.delete())
            assertTrue(copy.isFile)
            val invalid = runCatching { store.choose(Uri.fromFile(copy)) }.exceptionOrNull()
            assertTrue(invalid is IOException)
            assertEquals(chosen, store.settings.first())
            val bright = chosen.copy(blurDp = 12, brightnessPercent = 100, transparencyPercent = 0)
            store.adjust(bright)
            assertEquals(bright, PlayerPhotoStore(app).settings.first())
            ActivityScenario.launch(MainActivity::class.java).use { screen ->
                screen.onActivity { activity ->
                    activity.setContent {
                        LevyraTheme {
                            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Blue)) {
                                PlayerPhotoLayer()
                            }
                        }
                    }
                }
                suspend fun see(accept: (Int, Int) -> Boolean) = withTimeout(10000) {
                    while (true) {
                        delay(180)
                        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                        val done = CompletableDeferred<Int>()
                        screen.onActivity { activity ->
                            PixelCopy.request(activity.window, bitmap, { done.complete(it) }, Handler(Looper.getMainLooper()))
                        }
                        val code = done.await()
                        val pixel = bitmap.getPixel(32, 32)
                        bitmap.recycle()
                        if (code == PixelCopy.SUCCESS && accept(Color.red(pixel), Color.blue(pixel))) break
                    }
                }
                see { red, blue -> red > 180 && blue < 25 }
                store.adjust(bright.copy(brightnessPercent = 40))
                see { red, blue -> red in 65..135 && blue < 25 }
                store.adjust(bright.copy(transparencyPercent = 60))
                see { red, blue -> red in 55..130 && blue > 90 }
                store.remove()
                see { red, blue -> red < 25 && blue > 200 }
            }
            assertFalse(copy.exists())
            assertEquals(0L, store.settings.first().id)
        } finally {
            if (source.exists()) check(source.delete())
            store.remove()
        }
    }
}
