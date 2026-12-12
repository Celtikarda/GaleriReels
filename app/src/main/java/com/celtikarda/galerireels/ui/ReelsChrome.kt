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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import coil3.compose.AsyncImage
import com.celtikarda.galerireels.MediaActions
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.SeekPreview
import com.celtikarda.galerireels.SortOrder
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import com.celtikarda.galerireels.frameSaveSupported
import com.celtikarda.galerireels.videoEditSupported
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

private val textShadow = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 1.5f), blurRadius = 8f))

@Composable
internal fun BottomInfo(
    item: VideoItem,
    albumName: String,
    avatar: VideoItem,
    favorite: Boolean,
    fullscreen: Boolean = false,
    speed: Float = 1f,
    abLoop: Pair<Long, Long?>? = null,
    sleepAt: Long = 0L,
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
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
            .navigationBarsPadding()
            .padding(
                start = 14.dp,
                end = 76.dp,
                top = if (fullscreen) 24.dp else 80.dp,
                bottom = if (fullscreen) 14.dp else 22.dp,
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(avatar, Modifier.size(36.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                albumName,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = textShadow,
                modifier = Modifier.weight(1f, fill = false),
            )
            val relative = relativeDate(item.dateMillis)
            if (relative.isNotEmpty()) {
                Text(
                    "  ·  $relative",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    style = textShadow,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(formatDate(item.dateMillis), color = Color.White, fontSize = 14.sp, style = textShadow)
            if (favorite) {
                Spacer(Modifier.width(10.dp))
                Icon(
                    painterResource(R.drawable.ic_star),
                    contentDescription = null,
                    tint = FavoriteYellow,
                    modifier = Modifier.size(16.dp),
                )
                Text(" " + str(R.string.favorite), color = FavoriteYellow, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = textShadow)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (item.isPhoto) {
                val dims = if (item.width > 0) "${item.width} × ${item.height} · " else ""
                AnnotatedString("📷  ${str(R.string.photo)} · $dims${formatSize(item.sizeBytes)}")
            } else {
                buildAnnotatedString {
                    append("♫  ${str(R.string.original_audio)} · ${formatDuration(item.durationMs)}")
                    if (speed != 1f) append(" · ${formatSpeed(speed)}")
                    val b = abLoop?.second
                    if (abLoop != null && b != null) append(" · 🔁 ${formatDuration(abLoop.first)}–${formatDuration(b)}")
                    if (sleepAt > 0L && sleepLeftMs > 0L) {
                        append(" · ")
                        // Son dakikada saniyeyle ve sarı: birazdan duracağı fark edilsin
                        if (sleepLeftMs < 60_000L) {
                            withStyle(SpanStyle(color = FavoriteYellow)) { append("☾ ${formatDuration(sleepLeftMs)}") }
                        } else {
                            append("☾ " + str(R.string.sleep_left_short, (sleepLeftMs + 59_999L) / 60_000L))
                        }
                    }
                }
            },
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 13.sp,
            maxLines = 1,
            style = textShadow,
        )
    }
}

/** Klasörün kapak videosu, Instagram hikâye halkası içinde */
@Composable
private fun Avatar(cover: VideoItem, modifier: Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(Brush.sweepGradient(StoryRing))
            .padding(2.dp)
            .clip(CircleShape)
            .background(Color.Black)
            .padding(2.dp)
    ) {
        AsyncImage(
            model = VideoThumb(cover.uri, 128),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Color(0xFF333333)),
        )
    }
}

@Composable
internal fun ActionRail(
    isPhoto: Boolean = false,
    fullscreen: Boolean = false,
    liked: Boolean,
    likes: Int,
    favorite: Boolean,
    views: Int,
    muted: Boolean,
    boost: Float,
    speed: Float,
    sleepAt: Long,
    pipSupported: Boolean,
    abLoop: Pair<Long, Long?>?,
    onLike: () -> Unit,
    onRemoveOneLike: () -> Unit,
    onClearLikes: () -> Unit,
    onViews: () -> Unit,
    onShare: () -> Unit,
    onMute: () -> Unit,
    onBoost: () -> Unit,
    onAddToList: () -> Unit,
    onFavorite: () -> Unit,
    onInfo: () -> Unit,
    onPickSpeed: (Float) -> Unit,
    onPickSleep: (minutes: Int) -> Unit,
    autoNext: Boolean,
    onToggleAutoNext: () -> Unit,
    onPip: () -> Unit,
    onAbLoop: () -> Unit,
    onSaveFrame: () -> Unit,
    onTrim: () -> Unit,
    onDelete: (() -> Unit)?,
    onDeleteMode: (() -> Unit)?,
    modifier: Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var sleepMenuOpen by remember { mutableStateOf(false) }
    var likeMenuOpen by remember { mutableStateOf(false) }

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
        verticalArrangement = Arrangement.spacedBy(if (fullscreen) 8.dp else 18.dp),
    ) {
        if (onDelete != null) {
            RailButton(icon = R.drawable.ic_delete, tint = Color.White, label = str(R.string.delete), compact = fullscreen, onClick = onDelete)
        }
        // Instagram'daki gibi kalbin altında beğeni sayısı; kalp sadece bu açılışta beğenildiyse dolu
        // Basılı tutunca: önceki açılışlarda verilen beğenileri geri alma menüsü
        Box {
            RailButton(
                icon = if (liked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline,
                tint = if (liked) LikeRed else Color.White,
                label = formatCount(likes),
                description = str(if (liked) R.string.unlike else R.string.like),
                iconScale = likeScale.value,
                compact = fullscreen,
                onClick = onLike,
                onLongClick = if (likes > 0) ({ likeMenuOpen = true }) else null,
            )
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
                    onRemoveOne = onRemoveOneLike,
                    onClear = onClearLikes,
                    close = { likeMenuOpen = false },
                )
            }
        }
        RailButton(
            icon = R.drawable.ic_eye,
            tint = Color.White,
            label = formatCount(views),
            description = str(R.string.view_count),
            compact = fullscreen,
            onClick = onViews,
        )
        RailButton(icon = R.drawable.ic_send, tint = Color.White, label = str(R.string.share), compact = fullscreen, onClick = onShare)
        if (!isPhoto) {
            RailButton(
                icon = if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume_on,
                tint = if (!muted && boost > 0f) FavoriteYellow else Color.White,
                label = when {
                    muted -> str(R.string.muted_label)
                    boost > 0f -> str(R.string.percent, 100 + (boost * 100).roundToInt())
                    else -> str(R.string.sound)
                },
                compact = fullscreen,
                onClick = onMute,
            )
        }
        // Üç nokta: silme modu, favoriler, listeler, ses yükseltme ve video/fotoğraf bilgisi.
        // Arka planda oynatma, ses dengeleme ve "bitince" sadece Ayarlar'da.
        Box {
            RailButton(icon = R.drawable.ic_more_vert, tint = Color.White, label = "", description = str(R.string.more), compact = fullscreen, onClick = { menuOpen = true })
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                // İlk satır: menüye gömülüp unutulmasın diye en üstte
                if (onDeleteMode != null) {
                    DropdownMenuItem(
                        text = { Text(str(R.string.delete_mode), color = DeleteRed, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = DeleteRed) },
                        onClick = {
                            menuOpen = false
                            onDeleteMode()
                        },
                    )
                }
                if (MediaActions.favoritesSupported) {
                    DropdownMenuItem(
                        text = { Text(str(if (favorite) R.string.fav_remove else R.string.fav_add)) },
                        leadingIcon = {
                            Icon(
                                painterResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                                contentDescription = null,
                                tint = if (favorite) FavoriteYellow else appColors.textPrimary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onFavorite()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(str(R.string.add_to_list)) },
                    leadingIcon = {
                        Icon(painterResource(R.drawable.ic_tab_lists), contentDescription = null, tint = appColors.textPrimary)
                    },
                    onClick = {
                        menuOpen = false
                        onAddToList()
                    },
                )
                if (likes > 0) {
                    LikeRemovalItems(
                        likes = likes,
                        onRemoveOne = onRemoveOneLike,
                        onClear = onClearLikes,
                        close = { menuOpen = false },
                    )
                }
                if (!isPhoto) {
                    DropdownMenuItem(
                        text = { Text(str(if (boost > 0f) R.string.normal_volume else R.string.boost_volume)) },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_volume_on),
                                contentDescription = null,
                                tint = if (boost > 0f) FavoriteYellow else appColors.textPrimary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onBoost()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(str(R.string.speed_x, formatSpeed(speed))) },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_speed),
                                contentDescription = null,
                                tint = if (speed != 1f) FavoriteYellow else appColors.textPrimary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            speedMenuOpen = true
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            val left = ((sleepAt - SystemClock.elapsedRealtime()) / 60_000L + 1).coerceAtLeast(1)
                            Text(if (sleepAt > 0L) str(R.string.sleep_left, left) else str(R.string.sleep_timer))
                        },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_timer),
                                contentDescription = null,
                                tint = if (sleepAt > 0L) FavoriteYellow else appColors.textPrimary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            sleepMenuOpen = true
                        },
                    )
                    if (pipSupported) {
                        DropdownMenuItem(
                            text = { Text(str(R.string.pip_play)) },
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_pip), contentDescription = null, tint = appColors.textPrimary)
                            },
                            onClick = {
                                menuOpen = false
                                onPip()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                when {
                                    abLoop == null -> str(R.string.ab_mark_a)
                                    abLoop.second == null -> str(R.string.ab_mark_b)
                                    else -> str(R.string.ab_turn_off)
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_repeat),
                                contentDescription = null,
                                tint = if (abLoop != null) FavoriteYellow else appColors.textPrimary,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onAbLoop()
                        },
                    )
                    if (videoEditSupported) {
                        DropdownMenuItem(
                            text = { Text(str(R.string.trim_compress)) },
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_cut), contentDescription = null, tint = appColors.textPrimary)
                            },
                            onClick = {
                                menuOpen = false
                                onTrim()
                            },
                        )
                    }
                    if (frameSaveSupported) {
                        DropdownMenuItem(
                            text = { Text(str(R.string.save_frame)) },
                            leadingIcon = {
                                Icon(painterResource(R.drawable.ic_camera), contentDescription = null, tint = appColors.textPrimary)
                            },
                            onClick = {
                                menuOpen = false
                                onSaveFrame()
                            },
                        )
                    }
                }
                // Video bitince: sıradakine geç / başa sar (Ayarlar'daki ile aynı ayar); menü açık kalır, yeni durum görünür
                DropdownMenuItem(
                    text = {
                        Text(str(R.string.when_ends_menu, str(if (autoNext) R.string.when_ends_next_short else R.string.when_ends_replay_short)))
                    },
                    leadingIcon = {
                        Icon(
                            painterResource(if (autoNext) R.drawable.ic_skip_next else R.drawable.ic_repeat),
                            contentDescription = null,
                            tint = appColors.textPrimary,
                        )
                    },
                    onClick = onToggleAutoNext,
                )
                DropdownMenuItem(
                    text = { Text(str(if (isPhoto) R.string.photo_info else R.string.video_info)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_info), contentDescription = null, tint = appColors.textPrimary) },
                    onClick = {
                        menuOpen = false
                        onInfo()
                    },
                )
            }
            DropdownMenu(expanded = speedMenuOpen, onDismissRequest = { speedMenuOpen = false }) {
                Text(
                    str(R.string.playback_speed),
                    color = appColors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                speedOptions.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (option == 1f) str(R.string.speed_normal, formatSpeed(option)) else formatSpeed(option),
                                fontWeight = if (option == speed) FontWeight.Bold else FontWeight.Normal,
                                color = if (option == speed) FavoriteYellow else appColors.textPrimary,
                            )
                        },
                        onClick = {
                            speedMenuOpen = false
                            onPickSpeed(option)
                        },
                    )
                }
            }
            DropdownMenu(expanded = sleepMenuOpen, onDismissRequest = { sleepMenuOpen = false }) {
                Text(
                    str(R.string.stop_after),
                    color = appColors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                sleepOptions.forEach { minutes ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (minutes == 0) str(R.string.off) else plural(R.plurals.n_minutes, minutes, minutes),
                                color = if (minutes == 0 && sleepAt == 0L) FavoriteYellow else appColors.textPrimary,
                            )
                        },
                        onClick = {
                            sleepMenuOpen = false
                            onPickSleep(minutes)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RailButton(
    icon: Int,
    tint: Color,
    label: String,
    onClick: () -> Unit,
    description: String = label,
    iconScale: Float = 1f,
    compact: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick?.let { longClick ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        longClick()
                    }
                },
            ),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = description,
            tint = tint,
            modifier = Modifier
                .size(if (compact) 23.dp else 30.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        if (label.isNotEmpty()) {
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            Text(
                label,
                color = Color.White,
                fontSize = if (compact) 11.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                style = textShadow,
            )
        }
    }
}

