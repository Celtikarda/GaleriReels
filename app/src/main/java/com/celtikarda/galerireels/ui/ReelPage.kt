package com.celtikarda.galerireels.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.celtikarda.galerireels.EdgeHoldAction
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VlcEngine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun ReelPage(
    item: VideoItem,
    active: Boolean,
    /** Bu videoyu hazırlayan oynatıcı; yoksa sadece küçük resim görünür */
    player: ExoPlayer?,
    /** Bu video VLC ile oynatılıyorsa motor, değilse null */
    vlc: VlcEngine?,
    /** Videonun en / boy oranı; bilinmiyorsa 0 */
    aspectRatio: Float,
    firstFrameShown: Boolean,
    error: String?,
    paused: Boolean,
    clearView: Boolean,
    fullscreen: Boolean,
    /** Video ekranı doldurur (kenarları kırpılır) */
    /** Okuma yeniden çizimle olur, yeniden yerleşim olmaz: parmakları gecikmesiz takip eder */
    zoom: () -> Float,
    /** Parlaklık / ses kaydırma ve iki parmakla kademeli yakınlaştırma */
    gesturesEnabled: Boolean,
    onAdjust: (side: Int, delta: Float) -> Unit,
    onAdjustEnd: () -> Unit,
    onZoomBy: (delta: Float) -> Unit,
    onZoomEnd: () -> Unit,
    leftHoldAction: EdgeHoldAction,
    rightHoldAction: EdgeHoldAction,
    /** Bu açılışta beğenildi mi (kalp dolu) */
    liked: Boolean,
    /** Toplam beğeni sayısı */
    likes: Int,
    /** Telefonun galerisinde favori mi */
    favorite: Boolean,
    /** Bu videoyu kaç kez izledin */
    views: Int,
    muted: Boolean,
    boost: Float,
    /** Menüden seçilen oynatma hızı */
    speed: Float,
    /** Uyku zamanlayıcısının dolacağı an; kapalıysa 0 */
    sleepAt: Long,
    pipSupported: Boolean,
    /** Ekrandaki videonun A-B tekrarı (A, B); yoksa null */
    abLoop: Pair<Long, Long?>?,
    albumName: String,
    avatar: VideoItem,
    onTogglePause: () -> Unit,
    onSpeedHold: (Boolean) -> Unit,
    onRewindHold: (Boolean) -> Unit,
    onClearHold: (Boolean) -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleLike: () -> Unit,
    onRemoveOneLike: () -> Unit,
    onClearLikes: () -> Unit,
    onViewsTap: () -> Unit,
    onShare: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleBoost: () -> Unit,
    onAddToList: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInfo: () -> Unit,
    onSeek: (Float) -> Unit,
    /** Tam ekranda kenarlara çift dokununca ±10 sn */
    onSeekBy: (Long) -> Unit,
    onStepFrame: (forward: Boolean) -> Unit,
    onPickSpeed: (Float) -> Unit,
    onPickSleep: (minutes: Int) -> Unit,
    autoNext: Boolean,
    onToggleAutoNext: () -> Unit,
    onPip: () -> Unit,
    onAbLoop: () -> Unit,
    onSaveFrame: () -> Unit,
    onTrim: () -> Unit,
    /** Temizlik modunda: videoyu silinecekler listesine ekler (sola kaydırma ya da çöp kutusu) */
    onDelete: (() -> Unit)?,
    /** Beğenilen / favori video: kaydırınca hemen düşmez, geri gelir ve [onDelete] önce sorar */
    deleteNeedsConfirm: Boolean = false,
    /** ⋮ menüsünün ilk satırı: silme modunu açar (Temizlik'te ve modun içindeyken null) */
    onDeleteMode: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    var burstId by remember { mutableIntStateOf(0) }
    var burstAt by remember { mutableStateOf(Offset.Zero) }
    val tap by rememberUpdatedState(onTogglePause)
    val speedHold by rememberUpdatedState(onSpeedHold)
    val rewindHold by rememberUpdatedState(onRewindHold)
    val clearHold by rememberUpdatedState(onClearHold)
    val leftAction by rememberUpdatedState(leftHoldAction)
    val rightAction by rememberUpdatedState(rightHoldAction)
    val doubleTap by rememberUpdatedState(onDoubleTapLike)
    val seekBy by rememberUpdatedState(onSeekBy)
    // Kenarlara çift dokunarak sarma sadece yatay tam ekranda; dikeyde her yer beğenir
    val edgeSeek by rememberUpdatedState(fullscreen && !item.isPhoto)
    val delete by rememberUpdatedState(onDelete)
    val confirmFirst by rememberUpdatedState(deleteNeedsConfirm)
    // Çift dokunarak sarma göstergesi: hangi taraf (-1 / 1), toplam saniye, kaçıncı dokunuş
    var seekSide by remember { mutableIntStateOf(0) }
    var seekSeconds by remember { mutableIntStateOf(0) }
    var seekTick by remember { mutableIntStateOf(0) }
    var lastSeekAt by remember { mutableStateOf(0L) }
    val uiAlpha by animateFloatAsState(
        targetValue = if (clearView) 0f else 1f,
        animationSpec = tween(180),
        label = "uiAlpha",
    )

    // Temizlik: video sola kaydırılır, yeterince gidince silinecekler listesine düşer
    val swipeX = remember { Animatable(0f) }
    val pageScope = rememberCoroutineScope()
    val swipe = if (onDelete == null) Modifier else Modifier.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragEnd = {
                pageScope.launch {
                    if (swipeX.value < -size.width * 0.28f && confirmFirst) {
                        // Korunan video: yerine döner, işaretlemeden önce sorulur
                        swipeX.animateTo(0f, spring())
                        delete?.invoke()
                    } else if (swipeX.value < -size.width * 0.28f) {
                        swipeX.animateTo(-size.width.toFloat(), tween(160))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        delete?.invoke()
                    } else {
                        swipeX.animateTo(0f, spring())
                    }
                }
            },
            onDragCancel = { pageScope.launch { swipeX.animateTo(0f, spring()) } },
            onHorizontalDrag = { change, amount ->
                change.consume()
                pageScope.launch { swipeX.snapTo((swipeX.value + amount).coerceAtMost(0f)) }
            },
        )
    }

    val adjustBy by rememberUpdatedState(onAdjust)
    val adjustEnd by rememberUpdatedState(onAdjustEnd)
    val zoomBy by rememberUpdatedState(onZoomBy)
    val zoomEnd by rememberUpdatedState(onZoomEnd)
    val videoRatio by rememberUpdatedState(aspectRatio)
    val gestures = if (!gesturesEnabled) Modifier else Modifier.fullscreenGestures(
        onAdjust = { side, delta -> adjustBy(side, delta) },
        onAdjustEnd = { adjustEnd() },
        onPinch = { factor, width, height -> zoomBy(zoomDelta(factor, videoRatio, width, height)) },
        onPinchEnd = { zoomEnd() },
    )

    Box(Modifier.fillMaxSize().then(swipe).then(gestures)) {
        if (swipeX.value < 0f) DeleteBackdrop()
        Box(Modifier.fillMaxSize().offset { IntOffset(swipeX.value.roundToInt(), 0) }) {
            VideoSurface(item, player, vlc, aspectRatio, firstFrameShown, fullscreen, zoom)

            // Tek dokunma: durdur/oynat · Çift dokunma: beğen (yatay tam ekranda sol / sağ kenarda ∓10 sn)
            // Sağ/sol kenara (%25) basılı tutma: Ayarlar'da seçilen işlem · Ortaya basılı tutma: net görünüm (butonları gizle)
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { tap() },
                            onLongPress = { offset ->
                                val action = when {
                                    item.isPhoto -> EdgeHoldAction.CLEAR_VIEW
                                    offset.x < size.width * 0.25f -> leftAction
                                    offset.x > size.width * 0.75f -> rightAction
                                    else -> EdgeHoldAction.CLEAR_VIEW
                                }
                                when (action) {
                                    EdgeHoldAction.FAST_FORWARD -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        speedHold(true)
                                    }
                                    EdgeHoldAction.REWIND -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        rewindHold(true)
                                    }
                                    EdgeHoldAction.CLEAR_VIEW -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        clearHold(true)
                                    }
                                    EdgeHoldAction.NONE -> Unit
                                }
                            },
                            onPress = {
                                try {
                                    awaitRelease()
                                } finally {
                                    speedHold(false)
                                    rewindHold(false)
                                    clearHold(false)
                                }
                            },
                            onDoubleTap = { offset ->
                                val side = when {
                                    !edgeSeek -> 0
                                    offset.x < size.width * 0.3f -> -1
                                    offset.x > size.width * 0.7f -> 1
                                    else -> 0
                                }
                                if (side != 0) {
                                    // Aynı kenara art arda çift dokunulunca saniyeler toplanır
                                    val now = System.currentTimeMillis()
                                    seekSeconds = if (side == seekSide && now - lastSeekAt < 900) seekSeconds + 10 else 10
                                    seekSide = side
                                    lastSeekAt = now
                                    seekTick++
                                    seekBy(side * 10_000L)
                                } else {
                                    burstAt = offset
                                    burstId++
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    doubleTap()
                                }
                            },
                        )
                    }
            )

            if (paused && !clearView) {
                PlayIcon(Modifier.align(Alignment.Center))
                if (!item.isPhoto) {
                    FrameStepButtons(
                        onStep = onStepFrame,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = 76.dp),
                    )
                }
            }
            if (seekTick > 0) {
                key(seekTick) {
                    SeekBurst(
                        seconds = seekSeconds,
                        forward = seekSide > 0,
                        modifier = Modifier
                            .align(if (seekSide > 0) Alignment.CenterEnd else Alignment.CenterStart)
                            .padding(horizontal = 72.dp),
                    )
                }
            }
            if (error != null) {
                val ctx = LocalContext.current
                ErrorBox(
                    message = error,
                    onReport = { openIssueReport(ctx, item = item, errorText = error) },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (burstId > 0) key(burstId) { HeartBurst(burstAt) }

            if (uiAlpha > 0f) {
                BottomInfo(
                    item = item,
                    albumName = albumName,
                    avatar = avatar,
                    favorite = favorite,
                    fullscreen = fullscreen,
                    speed = speed,
                    abLoop = abLoop,
                    sleepAt = sleepAt,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .graphicsLayer { alpha = uiAlpha },
                )

                // Sağdaki butonların arkasında hafif karartma: parlak videolarda simge ve sayılar okunsun
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(96.dp)
                        // Tam boy: kısa olunca üst kenarı videonun üstünde dikdörtgen gibi görünüyordu
                        .fillMaxHeight()
                        .graphicsLayer { alpha = uiAlpha }
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))))
                )

                ActionRail(
                    isPhoto = item.isPhoto,
                    fullscreen = fullscreen,
                    liked = liked,
                    likes = likes,
                    favorite = favorite,
                    views = views,
                    muted = muted,
                    boost = boost,
                    speed = speed,
                    sleepAt = sleepAt,
                    pipSupported = pipSupported,
                    abLoop = abLoop,
                    onLike = onToggleLike,
                    onRemoveOneLike = onRemoveOneLike,
                    onClearLikes = onClearLikes,
                    onViews = onViewsTap,
                    onShare = onShare,
                    onMute = onToggleMute,
                    onBoost = onToggleBoost,
                    onAddToList = onAddToList,
                    onFavorite = onToggleFavorite,
                    onInfo = onInfo,
                    onPickSpeed = onPickSpeed,
                    onPickSleep = onPickSleep,
                    autoNext = autoNext,
                    onToggleAutoNext = onToggleAutoNext,
                    onPip = onPip,
                    onAbLoop = onAbLoop,
                    onSaveFrame = onSaveFrame,
                    onTrim = onTrim,
                    onDelete = onDelete,
                    onDeleteMode = onDeleteMode,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 8.dp, bottom = if (fullscreen) 14.dp else 24.dp)
                        .graphicsLayer { alpha = uiAlpha },
                )

                if (active && !item.isPhoto) {
                    VideoProgress(
                        progress = {
                            when {
                                vlc != null -> vlc.progress
                                player != null -> player.duration.let { d -> if (d > 0) player.currentPosition.toFloat() / d else 0f }
                                else -> 0f
                            }
                        },
                        durationMs = item.durationMs,
                        uri = item.uri,
                        onSeek = onSeek,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .graphicsLayer { alpha = uiAlpha },
                    )
                }
            }
        }
    }
}
