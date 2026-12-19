package com.celtikarda.galerireels.ui

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.withFrameNanos
import com.celtikarda.galerireels.Season
import com.celtikarda.galerireels.StatsStore
import com.celtikarda.galerireels.seasonOf
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val FLAKES = 36
private const val CONFETTI = 70
private const val KEY_CONFETTI_DAY = "confetti_day"
/** Videoya geçişte tanelerin sönme süresi */
private const val LEAVE_MS = 180

/**
 * Kar uygulama boyunca tek: ana ekran kapanıp açılınca taneler baştan dağılmasın, videoya geçerken
 * oynatıcının üstünde ([SnowLeave]) aynı taneler sönebilsin.
 */
internal object WinterSnow {
    private var sim: WinterSim? = null
    private var simDensity = 0f
    /**
     * Ana ekranda kar şu an çiziliyor. Videoya geçilen karede ana ekran henüz kapanmamıştır
     * (Compose eski ekranı yeni ekran çizildikten sonra kaldırır), bu yüzden [SnowLeave] ilk
     * çiziminde bu hâlâ true'dur; Listeler sekmesinden açılan videoda false.
     */
    var showing = false

    fun sim(density: Float): WinterSim =
        sim?.takeIf { simDensity == density } ?: WinterSim(density).also { sim = it; simDensity = density }

    fun current(): WinterSim? = sim
}

private val ConfettiColors = listOf(Makara.Amber, Makara.Cream, Makara.CreamSoft, Color(0xFFE07A3F), Makara.Muted)

/** Animasyonlar kapalıysa ya da pil tasarrufu açıksa efekt çizilmez */
private fun effectsAllowed(context: Context): Boolean {
    val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val power = context.getSystemService(PowerManager::class.java)
    return scale > 0f && power?.isPowerSaveMode != true
}

/**
 * Ana ekranda kış: kar yağar, hiçbir yerde birikmez. 31 Aralık ve 1 Ocak'ta
 * günde bir kez konfeti. Dokunuşları almaz (pointer girdisi yok), sadece çizer.
 */
@Composable
fun WinterLayer(enabled: Boolean, modifier: Modifier = Modifier) {
    val season = remember { seasonOf(LocalDate.now()) }
    if (!enabled || season == Season.NONE) return
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val allowed = remember(resumed) { effectsAllowed(context) }
    if (!allowed) return

    val density = LocalDensity.current
    val sim = remember(density.density) { WinterSnow.sim(density.density) }
    DisposableEffect(Unit) {
        WinterSnow.showing = true
        onDispose { WinterSnow.showing = false }
    }
    val confettiToday = remember {
        if (season != Season.NEW_YEAR) false
        else {
            val prefs = context.getSharedPreferences(StatsStore.PREFS, Context.MODE_PRIVATE)
            val today = LocalDate.now().toString()
            val fresh = prefs.getString(KEY_CONFETTI_DAY, null) != today
            if (fresh) prefs.edit().putString(KEY_CONFETTI_DAY, today).apply()
            fresh
        }
    }
    if (confettiToday) remember { sim.startConfetti() }

    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(resumed) {
        if (!resumed) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                sim.step(dt)
                frame = now
            }
        }
    }
    // Kendi katmanı: her karede yalnız kar yeniden çizilir, arkadaki ana ekran listesi değil
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        frame // her karede yeniden çiz
        sim.resize(size)
        sim.draw(this)
    }
}

/**
 * Ana ekrandan videoya geçerken taneler oynatıcının üstünde yerinde durup [LEAVE_MS]'de söner.
 * Bir kez çizilir, sonra sadece katmanın saydamlığı değişir: oynatıcı açılırken telefonu yormaz.
 */
@Composable
fun SnowLeave() {
    val sim = WinterSnow.current() ?: return
    // Sadece ana ekranda kar yağarken açılan videoda; ör. Listeler sekmesinden açılanda yok
    val fresh = remember { WinterSnow.showing }
    if (!fresh) return
    val context = LocalContext.current
    if (!remember { effectsAllowed(context) }) return
    val fade = remember { Animatable(1f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        fade.animateTo(0f, tween(LEAVE_MS))
        done = true
    }
    if (done) return
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) { sim.drawFlakes(this) }
}

