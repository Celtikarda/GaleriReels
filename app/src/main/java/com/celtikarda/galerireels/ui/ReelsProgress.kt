package com.celtikarda.galerireels.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celtikarda.galerireels.SeekPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

private const val SegmentCount = 12

/**
 * Alttaki parçalı ilerleme şeridi; parmakla sürükleyince o andaki tek kare görünür, bırakınca video oraya sarılır.
 * Şerit tek Canvas'ta çizilir (24 ayrı düzen düğümü yok), konum okuması yalnızca çizimi yeniler.
 */
@Composable
internal fun VideoProgress(
    progress: () -> Float,
    durationMs: Long,
    uri: Uri,
    maxPreviewDp: Float,
    onSeek: (Float) -> Unit,
    onScrubbing: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val read by rememberUpdatedState(progress)
    val seek by rememberUpdatedState(onSeek)
    val scrubbing by rememberUpdatedState(onScrubbing)
    var value by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            if (!dragging) value = read().coerceIn(0f, 1f)
            delay(100)
        }
    }

    val context = LocalContext.current
    val preview = remember(uri) { SeekPreview(context, uri) }
    var previewFrame by remember(uri) { mutableStateOf<Bitmap?>(null) }
    DisposableEffect(preview) { onDispose { preview.release() } }
    LaunchedEffect(dragging, preview) {
        if (!dragging || durationMs <= 0) return@LaunchedEffect
        // Yarım saniyelik adımlarla. Kare çıkarılırken parmak ilerlerse aradaki konumlar atlanır,
        // sıradaki kare en son konumdan alınır (iptal edilseydi parmak hareket ettikçe hiç kare yetişmiyordu)
        snapshotFlow { (durationMs * dragValue).toLong() / 500 }
            .distinctUntilChanged()
            .conflate()
            .collect { step -> preview.frameAt(step * 500)?.let { previewFrame = it } }
    }
    LaunchedEffect(dragging) { if (!dragging) previewFrame = null }
    // Sürüklerken üstteki bilgi satırı gizlensin diye sayfaya bildirilir (süre yazısı tarihin üstüne binmesin)
    LaunchedEffect(dragging) { scrubbing(dragging) }
    // Şerit sürükleme sırasında ekrandan kalkarsa (arayüz söndü, sayfa değişti) bilgi satırı gizli kalmasın
    DisposableEffect(Unit) { onDispose { scrubbing(false) } }

    val stripHeight by animateDpAsState(if (dragging) 24.dp else 10.dp, label = "stripHeight")

    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
    ) {
        if (dragging && durationMs > 0) {
            // Önizleme düzende yer tutmaz (yükseklik 0); şeridin üstüne çizilir, böylece sürüklemek alttaki sütunu oynatmaz
            Column(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .layout { measurable, constraints ->
                        val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                        layout(p.width, 0) { p.place(0, -p.height) }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .height(maxPreviewDp.dp)
                        .clip(MakaraShape.Frame)
                        .background(Makara.Surface),
                ) {
                    previewFrame?.let { frame ->
                        Image(
                            bitmap = frame.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(maxPreviewDp.dp),
                        )
                    } ?: Spacer(Modifier.height(maxPreviewDp.dp).width((maxPreviewDp * 16f / 9f).dp))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "${formatDuration((durationMs * dragValue).toLong())} / ${formatDuration(durationMs)}",
                    color = Makara.Cream,
                    style = MakaraType.Counter,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        val shownMs = (durationMs * value).toLong()
        Row(Modifier.fillMaxWidth().graphicsLayer { alpha = if (dragging) 0f else 1f }, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(shownMs), color = Makara.CreamSoft, fontSize = 12.sp)
            Text(formatDuration(durationMs), color = Makara.CreamSoft, fontSize = 12.sp)
        }

        // Şerit ince ama dokunma alanı en az 32 dp
        Box(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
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
        ) {
            Canvas(Modifier.fillMaxWidth().height(32.dp)) {
                val shown = if (dragging) dragValue else value
                val gap = 2.dp.toPx()
                val segW = (size.width - gap * (SegmentCount - 1)) / SegmentCount
                val h = stripHeight.toPx()
                val top = (size.height - h) / 2f
                val radius = CornerRadius(2.dp.toPx())
                for (i in 0 until SegmentCount) {
                    val x = i * (segW + gap)
                    drawRoundRect(Makara.Cream.copy(alpha = 0.28f), Offset(x, top), Size(segW, h), radius)
                    val fill = (shown * SegmentCount - i).coerceIn(0f, 1f)
                    if (fill > 0f) drawRoundRect(Makara.Amber, Offset(x, top), Size(segW * fill, h), radius)
                }
                val headW = 3.dp.toPx()
                val headX = (shown * size.width - headW / 2f).coerceIn(0f, size.width - headW)
                val headH = 18.dp.toPx()
                drawRoundRect(Makara.Amber, Offset(headX, (size.height - headH) / 2f), Size(headW, headH), radius)
            }
        }
    }
}
