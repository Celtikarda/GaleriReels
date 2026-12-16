package com.celtikarda.galerireels

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Yıl özeti afişini paylaşır ya da galeriye kaydeder. Ekrandaki afiş resme çevrilip
 * 1080×1920'ye büyütülür (hikâye / durum boyutu).
 */
object YearPosterExport {

    private const val W = 1080
    private const val H = 1920

    private fun scaled(bitmap: Bitmap): Bitmap = Bitmap.createScaledBitmap(bitmap, W, H, true)

    suspend fun share(context: Context, bitmap: Bitmap, year: Int) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "paylasim").apply { mkdirs() }
            File(dir, "galerireels-$year.png").also { out ->
                out.outputStream().use { scaled(bitmap).compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, str(R.string.share_recap)))
    }

    /** Pictures/GaleriReels klasörüne PNG yazar; başarılıysa true */
    suspend fun saveToGallery(context: Context, bitmap: Bitmap, year: Int): Boolean = withContext(Dispatchers.IO) {
        val name = "galerireels-$year-${System.currentTimeMillis() / 1000}.png"
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GaleriReels")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { scaled(bitmap).compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return@runCatching false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                // Android 8-9: yazma izni (veri klasörü için istenmişti) gerekir; yoksa hata döner
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "GaleriReels").apply { mkdirs() }
                val file = File(dir, name)
                file.outputStream().use { scaled(bitmap).compress(Bitmap.CompressFormat.PNG, 100, it) }
                android.media.MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("image/png"), null)
                true
            }
        }.getOrDefault(false)
    }
}
