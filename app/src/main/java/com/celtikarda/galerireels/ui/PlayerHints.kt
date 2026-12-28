package com.celtikarda.galerireels.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.celtikarda.galerireels.PlayerHint
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.str
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** Video başlayınca ipucu hemen üstüne binmesin */
private const val HINT_WAIT_MS = 900L
/** Bu kadar görünen ipucu okunmuş sayılır, sonraki videoda sıradaki gelir */
private const val HINT_READ_MS = 2500L
private const val HINT_REST_MS = 4500L

/**
 * İlk videolardaki hareket ipuçları: videoda en çok bir tane, yapılınca ya da birkaç saniyede kaybolur.
 * Dokunuşu tutmaz, altındaki video kaydırılmaya ve dokunulmaya devam eder.
 */
@Composable
internal fun BoxScope.PlayerHints(
    item: VideoItem?,
    /** Menü, kilit, küçük pencere gibi ipucunun araya girmemesi gereken bir şey yok */
    allowed: Boolean,
    scrolling: () -> Boolean,
    /** Videoda çıkacak ipucu; ikinci değer: bu oturumda kaydırıldı mı (kaydıran, kaydırma ipucunu görmez) */
    pick: (VideoItem, Boolean) -> PlayerHint?,
    /** İpucunun anlattığı hareket bu videoda yapıldı mı */
    done: (PlayerHint, VideoItem) -> Boolean,
    onSeen: (PlayerHint) -> Unit,
) {
    // Video değişince yeniden seçilir; "görüldü" kaydı ekrandakini değiştirmez
    val firstId = remember { item?.id }
    val swiped = item != null && item.id != firstId
    val hint = remember(item?.id) { item?.let { pick(it, swiped) } }
    var showing by remember(item?.id) { mutableStateOf(false) }
    // Yapılan ya da sönen ipucu bu videoda geri gelmez (menü açılıp kapanınca, basılı tutma bitince)
    var over by remember(item?.id) { mutableStateOf(false) }
    val finished = hint != null && item != null && done(hint, item)
    LaunchedEffect(item?.id, allowed, finished) {
        if (swiped) onSeen(PlayerHint.SWIPE)
        if (hint == null) return@LaunchedEffect
        if (finished) {
            onSeen(hint)
            showing = false
            over = true
        }
        if (over || !allowed) return@LaunchedEffect
        delay(HINT_WAIT_MS)
        showing = true
        delay(HINT_READ_MS)
        onSeen(hint)
        delay(HINT_REST_MS)
        showing = false
        over = true
    }
    // Kapanırken de çizilsin diye son ipucu tutulur
    var last by remember { mutableStateOf(hint) }
    if (hint != null) last = hint
    AnimatedVisibility(
        visible = showing && allowed && !scrolling(),
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(140)),
        modifier = Modifier.align(
            when (last) {
                PlayerHint.SPEED -> BiasAlignment(1f, -0.25f)
                PlayerHint.LIKE -> Alignment.Center
                else -> BiasAlignment(0f, 0.3f)
            },
        ),
    ) {
        when (last) {
            PlayerHint.SWIPE -> SwipeHint()
            PlayerHint.LIKE -> LikeHint()
            PlayerHint.SPEED -> SpeedHint()
            null -> Unit
        }
    }
}

/** Hareketi iki kez gösterir, sonra durur (0 ve 1 aynı duruş); hafif modda hiç oynamaz */
@Composable
private fun rememberDemo(durationMs: Int): () -> Float {
    val light = rememberLightMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(light) {
        if (light) return@LaunchedEffect
        repeat(2) {
            delay(250)
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
        }
    }
    return { progress.value }
}

@Composable
private fun HintText(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        str(text),
        style = MakaraType.Title,
        color = Makara.Cream,
        textAlign = TextAlign.Center,
        modifier = modifier
            .background(Makara.Black.copy(alpha = 0.72f), RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

/** Parmak izi yukarı kayar, soluklaşıp yerine döner */
@Composable
private fun SwipeHint() {
    val demo = rememberDemo(1300)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.size(width = 72.dp, height = 132.dp)) {
            val x = size.width / 2
            val radius = 17.dp.toPx()
            val top = 5.dp.toPx()
            val stroke = 3.dp.toPx()
            // Ok videonun üstünde de seçilsin diye arkasında koyu izi var
            for ((color, width) in listOf(Makara.Black.copy(alpha = 0.5f) to stroke * 2.4f, Makara.Amber to stroke)) {
                drawLine(color, Offset(x, size.height - radius * 2), Offset(x, top), width, StrokeCap.Round)
                drawLine(color, Offset(x - 11.dp.toPx(), top + 11.dp.toPx()), Offset(x, top), width, StrokeCap.Round)
                drawLine(color, Offset(x + 11.dp.toPx(), top + 11.dp.toPx()), Offset(x, top), width, StrokeCap.Round)
            }
            val p = demo()
            val up = MakaraEase.transform((p / 0.6f).coerceIn(0f, 1f))
            val back = ((p - 0.7f) / 0.3f).coerceIn(0f, 1f)
            val travel = size.height - radius * 2 - top
            val y = size.height - radius - travel * up * (1 - back)
            val fade = if (p < 0.6f) 1f else 0.35f + 0.65f * back
            drawCircle(Makara.Black.copy(alpha = 0.35f * fade), radius + 3.dp.toPx(), Offset(x, y))
            drawCircle(Makara.Amber.copy(alpha = fade), radius, Offset(x, y))
        }
        HintText(R.string.hint_swipe)
    }
}

/** İki kısa basış */
@Composable
private fun LikeHint() {
    val demo = rememberDemo(900)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(84.dp).border(2.dp, Makara.Amber.copy(alpha = 0.7f), CircleShape).background(Makara.Black.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        // İlk %60'ta iki basış, kalanı bekleme
                        val t = (demo() / 0.6f).coerceIn(0f, 1f)
                        val press = 1f - 0.2f * sin(t * 2 * PI).toFloat().let { it * it }
                        scaleX = press
                        scaleY = press
                    }
                    .background(Makara.Amber, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_heart_filled), contentDescription = null, tint = Makara.OnAmber, modifier = Modifier.size(28.dp))
            }
        }
        HintText(R.string.hint_like)
    }
}

/** Sağ kenarda bir basılı tutuş; yazı solunda */
@Composable
private fun SpeedHint() {
    val demo = rememberDemo(1500)
    Row(
        Modifier.padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HintText(R.string.hint_speed, Modifier.widthIn(max = 220.dp))
        Box(
            Modifier.size(76.dp).border(2.dp, Makara.Amber.copy(alpha = 0.7f), CircleShape).background(Makara.Black.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        val p = demo()
                        val down = MakaraEase.transform((p / 0.2f).coerceIn(0f, 1f))
                        val up = MakaraEase.transform(((p - 0.8f) / 0.2f).coerceIn(0f, 1f))
                        val press = 1f - 0.2f * down * (1 - up)
                        scaleX = press
                        scaleY = press
                    }
                    .background(Makara.Amber, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("2×", style = MakaraType.Counter, color = Makara.OnAmber)
            }
        }
    }
}
