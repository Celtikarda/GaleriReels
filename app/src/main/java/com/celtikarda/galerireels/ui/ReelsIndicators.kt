package com.celtikarda.galerireels.ui
import kotlin.math.abs
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.LinearEasing

import com.celtikarda.galerireels.str
import com.celtikarda.galerireels.MainActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.Canvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celtikarda.galerireels.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Çift dokunulan yerde büyüyüp kaybolan kalp */
@Composable
internal fun HeartBurst(position: Offset) {
    val scale = remember { Animatable(0f) }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        delay(200)
        alpha.animateTo(0f, tween(250))
    }
    val half = with(LocalDensity.current) { 50.dp.toPx() }
    Icon(
        painterResource(R.drawable.ic_heart_filled),
        contentDescription = null,
        tint = Makara.Amber,
        modifier = Modifier
            .offset { IntOffset((position.x - half).roundToInt(), (position.y - half).roundToInt()) }
            .size(100.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
                rotationZ = -10f
            },
    )
}

/**
 * Ses tuşlarına basınca sağ kenardan kayarak gelen dikey çubuk. [level] 0..2: alt yarısı krem
 * (telefonun sesi, %0..%100), üst yarısı kehribar (yükseltme, %100..%200); dolgu su gibi akar.
 * Her basışta yüzde yazısı yukarı/aşağı kayarak değişir ve hafifçe zıplar; %200'de çerçeve
 * kehribar parlar. Tuşa basılmayınca, telefon kıpırdamayınca ve su durulunca kaybolur.
 */
@Composable
internal fun BoostKeyIndicator(level: Float, tick: Int, modifier: Modifier) {
    var visible by remember { mutableStateOf(false) }
    val pulse = remember { Animatable(1f) }
    val slosh = remember { Slosh() }
    var frame by remember { mutableLongStateOf(0L) }
    var lastKick by remember { mutableLongStateOf(0L) }
    val context = LocalContext.current
    val view = LocalView.current
    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        lastKick = System.nanoTime()
        // Gizliyken açılınca boştan değil, basıştan önceki seviyeden biraz dökülerek başlar
        if (!visible) slosh.level = (level - 0.07f).coerceAtLeast(0f)
        slosh.pour(level)
        visible = true
    }
    // Çubuk ekrandayken sensörler dinlenir ve sıvı her karede adımlanır. Son tuşa basıştan
    // 1.8 sn sonra sıvı durulunca, durulmazsa (yürürken telefon hep sallanır) en geç 2.6 sn sonra
    // çubuk kaybolur; telefonun hareketi çubuğu ekranda tutmaz
    // Sadece debug testleri (MainActivity.fakeFlip / slowMo); release'de ikisi de kapalı
    val slowMo = MainActivity.slowMo
    var simTime by remember { mutableFloatStateOf(0f) }
    DisposableEffect(visible) {
        val stop = if (visible) {
            listenGravity(
                context,
                { view.display?.rotation ?: 0 },
                onShake = { side, along -> slosh.onShake(side, along) },
            ) { x, y ->
                if (MainActivity.fakeFlip) {
                    // Masada yatan telefonda da çalışsın: önce dik, 0,3 sn sonra ters
                    slosh.onGravity(0f, if (simTime > 0.3f) -9.8f else 9.8f, System.nanoTime())
                } else {
                    slosh.onGravity(x, y, System.nanoTime())
                }
            }
        } else ({})
        onDispose { stop() }
    }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        var last = 0L
        simTime = 0f
        while (true) {
            val now = withFrameNanos { it }
            if (last != 0L) {
                val dt = (now - last) / 1e9f * slowMo
                slosh.step(dt)
                simTime += dt
            }
            last = now
            frame = now
            val quiet = System.nanoTime() - lastKick
            if (slowMo < 1f) {
                if (quiet > 30_000_000_000L) { visible = false; break } else continue
            }
            if (quiet > 2_600_000_000L || (quiet > 1_800_000_000L && slosh.settled)) {
                visible = false
                break
            }
        }
    }
    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        pulse.snapTo(1.22f)
        pulse.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 600f))
    }
    val glow by animateFloatAsState(if (level >= 1.995f) 1f else 0f, tween(260), label = "boostGlow")
    val percent = (level * 100).roundToInt()
    val accent = if (percent > 100) Makara.Amber else Makara.Cream
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.padding(end = 18.dp),
        enter = slideInHorizontally(spring(dampingRatio = 0.7f, stiffness = 500f)) { it * 2 } + fadeIn(),
        exit = slideOutHorizontally(tween(260)) { it * 2 } + fadeOut(tween(260)),
    ) {
        val shape = RoundedCornerShape(30.dp)
        Column(
            Modifier
                .graphicsLayer {
                    val s = 1f + (pulse.value - 1f) * 0.25f
                    scaleX = s
                    scaleY = s
                }
                .border(2.dp, Makara.Amber.copy(alpha = 0.9f * glow), shape)
                .clip(shape)
                .background(Makara.Black.copy(alpha = 0.72f))
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                targetState = percent,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                    } else {
                        (slideInVertically { -it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut())
                    }
                },
                label = "boostPercent",
            ) { value ->
                Text(
                    str(R.string.percent, value),
                    color = if (value > 100) Makara.Amber else Makara.Cream,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    // Sabit genişlik: %80 → %200 arasında kutu daralıp genişlemesin
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .width(54.dp)
                        .graphicsLayer {
                            scaleX = pulse.value
                            scaleY = pulse.value
                        },
                )
            }
            Spacer(Modifier.height(12.dp))
            // Su gibi akan dolgu: krem %100 yerçekimi tarafında, kehribar yükseltme onun üstünde
            val boostBrush = remember { Brush.verticalGradient(listOf(Makara.Amber, Makara.Amber)) }
            Canvas(Modifier.width(22.dp).height(170.dp)) {
                frame // her karede yeniden çiz
                drawLiquid(slosh, Makara.Cream, boostBrush, Makara.Cream.copy(alpha = 0.18f))
            }
            Spacer(Modifier.height(12.dp))
            Icon(
                painterResource(if (percent == 0) R.drawable.ic_volume_off else R.drawable.ic_volume_on),
                contentDescription = str(R.string.volume),
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Parlaklık / ses ayarlanırken ekranın ortasında simge, çubuk ve yüzde. Ses için [level] 1'in
 * üstündeyse yükseltme bölgesi: çubuk dolu kalır, üstüne kehribar yükseltme kısmı biner.
 */
@Composable
internal fun AdjustIndicator(brightness: Boolean, level: Float, modifier: Modifier) {
    val boosting = !brightness && level > 1f
    val accent = if (boosting) Makara.Amber else Makara.Cream
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Makara.Black.copy(alpha = 0.65f))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(
                when {
                    brightness -> R.drawable.ic_brightness
                    level <= 0f -> R.drawable.ic_volume_off
                    else -> R.drawable.ic_volume_on
                }
            ),
            contentDescription = str(if (brightness) R.string.brightness else R.string.volume),
            tint = accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .width(140.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(Makara.Cream.copy(alpha = 0.25f))
        ) {
            Box(Modifier.fillMaxWidth(level.coerceIn(0f, 1f)).fillMaxHeight().background(Makara.Cream))
            if (boosting) {
                Box(Modifier.fillMaxWidth((level - 1f).coerceIn(0f, 1f)).fillMaxHeight().background(Makara.Amber))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            str(R.string.percent, (level * 100).roundToInt()),
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(44.dp),
        )
    }
}

