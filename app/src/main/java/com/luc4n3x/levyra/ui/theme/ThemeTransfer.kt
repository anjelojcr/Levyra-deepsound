package com.luc4n3x.levyra.ui.theme

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.domain.LevyraCustomTheme
import com.luc4n3x.levyra.domain.LevyraCustomThemes
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal class ThemeTransfer(val importTheme: () -> Unit, val exportTheme: (LevyraCustomTheme) -> Unit)

internal fun readPortableTheme(input: InputStream): LevyraCustomTheme {
    val buffer = ByteArray(16_385)
    var used = 0
    while (used < buffer.size) {
        val count = input.read(buffer, used, buffer.size - used)
        if (count < 0) break
        require(count > 0)
        used += count
    }
    require(used in 1 until buffer.size)
    val raw = buffer.decodeToString(endIndex = used, throwOnInvalidSequence = true)
    require(raw.count { it == '{' || it == '[' } <= 64)
    val json = JSONObject(raw)
    require(json.getInt("version") == 1)
    val themes = json.getJSONArray("themes")
    require(themes.length() == 1)
    val theme = themes.getJSONObject(0)
    require(theme.getString("name").isNotBlank())
    for (key in listOf("background", "surface", "primary", "secondary", "accent")) {
        require(theme.get(key) is Int)
    }
    return requireNotNull(LevyraCustomTheme.fromJson(theme)).copy(id = LevyraCustomTheme.newId()).normalized()
}

@Composable
internal fun rememberThemeTransfer(
    themes: List<LevyraCustomTheme>,
    onPreview: (LevyraCustomTheme) -> Unit
): ThemeTransfer {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val scope = rememberCoroutineScope()
    var exporting by rememberSaveable { mutableStateOf<String?>(null) }
    fun notify(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val selected = themes.firstOrNull { it.id == exporting }
        exporting = null
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val payload = LevyraCustomThemes.encode(listOf(checkNotNull(selected)))
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(payload.toByteArray()) }
                }
                notify(strings.done)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notify(strings.value("operationFailed"))
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val theme = withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openInputStream(uri)).use(::readPortableTheme)
                }
                if (themes.size < LevyraCustomThemes.MAX_THEMES) onPreview(theme)
                else notify(strings.value("operationFailed"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notify(strings.value("operationFailed"))
            }
        }
    }
    return ThemeTransfer(
        importTheme = { open.launch(arrayOf("application/json", "text/plain")) },
        exportTheme = { theme ->
            exporting = theme.id
            save.launch("theme.json")
        }
    )
}
