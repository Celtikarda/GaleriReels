package com.celtikarda.galerireels

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * VLC'nin ses önceliği. ExoPlayer bunu kendisi ister, VLC istemez: telefonda çalan müzik susmuyor,
 * videoyla aynı anda çalıyordu. Yalnız ana iş parçacığından kullanılır.
 */
internal class AudioFocus(
    context: Context,
    /** Başka uygulama çalmaya başladı ya da kulaklık çıktı: video durmalı, kendiliğinden devam etmez */
    private val onLost: () -> Unit,
    /** [suspended] değişti */
    private val onSuspend: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(AudioManager::class.java)
    private var held = false

    /** Arama, navigasyon gibi kısa bir kesinti sürüyor; bitince video kendiliğinden devam eder */
    var suspended = false
        private set

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build(),
        )
        .setOnAudioFocusChangeListener({ change -> if (held) onChange(change) }, Handler(Looper.getMainLooper()))
        .build()

    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (held) lose()
        }
    }

    private fun onChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> lose()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (!suspended) {
                suspended = true
                onSuspend()
            }
            AudioManager.AUDIOFOCUS_GAIN -> if (suspended) {
                suspended = false
                onSuspend()
            }
        }
    }

    private fun lose() {
        release()
        onLost()
    }

    /** Diğer uygulamaların sesini susturur; telefon izin vermezse (ör. arama sürüyor) false */
    fun take(): Boolean {
        if (held) return true
        if (manager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        held = true
        ContextCompat.registerReceiver(
            appContext, unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        return true
    }

    fun release() {
        if (!held) return
        held = false
        suspended = false
        appContext.unregisterReceiver(unplugged)
        manager.abandonAudioFocusRequest(request)
    }
}