/**
 * Ekran kilidi: bütün dokunuşları yutar. Dokununca (ya da geri tuşunda) kilit düğmesi birkaç
 * saniye görünür; ona dokununca kilit açılır.
 */
@Composable
internal fun LockOverlay(hintTick: Int, onUnlock: () -> Unit, onShowHint: () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(hintTick) {
        visible = true
        delay(2500)
        visible = false
    }
    val showHint by rememberUpdatedState(onShowHint)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    showHint()
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(16.dp),
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Makara.Black.copy(alpha = 0.65f))
                    .clickable(onClick = onUnlock)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_lock_open), contentDescription = str(R.string.unlock), tint = Makara.Cream, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(str(R.string.tap_to_unlock), color = Makara.Cream, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Durdurulmuş videoda bir kare geri / ileri */
@Composable
internal fun FrameStepButtons(onStep: (forward: Boolean) -> Unit, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(false to "‹ " + str(R.string.one_frame), true to str(R.string.one_frame) + " ›").forEach { (forward, label) ->
            Text(
                label,
                color = Makara.Cream,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Makara.Black.copy(alpha = 0.5f))
                    .clickable { onStep(forward) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Yatay tam ekranda kenara çift dokununca: o kenardan yayılan yarım koyu parlama, içinde sırayla
 * yanan üç ok ve biriken saniye (art arda dokundukça 10, 20, 30). Son dokunuştan sonra solar.
 */
@Composable
internal fun SeekBurst(seconds: Int, forward: Boolean, modifier: Modifier) {
    val alpha = remember { Animatable(1f) }
    val spread = remember { Animatable(0.85f) }
    val phase = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { spread.animateTo(1f, tween(300)) }
        launch { phase.animateTo(1f, tween(650, easing = LinearEasing)) }
        delay(600)
        alpha.animateTo(0f, tween(250))
    }
    Box(
        modifier
            .graphicsLayer { this.alpha = alpha.value }
            .drawBehind {
                val cx = if (forward) size.width else 0f
                val rx = size.width * spread.value
                val ry = size.height * 0.62f * spread.value
                drawOval(
                    Makara.Black.copy(alpha = 0.3f),
                    topLeft = Offset(cx - rx, size.height / 2f - ry),
                    size = Size(rx * 2f, ry * 2f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SeekChevrons(forward = forward, phase = { phase.value }, modifier = Modifier.size(width = 54.dp, height = 22.dp))
            Spacer(Modifier.height(6.dp))
            Text(str(R.string.seconds_short, seconds), style = MakaraType.Counter.copy(fontSize = 24.sp), color = Makara.Cream)
        }
    }
}

/**
 * Üç ok (ileri ›››, geri ‹‹‹). [phase] 0→1 ilerledikçe oklar sırayla kehribar yanıp kreme döner;
 * null ise hepsi sabit kehribar (2× rozetinde).
 */
@Composable
internal fun SeekChevrons(forward: Boolean, phase: (() -> Float)?, modifier: Modifier, count: Int = 3) {
    Canvas(modifier) {
        val stroke = 2.6.dp.toPx()
        val w = size.width / count
        val h = size.height
        val p = phase?.invoke()
        for (i in 0 until count) {
            // İleride soldan sağa, geride sağdan sola yanar
            val order = if (forward) i else count - 1 - i
            val glow = if (p == null) 1f else (1f - abs(p * (count + 1) - order - 0.5f)).coerceIn(0f, 1f)
            val color = lerp(Makara.Cream.copy(alpha = 0.55f), Makara.Amber, glow)
            val left = i * w + w * 0.25f
            val right = left + w * 0.5f
            val tip = if (forward) right else left
            val back = if (forward) left else right
            drawLine(color, Offset(back, h * 0.15f), Offset(tip, h / 2f), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(tip, h / 2f), Offset(back, h * 0.85f), stroke, cap = StrokeCap.Round)
        }
    }
}
