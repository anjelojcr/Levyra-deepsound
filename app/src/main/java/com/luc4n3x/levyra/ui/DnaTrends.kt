package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.domain.ListeningDna
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraGlass
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import java.text.NumberFormat

@Composable
internal fun DnaTrends(dna: ListeningDna, accent: Color, percent: NumberFormat) {
    val strings = LocalLevyraStrings.current
    Column(
        Modifier.fillMaxWidth().background(LevyraGlass, RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (dna.genres.any { it.previous != null } || dna.decliningArtists.isNotEmpty()) {
            Text(strings.value("dnaComparison"), color = LevyraMuted, fontSize = 13.sp)
        }
        if (dna.genres.isNotEmpty()) {
            Text(strings.insightsTopGenres, color = LevyraText, fontWeight = FontWeight.Bold)
            dna.genres.forEach { genre ->
                val before = genre.previous?.let { percent.format(it / 100.0) + " → " }.orEmpty()
                Text("${genre.name}   $before${percent.format(genre.current / 100.0)}", color = LevyraText)
                Box(Modifier.fillMaxWidth().height(7.dp).background(accent.copy(alpha = 0.14f), RoundedCornerShape(50))) {
                    Box(Modifier.fillMaxWidth(genre.current / 100f).height(7.dp).background(accent, RoundedCornerShape(50)))
                }
            }
        }
        if (dna.decliningArtists.isNotEmpty()) {
            Text(strings.value("dnaLessPlayed"), color = LevyraText, fontWeight = FontWeight.Bold)
            dna.decliningArtists.forEach { artist ->
                Text("${artist.name}   ${artist.previous} → ${artist.current}", color = LevyraText)
            }
        }
    }
}
