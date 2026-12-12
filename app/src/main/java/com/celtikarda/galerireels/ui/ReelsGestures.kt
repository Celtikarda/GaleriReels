package com.celtikarda.galerireels.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.abs
import kotlin.math.ln

/** Videonun sayfayı doldurması için gereken ölçek; oran bilinmiyorsa ya da zaten doluyorsa 1 */
internal fun fillScale(ratio: Float, pageWidth: Float, pageHeight: Float): Float {
    if (ratio <= 0f || pageWidth <= 0f || pageHeight <= 0f) return 1f
    val pageRatio = pageWidth / pageHeight
    return maxOf(ratio / pageRatio, pageRatio / ratio)
}

/**
 * Parmakların [factor] kadar açılması yakınlaştırmayı ne kadar değiştirir: ölçek `fillScale ^ zoom`
 * olduğu için görüntü parmaklarla birebir büyür. Oran bilinmiyorsa ya da video sayfayı zaten
 * dolduruyorsa değişmez.
 */
internal fun zoomDelta(factor: Float, ratio: Float, pageWidth: Float, pageHeight: Float): Float {
    val maxScale = fillScale(ratio, pageWidth, pageHeight)
    return if (maxScale < 1.01f || factor <= 0f) 0f else ln(factor) / ln(maxScale)
}

/** Parmak kalkınca uçlara çok yakınsa tam uca oturur */
internal fun snapZoom(zoom: Float): Float = when {
    zoom < 0.04f -> 0f
    zoom > 0.96f -> 1f
    else -> zoom
}

/**
 * Yatay tam ekran hareketleri:
 * - Sol %20'de yukarı / aşağı kaydırma: parlaklık, sağ %20'de: ses ([onAdjust] side -1 / 1,
 *   delta: ekran yüksekliğinin kesri, yukarı artı)
 * - İki parmak: parmakları izleyerek kademeli yakınlaşır / uzaklaşır ([onPinch] son olaydan beri
 *   açılma oranı ve sayfa boyutu, parmaklar kalkınca [onPinchEnd])
 * Ortadaki geniş alanda dikey kaydırma sonraki videoya geçer; yatay kaydırmalar (ilerleme çubuğu,
 * temizlikte silme) dokunulmadan bırakılır.
 */
internal fun Modifier.fullscreenGestures(
    onAdjust: (side: Int, delta: Float) -> Unit,
    onAdjustEnd: () -> Unit,
    onPinch: (factor: Float, pageWidth: Float, pageHeight: Float) -> Unit,
    onPinchEnd: () -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val side = when {
            down.position.x < size.width * ADJUST_EDGE_FRACTION -> -1
            down.position.x > size.width * (1f - ADJUST_EDGE_FRACTION) -> 1
            else -> 0
        }
        // 0: henüz belli değil, 1: parlaklık / ses, 2: iki parmak, -1: başka bir hareket
        var mode = 0
        var moved = Offset.Zero
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.none { it.pressed }) break
            val fingers = event.changes.count { it.pressed }
            // İlk parmak biraz kaymış olsa da ikinci parmak gelince yakınlaştırmaya geçilir
            if (fingers >= 2 && mode != -1) {
                if (mode == 1) onAdjustEnd()
                mode = 2
                val factor = event.calculateZoom()
                if (factor != 1f) onPinch(factor, size.width.toFloat(), size.height.toFloat())
                event.changes.forEach { it.consume() }
                continue
            }
            if (mode == 2) {
                event.changes.forEach { it.consume() }
                continue
            }
            if (mode == -1) continue
            val change = event.changes.firstOrNull { it.id == down.id } ?: continue
            val delta = change.positionChange()
            if (mode == 0) {
                // Alttaki bir öğe (ör. ilerleme çubuğu) hareketi aldıysa karışma
                if (change.isConsumed) {
                    mode = -1
                    continue
                }
                moved += delta
                if (moved.getDistance() > viewConfiguration.touchSlop) {
                    mode = if (side != 0 && abs(moved.y) > abs(moved.x) * 1.5f) 1 else -1
                }
            }
            if (mode == 1) {
                change.consume()
                if (delta.y != 0f) onAdjust(side, -delta.y / (size.height * 0.8f))
            }
        }
        when (mode) {
            1 -> onAdjustEnd()
            2 -> onPinchEnd()
        }
    }
}

/** Parlaklık / ses kaydırmasının başladığı kenar alanı: kalan orta kısım sonraki videoya geçer */
private const val ADJUST_EDGE_FRACTION = 0.2f

/** Ses %100'deyken yükseltmeye geçmek için fazladan kaydırılması gereken miktar (seviye ölçeğinde) */
internal const val BOOST_DETENT = 0.08f

/** Ses tuşuyla yükseltme adımı sayısı: 5 adım = %20'şer, %100 → %200 */
private const val BOOST_KEY_STEPS = 5

/** Ses açma tuşu: bir sonraki %20 basamağına çıkar (kaydırmayla %130 olduysa %140'a) */
internal fun boostKeyUp(boost: Float): Float {
    val step = floor(boost * BOOST_KEY_STEPS + 0.01f).toInt()
    return ((step + 1).coerceAtMost(BOOST_KEY_STEPS)).toFloat() / BOOST_KEY_STEPS
}

/** Ses kısma tuşu: bir önceki %20 basamağına iner (%130'dan %120'ye), en az %100 */
internal fun boostKeyDown(boost: Float): Float {
    val step = ceil(boost * BOOST_KEY_STEPS - 0.01f).toInt()
    return ((step - 1).coerceAtLeast(0)).toFloat() / BOOST_KEY_STEPS
}
