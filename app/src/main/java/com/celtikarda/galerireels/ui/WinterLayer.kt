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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.withFrameNanos
import com.celtikarda.galerireels.MainActivity
import com.celtikarda.galerireels.Season
import com.celtikarda.galerireels.SnowPile
import com.celtikarda.galerireels.StatsStore
import com.celtikarda.galerireels.seasonOf
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val FLAKES = 36
private const val COLUMNS = 48
private const val CONFETTI = 70
private const val PLOW_SECONDS = 3f
/** Yığın dolmasa da bu kadar saniyede bir araç geçer (yarıdan fazla birikmişse) */
private const val PLOW_EVERY_SECONDS = 60f
private const val KEY_CONFETTI_DAY = "confetti_day"
/** Videoya geçişte karın savrulup kaybolma süresi */
private const val LEAVE_MS = 400f
/** Ana ekrana dönüşte karın yeniden belirme süresi */
private const val RETURN_MS = 700

/**
 * Kar uygulama boyunca tek: ana ekran kapanıp açılınca yığın sıfırlanmasın, videoya geçerken
 * oynatıcının üstünde ([SnowLeave]) aynı taneler dokunulan yerden savrulabilsin.
 */
internal object WinterSnow {
    private var sim: WinterSim? = null
    private var simDensity = 0f
    /** Son dokunulan nokta (ekran koordinatı); kar buradan dışa savrulur */
    var lastTap = Offset.Unspecified
    /**
     * Ana ekranda kar şu an çiziliyor. Videoya geçilen karede ana ekran henüz kapanmamıştır
     * (Compose eski ekranı yeni ekran çizildikten sonra kaldırır), bu yüzden [SnowLeave] ilk
     * çiziminde bu hâlâ true'dur; Listeler sekmesinden açılan videoda false.
     */
    var showing = false
    /** Kar savruldu: ana ekrana dönünce taneler yeniden dağıtılıp yavaşça belirir */
    var blown = false

    fun sim(density: Float): WinterSim =
        sim?.takeIf { simDensity == density } ?: WinterSim(density).also { sim = it; simDensity = density }

    fun current(): WinterSim? = sim
}

private val Tire = Color(0xFF5A4C40)
private val ConfettiColors = listOf(Makara.Amber, Makara.Cream, Makara.CreamSoft, Color(0xFFE07A3F), Makara.Muted)

/** Animasyonlar kapalıysa ya da pil tasarrufu açıksa efekt çizilmez */
private fun effectsAllowed(context: Context): Boolean {
    val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val power = context.getSystemService(PowerManager::class.java)
    return scale > 0f && power?.isPowerSaveMode != true
}

/**
 * Ana ekranda kış: kar yağar, [bottomInset] yüksekliğindeki alt menünün hemen üstünde birikir,
 * dolunca küçük bir küreme aracı soldan sağa geçip toplar. 31 Aralık ve 1 Ocak'ta günde bir kez
 * konfeti. Dokunuşları almaz (pointer girdisi yok), sadece çizer.
 */
@Composable
fun WinterLayer(enabled: Boolean, bottomInset: Dp, modifier: Modifier = Modifier) {
    val season = remember { seasonOf(LocalDate.now()) }
    if (!enabled || season == Season.NONE) return
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val allowed = remember(resumed) { effectsAllowed(context) }
    if (!allowed) return

    val density = LocalDensity.current
    val sim = remember(density.density) { WinterSnow.sim(density.density) }
    // Videodan dönüş: savrulan kar yeniden dağıtılır ve yavaşça belirir
    val fade = remember {
        val returning = WinterSnow.blown
        if (returning) {
            WinterSnow.blown = false
            sim.respawnAll()
        }
        Animatable(if (returning) 0f else 1f)
    }
    LaunchedEffect(Unit) { if (fade.value < 1f) fade.animateTo(1f, tween((RETURN_MS / MainActivity.slowMo).toInt())) }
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
    val insetPx = with(density) { bottomInset.toPx() }
    // Kendi katmanı: her karede yalnız kar yeniden çizilir, arkadaki ana ekran listesi değil
    Canvas(modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) {
        frame // her karede yeniden çiz
        sim.resize(size, size.height - insetPx)
        sim.draw(this)
    }
}

/**
 * Ana ekrandan videoya geçerken oynatıcının üstünde [LEAVE_MS] boyunca: kar ve yığın son dokunulan
 * noktadan rüzgâr çarpmış gibi dışa savrulup kaybolur. Video arkada beklemeden açılır.
 */