private val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private val sleepOptions = listOf(0, 15, 30, 45, 60, 90)

/** "1x", "1,5x", "0,75x" */
internal fun formatSpeed(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed.toString().trimEnd('0').replace('.', java.text.DecimalFormatSymbols.getInstance(Strings.locale).decimalSeparator)}x"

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

@Composable
internal fun TopBar(
    title: String,
    sortOrder: SortOrder,
    showSort: Boolean,
    fullscreen: Boolean,
    onBack: () -> Unit,
    onPickSort: (SortOrder) -> Unit,
    onToggleFullscreen: () -> Unit,
    onLock: () -> Unit,
    onHideUi: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)))
            .statusBarsPadding()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = str(R.string.back), tint = Color.White)
        }
        Text(
            title,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = textShadow,
            modifier = Modifier.weight(1f),
        )
        if (showSort) {
            // Sıra menüsü: karışık, en yeni, en eski, en büyük, en uzun, en çok izlenen
            var sortMenuOpen by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { sortMenuOpen = true }) {
                    Icon(
                        painterResource(if (sortOrder == SortOrder.SHUFFLE) R.drawable.ic_shuffle else R.drawable.ic_sort),
                        contentDescription = str(R.string.sort_by_current, sortOrder.title),
                        tint = Color.White,
                    )
                }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    Text(
                        str(R.string.sort_by),
                        color = appColors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                    SortOrder.entries.forEach { order ->
                        val selected = order == sortOrder
                        DropdownMenuItem(
                            text = {
                                Text(
                                    order.title,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) FavoriteYellow else appColors.textPrimary,
                                )
                            },
                            trailingIcon = if (selected) {
                                { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = FavoriteYellow) }
                            } else null,
                            onClick = {
                                sortMenuOpen = false
                                onPickSort(order)
                            },
                        )
                    }
                }
            }
        }
        if (fullscreen) {
            IconButton(onClick = onHideUi) {
                Icon(painterResource(R.drawable.ic_visibility_off), contentDescription = str(R.string.clean_view), tint = Color.White)
            }
            IconButton(onClick = onLock) {
                Icon(painterResource(R.drawable.ic_lock), contentDescription = str(R.string.lock_screen), tint = Color.White)
            }
        }
        IconButton(onClick = onToggleFullscreen) {
            Icon(
                painterResource(if (fullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen),
                contentDescription = str(if (fullscreen) R.string.exit_fullscreen else R.string.fullscreen),
                tint = Color.White,
            )
        }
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
