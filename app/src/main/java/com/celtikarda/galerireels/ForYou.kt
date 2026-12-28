package com.celtikarda.galerireels

import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

/*
 * "Senin için" sırası. Tamamen telefondaki kayıttan hesaplanır, Android'e dokunmaz (ForYouTest).
 */

/** Bir videoyla geçmişin: sıralamanın baktığı her şey */
data class Taste(
    val views: Int = 0,
    /** Beğenildi ya da favorilerde */
    val loved: Boolean = false,
    val likes: Int = 0,
    val lastViewedAt: Long = 0,
)

private const val DAY_MS = 24L * 60 * 60 * 1000
/** Bu kadar yakında izlenen video sona gider */
private const val REST_DAYS = 3
/** Bundan eski çekimler hiç izlenmemişler arasında öne çıkar: unutulmuş anılar */
private const val OLD_DAYS = 180

private enum class Pool { UNSEEN, LOVED, FORGOTTEN }

/** Akışın karışımı; bir kümede video kalmayınca sırası atlanır */
private val pattern = listOf(Pool.LOVED, Pool.UNSEEN, Pool.FORGOTTEN, Pool.UNSEEN, Pool.LOVED, Pool.UNSEEN)

/**
 * Sevip uzun süredir açmadıkların, hiç izlemediklerin ve unuttukların dönüşümlü gelir; her küme kendi
 * içinde ağırlıklı karışıktır, yani sıra her açılışta değişir. Son [REST_DAYS] günde izlenenler en
 * sona kalır, en son izlenen en sonda. Çok kısa videolar ve ekran kayıtları nadiren öne çıkar.
 */
fun forYouOrder(list: List<VideoItem>, tasteOf: (VideoItem) -> Taste, now: Long, random: Random = Random.Default): List<VideoItem> {
    val recent = ArrayList<Pair<VideoItem, Long>>()
    val pools = Pool.entries.associateWith { ArrayList<Pair<VideoItem, Double>>() }
    for (item in list) {
        val taste = tasteOf(item)
        val restDays = if (taste.lastViewedAt > 0) (now - taste.lastViewedAt).toDouble() / DAY_MS else null
        if (restDays != null && restDays < REST_DAYS) {
            recent += item to taste.lastViewedAt
            continue
        }
        // Ne kadar uzun süredir açılmadıysa o kadar öne; bir yıldan sonrası fark etmez
        val longing = 1 + (restDays ?: 0.0).coerceIn(0.0, 365.0) / 30
        val (pool, base) = when {
            taste.loved -> Pool.LOVED to longing * (1 + ln(1.0 + taste.likes))
            taste.views == 0 -> Pool.UNSEEN to if (now - item.dateMillis > OLD_DAYS * DAY_MS) 2.0 else 1.0
            else -> Pool.FORGOTTEN to longing
        }
        val dull = SmartCleanup.isShortVideo(item) || SmartCleanup.isScreenCapture(item)
        pools.getValue(pool) += item to if (dull && !taste.loved) base * 0.1 else base
    }
    val queues = pools.mapValues { (_, items) -> ArrayDeque(weightedShuffle(items, random)) }
    return buildList(list.size) {
        while (queues.values.any { it.isNotEmpty() }) {
            pattern.forEach { pool -> queues.getValue(pool).removeFirstOrNull()?.let(::add) }
        }
        recent.sortedBy { it.second }.mapTo(this) { it.first }
    }
}

/** Ağırlığı büyük olan öne gelme şansı yüksek olacak biçimde karıştırır (Efraimidis-Spirakis) */
private fun weightedShuffle(items: List<Pair<VideoItem, Double>>, random: Random): List<VideoItem> =
    items.map { (item, weight) -> item to random.nextDouble().pow(1 / weight) }
        .sortedByDescending { it.second }
        .map { it.first }

/** Listeyi [first]'ten başlatır: kaydırınca ekrandaki sırayla sonraki gelir, sondan başa dönülür */
fun startingAt(list: List<VideoItem>, first: VideoItem): List<VideoItem> {
    val start = list.indexOfFirst { it.id == first.id }
    return if (start < 0) listOf(first) + list else list.drop(start) + list.take(start)
}
