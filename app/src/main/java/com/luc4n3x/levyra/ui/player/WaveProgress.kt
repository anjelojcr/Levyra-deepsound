package com.luc4n3x.levyra.ui.player

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.player.SoundPrint

@Composable
internal fun WaveProgress(
    sound: SoundPrint,
    position: Long,
    duration: Long,
    color: Color,
    secondary: Color,
    seek: (Float) -> Unit
) {
    var drag by remember(sound, duration) { mutableStateOf<Float?>(null) }
    val progress = drag ?: (position.toFloat() / duration).coerceIn(0f, 1f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(40.dp)) {
                val step = size.width / sound.peaks.size
                sound.peaks.forEachIndexed { i, peak ->
                    val x = (i + 0.5f) * step
                    val half = maxOf(1f, peak * center.y)
                    drawLine(
                        if (x <= size.width * progress) color else secondary.copy(alpha = 0.48f),
                        Offset(x, center.y - half), Offset(x, center.y + half), step * 0.68f
                    )
                }
            }
            Slider(
                progress,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let(seek)
                    drag = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = color, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent
                )
            )
        }
        val time = DateUtils.formatElapsedTime((progress * duration).toLong() / 1000)
        val total = DateUtils.formatElapsedTime(duration / 1000)
        val tempo = sound.bpm?.let { " · $it BPM" }.orEmpty()
        val warning = if (sound.clipped) " · ⚠ CLIP" else ""
        Text("$time / $total$tempo · ${sound.rmsDb} dBFS$warning", color = secondary, style = MaterialTheme.typography.labelSmall)
    }
}
