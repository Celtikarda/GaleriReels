package com.celtikarda.galerireels.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.toSize
import coil3.compose.asPainter
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.celtikarda.galerireels.TileSize
import com.celtikarda.galerireels.MosaicCell
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Bir videonun kendi karesinden açılması ya da karesine dönmesi */
@Stable
internal class Flight(val key: String, val video: VideoItem, val opening: Boolean, from: Rect?, painter: Painter?, val go: () -> Unit) {
    var from by mutableStateOf(from)
    var painter by mutableStateOf(painter)
    /** 0 = ana ekrandaki karede, 1 = oynatıcıdaki yerinde */
    val progress = Animatable(if (opening) 0f else 1f)
    /** Uçan karenin ve arkasındaki siyahın saydamlığı; sonda söner, altındaki ekran görünür */
    val veil = Animatable(1f)
}

/**
 * Ana ekranla oynatıcı arasındaki geçişin durumu. Ana ekran bellekten çıkabildiği için (başka sekme,
 * az bellekli telefon) onun dışında tutulur ([GaleriReelsApp]).
 */
@Stable
internal class HomeMotion {
    private class Placed(val coords: LayoutCoordinates?, var painter: Painter? = null)

    private val frames = HashMap<String, Placed>()

    var flight by mutableStateOf<Flight?>(null)
        private set

    /** Kare büyürken ana ekran altta kalır, oynatıcı onun da altında hazırlanır */
    var holdsHome by mutableStateOf(false)
        private set

    /** Ana ekran şu an kurulu: oynatıcı açılırsa [Backstage]'de bekletilebilir */
    var homeBuilt = false

    /** Oynatıcıda o an ekrandaki öğe (ReelsScreen yazar) */
    var onScreen: VideoItem? = null

    /** Son açılan karenin yeri; oynatıcı kapanınca buraya dönülür */
    private var openedKey: String? = null
    private var openedId = 0L
    private var openedPainter: Painter? = null

    /** "En çok sarılanlar"ın en son çizilen dizilimi: sırası değişen kutu eski yerinden kayar */
    var mosaicBefore: Map<Long, Pair<MosaicCell, TileSize>> = emptyMap()

    fun place(key: String, coords: LayoutCoordinates) {
        val old = frames[key]
        if (old?.coords !== coords) frames[key] = Placed(coords, old?.painter)
    }

    /** Bellekteki resim kare yerleşmeden önce de gelebilir */
    fun painted(key: String, painter: Painter) {
        frames.getOrPut(key) { Placed(null) }.painter = painter
    }

    fun forget(key: String) {
        frames.remove(key)
    }

    /** Karenin ekrandaki yeri; yarısından azı görünüyorsa null (kenara kaymış) */
    fun boundsOf(key: String): Rect? {
        val coords = frames[key]?.coords?.takeIf { it.isAttached } ?: return null
        val full = Rect(coords.positionInRoot(), coords.size.toSize())
        if (full.width <= 0f || full.height <= 0f) return null
        val seen = coords.boundsInRoot()
        return full.takeIf { seen.width * seen.height >= full.width * full.height * 0.5f }
    }

    /** Videoyu karesinden büyüterek açar; karenin yeri ya da resmi yoksa hemen açar */
    fun open(key: String, video: VideoItem, go: () -> Unit) {
        if (flight != null) return
        val from = boundsOf(key)
        val painter = frames[key]?.painter
        openedKey = null
        if (from == null || painter == null || video.aspectRatio <= 0f) return go()
        openedKey = key
        openedId = video.id
        openedPainter = painter
        holdsHome = true
        flight = Flight(key, video, opening = true, from, painter, go)
    }

    /** Oynatıcı kapanırken: açılan video hâlâ ekrandaysa karesine küçülür. Kapatmadan hemen önce çağrılır. */
    fun closing() {
        val key = openedKey ?: return
        openedKey = null
        val video = onScreen
        if (video != null && video.id == openedId && flight == null) {
            flight = Flight(key, video, opening = false, null, openedPainter, go = {})
        }
        openedPainter = null
    }

    fun sharper(flight: Flight, painter: Painter) {
        flight.painter = painter
        if (openedKey == flight.key) openedPainter = painter
    }

    fun homeCanGo() {
        holdsHome = false
    }

    fun finish(done: Flight) {
        if (flight !== done) return
        holdsHome = false
        flight = null
    }
}

internal val LocalHomeMotion = staticCompositionLocalOf<HomeMotion?> { null }

/**
 * Oynatıcı açıkken ana ekranın beklediği yer. Ana ekran bellekten çıkıp video kapanınca baştan
 * kuruluyordu; eski telefonda bu tek kareye 160 ms bindirip dönüş hareketini donduruyordu.
 * [hidden] iken içerik kurulu kalır ama ölçülmez, çizilmez, dokunuş almaz: oynatıcıya yükü olmaz.
 */
@Composable
internal fun Backstage(hidden: Boolean, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val placeables = if (hidden) emptyList() else measurables.map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) { placeables.forEach { it.place(0, 0) } }
    }
}

/** Karenin yerini [HomeMotion]'a bildirir; yer yalnızca gerektiğinde hesaplanır, kaydırmaya yük bindirmez */
@Composable
internal fun Modifier.flightFrame(key: String): Modifier {
    val motion = LocalHomeMotion.current ?: return this
    DisposableEffect(motion, key) { onDispose { motion.forget(key) } }
    return onPlaced { motion.place(key, it) }
}

