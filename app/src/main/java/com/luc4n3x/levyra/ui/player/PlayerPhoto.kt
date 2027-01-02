package com.luc4n3x.levyra.ui.player

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import com.luc4n3x.levyra.data.PlayerPhoto
import com.luc4n3x.levyra.data.PlayerPhotoStore
import com.luc4n3x.levyra.domain.ListeningStudio
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.ui.artwork.ArtworkBlurTransformation
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.appWallpaperCopy
import com.luc4n3x.levyra.ui.theme.LevyraIsAtelier
import com.luc4n3x.levyra.ui.theme.LevyraIsNocturne
import com.luc4n3x.levyra.ui.theme.LevyraPanel
import com.luc4n3x.levyra.ui.theme.LevyraText
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
private fun photoStore(): PlayerPhotoStore {
    val context = LocalContext.current
    return remember(context) { PlayerPhotoStore(context) }
}

@Composable
private fun photoPaused(): Boolean {
    val studio by ListeningStudio.options.collectAsStateWithLifecycle()
    return StudioFeature.Travel in studio || StudioFeature.Black in studio || LevyraIsNocturne || LevyraIsAtelier
}

@Composable
internal fun PlayerPhotoLayer() {
    if (photoPaused()) return
    val store = photoStore()
    val photo by store.settings.collectAsStateWithLifecycle(PlayerPhoto())
    if (photo.id == 0L || photo.opacity == 0f) return
    key(photo.id) {
        val file by produceState<File?>(null, store) { value = store.file(photo.id) }
        file?.let { PlayerPhotoImage(it, photo, Modifier.fillMaxSize()) }
    }
}

@Composable
internal fun PlayerPhotoImage(file: File, photo: PlayerPhoto, modifier: Modifier) {
    val context = LocalContext.current
    val filter = remember(photo.light) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(photo.light, photo.light, photo.light, 1f) })
    }
    BoxWithConstraints(modifier.clipToBounds()) {
        val hardwareBlur = Build.VERSION.SDK_INT >= 31
        val radius = photo.blurDp.dp
        val softwareRadius = if (hardwareBlur) 0f else with(LocalDensity.current) { radius.toPx() }
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val request = remember(context, file, width, height, softwareRadius) {
            ImageRequest.Builder(context)
                .data(file)
                .diskCachePolicy(CachePolicy.DISABLED)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .apply {
                    if (softwareRadius > 0) {
                        transformations(ArtworkBlurTransformation(width, height, softwareRadius, false))
                    }
                }
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = photo.opacity,
            colorFilter = filter,
            modifier = Modifier.fillMaxSize().then(if (hardwareBlur && photo.blurDp > 0) Modifier.blur(radius) else Modifier)
        )
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            Color.Black.copy(alpha = .42f * photo.opacity),
            Color.Transparent,
            Color.Black.copy(alpha = .62f * photo.opacity)
        ))))
    }
}

@Composable
internal fun PlayerPhotoButton() {
    val strings = LocalLevyraStrings.current
    var open by rememberSaveable { mutableStateOf(false) }
    FilledTonalButton(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Icon(Icons.Rounded.PhotoLibrary, null)
        Text(strings.playerBackground + " · " + strings.appWallpaperCopy().presetCustom, Modifier.padding(start = 8.dp))
    }
    if (open) PlayerPhotoEditor { open = false }
}

@Composable
internal fun PlayerPhotoEditor(close: () -> Unit) {
    val strings = LocalLevyraStrings.current
    val copy = strings.appWallpaperCopy()
    val store = photoStore()
    val scope = rememberCoroutineScope()
    val saved by store.settings.collectAsStateWithLifecycle(PlayerPhoto())
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun save(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            try {
                action()
            } catch (_: IOException) {
                failed = true
            } finally {
                busy = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) save { store.choose(uri) }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        containerColor = LevyraPanel,
        titleContentColor = LevyraText,
        textContentColor = LevyraText,
        title = { Text(strings.playerBackground) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(strings.value("playerPhotoHelp"))
                if (photoPaused()) Text(strings.value("playerPhotoPaused"), color = MaterialTheme.colorScheme.primary)
                var draft by remember(saved) { mutableStateOf(saved) }
                if (saved.id != 0L) key(saved.id) {
                    val file by produceState<File?>(null, store) { value = store.file(saved.id) }
                    Box(Modifier.fillMaxWidth().height(148.dp).clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.BottomStart) {
                        file?.let { PlayerPhotoImage(it, draft, Modifier.fillMaxSize()) }
                        Text(copy.previewLabel, Modifier.padding(12.dp).background(Color.Black.copy(alpha = .6f),
                            MaterialTheme.shapes.small).padding(horizontal = 10.dp, vertical = 6.dp), color = Color.White)
                    }
                }
                FilledTonalButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null)
                    Text(copy.pickGallery, Modifier.padding(start = 8.dp))
                }
                if (busy) CircularProgressIndicator()
                if (failed) Text(copy.failedMessage, color = MaterialTheme.colorScheme.error)
                if (saved.id != 0L) {
                    val persist = { save { store.adjust(draft) } }
                    PhotoSlider(strings.playerBackgroundBlur, draft.blurDp, 32, " dp", !busy, persist) {
                        draft = draft.copy(blurDp = it)
                    }
                    PhotoSlider(strings.value("brightness"), draft.brightnessPercent, 150, "%", !busy, persist) {
                        draft = draft.copy(brightnessPercent = it)
                    }
                    PhotoSlider(strings.value("playerPhotoTransparency"), draft.transparencyPercent, 100, "%", !busy, persist) {
                        draft = draft.copy(transparencyPercent = it)
                    }
                }
            }
        },
        confirmButton = { TextButton(close, enabled = !busy) { Text(strings.value("done")) } },
        dismissButton = {
            if (saved.id != 0L) TextButton({ save { store.remove() } }, enabled = !busy) { Text(strings.value("remove")) }
        }
    )
}

@Composable
private fun PhotoSlider(
    label: String,
    value: Int,
    max: Int,
    suffix: String,
    enabled: Boolean,
    finish: () -> Unit,
    change: (Int) -> Unit
) {
    val display = "$value$suffix"
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f))
            Text(display, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { change(it.roundToInt()) },
            onValueChangeFinished = finish,
            valueRange = 0f..max.toFloat(),
            enabled = enabled,
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = display
            }
        )
    }
}
