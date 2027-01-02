package com.luc4n3x.levyra.ui.assistant

import android.content.Context
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.viewmodel.LevyraViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object DjBubble {
    var enabled by mutableStateOf(false)
        private set

    suspend fun sync(context: Context, next: Boolean? = null) {
        enabled = withContext(Dispatchers.IO) {
            val settings = context.applicationContext.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE)
            if (next != null) check(settings.edit().putBoolean("floatingChat", next).commit())
            settings.getBoolean("floatingChat", false)
        }
    }
}

@Composable
internal fun FloatingDj(owner: LevyraViewModel, visible: Boolean) {
    val context = LocalContext.current
    LaunchedEffect(context) { DjBubble.sync(context) }
    var open by rememberSaveable { mutableStateOf(false) }
    if (!visible || !DjBubble.enabled && !open) return
    val terms by owner.termsRequired.collectAsStateWithLifecycle()
    if (terms) return
    if (open) {
        val snapshot by owner.state.collectAsStateWithLifecycle()
        LevyraDjAssistantSheet(
            libraryContext = owner.buildAssistantLibraryContext(snapshot),
            onExecuteAction = owner::executeAssistantAction,
            onDismiss = { open = false }
        )
        return
    }
    val label = LocalLevyraStrings.current.value("djFloating")
    BoxWithConstraints(Modifier.fillMaxSize().zIndex(17f).safeDrawingPadding().padding(12.dp)) {
        val size = with(LocalDensity.current) { 52.dp.roundToPx() }
        val width = (constraints.maxWidth - size).coerceAtLeast(1)
        val height = (constraints.maxHeight - size).coerceAtLeast(1)
        var x by rememberSaveable { mutableFloatStateOf(1f) }
        var y by rememberSaveable { mutableFloatStateOf(0.60f) }
        FloatingActionButton(
            onClick = { open = true },
            shape = CircleShape,
            containerColor = LevyraCyan,
            contentColor = LevyraBlack,
            modifier = Modifier.absoluteOffset { IntOffset((width * x).roundToInt(), (height * y).roundToInt()) }
                .size(52.dp).pointerInput(width, height) {
                    detectDragGestures { change, distance ->
                        change.consume()
                        x = (x + distance.x / width).coerceIn(0f, 1f)
                        y = (y + distance.y / height).coerceIn(0f, 1f)
                    }
                }
        ) {
            Icon(Icons.Rounded.Chat, label)
        }
    }
}
