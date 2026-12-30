package com.celtikarda.galerireels

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.widget.RemoteViews
import androidx.core.content.edit
import java.util.concurrent.Executors

/**
 * 4×2 "Bugünün Makarası" ana ekran widget'ı (Seçenek 1).
 * Üstte başlık + kare sayısı + kehribar oynat düğmesi, altta günün ilk 3 karesi; dokununca doğrudan
 * Bugünün Makarası oynatıcısı açılır.
 */
class DailyReelWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pending = goAsync()
        executor.execute {
            try {
                for (id in appWidgetIds) {
                    appWidgetManager.updateAppWidget(id, buildViews(context))
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val PREFS = "daily_widget"
        private const val KEY_COUNT = "count"
        private const val KEY_URIS = "uris"
        private const val THUMB_W = 320
        private const val THUMB_H = 240
        private val THUMB_IDS = intArrayOf(R.id.widget_thumb_1, R.id.widget_thumb_2, R.id.widget_thumb_3)
        private val executor = Executors.newSingleThreadExecutor()

        /** Günün makarası güncellendiğinde son 3 kareyi kaydeder ve varsa kurulu widget'ları yeniler */
        fun sync(context: Context, items: List<VideoItem>) {
            val app = context.applicationContext
            val uris = items.take(3).joinToString("\n") { it.uri.toString() }
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                putInt(KEY_COUNT, items.size)
                putString(KEY_URIS, uris)
            }
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, DailyReelWidget::class.java))
            if (ids.isEmpty()) return
            executor.execute {
                val views = buildViews(app)
                for (id in ids) {
                    manager.updateAppWidget(id, views)
                }
            }
        }

        private fun buildViews(context: Context): RemoteViews {
            val localized = AppLanguage.wrap(context)
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val count = prefs.getInt(KEY_COUNT, 0)
            val uris = prefs.getString(KEY_URIS, null)
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                .orEmpty()

            val views = RemoteViews(context.packageName, R.layout.widget_daily_reel)
            views.setTextViewText(R.id.widget_title, localized.getString(R.string.today_reel))
            val subtitle = if (count > 0) {
                localized.getString(R.string.widget_daily_count, count)
            } else {
                localized.getString(R.string.widget_daily_empty)
            }
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            THUMB_IDS.forEachIndexed { index, viewId ->
                val bmp = uris.getOrNull(index)?.let { loadThumb(context, Uri.parse(it)) }
                if (bmp != null) {
                    views.setImageViewBitmap(viewId, bmp)
                } else {
                    views.setImageViewResource(viewId, R.drawable.widget_thumb_bg)
                }
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MemoryAlarm.EXTRA_OPEN_MEMORIES, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pi = PendingIntent.getActivity(context, 4270, openIntent, flags)
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            return views
        }

        private fun loadThumb(context: Context, uri: Uri): Bitmap? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(THUMB_W, THUMB_H), null)
            } else {
                val id = uri.lastPathSegment?.toLongOrNull() ?: return@runCatching null
                @Suppress("DEPRECATION")
                val raw = MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver,
                    id,
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    null,
                ) ?: context.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                raw?.let { ThumbnailUtils.extractThumbnail(it, THUMB_W, THUMB_H) }
            }
        }.getOrNull()
    }
}
