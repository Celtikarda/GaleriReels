package com.celtikarda.galerireels

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Coil'e verilen model: videonun küçük resmi, en uzun kenarı en fazla [maxSize] piksel.
 * [allowLarge] true ise 300 MB üstü dosyalarda da (bir kez, sırayla) içinden kare aranır;
 * yalnızca "Kaldığın yer" kartı gibi tek ve büyük gösterilen yerlerde açılır.
 */
data class VideoThumb(val uri: Uri, val maxSize: Int, val allowLarge: Boolean = false)

/**
 * Videonun siyah olmayan küçük resmini Bitmap olarak döner (Coil ve aylık özet kartı ortak kullanır).
 */
suspend fun loadThumbBitmap(context: Context, uri: Uri, maxSize: Int, allowLarge: Boolean = false): Bitmap? {
    val isImage = uri.toString().contains("/images/")
    val system = if (Build.VERSION.SDK_INT >= 29) {
        runCatching { context.contentResolver.loadThumbnail(uri, Size(maxSize, maxSize), null) }.getOrNull()
    } else {
        null
    }
    val raw = if (isImage) {
        system ?: runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }?.let { scaleDownBitmap(it, maxSize) }
        }.getOrNull() ?: return null
    } else {
        system?.takeUnless { isNearlyBlack(it) }
            ?: FrameCache.get(context, uri, allowLarge)?.let { scaleDownBitmap(it, maxSize) }
            ?: system
            ?: return null
    }
    return if (Build.VERSION.SDK_INT >= 26 && raw.config == Bitmap.Config.HARDWARE) {
        raw.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        raw
    }
}

private fun scaleDownBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
    val longest = maxOf(bitmap.width, bitmap.height)
    if (longest <= maxSize) return bitmap
    val ratio = maxSize.toFloat() / longest
    return Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
}

/**
 * Önce sistemin hazır küçük resmini dener (hızlı, galeri uygulamasıyla ortak önbellek).
 * Sistem resmi yoksa ya da simsiyahsa (kararmayla açılan videolar) videonun içinden bir kare
 * bulur; bu pahalı olduğu için bir kez hesaplanıp diskte saklanır.
 */
class VideoThumbFetcher(private val data: VideoThumb, private val options: Options) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val context = options.context
        val bitmap = loadThumbBitmap(context, data.uri, data.maxSize, data.allowLarge)
            ?: throw IOException("Küçük resim alınamadı: ${data.uri}")
        // isSampled false: boy zaten önbellek anahtarında (maxSize). true iken Coil kutudan küçük resmi
        // yetersiz sayıp her görünüşte yeniden okuyordu (ana ekranda 26 resim için 39 okuma).
        return ImageFetchResult(image = bitmap.asImage(), isSampled = false, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<VideoThumb> {
        override fun create(data: VideoThumb, options: Options, imageLoader: ImageLoader): Fetcher =
            VideoThumbFetcher(data, options)
    }
}

class VideoThumbKeyer : Keyer<VideoThumb> {
    override fun key(data: VideoThumb, options: Options): String = "${data.uri}#${data.maxSize}" + if (data.allowLarge) "#L" else ""
}

/**
 * Videonun içinden bulunan kareler. Büyük dosyalarda (2 GB'lık dizi bölümleri) saniyeler
 * sürebildiği için her video için bir kez, aynı anda tek bir kez hesaplanır ve uygulamanın
 * önbellek klasörüne kaydedilir; sonraki açılışlarda diskten gelir.
 */
private object FrameCache {
    private const val SIZE = 720
    private const val LARGE_BYTES = 300L * 1024 * 1024
    /** Büyük dosyada aramaya başlamadan önce ekrandaki diğer küçük resimlere verilen süre */
    private const val LARGE_HEAD_START_MS = 1500L
    private val locks = ConcurrentHashMap<String, Mutex>()
    /** Büyük dosyalar aynı anda en fazla bir tane aranır */
    private val largeLock = Mutex()

