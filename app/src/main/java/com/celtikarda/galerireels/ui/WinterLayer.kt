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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.withFrameNanos
import com.celtikarda.galerireels.MainActivity
import com.celtikarda.galerireels.Season
import com.celtikarda.galerireels.SnowCap
import com.celtikarda.galerireels.StatsStore
import com.celtikarda.galerireels.seasonOf
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val FLAKES = 36
private const val CONFETTI = 70
/** Kartın üstündeki karın en kalın yeri ve sütun genişliği (dp) */
private const val CAP_DP = 10.5f
private const val CAP_COLUMN_DP = 4f
/** Bir kartın tepesine değen tanenin konma olasılığı; gerisi alttaki kartlara yağmaya devam eder */
private const val LAND_CHANCE = 0.45f
private const val KEY_CONFETTI_DAY = "confetti_day"
/** Videoya geçişte karın savrulup kaybolma süresi */
private const val LEAVE_MS = 400f
/** Ana ekrana dönüşte karın yeniden belirme süresi */
private const val RETURN_MS = 700

/**
 * Kar uygulama boyunca tek: ana ekran kapanıp açılınca kartlardaki kar sıfırlanmasın, videoya geçerken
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
    /** Kartlardaki karın görünürlüğü: 0 = çizilmez (mevsim dışı, ayar kapalı, ana ekran kapalı) */
    var capAlpha by mutableFloatStateOf(0f)

    private val spots = HashMap<String, SnowSpot>()
    /** Şu an ekranda olan (bellekte duran) kartlar */
    val active = ArrayList<SnowSpot>()

    fun spot(key: String): SnowSpot = spots.getOrPut(key) { SnowSpot(key) }

    /** Savrulan kartlar dönüşte ince karla başlar */
    fun resetCaps() = spots.values.forEach { it.reset() }

    fun sim(density: Float): WinterSim =
        sim?.takeIf { simDensity == density } ?: WinterSim(density).also { sim = it; simDensity = density }

    fun current(): WinterSim? = sim
}

/** Karın alt kenarındaki hafif gölge */
private val SnowShade = Color(0xFFC3BDBB)

/** Bir kartın üstündeki kar ve kartın ekrandaki yeri */
internal class SnowSpot(private val key: String) {
    var coords: LayoutCoordinates? = null
    var cap: SnowCap? = null
        private set
    /** Kartın son bilinen yeri (ekran koordinatı), her karede [locate] ile tazelenir */
    var x = 0f
    var y = 0f
    var width = 0f
    private var version by mutableIntStateOf(0)
    private var drawnVersion = -1
    private val path = Path()
    private var shade: Brush = SolidColor(Makara.Cream)

    fun locate(): Boolean {
        val c = coords?.takeIf { it.isAttached } ?: return false
        val p = c.positionInRoot()
        x = p.x
        y = p.y
        width = c.size.width.toFloat()
        return cap != null
    }

    fun land(col: Int, amount: Float) {
        cap?.land(col, amount)
        version++
    }

    fun reset() {
        cap?.reset()
        version++
    }

    /** Kartın üst kenarına oturan kar; kartın kendi çiziminde, kaydırırken yeniden çizilmez */
    fun draw(scope: DrawScope) = with(scope) {
        val dp = density
        val columns = (size.width / (CAP_COLUMN_DP * dp)).roundToInt().coerceAtLeast(6)
        val snow = cap?.takeIf { it.columns == columns && it.maxHeight == CAP_DP * dp }
            ?: SnowCap(key.hashCode(), columns, CAP_DP * dp).also { cap = it; drawnVersion = -1 }
        if (drawnVersion != version) {
            drawnVersion = version
            build(snow, size.width, dp)
        }
        drawPath(path, shade)
    }

    private fun build(snow: SnowCap, w: Float, dp: Float) {
        shade = Brush.verticalGradient(
            0.45f to Makara.Cream,
            1f to SnowShade,
            startY = -snow.maxHeight,
            endY = snow.maxHeight * 0.6f,
        )
        val step = w / snow.columns
        // Uçlar kartın yuvarlak köşesine oturur
        val endX = 2f * dp
        val endY = 2.2f * dp
        path.reset()
        path.moveTo(endX, endY)
        // Tepe: sütunların ortasından geçen yumuşak eğri
        var px = endX - 1.5f * dp
        var py = 0.5f * dp
        for (c in 0 until snow.columns) {
            val nx = (c + 0.5f) * step
            val ny = -snow.heightAt(c)
            path.quadraticTo(px, py, (px + nx) / 2f, (py + ny) / 2f)
            px = nx
            py = ny
        }
        path.quadraticTo(px, py, (px + w) / 2f, (py + 0.5f * dp) / 2f)
        path.quadraticTo(w - endX + 1.5f * dp, 0.5f * dp, w - endX, endY)
        // Alt kenar: yer yer kartın üstüne yuvarlak uçlar sarkar
        px = w - endX
        py = endY
        for (c in snow.columns - 1 downTo 0) {
            val nx = (c + 0.5f) * step
            if (nx > w - endX || nx < endX) continue
            val ny = 1.2f * dp + snow.dripAt(c)
            path.quadraticTo(px, py, (px + nx) / 2f, (py + ny) / 2f)
            px = nx
            py = ny
        }
        path.quadraticTo(px, py, endX, endY)
        path.close()
    }
}

/**
 * Kartın üst kenarında kar ([key] kartı tanır: kar kart ekrandan çıkıp dönünce de aynı kalır).
 * Kırpmadan (`clip`) önce eklenmeli, kar kartın biraz üstüne taşar. Kış değilse bir şey çizmez.
 */
