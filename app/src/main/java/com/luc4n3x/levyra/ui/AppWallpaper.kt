package com.luc4n3x.levyra.ui

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotInterested
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.luc4n3x.levyra.R
import com.luc4n3x.levyra.data.AppWallpaperStore
import com.luc4n3x.levyra.domain.AppWallpaperPreset
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.appWallpaperCopy
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanelSoft
import com.luc4n3x.levyra.ui.theme.LevyraText
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val LocalAppWallpaperActive = compositionLocalOf { false }

@DrawableRes
internal fun appWallpaperDrawableRes(preset: AppWallpaperPreset): Int? = when (preset) {
    AppWallpaperPreset.AnimeNeon -> R.drawable.wallpaper_anime_neon
    AppWallpaperPreset.AnimeSky -> R.drawable.wallpaper_anime_sky
    AppWallpaperPreset.LandscapeAurora -> R.drawable.wallpaper_landscape_aurora
    AppWallpaperPreset.LandscapeTwilight -> R.drawable.wallpaper_landscape_twilight
    AppWallpaperPreset.None, AppWallpaperPreset.Custom -> null
}

internal fun resolveAppWallpaperActive(settings: LevyraInterfaceSettings): Boolean = when (settings.appWallpaperPreset) {
    AppWallpaperPreset.None -> false
    AppWallpaperPreset.Custom -> resolveCustomWallpaperFileUri(settings.appWallpaperPath) != null
    else -> true
}

internal fun resolveCustomWallpaperFileUri(path: String): String? {
    val clean = path.trim()
    if (clean.isBlank()) return null
    val file = File(clean)
    return file.takeIf { it.isFile && it.length() > 0L }?.toURI()?.toString()
}

