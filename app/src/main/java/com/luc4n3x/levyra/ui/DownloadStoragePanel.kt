package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.data.LevyraCacheBudgetManager
import com.luc4n3x.levyra.data.network.LevyraNetworkIntelligence
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.formatLibraryBytes
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraGlass
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraOrange
import com.luc4n3x.levyra.ui.theme.LevyraText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class StorageReading(val cached: Long, val free: Long, val total: Long)

@Composable
internal fun DownloadStoragePanel(downloadBytes: Long) {
    val strings = LocalLevyraStrings.current
    val connected by LevyraNetworkIntelligence.internetAvailable.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    val status = if (connected) strings.connected else strings.offline
    val accent = if (connected) LevyraCyan else LevyraOrange
    Surface(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = LevyraGlass
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Storage, null, tint = accent)
                Column(Modifier.weight(1f)) {
                    Text(strings.value("storagePanel"), color = LevyraText, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp).background(accent, CircleShape))
                        Text(strings.networkTitle + " · " + status, color = LevyraMuted, fontSize = 13.sp)
                    }
                }
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = LevyraMuted)
            }
            if (expanded) {
                val context = LocalContext.current.applicationContext
                val reading by produceState<StorageReading?>(null, context, downloadBytes) {
                    value = withContext(Dispatchers.IO) {
                        val cache = LevyraCacheBudgetManager.inspect(context)
                        val volume = context.filesDir
                        StorageReading(cache.totalBytes, volume.usableSpace, volume.totalSpace)
                    }
                }
                StorageAmount(strings.downloads, downloadBytes)
                val current = reading
                if (current == null) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
                } else {
                    StorageAmount(strings.value("storageCache"), current.cached)
                    StorageAmount(strings.value("internalSpaceFree"), current.free)
                    if (current.total > 0) {
                        LinearProgressIndicator(
                            progress = { (current.free.toFloat() / current.total).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().semantics { stateDescription = strings.formatLibraryBytes(current.free) },
                            color = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageAmount(label: String, bytes: Long) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = LevyraMuted)
        Text(LocalLevyraStrings.current.formatLibraryBytes(bytes), color = LevyraText, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun OfflinePlayerStatus(onRetry: () -> Unit, onCancel: () -> Unit) {
    val strings = LocalLevyraStrings.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(strings.offlineHomeTitle, Modifier.weight(1f), color = LevyraOrange)
        TextButton(onClick = onRetry) { Text(strings.offlineHomeRetry) }
        TextButton(onClick = onCancel) { Text(strings.cancel) }
    }
}
