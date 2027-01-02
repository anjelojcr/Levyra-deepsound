package com.luc4n3x.levyra.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.ui.library.LibraryFlowDialog
import com.luc4n3x.levyra.ui.library.LocalLibraryDoctorSheet
import com.luc4n3x.levyra.ui.assistant.LevyraDjAssistantSheet
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.domain.LevyraTab
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.library.LocalRepairDialog
import com.luc4n3x.levyra.ui.player.StudioDialog
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import com.luc4n3x.levyra.widget.studio.WidgetStudioActivity

@Composable
internal fun FeatureGuideEntry(
    owner: LevyraViewModel,
    library: LibraryViewModel,
    guide: List<GuideLink>,
    matches: List<GuideLink>,
    settingsQuery: String
) {
    val strings = LocalLevyraStrings.current
    val context = LocalContext.current
    val title = strings.value("featureGuide")
    var opened by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<GuideLink?>(null) }
    var repairRows by remember { mutableStateOf<Collection<LocalMediaEntity>?>(null) }
    var single by remember { mutableStateOf(false) }

    Surface(
        onClick = { query = settingsQuery.takeUnless { title.contains(it.trim(), true) }.orEmpty(); opened = true },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Rounded.Search, null)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(if (settingsQuery.isBlank()) "AI DJ · BOOM · Sound DNA · Flow · " + strings.value("repairTitle")
                    else matches.take(2).joinToString(" · ") { it.title }, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }

    if (!opened) return
    val links = remember(guide, query) { guideRows(guide, query) }
    val listState = rememberLazyListState()
    LaunchedEffect(query) { listState.scrollToItem(0) }

    fun leaveGuide() {
        selected = null
        opened = false
        owner.closeSettings()
    }

    fun navigate(link: GuideLink) {
        val state = owner.state.value
        val current = state.currentTrack
        when (link.target) {
            GuideTarget.Studio, GuideTarget.Dj, GuideTarget.DjSettings, GuideTarget.DjWorkbench, GuideTarget.Doctor,
            GuideTarget.Flow, GuideTarget.Storage, GuideTarget.Device, GuideTarget.Player,
            GuideTarget.Offline, GuideTarget.Lyrics, GuideTarget.Ambient -> selected = link
            GuideTarget.PlayerPhoto, GuideTarget.Power, GuideTarget.Adaptive, GuideTarget.Boom, GuideTarget.Schedule -> selected = link
            GuideTarget.Widget -> context.startActivity(WidgetStudioActivity.intent(context))
            GuideTarget.Repair, GuideTarget.Recognize -> {
                single = link.target == GuideTarget.Recognize
                val indexed = state.localLibrary.catalog.mediaByUri
                val entries = if (single) listOfNotNull(current?.let { indexed[it.streamUrl] }) else indexed.values
                if (entries.isEmpty()) selected = link else repairRows = entries
            }
            GuideTarget.Theme -> { leaveGuide(); owner.openThemeStudio() }
            GuideTarget.Mix -> { leaveGuide(); owner.openAutoMixStudio() }
            GuideTarget.Sound -> { leaveGuide(); owner.openYourSound() }
            GuideTarget.Audio -> { leaveGuide(); owner.openAudioQualityPanel() }
        }
    }

    AlertDialog(
        onDismissRequest = { opened = false },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.value("search")) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) TextButton({ query = "" }) { Text(strings.clear) }
                    }
                )
                if (links.isEmpty()) Text(strings.settingsSearchEmpty)
                LazyColumn(Modifier.heightIn(max = 490.dp), state = listState) {
                    items(links) { link ->
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { navigate(link) }.padding(vertical = 13.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(link.title, style = MaterialTheme.typography.titleSmall)
                                Text(if (link.feature != null) strings.value("djSwitch") else link.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(link.version, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ opened = false }) { Text(strings.close) } }
    )
    selected?.let { link ->
        val state by owner.state.collectAsStateWithLifecycle()
        val catalog = state.localLibrary.catalog
        val close = { selected = null }
        when {
            link.target == GuideTarget.PlayerPhoto -> com.luc4n3x.levyra.ui.player.PlayerPhotoEditor(close)
            link.target == GuideTarget.Boom -> com.luc4n3x.levyra.ui.player.BoomDialog(close)
            link.target == GuideTarget.Schedule -> AlertDialog(
                onDismissRequest = close,
                title = { Text(link.title) },
                text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                    com.luc4n3x.levyra.ui.player.DownloadScheduleEntry(expanded = true)
                } },
                confirmButton = { TextButton(close) { Text(strings.close) } }
            )
            link.target == GuideTarget.Power || link.target == GuideTarget.Adaptive -> {
                val power = link.target == GuideTarget.Power
                val options = state.interfaceSettings
                val saved = if (power) options.smartPowerSaving else options.adaptiveLocalPlayback
                var active by remember(saved) { mutableStateOf(saved) }
                AlertDialog(
                    onDismissRequest = close,
                    title = { Text(link.title) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.value(if (power) "smartPowerSavingSummary" else "adaptiveLocalPlaybackSummary"))
                            Text(strings.value("djSwitchHelp"))
                            Row(Modifier.fillMaxWidth().toggleable(active, role = Role.Switch) { active = it },
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(strings.value(if (active) "lyricsProviderEnabled" else "lyricsProviderDisabled"), Modifier.weight(1f))
                                androidx.compose.material3.Switch(active, onCheckedChange = null)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton({
                            if (active != saved) owner.setInterfaceSettings(
                                if (power) options.copy(smartPowerSaving = active) else options.copy(adaptiveLocalPlayback = active)
                            )
                            close()
                        }) { Text(strings.save) }
                    },
                    dismissButton = { TextButton(close) { Text(strings.cancel) } }
                )
            }
            link.target == GuideTarget.Studio -> StudioDialog(link.feature, link.title, close)
            link.target == GuideTarget.Dj || link.target == GuideTarget.DjSettings || link.target == GuideTarget.DjWorkbench ->
                LevyraDjAssistantSheet(owner.buildAssistantLibraryContext(), owner::executeAssistantAction,
                    onDismiss = { leaveGuide() }, startConfig = link.target == GuideTarget.DjSettings, startTool = link.tool)
            link.target == GuideTarget.Flow && catalog.songs.isNotEmpty() ->
                LibraryFlowDialog(library, catalog.songs, emptyList(), close)
            link.target == GuideTarget.Doctor && catalog.songs.isNotEmpty() ->
                LocalLibraryDoctorSheet(
                    repairs = owner.localRepairs,
                    idle = state.downloadQueue.isEmpty() && state.downloadingTrackIds.isEmpty() && !state.isOfflineExporting,
                    mediaByUri = catalog.mediaByUri,
                    songs = catalog.songs,
                    onApplyCleanup = { media, edits, done -> owner.saveLocalAudioTags(media.identityKey, edits, done) },
                    onDismiss = close
                )
            else -> {
                val destination = guideDestination(link.target, state.currentTrack != null)
                val action = when (destination) {
                    GuideTarget.Offline -> strings.value("offline")
                    GuideTarget.Device -> strings.value("navDevice")
                    GuideTarget.Lyrics -> strings.value("lyrics")
                    GuideTarget.Ambient -> strings.value("ambientSettingsTitle")
                    else -> strings.value("openPlayer")
                }
                AlertDialog(
                    onDismissRequest = close,
                    title = { Text(link.title) },
                    text = {
                        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(link.path)
                            if (destination == GuideTarget.Device) {
                                if (catalog.songs.isEmpty()) Text(strings.value("localEmpty"))
                                if (link.target == GuideTarget.Recognize || link.target != destination && state.currentTrack == null)
                                    Text(strings.value("djChooseLocal"))
                            }
                            if (link.target == GuideTarget.Storage)
                                com.luc4n3x.levyra.ui.DownloadStoragePanel(state.downloadStorageBytes)
                            if (destination == GuideTarget.Offline) Text(strings.formatSavedTrackCount(state.downloads.size))
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            leaveGuide()
                            when (destination) {
                                GuideTarget.Offline -> owner.openDownloadsFolder()
                                GuideTarget.Player -> owner.openPlayerScreen()
                                GuideTarget.Lyrics -> owner.openLyrics()
                                GuideTarget.Ambient -> owner.openAmbient()
                                else -> owner.selectTab(LevyraTab.Device)
                            }
                        }) { Text(strings.value("open") + " · " + action) }
                    },
                    dismissButton = { TextButton(close) { Text(strings.close) } }
                )
            }
        }
    }
    repairRows?.let { rows ->
        LocalRepairDialog(owner.localRepairs, rows, single, onDismiss = { repairRows = null })
    }
}
