package com.celtikarda.galerireels

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.File

/**
 * "Şununla aç" ile başka bir uygulamadan (Dosyalar, WhatsApp, Telegram...) gelen video.
 * Önce galerideki karşılığı aranır; bulunamazsa sadece o dosyayı oynatmak için geçici bir [VideoItem] kurulur.
 * Dosya okuduğu için ana iş parçacığında çağrılmamalı.
 */
object ExternalVideo {

    /** Galerideki karşılığı: önce galeri numarası, sonra beğenilerin de kullandığı "ad|boyut" anahtarı */
    fun match(context: Context, uri: Uri, videos: List<VideoItem>): VideoItem? {
        if (uri.authority == MediaStore.AUTHORITY) {
            uri.lastPathSegment?.toLongOrNull()?.let { id ->
                videos.firstOrNull { it.id == id }?.let { return it }
            }
        }
        val (name, size) = nameAndSize(context, uri) ?: return null
        if (name == null || size <= 0) return null
        val key = "$name|$size"
        return videos.firstOrNull { it.key == key }
    }

    /** Galeride olmayan dosya için oynatıcıya verilecek öğe; dosya okunamıyorsa null */
    fun describe(context: Context, uri: Uri, intentType: String?): VideoItem? {
        val (rawName, size, modified) = runCatching { details(context, uri) }.getOrNull() ?: return null
        val name = rawName ?: uri.lastPathSegment?.substringAfterLast('/') ?: str(R.string.video)
        var durationMs = 0L
        var width = 0
        var height = 0
        runCatching {
            MediaMetadataRetriever().apply {
                try {
                    setDataSource(context, uri)
                    durationMs = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val w = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val h = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val rotation = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    val sideways = rotation == 90 || rotation == 270
                    width = if (sideways) h else w
                    height = if (sideways) w else h
                } finally {
                    release()
                }
            }
        }
        val key = "$name|$size"
        return VideoItem(
            // Galeri numaraları pozitif; dışarıdan gelenler negatif ve dosyaya göre sabit (oynatıcı önbelleği karışmasın)
            id = -1L - (key.hashCode().toLong() and 0x7fffffff),
            key = key,
            name = name,
            sizeBytes = size,
            favorite = false,
            uri = uri,
            dateMillis = modified,
            durationMs = durationMs,
            albumId = Album.EXTERNAL,
            albumName = null,
            albumPath = "",
            mimeType = context.contentResolver.getType(uri) ?: intentType,
            width = width,
            height = height,
        )
    }

    private fun nameAndSize(context: Context, uri: Uri): Pair<String?, Long>? =
        runCatching { details(context, uri) }.getOrNull()?.let { (name, size, _) -> name to size }

    /** Dosya adı, boyutu ve (biliniyorsa) değiştirilme tarihi */
    private fun details(context: Context, uri: Uri): Triple<String?, Long, Long> {
        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            val file = File(requireNotNull(uri.path))
            return Triple(file.name, file.length(), file.lastModified())
        }
        var name: String? = null
        var size = 0L
        var modified = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 && !c.isNull(it) }?.let { name = c.getString(it) }
                c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { size = c.getLong(it) }
                c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED).takeIf { it >= 0 && !c.isNull(it) }
                    ?.let { modified = c.getLong(it) }
            }
        }
        if (size <= 0) {
            size = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: 0L
        }
        return Triple(name, size.coerceAtLeast(0), modified)
    }
}