    suspend fun get(context: Context, uri: Uri, allowLarge: Boolean = false): Bitmap? {
        val file = File(context.cacheDir, "kareler/${uri.lastPathSegment}.jpg")
        // Daha önce bulunmuş kare her yerde kullanılır (büyük dosyanınki de)
        if (file.exists()) BitmapFactory.decodeFile(file.path)?.let { return it }
        // Çok büyük dosyalarda (2 GB'lık .ts dizi bölümleri) ortadan kare çıkarmak dosyanın neredeyse
        // tamamını okumak demek; telefonun kare çıkarma servisi de aynı anda tek iş yaptığı için
        // bütün diğer küçük resimler onu bekliyordu. Bunlarda yalnızca istenirse ([allowLarge]),
        // kısa bir beklemeden sonra, tek tek ve yalnızca hızlı anahtar karelerle aranır.
        val large = fileSize(context, uri) > LARGE_BYTES
        if (large && !allowLarge) return null
        val lock = locks.getOrPut(file.name) { Mutex() }
        return lock.withLock {
            if (file.exists()) BitmapFactory.decodeFile(file.path)?.let { return@withLock it }
            val frame = if (large) {
                delay(LARGE_HEAD_START_MS)
                largeLock.withLock { findFrame(context, uri, quick = true) }
            } else {
                findFrame(context, uri)
            }
            frame?.also { frame ->
                // Hepsi karanlık çıktıysa saklama; bir dahaki sefere yeniden denensin
                if (!isNearlyBlack(frame)) runCatching {
                    file.parentFile?.mkdirs()
                    file.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                }
            }
        }
    }

    private fun findFrame(context: Context, uri: Uri, quick: Boolean = false): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationUs = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
            // Kararmayla açılan videolarda başlangıç birkaç saniye simsiyah olabiliyor (5 sn'yi
            // geçeni de var); videonun üçte birine, yarısına, üçte ikisine ve sonlarına bakılır
            val positions = if (durationUs > 0) {
                if (quick) listOf(durationUs / 3, durationUs / 2)
                else listOf(durationUs / 3, durationUs / 2, durationUs * 2 / 3, durationUs * 85 / 100)
            } else {
                listOf(1_000_000L)
            }
            // Önce en yakın anahtar kareler (hızlı)
            var fallback: Bitmap? = null
            for (atUs in positions) {
                val sync = retriever.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                if (!isNearlyBlack(sync)) return scale(sync)
                fallback = fallback ?: sync
            }
            // Bazı videolarda tek anahtar kare en baştaki siyah kare; o zaman tam o andaki kare
            // çözülür (daha yavaş; büyük dosyalarda atlanır)
            if (!quick) for (atUs in positions.reversed()) {
                val exact = retriever.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST) ?: continue
                if (!isNearlyBlack(exact)) return scale(exact)
            }
            (fallback ?: retriever.frameAtTime)?.let { scale(it) }
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun fileSize(context: Context, uri: Uri): Long =
        runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } }.getOrNull() ?: Long.MAX_VALUE

    private fun scale(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= SIZE) return bitmap
        val ratio = SIZE.toFloat() / longest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
    }
}

/** Ortalama parlaklık çok düşükse (neredeyse simsiyah kare) true */
private fun isNearlyBlack(bitmap: Bitmap): Boolean = runCatching {
    // Donanım belleğindeki resmin piksellerine doğrudan bakılamıyor
    val readable = if (Build.VERSION.SDK_INT >= 26 && bitmap.config == Bitmap.Config.HARDWARE) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        bitmap
    }
    val small = Bitmap.createScaledBitmap(readable, 12, 12, true)
    var sum = 0.0
    for (y in 0 until 12) for (x in 0 until 12) {
        val c = small.getPixel(x, y)
        sum += 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
    }
    sum / 144 < 16
}.getOrDefault(false)
