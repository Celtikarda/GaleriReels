package com.celtikarda.galerireels.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp

/**
 * Dar kutudaki yazı: [texts] içindeki en uzun kelime [room]'a sığmıyorsa hepsi aynı oranda küçülür.
 * Büyük yazı ayarında kelime ortasından bölünmez ("Favori/te"), kutular birbirinden farklı durmaz.
 */
@Composable
internal fun fitWords(texts: List<String>, style: TextStyle, room: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, room, density) {
        val widest = texts.flatMap { it.split(' ') }.maxOfOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } ?: 0
        val scale = wordScale(widest, with(density) { room.toPx() })
        if (scale == 1f) style else style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale)
    }
}

/** Yuvarlama payı için sığacak olandan %2 küçük; yer hiç yoksa (ilk ölçüm) dokunulmaz */
internal fun wordScale(widest: Int, room: Float): Float = if (widest <= room || room <= 0f) 1f else room / widest * 0.98f
