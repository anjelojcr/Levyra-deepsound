package com.luc4n3x.levyra.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.data.HomeCoverPhotoStore
import com.luc4n3x.levyra.data.LevyraCacheBudgetManager
import com.luc4n3x.levyra.domain.HomeCoverMode
import com.luc4n3x.levyra.domain.HomeCoverSource
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.domain.NavDestinations
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.forkInnovationsCopy
import com.luc4n3x.levyra.ui.i18n.homeCoverCopy
import com.luc4n3x.levyra.ui.library.PlaylistCoverCropDialog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun SettingsGroupCollector.homeCoverAndStartupSettingsItems(
    interfaceSettings: LevyraInterfaceSettings,
    strings: LevyraStrings,
    onInterfaceSettings: (LevyraInterfaceSettings) -> Unit
) {
    val copy = strings.homeCoverCopy()
    item {
        SettingsChoiceRow(
            icon = Icons.Rounded.Home,
            title = copy.startTabTitle,
            subtitle = copy.startTabSubtitle,
            options = listOf(
                NavDestinations.storageId(LevyraTab.Home) to strings.home,
                NavDestinations.storageId(LevyraTab.Device) to strings.navDevice,
                NavDestinations.storageId(LevyraTab.Library) to strings.library,
                NavDestinations.storageId(LevyraTab.Explore) to strings.explore,
                NavDestinations.storageId(LevyraTab.Search) to strings.search
            ),
            selected = NavDestinations.storageId(interfaceSettings.startTab),
            onSelect = { value ->
                val target = NavDestinations.from(value) ?: LevyraTab.Home
                onInterfaceSettings(interfaceSettings.copy(startTab = target))
            }
        )
    }
    item {
        SettingsChoiceRow(
            icon = Icons.Rounded.Image,
            title = copy.title,
            subtitle = copy.subtitle,
            options = listOf(
                HomeCoverMode.YourMusic.storageId to copy.modeYourMusic,
                HomeCoverMode.AutoRotate.storageId to copy.modeAutoRotate,
                HomeCoverMode.Custom.storageId to copy.modeCustom,
                HomeCoverMode.Original.storageId to copy.modeOriginal
            ),
            selected = interfaceSettings.homeCoverMode.storageId,
            onSelect = { value ->
                onInterfaceSettings(interfaceSettings.copy(homeCoverMode = HomeCoverMode.from(value)))
            }
        )
    }
    if (interfaceSettings.homeCoverMode == HomeCoverMode.AutoRotate) {
        item {
            SettingsChoiceRow(
                icon = Icons.Rounded.Timer,
                title = copy.intervalTitle,
                subtitle = copy.intervalSubtitle,
                options = LevyraInterfaceSettings.HOME_COVER_ROTATE_OPTIONS.map { seconds ->
                    seconds.toString() to copy.formatInterval(seconds)
                },
                selected = interfaceSettings.homeCoverRotateSeconds.toString(),
                onSelect = { value ->
                    val parsed = value.toIntOrNull() ?: LevyraInterfaceSettings.DEFAULT_HOME_COVER_ROTATE_SECONDS
                    onInterfaceSettings(interfaceSettings.copy(homeCoverRotateSeconds = parsed))
                }
            )
        }
        item {
            SettingsToggle(
                icon = Icons.Rounded.Refresh,
                title = copy.showRotateButtonTitle,
                subtitle = copy.showRotateButtonSubtitle,
                checked = interfaceSettings.homeCoverShowRotateButton,
                onCheckedChange = { checked ->
                    onInterfaceSettings(interfaceSettings.copy(homeCoverShowRotateButton = checked))
                }
            )
        }
        item {
            HomeCoverSourcesPanel(
                selected = interfaceSettings.homeCoverSources,
                strings = strings,
                onToggle = { source ->
                    val current = interfaceSettings.homeCoverSources
                    val updated = if (source in current) {
                        if (current.size <= 1) current else current - source
                    } else {
                        current + source
                    }
                    if (updated != current) {
                        onInterfaceSettings(interfaceSettings.copy(homeCoverSources = updated))
                    }
                }
            )
        }
    }
    if (interfaceSettings.homeCoverMode == HomeCoverMode.Custom) {
        item {
            HomeCoverCustomPanel(
                interfaceSettings = interfaceSettings,
                strings = strings,
                onInterfaceSettings = onInterfaceSettings
            )
        }
    }
    item {
        SettingsToggle(
            icon = Icons.Rounded.Bolt,
            title = strings.value("smartPowerSaving"),
            subtitle = strings.value("smartPowerSavingSummary"),
            checked = interfaceSettings.smartPowerSaving,
            onCheckedChange = { onInterfaceSettings(interfaceSettings.copy(smartPowerSaving = it)) }
        )
    }
    item {
        SettingsToggle(
            icon = Icons.Rounded.Storage,
            title = strings.value("adaptiveLocalPlayback"),
            subtitle = strings.value("adaptiveLocalPlaybackSummary"),
            checked = interfaceSettings.adaptiveLocalPlayback,
            onCheckedChange = { onInterfaceSettings(interfaceSettings.copy(adaptiveLocalPlayback = it)) }
        )
    }
    val forkCopy = strings.forkInnovationsCopy()
    item {
        SettingsToggle(
            icon = Icons.Rounded.Bolt,
            title = forkCopy.ultraLiteTitle,
            subtitle = forkCopy.ultraLiteSubtitle,
            checked = interfaceSettings.ultraLiteMode,
            onCheckedChange = { checked ->
                onInterfaceSettings(interfaceSettings.copy(ultraLiteMode = checked))
            }
        )
    }
    item {
        SettingsChoiceRow(
            icon = Icons.Rounded.Storage,
            title = forkCopy.cacheLimitTitle,
            subtitle = forkCopy.cacheLimitSubtitle,
            options = LevyraInterfaceSettings.CACHE_LIMIT_MB_OPTIONS.map { mb ->
                mb.toString() to forkCopy.formatCacheLimit(mb)
            },
            selected = interfaceSettings.cacheLimitMb.toString(),
            onSelect = { value ->
                val parsed = value.toIntOrNull() ?: 0
                onInterfaceSettings(interfaceSettings.copy(cacheLimitMb = parsed))
            }
        )
    }
    item {
        CacheCleanerSettingsRow(strings = strings)
    }
    appWallpaperSettingsItems(
        interfaceSettings = interfaceSettings,
        strings = strings,
        onInterfaceSettings = onInterfaceSettings
    )
}

