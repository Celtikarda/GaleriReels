package com.celtikarda.galerireels.ui
import androidx.compose.foundation.layout.fillMaxHeight

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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

/** Alt zincirin gradyanı; her çizimde yeniden üretilmesin diye tek sefer */
private val BottomScrimBrush = Brush.verticalGradient(listOf(Color.Transparent, Makara.Black.copy(alpha = 0.93f)))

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
    /** Sararken görünen önizleme karesinin en çok yüksekliği (dp) */
    maxPreviewDp: Float,
    /** Okuma yeniden çizimle olur, yeniden yerleşim olmaz: parmakları gecikmesiz takip eder */
    zoom: () -> Float,
    /** Ekrandaki fotoğrafın yakınlaştırması; komşu sayfalarda ve videolarda null */
    photoZoom: PhotoZoomState?,
    gesturesEnabled: Boolean,
    leftHoldAction: EdgeHoldAction,
    rightHoldAction: EdgeHoldAction,
    /** Bu açılışta beğenildi mi (kalp dolu) */
    liked: Boolean,
    /** Toplam beğeni sayısı */
    likes: Int,
    /** Telefonun galerisinde favori mi */
    favorite: Boolean,
    /** Alt bilgideki "N. kez izliyorsun" sırası */
    ordinal: Int,
    muted: Boolean,
    boost: Float,
    /** Menüden seçilen oynatma hızı */
    speed: Float,
    /** Uyku zamanlayıcısının dolacağı an; kapalıysa 0 */
    sleepAt: Long,
    /** Ekrandaki videonun A-B tekrarı (A, B); yoksa null */
    abLoop: Pair<Long, Long?>?,
    /** Pencere yüksekliğine göre ölçüler (düğme, aralık, üst çubuk) */
    metrics: PlayerMetrics,
    /** Sağ sütunda gösterilecek ve ⋮ menüsüne düşen düğmeler */
    railFit: RailFit,
    /** Sıradaki kare (son sayfada null) ve onun kare numarası */
    next: VideoItem? = null,
    nextNumber: Int = 0,
    /** Silme / temizlik modunda hap gizlenir */
    deleting: Boolean = false,
    /** Otomatik geçiş açık mı */
    autoNext: Boolean = false,
    /** Beğenilen / favori video: kaydırınca hemen düşmez, geri gelir ve [ReelActions.onDelete] önce sorar */
    deleteNeedsConfirm: Boolean = false,
    actions: ReelActions,
) {
    val haptic = LocalHapticFeedback.current
    var burstId by remember { mutableIntStateOf(0) }
    var burstAt by remember { mutableStateOf(Offset.Zero) }
    val tap by rememberUpdatedState(actions.onTogglePause)
    val speedHold by rememberUpdatedState(actions.onSpeedHold)
    val rewindHold by rememberUpdatedState(actions.onRewindHold)
    val clearHold by rememberUpdatedState(actions.onClearHold)
    val leftAction by rememberUpdatedState(leftHoldAction)
    val rightAction by rememberUpdatedState(rightHoldAction)
    val doubleTap by rememberUpdatedState(actions.onDoubleTapLike)
    val seekBy by rememberUpdatedState(actions.onSeekBy)
    // Kenarlara çift dokunarak sarma sadece yatay tam ekranda; dikeyde her yer beğenir
    val edgeSeek by rememberUpdatedState(fullscreen && !item.isPhoto)
    val delete by rememberUpdatedState(actions.onDelete)
    val confirmFirst by rememberUpdatedState(deleteNeedsConfirm)
    // Çift dokunarak sarma göstergesi: hangi taraf (-1 / 1), toplam saniye, kaçıncı dokunuş
    var seekSide by remember { mutableIntStateOf(0) }
    var seekSeconds by remember { mutableIntStateOf(0) }
    var seekTick by remember { mutableIntStateOf(0) }
    var lastSeekAt by remember { mutableStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    val uiAlpha by animateFloatAsState(
        targetValue = if (clearView) 0f else 1f,
        animationSpec = tween(180),
        label = "uiAlpha",
    )

    // Temizlik: video sola kaydırılır, yeterince gidince silinecekler listesine düşer
    val swipeX = remember { Animatable(0f) }
    val pageScope = rememberCoroutineScope()
    val swipe = if (actions.onDelete == null) Modifier else Modifier.pointerInput(Unit) {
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

    val adjustBy by rememberUpdatedState(actions.onAdjust)
    val adjustEnd by rememberUpdatedState(actions.onAdjustEnd)
    val zoomBy by rememberUpdatedState(actions.onZoomBy)
    val zoomEnd by rememberUpdatedState(actions.onZoomEnd)
    val videoRatio by rememberUpdatedState(aspectRatio)
    val gestures = if (!gesturesEnabled) Modifier else Modifier.fullscreenGestures(
        onAdjust = { side, delta -> adjustBy(side, delta) },
        onAdjustEnd = { adjustEnd() },
        // Fotoğrafı [photoZoomGestures] büyütür; videoların yakınlığı değişmesin
        onPinch = { factor, width, height -> if (!item.isPhoto) zoomBy(zoomDelta(factor, videoRatio, width, height)) },
        onPinchEnd = { if (!item.isPhoto) zoomEnd() },
    )
    val photoGestures = if (photoZoom == null) Modifier else Modifier.photoZoomGestures(photoZoom, pageScope)
    val currentPhotoZoom by rememberUpdatedState(photoZoom)

    Box(
        Modifier
            .fillMaxSize()
            // Ekran dönünce kayma sınırları değişir: fotoğraf tam boyuna döner
            .onSizeChanged { currentPhotoZoom?.reset() }
            .then(swipe)
            .then(gestures)
            .then(photoGestures),
    ) {
        if (swipeX.value < 0f) DeleteBackdrop()
        Box(Modifier.fillMaxSize().offset { IntOffset(swipeX.value.roundToInt(), 0) }) {
            VideoSurface(item, player, vlc, aspectRatio, firstFrameShown, fullscreen, zoom, photoZoom)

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
                        onStep = actions.onStepFrame,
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
                            .fillMaxHeight()
                            .fillMaxWidth(0.4f),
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
                val pillOn = pillShown(next != null, deleting)
                val pill: (@Composable () -> Unit)? = if (pillOn && next != null) {
                    { NextPill(autoNext, nextNumber, next, actions.onToggleAutoNext) }
                } else null
                // Alt zincir tek sütunda: bilgi + sütun, şerit, hap (NORMAL) doğal yığılır; yazı ölçeği ne olursa olsun üst üste binmez.
                // Gradyan sütunun arkasında ve ekran kenarına kadar iner; sistem alanı payı sütuna bir kez uygulanır.
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = uiAlpha }
                        // Gradyan sütunun 48 dp üstüne taşar ama düzende yer tutmaz (az alan = video üstünde az saydam katman)
                        .drawBehind { inset(0f, -48.dp.toPx(), 0f, 0f) { drawRect(BottomScrimBrush) } }
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
                ) {
                    // Şerit sürüklenirken bilgi + sütun yerini korur ama görünmez; önizleme ve süre yazısı tek başına kalır
                    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = if (scrubbing) 0f else 1f }, verticalAlignment = Alignment.Bottom) {
                        BottomInfo(
                            item = item,
                            favorite = favorite,
                            ordinal = ordinal,
                            muted = muted,
                            boost = boost,
                            abLoop = abLoop,
                            sleepAt = sleepAt,
                            metrics = metrics,
                            pill = if (metrics.pillInInfo) pill else null,
                            modifier = Modifier.weight(1f),
                        )
                        PlayerRail(
                            shown = railFit.shown,
                            metrics = metrics,
                            liked = liked,
                            likes = likes,
                            speed = speed,
                            actions = actions,
                            modifier = Modifier.padding(end = 10.dp, bottom = 8.dp),
                        )
                    }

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
                            maxPreviewDp = maxPreviewDp,
                            onSeek = actions.onSeek,
                            onScrubbing = { scrubbing = it },
                            // Yatay tam ekranda iki yanda 24 dp, dikeyde 16 dp
                            modifier = Modifier.padding(horizontal = if (fullscreen) 24.dp else 16.dp),
                        )
                    }

                    if (pillOn && !metrics.pillInInfo && pill != null) {
                        Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)) { pill() }
                    }
                }
            }
        }
    }
}