/** Taneler ve konfetinin bütün durumu; karede yeni nesne oluşturmaz */
internal class WinterSim(private val dp: Float) {
    private val rnd = Random(System.nanoTime())
    private var width = 0f
    private var height = 0f

    private val fx = FloatArray(FLAKES)
    private val fy = FloatArray(FLAKES)
    private val fr = FloatArray(FLAKES)
    private val fv = FloatArray(FLAKES)
    private val fp = FloatArray(FLAKES)

    private var time = 0f

    private val cx = FloatArray(CONFETTI)
    private val cy = FloatArray(CONFETTI)
    private val cvx = FloatArray(CONFETTI)
    private val cvy = FloatArray(CONFETTI)
    private val crot = FloatArray(CONFETTI)
    private val cspin = FloatArray(CONFETTI)
    private val ccolor = IntArray(CONFETTI)
    private var confettiLeft = 0f
    private var confettiPending = false

    fun resize(size: Size) {
        if (size.width == width && size.height == height) return
        val first = width == 0f
        width = size.width
        height = size.height
        if (first) for (i in 0 until FLAKES) spawn(i, randomY = true)
        if (confettiPending) launchConfetti()
    }

    fun startConfetti() {
        confettiPending = true
        if (width > 0f) launchConfetti()
    }

    private fun launchConfetti() {
        confettiPending = false
        confettiLeft = 3f
        for (i in 0 until CONFETTI) {
            cx[i] = width * (0.2f + 0.6f * rnd.nextFloat())
            cy[i] = -10f * dp
            cvx[i] = (rnd.nextFloat() - 0.5f) * 260f * dp
            cvy[i] = (120f + rnd.nextFloat() * 260f) * dp
            crot[i] = rnd.nextFloat() * 360f
            cspin[i] = (rnd.nextFloat() - 0.5f) * 720f
            ccolor[i] = rnd.nextInt(ConfettiColors.size)
        }
    }

    private fun spawn(i: Int, randomY: Boolean) {
        fx[i] = rnd.nextFloat() * width
        fy[i] = if (randomY) rnd.nextFloat() * height else -8f * dp
        fr[i] = (1.5f + rnd.nextFloat() * 2.5f) * dp
        fv[i] = (35f + rnd.nextFloat() * 45f) * dp
        fp[i] = rnd.nextFloat() * 2f * PI.toFloat()
    }

    fun step(dt: Float) {
        if (width == 0f || dt == 0f) return
        time += dt
        for (i in 0 until FLAKES) {
            fy[i] += fv[i] * dt
            fx[i] += sin(time * 1.3f + fp[i]) * 12f * dp * dt
            if (fy[i] > height + 8f * dp) spawn(i, randomY = false)
        }
        if (confettiLeft > 0f) {
            confettiLeft -= dt
            for (i in 0 until CONFETTI) {
                cvy[i] += 220f * dp * dt
                cvx[i] *= 1f - 0.8f * dt
                cx[i] += cvx[i] * dt
                cy[i] += cvy[i] * dt
                crot[i] += cspin[i] * dt
            }
        }
    }

    fun drawFlakes(scope: DrawScope) = with(scope) {
        for (i in 0 until FLAKES) {
            drawCircle(Makara.Cream.copy(alpha = 0.55f + 0.1f * (fr[i] / dp - 1.5f)), fr[i], Offset(fx[i], fy[i]))
        }
    }

    fun draw(scope: DrawScope) = with(scope) {
        drawFlakes(this)
        if (confettiLeft > 0f) {
            val alpha = (confettiLeft / 0.8f).coerceIn(0f, 1f)
            for (i in 0 until CONFETTI) {
                rotate(crot[i], Offset(cx[i], cy[i])) {
                    drawRect(
                        ConfettiColors[ccolor[i]].copy(alpha = alpha),
                        topLeft = Offset(cx[i] - 3f * dp, cy[i] - 1.5f * dp),
                        size = Size(6f * dp, 3f * dp),
                    )
                }
            }
        }
    }
}