@Composable
private fun CacheCleanerSettingsRow(strings: LevyraStrings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copy = strings.forkInnovationsCopy()
    var usageBytes by remember { mutableStateOf<Long?>(null) }
    var clearing by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        usageBytes = LevyraCacheBudgetManager.inspect(context).totalBytes
    }

    val subtitle = usageBytes?.let { bytes ->
        copy.formatCacheUsage(LevyraCacheBudgetManager.formatMegabytes(bytes))
    } ?: copy.cacheLimitSubtitle

    SettingsValueRow(
        icon = Icons.Rounded.CleaningServices,
        title = copy.cacheClearTitle,
        subtitle = subtitle,
        value = if (clearing) "..." else strings.clear,
        onClick = {
            if (clearing) return@SettingsValueRow
            clearing = true
            scope.launch {
                val freed = LevyraCacheBudgetManager.clearNonEssential(context)
                usageBytes = LevyraCacheBudgetManager.inspect(context).totalBytes
                clearing = false
                Toast.makeText(
                    context,
                    copy.formatCacheCleared(LevyraCacheBudgetManager.formatMegabytes(freed)),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeCoverSourcesPanel(
    selected: Set<HomeCoverSource>,
    strings: LevyraStrings,
    onToggle: (HomeCoverSource) -> Unit
) {
    val copy = strings.homeCoverCopy()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = copy.sourcesTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = copy.sourcesSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HomeCoverSource.entries.forEach { source ->
                val active = source in selected
                FilterChip(
                    selected = active,
                    onClick = { onToggle(source) },
                    label = { Text(copy.sourceLabel(source), maxLines = 1) }
                )
            }
        }
    }
}

@Composable
private fun HomeCoverCustomPanel(
    interfaceSettings: LevyraInterfaceSettings,
    strings: LevyraStrings,
    onInterfaceSettings: (LevyraInterfaceSettings) -> Unit
) {
    val copy = strings.homeCoverCopy()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { HomeCoverPhotoStore(context) }
    var artistDraft by rememberSaveable(interfaceSettings.homeCoverCustomArtist) {
        mutableStateOf(interfaceSettings.homeCoverCustomArtist)
    }
    var savingPhoto by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    val photoUri = remember(interfaceSettings.homeCoverPhotoPath, interfaceSettings.homeCoverPhotoVersion) {
        resolveCustomHomeCoverPhotoUri(interfaceSettings.homeCoverPhotoPath)
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingCropUri = uri
    }
    pendingCropUri?.let { cropSource ->
        PlaylistCoverCropDialog(
            source = cropSource,
            onDismiss = { pendingCropUri = null },
            onConfirm = { crop ->
                pendingCropUri = null
                savingPhoto = true
                scope.launch {
                    val saved = store.saveCropped(cropSource, crop)
                    savingPhoto = false
                    if (saved == null) {
                        Toast.makeText(context, copy.photoFailed, Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    onInterfaceSettings(
                        interfaceSettings.copy(
                            homeCoverMode = HomeCoverMode.Custom,
                            homeCoverPhotoPath = saved.absolutePath,
                            homeCoverPhotoVersion = System.currentTimeMillis()
                        )
                    )
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (photoUri != null) {
            StableRemoteArtwork(
                url = photoUri,
                contentDescription = copy.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 160.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
                highRes = true
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !savingPhoto,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(copy.pickPhoto, maxLines = 1)
            }
            if (photoUri != null) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { store.clear() }
                            onInterfaceSettings(
                                interfaceSettings.copy(
                                    homeCoverPhotoPath = "",
                                    homeCoverPhotoVersion = 0L
                                )
                            )
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(copy.removePhoto, maxLines = 1)
                }
            }
        }
        OutlinedTextField(
            value = artistDraft,
            onValueChange = { artistDraft = it.take(80) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(copy.customArtistLabel) },
            placeholder = { Text(copy.customArtistHint) }
        )
        val cleanDraft = artistDraft.trim()
        if (cleanDraft != interfaceSettings.homeCoverCustomArtist) {
            Button(
                onClick = {
                    scope.launch {
                        if (cleanDraft.isNotEmpty() && interfaceSettings.homeCoverPhotoPath.isNotBlank()) {
                            withContext(Dispatchers.IO) { store.clear() }
                        }
                        onInterfaceSettings(
                            interfaceSettings.copy(
                                homeCoverMode = HomeCoverMode.Custom,
                                homeCoverCustomArtist = cleanDraft,
                                homeCoverPhotoPath = if (cleanDraft.isNotEmpty()) "" else interfaceSettings.homeCoverPhotoPath,
                                homeCoverPhotoVersion = if (cleanDraft.isNotEmpty()) 0L else interfaceSettings.homeCoverPhotoVersion
                            )
                        )
                    }
                },
                modifier = Modifier
                    .align(Alignment.End)
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.save, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

internal fun resolveCustomHomeCoverPhotoUri(photoPath: String): String? {
    val clean = photoPath.trim()
    if (clean.isBlank()) return null
    val file = File(clean)
    return file.takeIf { it.isFile && it.length() > 0L }?.toURI()?.toString()
}