@Composable
fun SnowLeave() {
    val sim = WinterSnow.current() ?: return
    // Sadece ana ekranda kar yağarken açılan videoda; ör. Listeler sekmesinden açılanda yok
    val fresh = remember { WinterSnow.showing }
    if (!fresh) return
    val context = LocalContext.current
    if (!remember { effectsAllowed(context) }) return
    val tap = remember { WinterSnow.lastTap }
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        WinterSnow.blown = true
        val start = withFrameNanos { it }
        while (progress < 1f) {
            // Debug sürümde --ef slow_mo 0.1 ile 10 kat yavaş (ekran görüntüsüyle bakmak için)
            withFrameNanos { now -> progress = ((now - start) / 1e6f / (LEAVE_MS / MainActivity.slowMo)).coerceAtMost(1f) }
        }
    }
    if (progress >= 1f) return
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val from = if (tap.isSpecified) tap else Offset(size.width / 2f, size.height / 2f)
        sim.drawLeave(this, progress, from)
    }
}

/** Kar, yığın, araç ve konfetinin bütün durumu; karede yeni nesne oluşturmaz */
internal class WinterSim(private val dp: Float) {
    private val rnd = Random(System.nanoTime())
    private var width = 0f
    private var ground = 0f

    private val fx = FloatArray(FLAKES)
    private val fy = FloatArray(FLAKES)
    private val fr = FloatArray(FLAKES)
    private val fv = FloatArray(FLAKES)
    private val fp = FloatArray(FLAKES)

    private val pile = SnowPile(COLUMNS, 20f * dp)
    private val pilePath = Path()

    private var plowX = Float.NaN
    private var collected = 0f
    private var sincePlow = 0f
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

    fun resize(size: Size, groundY: Float) {
        if (size.width == width && groundY == ground) return
        val first = width == 0f
        width = size.width
        ground = groundY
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
        fy[i] = if (randomY) rnd.nextFloat() * ground else -8f * dp
        fr[i] = (1.5f + rnd.nextFloat() * 2.5f) * dp
        fv[i] = (35f + rnd.nextFloat() * 45f) * dp
        fp[i] = rnd.nextFloat() * 2f * PI.toFloat()
    }

    /** Taneleri ekrana yeniden dağıtır (savrulduktan sonra dönüşte) */
    fun respawnAll() {
        if (width == 0f) return
        for (i in 0 until FLAKES) spawn(i, randomY = true)
    }

    /** [p] 0..1: taneler ve yığın [from] noktasından dışa savrulurken söner (araç çizilmez) */
    fun drawLeave(scope: DrawScope, p: Float, from: Offset) = with(scope) {
        if (width == 0f) return@with
        val e = p * p
        val fadeOut = 1f - p
        val reach = 700f * dp
        for (i in 0 until FLAKES) {
            val dx = fx[i] - from.x
            val dy = fy[i] - from.y
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            // Yakındakiler daha sert savrulur
            val push = e * 560f * dp * (1.25f - min(d, reach) / reach * 0.6f)
            drawCircle(
                Makara.Cream.copy(alpha = (0.55f + 0.1f * (fr[i] / dp - 1.5f)) * fadeOut),
                fr[i],
                Offset(fx[i] + dx / d * push, fy[i] + dy / d * push),
            )
        }
        // Yığın sütun sütun parçalanıp uçar
        val step = width / COLUMNS
        val pileColor = Makara.Cream.copy(alpha = 0.92f * fadeOut)
        for (c in 0 until COLUMNS) {
            val h = pile.heightAt(c)
            if (h < 0.5f) continue
            val cx = (c + 0.5f) * step
            val cy = ground - h / 2f
            val dx = cx - from.x
            val dy = cy - from.y
            val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            val push = e * 420f * dp
            drawRect(pileColor, topLeft = Offset(cx - step / 2f + dx / d * push, cy - h / 2f + dy / d * push), size = Size(step + 0.5f, h))
        }
    }

    private fun colOf(x: Float): Int = ((x / width) * COLUMNS).toInt().coerceIn(0, COLUMNS - 1)

