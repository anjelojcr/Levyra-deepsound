package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.player.offline.work.DownloadWindow
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlinx.coroutines.launch

@Composable
internal fun DownloadScheduleEntry(expanded: Boolean = false) {
    val context = LocalContext.current.applicationContext
    val strings = LocalLevyraStrings.current
    val scope = rememberCoroutineScope()
    var hour by remember { mutableIntStateOf(-2) }
    var editing by remember { mutableStateOf(expanded) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(context) { hour = DownloadWindow.hour(context) }
    if (hour == -2) return
    TextButton({ editing = !editing }) {
        val time = if (hour < 0) strings.value("audioEfficiencyOff") else "$hour:00"
        Text(strings.value("downloads") + " · Wi-Fi · " + time)
    }
    if (editing) {
        Text(strings.value("scheduleHint"))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            (-1..23).forEach { choice ->
                FilterChip(selected = choice == hour, enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        error = !DownloadWindow.save(context, choice)
                        if (!error) hour = choice
                        busy = false
                    }
                }, label = { Text(if (choice < 0) strings.value("audioEfficiencyOff") else "$choice:00") })
            }
        }
        if (error) Text(strings.value("operationFailed"))
    }
}
