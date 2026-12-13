package com.celtikarda.galerireels.ui

import com.celtikarda.galerireels.Strings
import com.celtikarda.galerireels.plural
import com.celtikarda.galerireels.str
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.SeekPreview
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

private val textShadow = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 1.5f), blurRadius = 8f))

@Composable
internal fun BottomInfo(
    item: VideoItem,
    favorite: Boolean,
    ordinal: Int,
    muted: Boolean,
    boost: Float,
    abLoop: Pair<Long, Long?>?,
    sleepAt: Long,
    metrics: PlayerMetrics,
    pill: (@Composable () -> Unit)?,
    modifier: Modifier,
) {
    // Uyku zamanlayıcısının kalan süresi (kuruluyken saniyede bir güncellenir)
    val sleepLeftMs by produceState(0L, sleepAt) {
        value = 0L
        while (sleepAt > 0L) {
            value = (sleepAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            if (value == 0L) break
            delay(1000)
        }
    }
    val abEnd = abLoop?.second
    val sleeping = sleepAt > 0L && sleepLeftMs > 0L
    val boosted = boost > 0f
    val showState = muted || boosted || sleeping || (abLoop != null && abEnd != null)
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Makara.Black.copy(alpha = 0.93f))))
            .navigationBarsPadding()
            .padding(start = 14.dp, end = (metrics.buttonDp + 24).dp, top = 80.dp, bottom = 22.dp)
    ) {
        Column(Modifier.widthIn(max = 420.dp)) {
            Text(
                formatDate(item.dateMillis) + " \u00B7 " + formatTime(item.dateMillis),
                color = Makara.Cream,
                style = MakaraType.Title.copy(fontSize = 17.sp, shadow = textShadow.shadow),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (metrics.showDetailLines) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (favorite) {
                        Icon(
                            painterResource(R.drawable.ic_star),
                            contentDescription = null,
                            tint = Makara.CreamSoft,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    val line = buildString {
                        if (favorite) append(str(R.string.favorite)).append(" \u00B7 ")
                        append(watchLine(item.isPhoto, ordinal))
                        if (item.isPhoto) {
                            if (item.width > 0 && item.height > 0) append(" \u00B7 ${item.width} \u00D7 ${item.height}")
                            append(" \u00B7 ").append(formatSize(item.sizeBytes))
                        }
                    }
                    Text(
                        line,
                        color = Makara.CreamSoft,
                        style = MakaraType.BodySmall.copy(shadow = textShadow.shadow),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showState) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (muted) StateChip(R.drawable.ic_volume_off, str(R.string.muted_label), Makara.CreamSoft)
                        if (boosted) StateChip(null, str(R.string.percent, ((1f + boost) * 100).roundToInt()), Makara.CreamSoft)
                        if (sleeping) {
                            // Son dakikada saniyeyle ve kehribar: birazdan duracağı fark edilsin
                            val last = sleepLeftMs < 60_000L
                            StateChip(
                                R.drawable.ic_timer,
                                if (last) formatDuration(sleepLeftMs) else str(R.string.sleep_left_short, (sleepLeftMs + 59_999L) / 60_000L),
                                if (last) Makara.Amber else Makara.CreamSoft,
                            )
                        }
                        if (abLoop != null && abEnd != null) {
                            StateChip(R.drawable.ic_repeat, "${formatDuration(abLoop.first)}\u2013${formatDuration(abEnd)}", Makara.CreamSoft)
                        }
                    }
                }
            }
            if (pill != null) {
                Spacer(Modifier.height(8.dp))
                pill()
            }
        }
    }
}