/**
 * Kare yolun bu kadarını alınca oynatıcı hazırlanır (340 ms'nin 200.'sü): kalan hareket göze görünmez,
 * ağır kare onu bölmez. Süre değil yol: telefonun animasyon hızı değiştirilmiş olabilir.
 */
private const val PLAYER_START = 0.97f

/** Uçan kare: yalnızca çizim aşamasında çalışır, hiçbir şeyin yerleşimi değişmez */
@Composable
internal fun FlightOverlay(motion: HomeMotion) {
    val flight = motion.flight ?: return
    val light = rememberLightMotion()
    val context = LocalContext.current
    // Uçuş sürerken geri tuşu yutulur: yarım açılmış oynatıcı kapanmaya çalışmasın
    BackHandler { }
    key(flight) {
        LaunchedEffect(Unit) {
            var gone = false
            try {
                coroutineScope {
                    val sharp = CompletableDeferred<Unit>()
                    // Oynatıcının bekleme resmi: uçuş biterken bellekte hazır olsun, araya siyah kare girmesin
                    val loading = launch {
                        val request = ImageRequest.Builder(context).data(VideoThumb(flight.video.uri, 1080)).build()
                        (context.imageLoader.execute(request) as? SuccessResult)?.let { motion.sharper(flight, it.image.asPainter(context)) }
                        sharp.complete(Unit)
                    }
                    // Ağır ilk kare hareketin süresinden yemesin
                    repeat(2) { withFrameNanos { } }
                    if (flight.opening) {
                        val player = launch {
                            snapshotFlow { flight.progress.value }.first { it >= PLAYER_START }
                            gone = true
                            flight.go()
                        }
                        flight.progress.animateTo(1f, tween(if (light) 260 else 340, easing = MakaraEase))
                        player.join()
                        withTimeoutOrNull(250) { sharp.await() }
                        motion.homeCanGo()
                        repeat(3) { withFrameNanos { } }
                        flight.veil.animateTo(0f, tween(100, easing = LinearEasing))
                    } else {
                        val to = motion.boundsOf(flight.key)
                        if (to != null) {
                            flight.from = to
                            flight.progress.animateTo(0f, tween(if (light) 200 else 280, easing = MakaraEase))
                        } else {
                            flight.veil.animateTo(0f, tween(140, easing = LinearEasing))
                        }
                    }
                    loading.cancel()
                }
            } finally {
                if (flight.opening && !gone) flight.go()
                motion.finish(flight)
            }
        }
        Canvas(
            Modifier
                .fillMaxSize()
                // Uçuş sürerken alttaki ekrana dokunulmaz (yarım saniyeden kısa)
                .pointerInput(Unit) { awaitEachGesture { awaitPointerEvent().changes.forEach { it.consume() } } },
        ) {
            val p = flight.progress.value
            val veil = flight.veil.value
            val full = fitInside(flight.video.aspectRatio, size)
            val rect = lerp(flight.from ?: full, full, p)
            drawRect(Makara.Black, alpha = p.coerceIn(0f, 1f) * veil)
            val painter = flight.painter ?: return@Canvas
            // Kare kırpılmış, oynatıcı kırpılmamış gösterir: resim kareyi hep doldurur, sınır açıldıkça gerisi görünür
            val drawn = coverSize(painter.intrinsicSize, rect.size)
            clipRect(rect.left, rect.top, rect.right, rect.bottom) {
                translate(rect.center.x - drawn.width / 2, rect.center.y - drawn.height / 2) {
                    with(painter) { draw(drawn, alpha = veil) }
                }
            }
        }
    }
}

/** [aspect] oranındaki resmin [bounds] içine kırpılmadan, ortalı sığdığı yer */
internal fun fitInside(aspect: Float, bounds: Size): Rect {
    val width = minOf(bounds.width, bounds.height * aspect)
    val height = width / aspect
    val left = (bounds.width - width) / 2
    val top = (bounds.height - height) / 2
    return Rect(left, top, left + width, top + height)
}

/** [image] oranı bozulmadan [area]'yı tamamen kaplayacak boy */
internal fun coverSize(image: Size, area: Size): Size {
    if (image.width <= 0f || image.height <= 0f) return area
    val scale = maxOf(area.width / image.width, area.height / image.height)
    return Size(image.width * scale, image.height * scale)
}

/** Mozaikte sırası değişen bir kutunun yeni yerine göre başlangıcı (hücre cinsinden merkez farkı ve ölçek) */
internal data class TileShift(val dx: Float, val dy: Float, val scale: Float)

/**
 * Önceki dizilimden yenisine geçişte her kutunun nereden başlayacağı; yeni giren kutular listede yok.
 * Kutuların yarısından azı ortaksa (medya modu değişmiş) hareket anlamsızdır: boş döner.
 */
internal fun mosaicShifts(
    before: Map<Long, Pair<MosaicCell, TileSize>>,
    after: Map<Long, Pair<MosaicCell, TileSize>>,
): Map<Long, TileShift> {
    val common = after.keys.filter { it in before }
    if (common.size * 2 < after.size || common.all { before[it] == after[it] }) return emptyMap()
    return common.filter { before[it] != after[it] }.associateWith { id ->
        val (oldCell, oldSize) = before.getValue(id)
        val (cell, size) = after.getValue(id)
        TileShift(
            dx = (oldCell.col + oldSize.cols / 2f) - (cell.col + size.cols / 2f),
            dy = (oldCell.row + oldSize.rows / 2f) - (cell.row + size.rows / 2f),
            scale = kotlin.math.sqrt((oldSize.cols * oldSize.rows).toFloat() / (size.cols * size.rows)),
        )
    }
}
