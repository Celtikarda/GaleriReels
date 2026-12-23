package com.celtikarda.galerireels.ui

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.celtikarda.galerireels.DecoderCheck
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.Strings
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import com.celtikarda.galerireels.ViewerType
import com.celtikarda.galerireels.YearPosterExport
import com.celtikarda.galerireels.YearRecap
import com.celtikarda.galerireels.str
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.TextStyle as DateTextStyle
import kotlin.math.roundToInt

/* Yıl özeti kartları. Görünüm: "2026 Özetin" tasarım tuvali (Arda onayladı, 12-16). */

private val Huge = TextStyle(fontFamily = MakaraFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 112.sp, lineHeight = 104.sp)
private val Big = TextStyle(fontFamily = MakaraFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 72.sp, lineHeight = 70.sp, letterSpacing = 0.02.em)
private val Lead = TextStyle(fontFamily = MakaraFonts.Body, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 24.sp)
private val StatLabel = TextStyle(fontFamily = MakaraFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp)

/** Kart iskeleti: üst çubuğun altından başlayan, kenarlarda 32 dp boşluklu sütun */
@Composable
private fun CardColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 32.dp, end = 32.dp, top = 72.dp, bottom = 32.dp),
        content = content,
    )
}

@Composable
private fun Kicker(text: String, color: Color = Makara.Amber) {
    Text(text.upper(), style = MakaraType.Overline, color = color)
}

@Composable
private fun Headline(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(text.upper(), style = MakaraType.DisplayLarge, color = Makara.Cream)
}

@Composable
private fun Note(text: String) {
    Text(text, style = MakaraType.BodySmall, color = Makara.Muted)
}

/** "12,4 GB" → ("12,4", "GB") */
private fun splitSize(bytes: Long): Pair<String, String> =
    formatSize(bytes).split(" ").let { it[0] to it.getOrElse(1) { "" } }

private fun monthName(month: YearMonth): String =
    month.month.getDisplayName(DateTextStyle.FULL_STANDALONE, Strings.locale).replaceFirstChar { it.titlecase(Strings.locale) }

private fun dayName(day: DayOfWeek): String =
    day.getDisplayName(DateTextStyle.FULL, Strings.locale).replaceFirstChar { it.titlecase(Strings.locale) }

// --- 1 · Açılış

@Composable
internal fun OpenCard(recap: YearRecap) {
    Box(Modifier.fillMaxSize()) {
        SidePerforations(Modifier.align(Alignment.CenterStart).padding(start = 6.dp))
        SidePerforations(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp))
        CardColumn {
            Kicker(str(R.string.year_recap_title, recap.year))
            Headline(str(R.string.yr_open_title))
            Spacer(Modifier.height(48.dp))
            Text(formatCount(recap.totalViews), style = Huge.copy(fontSize = 120.sp), color = Makara.Cream, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            Text(str(R.string.yr_views_label), style = StatLabel, color = Makara.CreamSoft)
            if (recap.cleanedBytes > 0) {
                Spacer(Modifier.height(32.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Makara.Outline))
                Spacer(Modifier.height(32.dp))
                val (num, unit) = splitSize(recap.cleanedBytes)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(num, style = Huge, color = Makara.Amber, maxLines = 1)
                    Spacer(Modifier.width(10.dp))
                    Text(unit, style = Big.copy(fontSize = 44.sp, lineHeight = 56.sp), color = Makara.Amber)
                }
                Spacer(Modifier.height(8.dp))
                Text(str(R.string.yr_freed_label), style = StatLabel, color = Makara.CreamSoft)
            }
            Spacer(Modifier.weight(1f))
            Note(str(R.string.yr_since_install))
        }
    }
}

@Composable
private fun SidePerforations(modifier: Modifier) {
    Column(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(60) { Box(Modifier.size(width = 8.dp, height = 6.dp).clip(RoundedCornerShape(2.dp)).background(Makara.SurfaceHigh)) }
    }
}

// --- 2 · Aylar

