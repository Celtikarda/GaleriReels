package com.celtikarda.galerireels.ui

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Fotoğraf en çok bu kadar büyür */
internal const val PHOTO_MAX_SCALE = 5f

/** Parmaklar kalkınca bundan küçükse fotoğraf tam boyuna oturur */
private const val PHOTO_SNAP_SCALE = 1.08f

/**
 * Ekrandaki fotoğrafın yakınlaştırması. [offset] sayfanın ortasına göre kaymadır; ölçek ve kayma
 * yalnızca çizimde okunur, yerleşim değişmez.
 */
@Stable
internal class PhotoZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set

    /** Fotoğrafın en / boy oranı; bilinmiyorsa 0 (sayfayı dolduruyor sayılır) */
    var ratio = 0f

    /** Fotoğraf büyükken sayfa kaymaz, düğmeler gizlenir */
    val zoomed by derivedStateOf { scale > 1.01f }

    private var motion: Job? = null

    /** [centroid] parmakların sayfadaki orta noktası; altındaki nokta parmaklarla birlikte gider */
    fun transform(centroid: Offset, pan: Offset, factor: Float, page: Size) {
        val next = (scale * factor).coerceIn(1f, PHOTO_MAX_SCALE)
        val fromCenter = centroid - Offset(page.width / 2f, page.height / 2f)
        val moved = fromCenter - (fromCenter - pan - offset) * (next / scale)
        scale = next
        offset = clamp(moved, next, page)
    }

    /** Fotoğrafın kenarı sayfanın içine girmez; sayfadan küçük kalan yönde ortada durur */
    private fun clamp(value: Offset, scale: Float, page: Size): Offset {
        val pageRatio = page.width / page.height
        val wide = ratio <= 0f || ratio > pageRatio
        val fitWidth = if (wide) page.width else page.height * ratio
        val fitHeight = if (ratio > pageRatio) page.width / ratio else page.height
        val maxX = ((fitWidth * scale - page.width) / 2f).coerceAtLeast(0f)
        val maxY = ((fitHeight * scale - page.height) / 2f).coerceAtLeast(0f)
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    fun stop() {
        motion?.cancel()
        motion = null
    }

    fun reset() {
        stop()
        scale = 1f
        offset = Offset.Zero
    }

    /** Yumuşakça tam boyuna döner */
    fun animateReset(scope: CoroutineScope) {
        stop()
        val fromScale = scale
        val fromOffset = offset
        motion = scope.launch {
            animate(1f, 0f) { left, _ ->
                scale = 1f + (fromScale - 1f) * left
                offset = fromOffset * left
            }
        }
    }

    fun release(scope: CoroutineScope, velocity: Offset, page: Size) {
        if (scale < PHOTO_SNAP_SCALE) {
            if (scale != 1f) animateReset(scope)
            return
        }
        if (velocity.getDistance() < 100f) return
        stop()
        motion = scope.launch {
            AnimationState(Offset.VectorConverter, offset, velocity).animateDecay(exponentialDecay(frictionMultiplier = 1.5f)) {
                val inside = clamp(value, scale, page)
                offset = inside
                if (inside.x != value.x && inside.y != value.y) cancelAnimation()
            }
        }
    }
}

/**
 * İki parmak yakınlaştırır, fotoğraf büyükken tek parmak içinde gezdirir. Fotoğraf tam boyundayken
 * tek parmağa karışmaz (sayfa kaydırma, silme, dokunma). Hareketler tüketildiği için büyükken
 * sayfa kaymaz; dokunma ve çift dokunma (beğeni) çalışmaya devam eder.
 */
internal fun Modifier.photoZoomGestures(state: PhotoZoomState, scope: CoroutineScope): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        state.stop()
        val page = size.toSize()
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(down)
        var pinched = false
        var panning = false
        var moved = Offset.Zero
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.none { it.pressed }) {
                // Parmak kalkışı da tüketilir: sürükleme dokunma sayılmasın
                if (pinched || panning) event.changes.forEach { it.consume() }
                break
            }
            if (event.changes.count { it.pressed } >= 2) {
                pinched = true
                state.transform(event.calculateCentroid(), event.calculatePan(), event.calculateZoom(), page)
                event.changes.forEach { it.consume() }
                continue
            }
            val change = event.changes.first { it.pressed }
            if (!pinched && !panning) {
                if (!state.zoomed) continue
                moved += change.positionChange()
                if (moved.getDistance() <= viewConfiguration.touchSlop) continue
                panning = true
            }
            if (change.id == down.id) tracker.addPointerInputChange(change)
            if (state.zoomed) state.transform(change.position, change.positionChange(), 1f, page)
            event.changes.forEach { it.consume() }
        }
        val speed = if (panning && !pinched) tracker.calculateVelocity() else null
        state.release(scope, if (speed == null) Offset.Zero else Offset(speed.x, speed.y), page)
    }
}