@Composable
private fun StateChip(icon: Int?, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text,
            color = color,
            style = MakaraType.BodySmall.copy(shadow = textShadow.shadow),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** B3 sağ sütun: [shown] sırasıyla dikey, kare düğmeler. */
@Composable
internal fun PlayerRail(
    shown: List<RailAction>,
    metrics: PlayerMetrics,
    liked: Boolean,
    likes: Int,
    speed: Float,
    actions: ReelActions,
    modifier: Modifier = Modifier,
) {
    var likeMenuOpen by remember { mutableStateOf(false) }
    var speedMenuOpen by remember { mutableStateOf(false) }

    // Beğenince kalp hafifçe zıplar
    val likeScale = remember { Animatable(1f) }
    var wasLiked by remember { mutableStateOf(liked) }
    LaunchedEffect(liked) {
        if (liked && !wasLiked) {
            likeScale.animateTo(1.3f, tween(110))
            likeScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
        wasLiked = liked
    }

    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(metrics.gapDp.dp),
    ) {
        shown.forEach { action ->
            when (action) {
                RailAction.DELETE -> actions.onDelete?.let { onDelete ->
                    RailButton(
                        metrics = metrics,
                        background = Makara.Error,
                        onClick = onDelete,
                        description = str(R.string.delete),
                    ) { RailIcon(R.drawable.ic_delete, Makara.OnError) }
                }
                RailAction.LIKE -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        RailButton(
                            metrics = metrics,
                            background = if (liked) Makara.Amber else Makara.Black.copy(alpha = 0.55f),
                            onClick = actions.onToggleLike,
                            onLongClick = if (likes > 0) ({ likeMenuOpen = true }) else null,
                            description = str(if (liked) R.string.unlike else R.string.like),
                        ) {
                            RailIcon(
                                if (liked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline,
                                if (liked) Makara.OnAmber else Makara.Cream,
                                scale = likeScale.value,
                            )
                        }
                        DropdownMenu(expanded = likeMenuOpen, onDismissRequest = { likeMenuOpen = false }) {
                            Text(
                                plural(R.plurals.n_likes, likes, formatCount(likes)),
                                color = appColors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                            LikeRemovalItems(
                                likes = likes,
                                onRemoveOne = actions.onRemoveOneLike,
                                onClear = actions.onClearLikes,
                                close = { likeMenuOpen = false },
                            )
                        }
                    }
                    if (likes > 0 && metrics.showLikeCount) {
                        Text(
                            "\u00D7" + formatCount(likes),
                            style = MakaraType.CounterSmall,
                            color = Makara.CreamSoft,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                RailAction.SHARE -> RailButton(
                    metrics = metrics,
                    onClick = actions.onShare,
                    description = str(R.string.share),
                ) { RailIcon(R.drawable.ic_share, Makara.Cream) }
                RailAction.SPEED -> Box {
                    RailButton(
                        metrics = metrics,
                        onClick = { speedMenuOpen = true },
                        description = str(R.string.playback_speed),
                    ) {
                        Text(
                            formatSpeed(speed),
                            fontFamily = MakaraFonts.Display,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = if (speed != 1f) Makara.Amber else Makara.Cream,
                            maxLines = 1,
                        )
                    }
                    SpeedMenu(
                        expanded = speedMenuOpen,
                        onDismiss = { speedMenuOpen = false },
                        current = speed,
                        onPick = actions.onPickSpeed,
                    )
                }
                RailAction.LOCK -> RailButton(
                    metrics = metrics,
                    onClick = actions.onLock,
                    description = str(R.string.lock_screen),
                ) { RailIcon(R.drawable.ic_lock, Makara.Cream) }
            }
        }
    }
}

@Composable
private fun RailIcon(icon: Int, tint: Color, scale: Float = 1f) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    )
}

@Composable
private fun RailButton(
    metrics: PlayerMetrics,
    onClick: () -> Unit,
    description: String,
    background: Color = Makara.Black.copy(alpha = 0.55f),
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(metrics.buttonDp.dp)
            .clip(MakaraShape.Control)
            .background(background)
            .semantics { contentDescription = description }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { longClick ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        longClick()
                    }
                },
            ),
    ) { content() }
}

/** "1×", "1,5×", "0,75×" */
internal fun formatSpeed(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}\u00D7" else "${speed.toString().trimEnd('0').replace('.', java.text.DecimalFormatSymbols.getInstance(Strings.locale).decimalSeparator)}\u00D7"

@Composable
internal fun PlayIcon(modifier: Modifier) {
    Box(
        modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_play), contentDescription = str(R.string.play), tint = Color.White, modifier = Modifier.size(44.dp))
    }
}

@Composable
internal fun ErrorBox(message: String, onReport: () -> Unit, modifier: Modifier) {
    Column(
        modifier
            .padding(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(str(R.string.cant_play), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(message, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onReport) {
            Text(str(R.string.report_this), color = InstaBlue, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Üst çubuk: geri · kare sayacı (geçerli kare kehribar) ve altında klasör adı · yatayda sade görünüm · tam ekran · ⋮ */
@Composable
internal fun TopBar(
    position: Int,
    total: Int,
    albumName: String,
    fullscreen: Boolean,
    metrics: PlayerMetrics,
    /** ⋮ menüsünün içeriği; ⋮ düğmesine bağlı açılır */
    menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onHideUi: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Sayaç tam ortada dursun: iki yanda, düğmesi çok olan tarafın genişliği kadar boşluk
    val sideDp = BarButtonDp * if (fullscreen) 3 else 2
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Makara.Black.copy(alpha = 0.8f), Color.Transparent)))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            // Geçiş çubuğun biraz altına uzar: yazının arkası tamamen açık kalmasın
            .padding(start = 4.dp, end = 4.dp, bottom = 12.dp)
            // Yazı büyüyünce çubuk da büyür, kesilmez
            .heightIn(min = metrics.topBarDp.dp),
    ) {
        BarButton(R.drawable.ic_arrow_back, str(R.string.back), onBack, Modifier.align(Alignment.CenterStart))
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(horizontal = sideDp.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Makara.Amber)) { append(frameNumber(position)) }
                    append(" / ")
                    append(frameNumber(total))
                },
                color = Makara.Cream,
                style = MakaraType.Counter.copy(fontSize = 22.sp, lineHeight = 22.sp, shadow = textShadow.shadow),
                maxLines = 1,
            )
            Text(
                albumName.upper(),
                color = Makara.CreamSoft,
                style = MakaraType.Overline.copy(shadow = textShadow.shadow),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
            if (fullscreen) BarButton(R.drawable.ic_visibility_off, str(R.string.clean_view), onHideUi)
            BarButton(
                if (fullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen,
                str(if (fullscreen) R.string.exit_fullscreen else R.string.fullscreen),
                onToggleFullscreen,
            )
            Box {
                BarButton(R.drawable.ic_more_vert, str(R.string.more), { menuOpen = true })
                menu(menuOpen) { menuOpen = false }
            }
        }
    }
}

