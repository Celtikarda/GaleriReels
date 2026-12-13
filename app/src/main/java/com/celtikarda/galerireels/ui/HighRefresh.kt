package com.celtikarda.galerireels.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.preferredFrameRate

/**
 * Parmak ekrana değdiği an ve kaydırma sürdükçe ekrandan yüksek yenileme hızı (120 Hz) ister, bırakınca isteği geri çeker.
 * Yeni oynatıcı video sakin oynarken neredeyse hiç kare çizmediği için ekran 60 Hz'e iniyor; kaydırmanın ilk
 * ~300 ms'si 60 Hz'de kalıyordu (vivo'da ölçüldü). Dokunma yutulmaz, alttaki kaydırıcı aynen alır.
 * Durum bu küçük kapsamda okunur: değişince yalnız burası yeniden çizilir, [content] atlanır.
 * Android 15 öncesinde etkisizdir.
 */
@Composable
internal fun HighRefreshDuringTouch(scrolling: () -> Boolean, content: @Composable () -> Unit) {
    var touching by remember { mutableStateOf(false) }
    val high = touching || scrolling()
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        touching = event.changes.any { it.pressed }
                    }
                }
            }
            .preferredFrameRate(if (high) FrameRateCategory.High else FrameRateCategory.Default),
    ) { content() }
}
