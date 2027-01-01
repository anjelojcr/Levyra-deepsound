package com.luc4n3x.levyra.ui.settings

import androidx.compose.foundation.clickable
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
    guide: List<GuideLink>,
    matches: List<GuideLink>,
    settingsQuery: String,
    onDesign: (String) -> Unit
) {
    val strings = LocalLevyraStrings.current
    val context = LocalContext.current
    val title = strings.value("featureGuide")
    var opened by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var studio by remember { mutableStateOf(false) }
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
                Text(if (settingsQuery.isBlank()) "BOOM · Sound DNA · Flow · " + strings.value("repairTitle")
                    else matches.take(2).joinToString(" · ") { it.title }, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }

    if (!opened) return
    val links = remember(guide, query) { searchFeatures(guide, query) }
    val listState = rememberLazyListState()
    LaunchedEffect(query) { listState.scrollToItem(0) }

    fun navigate(link: GuideLink) {
        val state = owner.state.value
        val current = state.currentTrack
        when (link.target) {
            GuideTarget.Studio -> studio = true
            GuideTarget.Design -> {
                opened = false
                onDesign(link.title)
            }
            GuideTarget.Widget -> context.startActivity(WidgetStudioActivity.intent(context))
            GuideTarget.Repair, GuideTarget.Recognize -> {
                single = link.target == GuideTarget.Recognize
                val indexed = state.localLibrary.catalog.mediaByUri
                val entries = if (single) listOfNotNull(current?.let { indexed[it.streamUrl] }) else indexed.values
                if (entries.isEmpty()) {
                    opened = false
                    owner.closeSettings()
                    owner.selectTab(LevyraTab.Device)
                } else repairRows = entries
            }
            else -> {
                opened = false
                owner.closeSettings()
                when (link.target) {
                    GuideTarget.Theme -> owner.openThemeStudio()
                    GuideTarget.Ambient -> owner.openAmbient()
                    GuideTarget.Mix -> owner.openAutoMixStudio()
                    GuideTarget.Sound -> owner.openYourSound()
                    GuideTarget.Audio -> owner.openAudioQualityPanel()
                    GuideTarget.Offline -> owner.openDownloadsFolder()
                    GuideTarget.Player -> if (current == null) owner.selectTab(LevyraTab.Device) else owner.openPlayerScreen()
                    GuideTarget.Lyrics -> if (current == null) owner.selectTab(LevyraTab.Device) else owner.openLyrics()
                    else -> owner.selectTab(LevyraTab.Device)
                }
            }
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
                                Text(link.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    if (studio) StudioDialog { studio = false }
    repairRows?.let { rows ->
        LocalRepairDialog(owner.localRepairs, rows, single, onDismiss = { repairRows = null })
    }
}