@Composable
internal fun AppWallpaperBackdrop(
    settings: LevyraInterfaceSettings,
    ultraLite: Boolean,
    modifier: Modifier = Modifier
) {
    val active = resolveAppWallpaperActive(settings)
    if (!active) return
    val context = LocalContext.current
    val drawableRes = appWallpaperDrawableRes(settings.appWallpaperPreset)
    val customUri = remember(settings.appWallpaperPreset, settings.appWallpaperPath, settings.appWallpaperVersion) {
        if (settings.appWallpaperPreset == AppWallpaperPreset.Custom) {
            resolveCustomWallpaperFileUri(settings.appWallpaperPath)
        } else {
            null
        }
    }
    val blurModifier = if (!ultraLite && settings.appWallpaperBlurDp > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(settings.appWallpaperBlurDp.dp)
    } else {
        Modifier
    }
    val dimAlpha = (settings.appWallpaperDimPercent.coerceIn(15, 85) / 100f)
    val scrimColor = if (LevyraIsLight) Color.White.copy(alpha = dimAlpha) else LevyraBlack.copy(alpha = dimAlpha)

    Box(modifier = modifier.fillMaxSize()) {
        if (drawableRes != null) {
            Image(
                painter = painterResource(drawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            )
        } else if (customUri != null) {
            val request = remember(context, customUri) {
                ImageRequest.Builder(context)
                    .data(customUri)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
        )
    }
}

internal fun SettingsGroupCollector.appWallpaperSettingsItems(
    interfaceSettings: LevyraInterfaceSettings,
    strings: LevyraStrings,
    onInterfaceSettings: (LevyraInterfaceSettings) -> Unit
) {
    val copy = strings.appWallpaperCopy()
    item {
        AppWallpaperPickerPanel(
            interfaceSettings = interfaceSettings,
            strings = strings,
            onInterfaceSettings = onInterfaceSettings
        )
    }
    if (interfaceSettings.appWallpaperPreset != AppWallpaperPreset.None) {
        item {
            SettingsChoiceRow(
                icon = Icons.Rounded.Brightness6,
                title = copy.dimTitle,
                subtitle = copy.dimSubtitle,
                options = LevyraInterfaceSettings.APP_WALLPAPER_DIM_OPTIONS.map { pct ->
                    pct.toString() to "$pct%"
                },
                selected = interfaceSettings.appWallpaperDimPercent.toString(),
                onSelect = { raw ->
                    val pct = raw.toIntOrNull() ?: LevyraInterfaceSettings.DEFAULT_APP_WALLPAPER_DIM_PERCENT
                    onInterfaceSettings(interfaceSettings.copy(appWallpaperDimPercent = pct))
                }
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            item {
                SettingsChoiceRow(
                    icon = Icons.Rounded.BlurOn,
                    title = copy.blurTitle,
                    subtitle = copy.blurSubtitle,
                    options = LevyraInterfaceSettings.APP_WALLPAPER_BLUR_OPTIONS.map { dp ->
                        dp.toString() to if (dp == 0) copy.blurOff else "$dp dp"
                    },
                    selected = interfaceSettings.appWallpaperBlurDp.toString(),
                    onSelect = { raw ->
                        val dp = raw.toIntOrNull() ?: 0
                        onInterfaceSettings(interfaceSettings.copy(appWallpaperBlurDp = dp))
                    }
                )
            }
        }
    }
}

@Composable
private fun AppWallpaperPickerPanel(
    interfaceSettings: LevyraInterfaceSettings,
    strings: LevyraStrings,
    onInterfaceSettings: (LevyraInterfaceSettings) -> Unit
) {
    val copy = strings.appWallpaperCopy()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { AppWallpaperStore(context) }
    var saving by remember { mutableStateOf(false) }
    val customUri = remember(interfaceSettings.appWallpaperPath, interfaceSettings.appWallpaperVersion) {
        resolveCustomWallpaperFileUri(interfaceSettings.appWallpaperPath)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        saving = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) { store.save(uri) }
            saving = false
            if (saved == null) {
                Toast.makeText(context, copy.failedMessage, Toast.LENGTH_SHORT).show()
                return@launch
            }
            onInterfaceSettings(
                interfaceSettings.copy(
                    appWallpaperPreset = AppWallpaperPreset.Custom,
                    appWallpaperPath = saved.absolutePath,
                    appWallpaperVersion = System.currentTimeMillis()
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = LevyraCyan, modifier = Modifier.size(20.dp))
            Column {
                Text(copy.title, style = MaterialTheme.typography.titleSmall, color = LevyraText)
                Text(copy.subtitle, style = MaterialTheme.typography.bodySmall, color = LevyraMuted)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppWallpaperPresetCard(
                label = copy.presetNone,
                selected = interfaceSettings.appWallpaperPreset == AppWallpaperPreset.None,
                drawableRes = null,
                customUri = null,
                onClick = {
                    onInterfaceSettings(interfaceSettings.copy(appWallpaperPreset = AppWallpaperPreset.None))
                }
            )
            listOf(
                AppWallpaperPreset.AnimeNeon,
                AppWallpaperPreset.AnimeSky,
                AppWallpaperPreset.LandscapeAurora,
                AppWallpaperPreset.LandscapeTwilight
            ).forEach { preset ->
                AppWallpaperPresetCard(
                    label = copy.presetLabel(preset),
                    selected = interfaceSettings.appWallpaperPreset == preset,
                    drawableRes = appWallpaperDrawableRes(preset),
                    customUri = null,
                    onClick = {
                        onInterfaceSettings(interfaceSettings.copy(appWallpaperPreset = preset))
                    }
                )
            }
            if (customUri != null) {
                AppWallpaperPresetCard(
                    label = copy.presetCustom,
                    selected = interfaceSettings.appWallpaperPreset == AppWallpaperPreset.Custom,
                    drawableRes = null,
                    customUri = customUri,
                    onClick = {
                        onInterfaceSettings(interfaceSettings.copy(appWallpaperPreset = AppWallpaperPreset.Custom))
                    }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !saving,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(copy.pickGallery, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (customUri != null) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { store.clear() }
                            onInterfaceSettings(
                                interfaceSettings.copy(
                                    appWallpaperPreset = if (interfaceSettings.appWallpaperPreset == AppWallpaperPreset.Custom) {
                                        AppWallpaperPreset.None
                                    } else {
                                        interfaceSettings.appWallpaperPreset
                                    },
                                    appWallpaperPath = "",
                                    appWallpaperVersion = 0L
                                )
                            )
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun AppWallpaperPresetCard(
    label: String,
    selected: Boolean,
    @DrawableRes drawableRes: Int?,
    customUri: String?,
    onClick: () -> Unit
) {
    Surface(
        color = LevyraPanelSoft,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) LevyraCyan else Color.White.copy(alpha = 0.12f)
        ),
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .background(LevyraBlack),
                contentAlignment = Alignment.Center
            ) {
                when {
                    drawableRes != null -> Image(
                        painter = painterResource(drawableRes),
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    customUri != null -> AsyncImage(
                        model = customUri,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Icon(Icons.Rounded.NotInterested, contentDescription = label, tint = LevyraMuted)
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = LevyraCyan,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(18.dp)
                    )
                }
            }
            Text(
                text = label,
                color = if (selected) LevyraCyan else LevyraText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }
}
