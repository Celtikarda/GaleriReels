package com.celtikarda.galerireels.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.str
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = MakaraShape.BAR_DP.dp, topEnd = MakaraShape.BAR_DP.dp)
private val Scrim = Color(0xFF080605)
private const val SCRIM_ALPHA = 0.42f
private val HandleColor = Color(0xFF6B5D50)
private val HandleArea = 26.dp
internal val SHEET_MAX_WIDTH = 480.dp

/**
 * Oynatıcının üstüne alttan gelen kart. Kendi penceresini açmaz (tam ekranda sistem çubukları geri
 * gelmesin), kartın boyu canlandırılmaz: ana liste ile alt liste aynı kartın içindedir, kart yalnızca
 * görünecek kadar yukarı kayar. Aşağı çekince, dışına dokununca ve geri tuşuyla kapanır; alt
 * listedeyken geri tuşu önce ana listeye döner.
 */
@Composable
internal fun BottomSheet(
    open: Boolean,
    title: String,
    /** Alt liste açık mı */
    inSub: Boolean,
    onCloseSub: () -> Unit,
    onDismiss: () -> Unit,
    main: @Composable ColumnScope.() -> Unit,
    sub: @Composable ColumnScope.() -> Unit,
) {
    var mounted by remember { mutableStateOf(false) }
    if (!open && !mounted) return

    val scope = rememberCoroutineScope()
    val light = rememberLightMotion()
    var mainHeight by remember { mutableIntStateOf(0) }
    var subHeight by remember { mutableIntStateOf(0) }
    // Kartın ekranda görünen yüksekliği; 0 iken tamamı ekranın altında
    val shown = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val target = when {
        !open -> 0
        inSub && subHeight > 0 -> subHeight
        else -> mainHeight
    }
    LaunchedEffect(open, target, light) {
        mounted = true
        if (open) {
            // İlk ölçüm bitmeden kayma başlamaz: ağır ilk kare hareketin içine düşmesin
            if (target == 0) return@LaunchedEffect
            if (light) {
                shown.snapTo(target.toFloat())
                fade.animateTo(1f, tween(120))
            } else {
                fade.snapTo(1f)
                shown.animateTo(target.toFloat(), tween(if (shown.value == 0f) 340 else 240, easing = MakaraEase))
            }
        } else {
            if (light) fade.animateTo(0f, tween(120)) else shown.animateTo(0f, tween(240, easing = MakaraEase))
            mounted = false
        }
    }
    val currentTarget by rememberUpdatedState(target)
    val currentDismiss by rememberUpdatedState(onDismiss)
    val dismissSpeed = with(LocalDensity.current) { 600.dp.toPx() }
    val drag = remember(scope, dismissSpeed) {
        SheetDrag(
            pull = { dy -> scope.launch { shown.snapTo((shown.value - dy).coerceIn(0f, currentTarget.toFloat())) } },
            isPulled = { shown.value < currentTarget - 0.5f },
            release = { speed ->
                if (speed > dismissSpeed || shown.value < currentTarget * 0.7f) currentDismiss()
                else scope.launch { shown.animateTo(currentTarget.toFloat(), tween(240, easing = MakaraEase)) }
            },
        )
    }

    BackHandler(enabled = open) { if (inSub) onCloseSub() else onDismiss() }

    val scrim = animateFloatAsState(if (open && target > 0) SCRIM_ALPHA else 0f, tween(160), label = "perde")
    val closeText = str(R.string.close_menu)
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Scrim, alpha = scrim.value) }
            .then(
                // Kapanırken dokunuşlar hemen videoya geçer
                if (open) {
                    Modifier
                        .pointerInput(Unit) { detectTapGestures { currentDismiss() } }
                        .semantics {
                            contentDescription = closeText
                            onClick { currentDismiss(); true }
                        }
                } else Modifier
            )
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Tam açıkken bile üstte videodan bir parça görünür
        val maxSheet = maxHeight - 48.dp
        val slide = animateFloatAsState(if (inSub) 1f else 0f, tween(if (light) 120 else 240, easing = MakaraEase), label = "alt liste")
        val subVisible by remember { derivedStateOf { slide.value > 0f } }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = SHEET_MAX_WIDTH)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = (size.height - shown.value).coerceAtLeast(0f)
                    alpha = fade.value
                }
                .clip(SheetShape)
                .background(Makara.Surface)
                // Kartın boş yerine dokunmak arkadaki perdeye geçip menüyü kapatmasın
                .pointerInput(Unit) { detectTapGestures { } }
                .nestedScroll(drag)
                .semantics {
                    paneTitle = title
                    isTraversalGroup = true
                    dismiss { currentDismiss(); true }
                },
        ) {
            SheetPanel(
                maxHeight = maxSheet,
                onHeight = { mainHeight = it },
                modifier = Modifier
                    .graphicsLayer {
                        alpha = 1f - slide.value
                        if (!light) translationX = -0.18f * size.width * slide.value
                    }
                    .then(if (inSub) Modifier.clearAndSetSemantics { } else Modifier),
                content = main,
            )
            if (inSub || subVisible) {
                SheetPanel(
                    maxHeight = maxSheet,
                    onHeight = { subHeight = it },
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = slide.value
                            if (!light) translationX = 0.3f * size.width * (1f - slide.value)
                        }
                        // Altta kalan ana listenin satırlarına dokunuş geçmesin
                        .pointerInput(Unit) { detectTapGestures { } },
                    content = sub,
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(HandleArea)
                    .draggable(
                        rememberDraggableState(drag.pull),
                        Orientation.Vertical,
                        onDragStopped = { drag.release(it) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Spacer(Modifier.size(width = 40.dp, height = 4.dp).background(HandleColor, CircleShape))
            }
        }
    }
}

/** Kartın içindeki bir liste; ekrana sığmazsa (yatay, büyük yazı) kendi içinde kayar */
@Composable
private fun SheetPanel(
    maxHeight: Dp,
    onHeight: (Int) -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .onSizeChanged { onHeight(it.height) }
            .padding(top = HandleArea),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            content = content,
        )
    }
}

/** Kartı parmakla aşağı çekme: tutamaktan ya da liste en üstteyken listenin kendisinden */
private class SheetDrag(
    val pull: (dy: Float) -> Unit,
    val isPulled: () -> Boolean,
    val release: (speed: Float) -> Unit,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // Çekilmiş kart önce yerine döner, liste sonra kayar
        if (available.y >= 0f || source != NestedScrollSource.UserInput || !isPulled()) return Offset.Zero
        pull(available.y)
        return Offset(0f, available.y)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
        pull(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!isPulled()) return Velocity.Zero
        release(available.y)
        return available
    }
}