    fun step(dt: Float) {
        if (width == 0f || dt == 0f) return
        time += dt
        for (i in 0 until FLAKES) {
            fy[i] += fv[i] * dt
            fx[i] += sin(time * 1.3f + fp[i]) * 12f * dp * dt
            val col = colOf(fx[i])
            if (fy[i] >= ground - pile.heightAt(col)) {
                pile.land(col, fr[i] * 0.35f)
                spawn(i, randomY = false)
            }
        }
        sincePlow += dt
        if (plowX.isNaN()) {
            val mean = (0 until COLUMNS).sumOf { pile.heightAt(it).toDouble() } / COLUMNS
            if (pile.full || (sincePlow > PLOW_EVERY_SECONDS && mean > pile.maxHeight * 0.3f)) {
                plowX = -PLOW_W * dp
                collected = 0f
            }
        } else {
            plowX += (width + 2 * PLOW_W * dp) / PLOW_SECONDS * dt
            val front = plowX + BLADE_X * dp
            if (front > 0f) collected += pile.plow(0, colOf(front) + 1)
            if (plowX > width + PLOW_W * dp) {
                plowX = Float.NaN
                sincePlow = 0f
            }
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

    fun draw(scope: DrawScope) = with(scope) {
        val snow = Makara.Cream
        for (i in 0 until FLAKES) {
            drawCircle(snow.copy(alpha = 0.55f + 0.1f * (fr[i] / dp - 1.5f)), fr[i], Offset(fx[i], fy[i]))
        }
        // Yığın: sütun tepelerinden geçen yumuşak bir çizgi, altı dolu
        pilePath.reset()
        val step = width / COLUMNS
        pilePath.moveTo(0f, ground)
        pilePath.lineTo(0f, ground - pile.heightAt(0))
        for (c in 0 until COLUMNS) pilePath.lineTo((c + 0.5f) * step, ground - pile.heightAt(c))
        pilePath.lineTo(width, ground - pile.heightAt(COLUMNS - 1))
        pilePath.lineTo(width, ground)
        pilePath.close()
        drawPath(pilePath, snow.copy(alpha = 0.92f))

        if (!plowX.isNaN()) drawPlow(plowX, ground, (collected / (40f * dp)).coerceIn(0f, 1f))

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

    /** Küçük küreme aracı: kehribar gövde, krem kabin camı, önde krem bıçak, önünde toplanan kar */
    private fun DrawScope.drawPlow(x: Float, groundY: Float, load: Float) {
        val u = dp
        val base = groundY - 5f * u
        // Bıçağın önünde toplanan kar tümseği
        if (load > 0f) {
            val w = (10f + 14f * load) * u
            val h = (6f + 12f * load) * u
            // Zemine oturan yarım tümsek (oval yarısı yerin altında kalır)
            drawOval(Makara.Cream, topLeft = Offset(x + 37f * u, groundY - h), size = Size(w, h * 2f))
        }
        // Gövde ve kabin
        drawRoundRect(Makara.Amber, topLeft = Offset(x, base - 14f * u), size = Size(30f * u, 11f * u), cornerRadius = CornerRadius(2f * u))
        drawRoundRect(Makara.Amber, topLeft = Offset(x + 4f * u, base - 24f * u), size = Size(15f * u, 11f * u), cornerRadius = CornerRadius(2f * u))
        drawRoundRect(Makara.CreamSoft, topLeft = Offset(x + 7f * u, base - 22f * u), size = Size(9f * u, 6f * u), cornerRadius = CornerRadius(1f * u))
        // Tepe lambası
        drawCircle(Makara.Cream, 1.6f * u, Offset(x + 11.5f * u, base - 25.5f * u))
        // Bıçak kolu ve bıçak
        drawRect(Makara.CreamSoft, topLeft = Offset(x + 29f * u, base - 9f * u), size = Size(7f * u, 2.5f * u))
        drawRoundRect(Makara.Cream, topLeft = Offset(x + 35f * u, base - 15f * u), size = Size(4.5f * u, 20f * u), cornerRadius = CornerRadius(1.5f * u))
        // Tekerlekler
        wheel(x + 7f * u, base, u)
        wheel(x + 23f * u, base, u)
    }

    private fun DrawScope.wheel(wx: Float, wy: Float, u: Float) {
        drawCircle(Tire, 5f * u, Offset(wx, wy))
        drawCircle(Makara.CreamSoft, 1.8f * u, Offset(wx, wy))
    }

    companion object {
        /** Aracın genişliği ve bıçağın aracın solundan uzaklığı (dp) */
        const val PLOW_W = 50f
        const val BLADE_X = 39f
    }
}
