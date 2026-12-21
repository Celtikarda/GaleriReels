package com.celtikarda.galerireels.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celtikarda.galerireels.MediaMode
import com.celtikarda.galerireels.str

/** Seçili tür krem, diğerleri sönük; kehribar yalnızca alttaki çizgide */
internal fun mediaModeTextColor(selected: Boolean): Color = if (selected) Makara.Cream else Makara.Muted

private val ModeStyle = MakaraType.Display.copy(fontSize = 24.sp, lineHeight = 26.sp)
private val ModeCountStyle = MakaraType.CounterSmall.copy(fontSize = 14.sp, lineHeight = 16.sp)

/**
 * Ana ekranda VİDEO / FOTO / HEPSİ geçişi: kutusuz afiş yazısı, yanında sayısı; ince kehribar çizgi
 * seçilene kayar. Yazı büyütülünce sığmazsa satır yana kayar.
 */
@Composable
internal fun MediaModeSelector(current: MediaMode, countOf: (MediaMode) -> Int, onSelect: (MediaMode) -> Unit) {
    // Her yazının satırdaki yeri (sol kenar, genişlik); çizgi bunu izler
    val places = remember { mutableStateMapOf<MediaMode, Offset>() }
    val target = places[current]
    val left = target?.let { animateFloatAsState(it.x, tween(180), label = "seçici sol") }
    val width = target?.let { animateFloatAsState(it.y, tween(180), label = "seçici genişlik") }
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .drawBehind {
                if (left == null || width == null) return@drawBehind
                val line = 3.dp.toPx()
                drawRoundRect(
                    color = Makara.Amber,
                    topLeft = Offset(left.value, size.height - line - 2.dp.toPx()),
                    size = Size(width.value, line),
                    cornerRadius = CornerRadius(line / 2),
                )
            },
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        MediaMode.entries.forEach { mode ->
            val selected = mode == current
            val color by animateColorAsState(mediaModeTextColor(selected), tween(180), label = "seçici yazı")
            Box(
                Modifier
                    .onPlaced { places[mode] = Offset(it.positionInParent().x, it.size.width.toFloat()) }
                    .heightIn(min = 48.dp)
                    .clip(MakaraShape.Default)
                    .selectable(selected = selected, role = Role.Tab) { onSelect(mode) },
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(str(mode.shortRes).upper(), style = ModeStyle, color = color, maxLines = 1, modifier = Modifier.alignByBaseline())
                    Text(formatCount(countOf(mode)), style = ModeCountStyle, color = Makara.Muted, maxLines = 1, modifier = Modifier.alignByBaseline())
                }
            }
        }
    }
}
