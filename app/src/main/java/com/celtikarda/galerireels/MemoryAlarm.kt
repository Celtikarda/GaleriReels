package com.celtikarda.galerireels

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Her akşam 19:00–19:30 arasında bir kez uyanır ve en çok bir bildirim atar (kendi sesimizle):
 * geçmiş yıllarda tam bugün çekilmiş video varsa "Geçen yıl bugün", yoksa birkaç gündür girilmediyse
 * "Bugünün makarası hazır". 31 Aralık'ta "özetin hazır". Hangisi atılacak: [eveningNotice].
 * Tam saat izni gerekmesin diye esnek pencere kullanılır.
 */
object MemoryAlarm {

    private const val TAG = "GaleriAnilar"
    const val CHANNEL_ID = "galerireels_memories"
    private const val NOTIFICATION_ID = 1907
    private const val WINDOW_MS = 30L * 60 * 1000

    /** Bildirime dokununca MainActivity'ye giden işaretler */
    const val EXTRA_OPEN_MEMORIES = "open_memories"
    const val EXTRA_OPEN_YEAR_RECAP = "open_year_recap"

    fun schedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val at = nextTrigger(ZonedDateTime.now()).toInstant().toEpochMilli()
        am.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, alarmIntent(context))
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0, Intent(context, Receiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Bildirim izni var mı (Android 13+ ayrıca sorulur) */
    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        // Kanal varsa yalnızca adı ve açıklaması güncellenir, kullanıcının ayarları kalır
        val sound = Uri.parse("android.resource://${context.packageName}/${R.raw.memories}")
        val channel = NotificationChannel(CHANNEL_ID, str(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = str(R.string.notif_channel_desc)
            setSound(
                sound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
        }
        nm.createNotificationChannel(channel)
    }

    /** Bugün bildirim gerekiyorsa atar. Arka planda çağrılır (medya listesini okur). */
    suspend fun check(context: Context, today: LocalDate = LocalDate.now()) {
        val prefs = context.getSharedPreferences(StatsStore.PREFS, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(StatsStore.KEY_MEMORIES_NOTIFY, true)
        val allowed = canNotify(context)
        val media = MediaAccess.current(context)
        if (!enabled || !allowed || media == MediaAccess.NONE) {
            Log.i(TAG, "atlandı: ayar=$enabled izin=$allowed medya=$media")
            return
        }

        val saved = runCatching {
            AtomicFile(File(context.filesDir, DataFolder.DATA_FILE)).readFully().toString(Charsets.UTF_8).let(StatsStore::parse)
        }.getOrNull()
        val hidden = saved?.hiddenAlbums.orEmpty()
        // Dokununca açılan "Tarihte bugün" seçili türü gösterir; bildirim de aynı türü saymalı
        val mode = MediaMode.entries.firstOrNull { it.name == prefs.getString(StatsStore.KEY_MEDIA_MODE, null) } ?: MediaMode.VIDEOS
        val items = itemsIn(
            mode,
            videos = if (mode == MediaMode.PHOTOS) emptyList() else MediaRepository.loadVideos(context),
            photos = if (mode == MediaMode.VIDEOS) emptyList() else MediaRepository.loadPhotos(context),
        )
        val visible = items.filter { it.albumId !in hidden }
        val memories = exactDayMemories(items, today, hidden)
        val recapYear = recapNoticeYear(today)?.takeIf { year ->
            saved != null && buildYearRecap(year, visible, saved.days, saved.cleaned, saved.activeDays, 0).showable
        }
        val away = daysAway(saved?.activeDays.orEmpty(), today)
        val notice = eveningNotice(recap = recapYear != null, memories = memories.size, gallery = dailyPool(visible).size, daysAway = away)
        Log.i(TAG, "kontrol: ${memories.size} anı, özet=$recapYear, $away gündür girilmedi: $notice")
        if (notice == null) return

        ensureChannel(context)
        val memoryLine = if (memories.isEmpty()) null else plural(
            when (mode) {
                MediaMode.VIDEOS -> R.plurals.notif_mem_body
                MediaMode.PHOTOS -> R.plurals.notif_mem_body_photos
                MediaMode.ALL -> R.plurals.notif_mem_body_items
            },
            memories.size, memories.size,
        )
        val (title, body) = when (notice) {
            Notice.RECAP -> str(R.string.notif_recap_title, recapYear!!) to listOfNotNull(str(R.string.notif_recap_body), memoryLine).joinToString("\n")
            Notice.MEMORY -> memoryTitle(memoryYears(memories, today)) to memoryLine!!
            Notice.DAILY -> str(R.string.notif_daily_title) to str(R.string.notif_daily_body)
        }
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            if (notice == Notice.RECAP) putExtra(EXTRA_OPEN_YEAR_RECAP, recapYear) else putExtra(EXTRA_OPEN_MEMORIES, true)
        }
        val tap = PendingIntent.getActivity(context, 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        // Kilit ekranında video karesi görünmesin diye bildirimde küçük resim yok
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tab_reel)
            .setColor(0xFFFFB547.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification) }
    }

    /** "Geçen yıl bugün", "3 yıl önce bugün", "1 ve 3 yıl önce bugün" */
    private fun memoryTitle(years: List<Int>): String = when {
        years == listOf(1) -> str(R.string.notif_last_year)
        years.size == 1 -> str(R.string.notif_years_ago, years[0].toString())
        else -> str(R.string.notif_years_ago, str(R.string.list_two, years.dropLast(1).joinToString(", "), years.last()))
    }

    /** Alarm çalınca: kontrol et, yarın için yeniden kur */
    class Receiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            Log.i(TAG, "alarm çaldı")
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    check(context)
                } catch (e: Exception) {
                    Log.w(TAG, "kontrol başarısız", e)
                } finally {
                    schedule(context)
                    pending.finish()
                }
            }
        }
    }

    /** Telefon yeniden açılınca, saat ya da saat dilimi değişince alarmı yeniden kurar */
    class RescheduleReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            schedule(context)
        }
    }
}
