package com.celtikarda.galerireels.ui

import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnAttach
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.celtikarda.galerireels.VideoItem
import com.celtikarda.galerireels.VideoThumb
import com.celtikarda.galerireels.VlcEngine
import kotlin.math.pow
import kotlin.math.pow

/**
 * Video alanı en baştan videonun oranında açılır (boyutu galeri biliyor); oynatıcı videonun
 * boyutunu söyleyene kadar tam ekran kalıp sonra küçülmez.
 */
@Composable
internal fun VideoSurface(
    item: VideoItem,
    player: ExoPlayer?,
    vlc: VlcEngine?,
    aspectRatio: Float,
    firstFrameShown: Boolean,
    fullscreen: Boolean,
    zoom: () -> Float,
    /** Ekrandaki fotoğrafın yakınlaştırması; komşu sayfalarda ve videolarda null */
    photoZoom: PhotoZoomState? = null,
) {
    if (item.isPhoto) {
        PhotoSurface(item, aspectRatio, photoZoom)
        return
    }
    // Galeri boyutu bilmiyorsa ve video VLC'deyse oranı VLC'den öğreniriz
    var vlcAspect by remember(item.id) { mutableFloatStateOf(0f) }
    val ratio = if (aspectRatio > 0f) aspectRatio else vlcAspect

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val videoBox = if (ratio > 0f) Modifier.aspectRatio(ratio) else Modifier.fillMaxSize()
        // Yakınlaştırma yalnızca ölçektir: yerleşim ve yüzey değişmez, parmakları gecikmesiz izler
        val maxScale = fillScale(ratio, maxWidth.value, maxHeight.value)
        // VLC yüzeyi taşan kısmıyla kaydırırken komşu sayfanın üstünde görünmesin (Android 13+)
        val density = LocalDensity.current
        val surfaceClip = if (vlc == null || ratio <= 0f) null else {
            val scale = maxScale.pow(zoom())
            if (scale <= 1.001f) null else with(density) {
                val pageRatio = maxWidth / maxHeight
                val fitWidth = if (ratio > pageRatio) maxWidth else maxHeight * ratio
                val fitHeight = if (ratio > pageRatio) maxWidth / ratio else maxHeight
                val visibleWidth = minOf(fitWidth, maxWidth / scale)
                val visibleHeight = minOf(fitHeight, maxHeight / scale)
                val left = ((fitWidth - visibleWidth) / 2).roundToPx()
                val top = ((fitHeight - visibleHeight) / 2).roundToPx()
                android.graphics.Rect(left, top, left + visibleWidth.roundToPx(), top + visibleHeight.roundToPx())
            }
        }
        Box(
            videoBox.graphicsLayer {
                val scale = maxScale.pow(zoom())
                scaleX = scale
                scaleY = scale
            },
        ) {
            when {
                vlc != null -> VlcSurface(vlc, surfaceClip, onAspectRatio = { vlcAspect = it })
                // Oynatıcı başka videoya geçerse yüzey de yenilenir
                player != null -> key(player, fullscreen) {
                    if (fullscreen) ExoTexture(player) else ExoSurface(player)
                }
            }

            // İlk kare gelene kadar küçük resim videonun yerinde durur, sonra hızlıca kaybolur
            val thumbAlpha by animateFloatAsState(
                targetValue = if (firstFrameShown) 0f else 1f,
                animationSpec = tween(150),
                label = "thumbAlpha",
            )
            if (thumbAlpha > 0f) {
                AsyncImage(
                    model = VideoThumb(item.uri, 1080),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = thumbAlpha },
                )
            }
        }
    }
}

/** Yakınlaştırılan fotoğrafın en uzun kenarı en çok bu kadar piksel açılır (bellek) */
private const val PHOTO_SHARP_PX = 4096

@Composable
private fun PhotoSurface(item: VideoItem, aspectRatio: Float, zoom: PhotoZoomState?) {
    // Asıl oran açılan resimden gelir: galerideki boyut eksik ya da dönüklüğü yanlış olabilir
    var loadedRatio by remember(item.id) { mutableFloatStateOf(0f) }
    val ratio = if (loadedRatio > 0f) loadedRatio else aspectRatio
    SideEffect { zoom?.ratio = ratio }
    // Büyüyen fotoğraf komşu sayfanın üstüne taşmasın
    Box(Modifier.fillMaxSize().clipToBounds()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                if (zoom != null) {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                }
            },
        ) {
            AsyncImage(
                model = item.uri,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = {
                    val size = it.painter.intrinsicSize
                    if (size.width > 0f && size.height > 0f) loadedRatio = size.width / size.height
                },
                modifier = Modifier.fillMaxSize(),
            )
            // Ekran boyutunda açılan resim büyüyünce bulanıklaşır: yalnızca yakınlaştırınca keskini
            // üstüne açılır. Bellek önbelleğine girmez, yoksa komşu resimleri oradan atar.
            if (zoom != null && zoom.zoomed) {
                val context = LocalContext.current
                val sharp = remember(item.id) {
                    ImageRequest.Builder(context)
                        .data(item.uri)
                        .size(PHOTO_SHARP_PX)
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = sharp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun ExoSurface(player: ExoPlayer) {
    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                keepScreenOn = true
                player.setVideoSurfaceView(this)
            }
        },
        onRelease = { player.clearVideoSurfaceView(it) },
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * Tam ekranda yakınlaştırılan video sayfadan taşar. SurfaceView pencerenin altında durduğu için
 * hiçbir kırpma onu kesmez (clipBounds yalnızca penceredeki deliği küçültür): komşu sayfanın taşan
 * kısmı ekrandaki videonun üstüne biniyordu. TextureView pencerenin içinde çizilir, Compose'un
 * kırpmasına uyar. Tam ekrana girerken bir kez bağlanır; yakınlaştırırken yüzey değişmez.
 */
@Composable
private fun ExoTexture(player: ExoPlayer) {
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                keepScreenOn = true
                player.setVideoTextureView(this)
            }
        },
        onRelease = { player.clearVideoTextureView(it) },
        modifier = Modifier.fillMaxSize(),
    )
}

/** VLC görüntüyü yüzeyin tamamına gerer; yüzeyi videonun oranında tutmak çağıranın işi. */
@Composable
private fun VlcSurface(vlc: VlcEngine, clip: android.graphics.Rect?, onAspectRatio: (Float) -> Unit) {
    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                keepScreenOn = true
                // Ekran o an duruk ise Compose yeni eklenen SurfaceView için çizim turu
                // başlatmıyor ve yüzey (dolayısıyla VLC görüntüsü) bir dokunuşa kadar oluşmuyor
                doOnAttach { post { requestLayout(); invalidate() } }
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) = Unit

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                        vlc.attach(this@apply, width, height, onAspectRatio)
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) = vlc.detach()
                })
            }
        },
        update = { if (it.clipBounds != clip) it.clipBounds = clip },
        onRelease = { vlc.detach() },
        modifier = Modifier.fillMaxSize(),
    )
}