private const val BarButtonDp = 44

@Composable
private fun BarButton(icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(BarButtonDp.dp)) {
        Icon(painterResource(icon), contentDescription = description, tint = Makara.Cream)
    }
}

@Composable
/** Alttaki ilerleme çubuğu; parmakla sürükleyince o andaki kare görünür, bırakınca video oraya sarılır */
internal fun VideoProgress(progress: () -> Float, durationMs: Long, uri: android.net.Uri, onSeek: (Float) -> Unit, modifier: Modifier) {
    val read by rememberUpdatedState(progress)
    val seek by rememberUpdatedState(onSeek)
    var value by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            if (!dragging) value = read().coerceIn(0f, 1f)
            delay(100)
        }
    }
    val shown = if (dragging) dragValue else value

    val context = LocalContext.current
    val preview = remember(uri) { SeekPreview(context, uri) }
    var previewFrame by remember(uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    DisposableEffect(preview) { onDispose { preview.release() } }
    LaunchedEffect(dragging, preview) {
        if (!dragging || durationMs <= 0) return@LaunchedEffect
        // Yarım saniyelik adımlarla. Kare çıkarılırken parmak ilerlerse aradaki konumlar atlanır,
        // sıradaki kare en son konumdan alınır (iptal edilseydi parmak hareket ettikçe hiç kare yetişmiyordu)
        androidx.compose.runtime.snapshotFlow { (durationMs * dragValue).toLong() / 500 }
            .distinctUntilChanged()
            .conflate()
            .collect { step -> preview.frameAt(step * 500)?.let { previewFrame = it } }
    }
    LaunchedEffect(dragging) { if (!dragging) previewFrame = null }

    // Çizgi ince ama dokunma alanı geniş
    Box(
        modifier
            .fillMaxWidth()
            .height(if (dragging) 220.dp else 24.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragValue = (offset.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        seek(dragValue)
                        value = dragValue
                        dragging = false
                    },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragValue = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                )
            },
        contentAlignment = Alignment.BottomStart,
    ) {
        if (dragging && durationMs > 0) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                previewFrame?.let { frame ->
                    Image(
                        bitmap = frame.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    "${formatDuration((durationMs * dragValue).toLong())} / ${formatDuration(durationMs)}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    style = textShadow,
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (dragging) 6.dp else 2.dp)
                .background(Color.White.copy(alpha = 0.25f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(shown)
                    .fillMaxHeight()
                    .background(Color.White)
            )
        }
    }
}

/** "Sıradaki / Otomatik" hapı: sıradaki kareyi gösterir, dokununca otomatik geçişi açar/kapar. */
@Composable
internal fun NextPill(
    auto: Boolean,
    nextNumber: Int,
    next: VideoItem,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onOff = str(if (auto) R.string.on else R.string.off).lowercase(Strings.locale)
    val desc = str(R.string.auto_next_pill_desc, onOff)
    // 44 dp dokunma alanı; görünen hap en az 30 dp
    Box(
        modifier
            .heightIn(min = 44.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                stateDescription = onOff
                contentDescription = desc
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .heightIn(min = 30.dp)
                .clip(RoundedCornerShape(50))
                .background(Makara.Black.copy(alpha = 0.6f))
                .border(
                    1.dp,
                    if (auto) Makara.Amber.copy(alpha = 0.55f) else Makara.Cream.copy(alpha = 0.18f),
                    RoundedCornerShape(50),
                )
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                nextPillLabel(auto),
                color = if (auto) Makara.Cream else Makara.CreamSoft,
                style = MakaraType.BodySmall.copy(fontWeight = if (auto) FontWeight.SemiBold else FontWeight.Normal),
                maxLines = 1,
            )
            Text(
                " \u2191 ",
                color = if (auto) Makara.Amber else Makara.CreamSoft,
                style = MakaraType.BodySmall,
                maxLines = 1,
            )
            Text(
                frameNumber(nextNumber),
                color = Makara.Amber,
                style = TextStyle(fontFamily = MakaraFonts.Display, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                maxLines = 1,
            )
            if (!next.isPhoto) {
                Text(
                    " \u00B7 " + formatDuration(next.durationMs),
                    color = Makara.CreamSoft,
                    style = MakaraType.BodySmall,
                    maxLines = 1,
                )
            }
        }
    }
}
