package com.pawbytes.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pawbytes.tracker.theme.Coat
import com.pawbytes.tracker.theme.CoatColors
import com.pawbytes.tracker.theme.Swatch
import com.pawbytes.tracker.theme.ThemeMode

/** Grid of coats, each previewed in its own colours (light or dark to match [dark]). */
@Composable
fun CoatPicker(selected: Coat, dark: Boolean, onPick: (Coat) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coats = remember { Coat.available() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        coats.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { coat ->
                    val swatch = remember(coat, dark) { CoatColors.swatch(context, coat, dark) }
                    CoatTile(coat, swatch, coat == selected, Modifier.weight(1f)) { onPick(coat) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CoatTile(coat: Coat, swatch: Swatch, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val bg = Brush.linearGradient(listOf(Color(swatch.widgetBase), Color(swatch.glow)))
    Column(
        modifier
            .clip(shape)
            .background(bg)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color(swatch.primary) else Color(swatch.inkSoft).copy(alpha = 0.25f),
                shape = shape,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(coat.emoji, fontSize = 18.sp)
            Spacer(Modifier.width(6.dp))
            Text(
                coat.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color(swatch.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = Color(swatch.primary), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniBars(swatch)
        Spacer(Modifier.height(6.dp))
        Text(
            coat.blurb,
            style = MaterialTheme.typography.labelSmall,
            color = Color(swatch.inkSoft),
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A tiny week of Wi-Fi / mobile bars in the coat's colours. */
@Composable
private fun MiniBars(swatch: Swatch) {
    val wifi = Color(swatch.primary)
    val mobile = Color(swatch.mobile)
    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
        val heights = floatArrayOf(0.35f, 0.62f, 0.45f, 0.95f, 0.55f, 0.78f, 0.4f)
        val mobileShare = floatArrayOf(0f, 0.3f, 0.15f, 0.2f, 0.45f, 0.1f, 0.35f)
        val slot = size.width / heights.size
        val barW = slot * 0.56f
        val r = CornerRadius(barW / 2, barW / 2)
        heights.forEachIndexed { i, h ->
            val x = i * slot + (slot - barW) / 2
            val bh = size.height * h
            drawRoundRect(wifi, Offset(x, size.height - bh), Size(barW, bh), r)
            val mh = bh * mobileShare[i]
            if (mh > 0) drawRoundRect(mobile, Offset(x, size.height - mh), Size(barW, mh), r)
        }
    }
}

/** Auto / Light / Dark chips. */
@Composable
fun ThemeModeChips(mode: ThemeMode, onMode: (ThemeMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { m ->
            FilterChip(selected = mode == m, onClick = { onMode(m) }, label = { Text(m.label) })
        }
    }
}
