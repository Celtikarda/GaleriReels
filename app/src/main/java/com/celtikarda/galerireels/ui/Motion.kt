package com.celtikarda.galerireels.ui

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/**
 * Makara'nın tek hareket eğrisi: hızlı başlar, yumuşak durur.
 * Kural (DESIGN.md Motion): yalnızca kaydırma, ölçek ve saydamlık canlandırılır, hepsi çizim
 * aşamasında (`graphicsLayer { }`); boyut, dolgu ve ağırlık canlandırılmaz (eski telefon takılır).
 */
internal val MakaraEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** Animasyonlar kapalıysa ya da pil tasarrufu açıksa efekt çizilmez */
internal fun effectsAllowed(context: Context): Boolean {
    val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val power = context.getSystemService(PowerManager::class.java)
    return scale > 0f && power?.isPowerSaveMode != true
}

/** Az bellekli telefon (Android'in kendi ölçütü) */
internal fun isLowRam(context: Context): Boolean =
    context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true

/**
 * Hafif mod: az bellekli telefon, pil tasarrufu ya da animasyonlar kapalı. Büyük kaymaların yerine
 * kısa bir saydamlık geçişi konur. Uygulamaya her dönüşte yeniden bakılır.
 */
@Composable
internal fun rememberLightMotion(): Boolean {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    return remember(resumed) {
        !effectsAllowed(context) || isLowRam(context)
    }
}
