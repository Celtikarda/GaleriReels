package com.celtikarda.galerireels

import androidx.annotation.StringRes
import java.time.Instant
import java.time.ZoneId

/**
 * Arama ve sıralama. Android'e dokunmaz, JVM testleriyle denenir (SortSearchTest).
 */

/** Reels ve arama sonuçlarının sırası (Reels'teki seçim kaydedilir) */
enum class SortOrder(@StringRes private val titleRes: Int) {
    /** Geçmişine göre karışım ([forYouOrder]); hiç sıra seçmemiş olanın sırası */
    FOR_YOU(R.string.sort_for_you),
    SHUFFLE(R.string.sort_shuffle),
    NEWEST(R.string.sort_newest),
    OLDEST(R.string.sort_oldest),
    LARGEST(R.string.sort_largest),
    LONGEST(R.string.sort_longest),
    MOST_WATCHED(R.string.sort_most_watched);

    val title: String get() = str(titleRes)

    /** Her açılışta değişen sıralar; aramada anlamsız, sıra değişince ekrandaki video başta kalır */
    val mixed: Boolean get() = this == FOR_YOU || this == SHUFFLE
}

/** Uygulama açılırken geçerli sıra: seçilmişse o, 2.1 öncesinde "yeniden eskiye" seçilmişse o, yoksa "Senin için" */
internal fun startSortOrder(saved: String?, shuffled: Boolean): SortOrder =
    SortOrder.entries.firstOrNull { it.name == saved } ?: if (shuffled) SortOrder.FOR_YOU else SortOrder.NEWEST

/** Listeyi verilen sıraya dizer; eşitlikte yeni olan önce gelir */
fun sortVideos(
    list: List<VideoItem>,
    order: SortOrder,
    viewsOf: (VideoItem) -> Int,
    /** Yalnız [SortOrder.FOR_YOU] bakar */
    tasteOf: (VideoItem) -> Taste = { Taste(views = viewsOf(it)) },
): List<VideoItem> = when (order) {
    SortOrder.FOR_YOU -> forYouOrder(list, tasteOf, System.currentTimeMillis())
    SortOrder.SHUFFLE -> list.shuffled()
    SortOrder.NEWEST -> list.sortedByDescending { it.dateMillis }
    SortOrder.OLDEST -> list.sortedBy { it.dateMillis }
    SortOrder.LARGEST -> list.sortedWith(compareByDescending<VideoItem> { it.sizeBytes }.thenByDescending { it.dateMillis })
    SortOrder.LONGEST -> list.sortedWith(compareByDescending<VideoItem> { it.durationMs }.thenByDescending { it.dateMillis })
    SortOrder.MOST_WATCHED -> {
        val views = list.associate { it.id to viewsOf(it) }
        list.sortedWith(compareByDescending<VideoItem> { views[it.id] ?: 0 }.thenByDescending { it.dateMillis })
    }
}

/**
 * Bir albüm açılırken kullanılacak başlangıç sırası: kullanıcının kendi listeleri eklenme sırasını
 * korur, diğer klasörler seçili küresel [order] sırasına göre dizilir.
 */
internal fun orderForAlbum(
    albumId: String,
    source: List<VideoItem>,
    order: SortOrder,
    viewsOf: (VideoItem) -> Int,
    tasteOf: (VideoItem) -> Taste = { Taste(views = viewsOf(it)) },
): List<VideoItem> =
    if (albumId.startsWith(Album.PLAYLIST_PREFIX)) source
    else sortVideos(source, order, viewsOf, tasteOf)

/**
 * Aramada büyük/küçük harf ve Türkçe harf farkı gözetilmez: "ŞARKI", "sarki", "Şarkı" aynı.
 * Alt çizgi, tire ve nokta boşluk sayılır ("VID_2024" içinde "2024" bulunur).
 */
fun foldForSearch(text: String): String {
    val sb = StringBuilder(text.length)
    for (c in text) {
        sb.append(
            when (c) {
                'İ', 'I', 'ı' -> 'i'
                'Ç', 'ç' -> 'c'
                'Ğ', 'ğ' -> 'g'
                'Ö', 'ö' -> 'o'
                'Ş', 'ş' -> 's'
                'Ü', 'ü' -> 'u'
                '_', '-', '.' -> ' '
                else -> c.lowercaseChar()
            }
        )
    }
    return sb.toString()
}

/**
 * Dosya adında, klasör adında ve yolunda arar; yazılan her kelime bulunmalı (sıra önemsiz).
 * Dört haneli bir sayı çekim yılıyla da eşleşir ("2024" → 2024'te çekilenler).
 * Boş aramada sonuç yok.
 */
fun searchVideos(list: List<VideoItem>, query: String, zone: ZoneId = ZoneId.systemDefault()): List<VideoItem> {
    val words = foldForSearch(query).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()
    return list.filter { video ->
        val haystack = foldForSearch("${video.name} ${video.albumName.orEmpty()} ${video.albumPath}")
        val year by lazy { Instant.ofEpochMilli(video.dateMillis).atZone(zone).year.toString() }
        words.all { word -> haystack.contains(word) || (word.length == 4 && word.all(Char::isDigit) && word == year) }
    }
}