@Composable
internal fun Modifier.snowCap(key: String): Modifier {
    val spot = remember(key) { WinterSnow.spot(key) }
    DisposableEffect(spot) {
        WinterSnow.active.add(spot)
        onDispose { WinterSnow.active.remove(spot) }
    }
    return this
        .onPlaced { spot.coords = it }
        .drawWithContent {
            drawContent()
            val alpha = WinterSnow.capAlpha
            if (alpha >= 1f) spot.draw(this)
            else if (alpha > 0f) {
                // Dönüşte kar kartın tepesinden kalınlaşarak belirir
                scale(1f, alpha, pivot = Offset.Zero) { spot.draw(this) }
            }
        }
}

private val ConfettiColors = listOf(Makara.Amber, Makara.Cream, Makara.CreamSoft, Color(0xFFE07A3F), Makara.Muted)

/** Animasyonlar kapalıysa ya da pil tasarrufu açıksa efekt çizilmez */
private fun effectsAllowed(context: Context): Boolean {
    val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val power = context.getSystemService(PowerManager::class.java)
    return scale > 0f && power?.isPowerSaveMode != true
}

/**
 * Ana ekranda kış: kar yağar, bir kısmı kartların tepesine konar ([snowCap]). 31 Aralık ve
 * 1 Ocak'ta günde bir kez konfeti. Dokunuşları almaz (pointer girdisi yok), sadece çizer.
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
    // Videodan dönüş: savrulan kar yeniden dağıtılır ve yavaşça belirir
    val fade = remember {
        val returning = WinterSnow.blown
        if (returning) {
            WinterSnow.blown = false
            sim.respawnAll()
            WinterSnow.resetCaps()
        }
        Animatable(if (returning) 0f else 1f)
    }
    LaunchedEffect(Unit) { if (fade.value < 1f) fade.animateTo(1f, tween((RETURN_MS / MainActivity.slowMo).toInt())) { WinterSnow.capAlpha = value } }
    DisposableEffect(Unit) {
        WinterSnow.showing = true
        WinterSnow.capAlpha = fade.value
        onDispose {
            WinterSnow.showing = false
            WinterSnow.capAlpha = 0f
        }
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
    Canvas(modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) {
        frame // her karede yeniden çiz
        sim.resize(size)
        sim.draw(this)
    }
}

/**
 * Ana ekrandan videoya geçerken oynatıcının üstünde [LEAVE_MS] boyunca: taneler ve kartlardaki kar son dokunulan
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
    // Ana ekranın kartları birazdan kalkacak, yerleri şimdiden alınır
    val caps = remember { WinterSnow.active.filter { it.cap != null } }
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
        sim.drawLeave(this, progress, from, caps)
    }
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

    /** Taneleri ekrana yeniden dağıtır (savrulduktan sonra dönüşte) */
    fun respawnAll() {
        if (width == 0f) return
        for (i in 0 until FLAKES) spawn(i, randomY = true)
    }

    /** [p] 0..1: taneler ve [caps] kartlarındaki kar [from] noktasından dışa savrulurken söner */
    fun drawLeave(scope: DrawScope, p: Float, from: Offset, caps: List<SnowSpot>) = with(scope) {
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
        // Kartlardaki kar topak topak uçar
        val capColor = Makara.Cream.copy(alpha = 0.95f * fadeOut)
        for (k in caps.indices) {
            val spot = caps[k]
            val cap = spot.cap ?: continue
            if (spot.y < -20f * dp || spot.y > height) continue
            val step = spot.width / cap.columns
            for (c in 0 until cap.columns) {
                val h = cap.heightAt(c)
                val px = spot.x + (c + 0.5f) * step
                val py = spot.y - h / 2f
                val dx = px - from.x
                val dy = py - from.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                // Her topağın hızı farklı (c ve k'ye bağlı, karelerde değişmez), yoksa şerit halinde uçar
                val wave = sin(c * 12.99f + k * 78.23f) * 437.58f
                val push = e * (260f + 460f * (wave - floor(wave))) * dp
                drawCircle(capColor, (h * 0.75f).coerceAtLeast(1.5f * dp), Offset(px + dx / d * push, py + dy / d * push))
            }
        }
    }

    /** Tane bu karede bir kartın tepesinden geçtiyse ve konduysa true */
    private fun landsOnCard(i: Int, fromY: Float): Boolean {
        val active = WinterSnow.active
        for (k in active.indices) {
            val spot = active[k]
            val cap = spot.cap ?: continue
            if (fx[i] < spot.x || fx[i] >= spot.x + spot.width) continue
            val col = ((fx[i] - spot.x) / spot.width * cap.columns).toInt().coerceIn(0, cap.columns - 1)
            val top = spot.y - cap.heightAt(col)
            if (fromY < top && fy[i] >= top && rnd.nextFloat() < LAND_CHANCE) {
                spot.land(col, fr[i] * 0.45f)
                return true
            }
        }
        return false
    }

    fun step(dt: Float) {
        if (width == 0f || dt == 0f) return
        time += dt
        val active = WinterSnow.active
        for (k in active.indices) active[k].locate()
        for (i in 0 until FLAKES) {
            val fromY = fy[i]
            fy[i] += fv[i] * dt
            fx[i] += sin(time * 1.3f + fp[i]) * 12f * dp * dt
            if (fy[i] > height + 8f * dp || landsOnCard(i, fromY)) spawn(i, randomY = false)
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