@Composable
internal fun MonthsCard(recap: YearRecap) {
    val months = recap.months
    val peak = recap.busiestMonth
    val values = months.map { it.second }
    val growing = values.zipWithNext().all { (a, b) -> b > a }
    val first = months.first()
    val peakViews = months.first { it.first == peak }.second
    CardColumn {
        Kicker(str(R.string.yr_months_kicker))
        Headline(if (growing) str(R.string.yr_months_growing) else str(R.string.yr_months_peak, monthName(peak!!)))
        if (peak != first.first && first.second > 0 && peakViews > first.second) {
            Spacer(Modifier.height(16.dp))
            val pct = ((peakViews - first.second) * 100f / first.second).roundToInt()
            Text(str(R.string.yr_months_more, monthName(peak!!), monthName(first.first), pct), style = Lead, color = Makara.CreamSoft)
        }
        val max = values.max().coerceAtLeast(1)
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(top = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(if (months.size > 6) 6.dp else 18.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            months.forEach { (month, views) ->
                val top = month == peak
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text(
                        formatCount(views),
                        style = MakaraType.Counter.copy(fontSize = if (months.size > 6) 14.sp else 26.sp),
                        color = if (top) Makara.Amber else Makara.CreamSoft,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.82f * views / max)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(if (top) Makara.Amber else Makara.SurfaceHigh)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        month.month.getDisplayName(DateTextStyle.SHORT_STANDALONE, Strings.locale).take(3).upper(),
                        style = MakaraType.Label,
                        color = if (top) Makara.Amber else Makara.Muted,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Note(str(R.string.yr_months_note))
    }
}

// --- 3 · En çok izlenen

@Composable
internal fun TopCard(recap: YearRecap, paused: Boolean, onHold: (Boolean) -> Unit, onOpen: (VideoItem) -> Unit) {
    val first = recap.top.first()
    Column(Modifier.fillMaxSize()) {
        // Video yazının üstünde kalan alana sığar: arkada tam ekran dönerken ortası yazının altında kalıyordu
        TopVideo(
            first.video,
            paused,
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 58.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 32.dp, end = 32.dp, top = 26.dp, bottom = 32.dp)
        ) {
            Kicker(str(R.string.yr_top_kicker))
            Spacer(Modifier.height(8.dp))
            val parts = str(R.string.yr_times, formatCount(first.views)).split(" ", limit = 2)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(parts[0], style = Huge.copy(fontSize = 88.sp, lineHeight = 84.sp), color = Makara.Amber)
                Spacer(Modifier.width(10.dp))
                Text(parts.getOrElse(1) { "" }, style = Big.copy(fontSize = 34.sp, lineHeight = 46.sp), color = Makara.Amber)
            }
            Spacer(Modifier.height(8.dp))
            val line = when {
                first.views >= 20 -> R.string.yr_top_heart
                first.views >= 5 -> R.string.yr_top_often
                else -> R.string.yr_top_some
            }
            Text(str(line), style = Lead.copy(fontSize = 16.sp, lineHeight = 22.sp), color = Makara.CreamSoft)
            val rest = recap.top.drop(1)
            if (rest.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                Kicker(str(R.string.yr_runners_up), Makara.Muted)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(4) { i ->
                        val ranked = rest.getOrNull(i)
                        Column(Modifier.weight(1f)) {
                            if (ranked != null) {
                                // Kare dokunmayı kendine alır; basılı tutunca kartı o da durdurur ve video açılmaz
                                val press = remember { MutableInteractionSource() }
                                val held by press.collectIsPressedAsState()
                                LaunchedEffect(held) { onHold(held) }
                                AsyncImage(
                                    model = VideoThumb(ranked.video.uri, 320),
                                    contentDescription = ranked.video.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(9f / 14f)
                                        .clip(MakaraShape.Default)
                                        .background(Makara.SurfaceHigh)
                                        .combinedClickable(
                                            interactionSource = press,
                                            indication = LocalIndication.current,
                                            hapticFeedbackEnabled = false,
                                            onLongClick = {},
                                            onClick = { onOpen(ranked.video) },
                                        ),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(str(R.string.yr_times_small, formatCount(ranked.views)), style = MakaraType.Counter.copy(fontSize = 18.sp), color = Makara.Cream)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Note(str(R.string.yr_tap_hint))
            }
        }
    }
}

/** En çok izlenen video kırpılmadan ve sessiz döner; ExoPlayer açamıyorsa küçük resmi yavaşça büyür */
@Composable
private fun TopVideo(video: VideoItem, paused: Boolean, modifier: Modifier = Modifier) {
    val canPlay = !video.isPhoto && DecoderCheck.decision(video.id) != true
    Box(modifier, contentAlignment = Alignment.Center) {
        if (canPlay) {
            val context = LocalContext.current
            var started by remember(video.id) { mutableStateOf(false) }
            // Galerideki boyut eksik ya da dönüklüğü yanlış olabilir: asıl oranı oynatıcı söyler
            var ratio by remember(video.id) { mutableFloatStateOf(video.aspectRatio) }
            val player = remember(video.id) {
                ExoPlayer.Builder(context).build().apply {
                    addListener(object : Player.Listener {
                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            if (videoSize.width > 0 && videoSize.height > 0) {
                                ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                            }
                        }

                        override fun onRenderedFirstFrame() { started = true }
                    })
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_ONE
                    setMediaItem(MediaItem.fromUri(video.uri))
                    prepare()
                }
            }
            DisposableEffect(player) { onDispose { player.release() } }
            LaunchedEffect(paused) { player.playWhenReady = !paused }
            // TextureView her kareyi pencereye yeniden çizdiriyordu, SD685'te karelerin yarısı takılıyordu
            AndroidView(
                factory = { ctx -> android.view.SurfaceView(ctx).also { player.setVideoSurfaceView(it) } },
                onRelease = { player.clearVideoSurfaceView(it) },
                modifier = if (ratio > 0f) Modifier.aspectRatio(ratio) else Modifier.fillMaxSize(),
            )
            // Video ilk kareyi verene kadar küçük resim üstte durur
            if (!started) {
                AsyncImage(
                    model = VideoThumb(video.uri, 1080, allowLarge = true),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().background(Makara.Black),
                )
            }
        } else {
            val zoom = remember(video.id) { Animatable(0.9f) }
            LaunchedEffect(video.id) { zoom.animateTo(1f, tween(6000, easing = LinearEasing)) }
            AsyncImage(
                model = VideoThumb(video.uri, 1080, allowLarge = true),
                contentDescription = video.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = zoom.value; scaleY = zoom.value },
            )
        }
    }
}

// --- 4 · Haftanın günleri

@Composable
internal fun DaysCard(recap: YearRecap) {
    val fav = recap.favoriteWeekday
    val views = recap.weekdayViews
    val favViews = views[fav.value - 1]
    val others = views.filterIndexed { i, _ -> i != fav.value - 1 }
    val avgOthers = others.average()
    CardColumn {
        Kicker(str(R.string.yr_days_kicker))
        Headline(str(R.string.yr_days_title, dayName(fav)))
        if (avgOthers > 0 && favViews > avgOthers) {
            Spacer(Modifier.height(16.dp))
            val pct = ((favViews - avgOthers) * 100 / avgOthers).roundToInt()
            Text(str(R.string.yr_days_more, dayName(fav), pct), style = Lead, color = Makara.CreamSoft)
        }
        Spacer(Modifier.height(44.dp))
        val max = views.max().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            DayOfWeek.entries.forEach { day ->
                val v = views[day.value - 1]
                val top = day == fav
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        day.getDisplayName(DateTextStyle.SHORT, Strings.locale).replaceFirstChar { it.titlecase(Strings.locale) },
                        style = MakaraType.Label,
                        color = if (top) Makara.Amber else Makara.Muted,
                        modifier = Modifier.width(40.dp),
                        maxLines = 1,
                    )
                    Box(Modifier.weight(1f).height(30.dp), contentAlignment = Alignment.CenterStart) {
                        Box(
                            Modifier
                                .fillMaxWidth((v.toFloat() / max).coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                                .background(if (top) Makara.Amber else Makara.SurfaceHigh)
                        )
                    }
                    Text(
                        formatCount(v),
                        style = MakaraType.Counter,
                        color = if (top) Makara.Amber else Makara.Muted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(48.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Note(str(R.string.yr_days_note))
    }
}

// --- 5 · İzleyici tipi

internal fun ViewerType.title(): String = str(
    when (this) {
        ViewerType.REPEATER -> R.string.yr_type_repeater
        ViewerType.WEEKEND -> R.string.yr_type_weekend
        ViewerType.CLEANER -> R.string.yr_type_cleaner
        ViewerType.EXPLORER -> R.string.yr_type_explorer
    }
)

internal fun ViewerType.icon(): Int = when (this) {
    ViewerType.REPEATER -> R.drawable.ic_repeat
    ViewerType.WEEKEND -> R.drawable.ic_timer
    ViewerType.CLEANER -> R.drawable.ic_delete_sweep
    ViewerType.EXPLORER -> R.drawable.ic_shuffle
}

private fun describe(recap: YearRecap): String {
    val weekendTenths = recap.weekdayViews.let { v ->
        val total = v.sum()
        if (total == 0) 0 else ((v[5] + v[6]) * 10f / total).roundToInt()
    }
    return when (recap.type) {
        ViewerType.REPEATER -> str(R.string.yr_type_repeater_d, (recap.repeatShare * 10).roundToInt())
        ViewerType.WEEKEND -> str(R.string.yr_type_weekend_d, weekendTenths)
        ViewerType.CLEANER -> str(R.string.yr_type_cleaner_d, formatSize(recap.cleanedBytes))
        ViewerType.EXPLORER -> str(R.string.yr_type_explorer_d)
    }
}

@Composable
internal fun TypeCard(recap: YearRecap) {
    CardColumn {
        Kicker(str(R.string.yr_type_kicker))
        Spacer(Modifier.height(40.dp))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(200.dp)
                .clip(CircleShape)
                .background(Makara.Surface)
                .border(2.dp, Makara.Amber, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(recap.type.icon()), contentDescription = null, tint = Makara.Amber, modifier = Modifier.size(110.dp))
        }
        Spacer(Modifier.height(36.dp))
        Text(
            recap.type.title().upper(),
            style = Big.copy(fontSize = if (recap.type.title().length > 12) 48.sp else 72.sp, lineHeight = if (recap.type.title().length > 12) 50.sp else 70.sp),
            color = Makara.Amber,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Text(describe(recap), style = Lead, color = Makara.CreamSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.weight(1f))
        Text(str(R.string.yr_type_others), style = MakaraType.Overline, color = Makara.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recap.otherTypes.forEach { other ->
                Text(
                    other.title(),
                    style = MakaraType.BodySmall,
                    color = Makara.CreamSoft,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .border(1.dp, Makara.Outline, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

// --- 6 · Paylaşma

@Composable
internal fun ShareCard(recap: YearRecap, onReplay: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val capture: (suspend (android.graphics.Bitmap) -> Unit) -> Unit = { use ->
        scope.launch { use(layer.toImageBitmap().asAndroidBitmap()) }
    }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 32.dp, end = 32.dp, top = 58.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(str(R.string.yr_share_size), style = MakaraType.Overline, color = Makara.Muted)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .weight(1f)
                .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                .drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
        ) {
            YearPoster(recap)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton(str(R.string.share), filled = true, modifier = Modifier.weight(1f)) {
                capture { YearPosterExport.share(context, it, recap.year) }
            }
            PillButton(str(R.string.yr_save), filled = false, modifier = Modifier.weight(1f)) {
                capture {
                    val ok = YearPosterExport.saveToGallery(context, it, recap.year)
                    Toast.makeText(context, str(if (ok) R.string.yr_saved else R.string.yr_save_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
        Text(
            str(R.string.yr_replay),
            style = MakaraType.Label,
            color = Makara.CreamSoft,
            modifier = Modifier
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onReplay)
                .padding(horizontal = 18.dp, vertical = 13.dp),
        )
    }
}

@Composable
private fun PillButton(text: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .then(if (filled) Modifier.background(Makara.Amber) else Modifier.border(1.dp, Makara.Outline, RoundedCornerShape(50)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MakaraType.Title, color = if (filled) Makara.OnAmber else Makara.Cream, maxLines = 1)
    }
}

/** Paylaşılan 9:16 amber afiş. Kişisel video karesi yok. Ölçüler 300 dp genişliğe göre, kutuya ölçeklenir. */
@Composable
private fun YearPoster(recap: YearRecap) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(Makara.Amber)
    ) {
        val k = maxWidth / 300.dp
        fun Dp.s() = this * k
        fun Float.s() = (this * k).sp
        val ink = Makara.OnAmber
        PosterPerforations(Modifier.align(Alignment.TopCenter).padding(top = 7.dp.s()), k)
        PosterPerforations(Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp.s()), k)
        Column(Modifier.fillMaxSize().padding(start = 22.dp.s(), end = 22.dp.s(), top = 26.dp.s(), bottom = 22.dp.s())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${recap.year}", style = TextStyle(fontFamily = MakaraFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 52f.s(), lineHeight = 50f.s()), color = ink, modifier = Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_tab_reel), contentDescription = null, tint = ink, modifier = Modifier.size(15.dp.s()))
                Spacer(Modifier.width(5.dp.s()))
                Text("GaleriReels", style = TextStyle(fontFamily = MakaraFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 12f.s()), color = ink)
            }
            Spacer(Modifier.height(12.dp.s()))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp.s())) {
                PosterBigStat(formatCount(recap.totalViews), str(R.string.yr_p_watched), k, Modifier.weight(1f))
                PosterBigStat(formatSize(recap.cleanedBytes), str(R.string.yr_p_freed), k, Modifier.weight(1f))
            }
            PosterRule(k)
            val rows = listOf(
                str(R.string.yr_p_month) to (recap.busiestMonth?.let(::monthName) ?: "–"),
                str(R.string.yr_p_day) to dayName(recap.favoriteWeekday),
                str(R.string.yr_p_streak) to str(R.string.yr_p_streak_v, formatCount(recap.bestStreak)),
                str(R.string.yr_p_liked) to str(R.string.yr_p_videos_v, formatCount(recap.likedCount)),
                str(R.string.yr_p_repeat) to str(R.string.yr_times, formatCount(recap.top.firstOrNull()?.views ?: 0)),
                str(R.string.yr_p_shot) to str(R.string.yr_p_videos_v, formatCount(recap.shotVideos)),
            )
            rows.chunked(2).forEachIndexed { i, pair ->
                if (i > 0) Spacer(Modifier.height(12.dp.s()))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp.s())) {
                    pair.forEach { (label, value) ->
                        Column(Modifier.weight(1f)) {
                            Text(label, style = TextStyle(fontFamily = MakaraFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 10f.s(), letterSpacing = 0.14.em), color = ink, maxLines = 1)
                            Text(value.upper(), style = TextStyle(fontFamily = MakaraFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = 24f.s(), lineHeight = 26f.s()), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            PosterRule(k)
            Text(str(R.string.yr_p_type), style = TextStyle(fontFamily = MakaraFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 10f.s(), letterSpacing = 0.14.em), color = ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = recap.type.title().upper()
                Text(title, style = TextStyle(fontFamily = MakaraFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = (if (title.length > 12) 28f else 40f).s(), lineHeight = 42f.s()), color = ink, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(10.dp.s()))
                Icon(painterResource(recap.type.icon()), contentDescription = null, tint = ink, modifier = Modifier.size(28.dp.s()))
            }
            Spacer(Modifier.weight(1f))
            Text(str(R.string.yr_p_footer), style = TextStyle(fontFamily = MakaraFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = 11f.s()), color = ink.copy(alpha = 0.8f), maxLines = 1)
        }
    }
}

@Composable
private fun PosterBigStat(value: String, label: String, k: Float, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = TextStyle(fontFamily = MakaraFonts.Display, fontWeight = FontWeight.ExtraBold, fontSize = (40 * k).sp, lineHeight = (40 * k).sp), color = Makara.OnAmber, maxLines = 1)
        Text(label, style = TextStyle(fontFamily = MakaraFonts.Body, fontWeight = FontWeight.SemiBold, fontSize = (12 * k).sp), color = Makara.OnAmber, maxLines = 1)
    }
}

@Composable
private fun PosterRule(k: Float) {
    Spacer(Modifier.height(14.dp * k))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Makara.OnAmber.copy(alpha = 0.3f)))
    Spacer(Modifier.height(14.dp * k))
}

@Composable
private fun PosterPerforations(modifier: Modifier, k: Float) {
    Row(modifier.fillMaxWidth().padding(horizontal = 9.dp * k), horizontalArrangement = Arrangement.SpaceBetween) {
        repeat(11) { Box(Modifier.size(width = 12.dp * k, height = 8.dp * k).clip(RoundedCornerShape(2.dp * k)).background(Makara.OnAmber)) }
    }
}
