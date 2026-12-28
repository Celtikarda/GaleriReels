package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ForYouTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    private fun item(id: Long, ageDays: Long = 400, durationMs: Long = 20_000, path: String = "DCIM/Camera") = VideoItem(
        id = id, key = "k$id", name = "VID_$id.mp4", sizeBytes = 1_000, favorite = false, uri = dummyUri,
        dateMillis = now - ageDays * day, durationMs = durationMs, albumId = path, albumName = path.substringAfterLast('/'),
        albumPath = path, mimeType = null, width = 0, height = 0,
    )

    private fun order(items: List<VideoItem>, taste: Map<Long, Taste> = emptyMap(), seed: Int = 1) =
        forYouOrder(items, { taste[it.id] ?: Taste() }, now, Random(seed)).map { it.id }

    private fun seen(daysAgo: Long, loved: Boolean = false, likes: Int = 0) =
        Taste(views = 2, loved = loved, likes = likes, lastViewedAt = now - daysAgo * day)

    @Test
    fun keepsEveryVideoExactlyOnce() {
        val items = (1L..60L).map { item(it) }
        val taste = items.filter { it.id % 3 == 0L }.associate { it.id to seen(it.id, loved = it.id % 2 == 0L) }
        assertEquals(items.map { it.id }, order(items, taste).sorted())
    }

    @Test
    fun watchedInTheLastDaysGoesToTheEnd_justWatchedVeryLast() {
        val items = (1L..20L).map { item(it) }
        val taste = mapOf(5L to seen(0), 6L to seen(2), 7L to seen(1))
        assertEquals(listOf(6L, 7L, 5L), order(items, taste).takeLast(3))
    }

    @Test
    fun startMixesLovedForgottenAndNeverWatched() {
        val items = (1L..90L).map { item(it) }
        val taste = (1L..30L).associateWith { seen(60, loved = true, likes = 1) } + (31L..60L).associateWith { seen(60) }
        repeat(20) { seed ->
            val start = order(items, taste, seed).take(8)
            assertTrue("beğenilen yok: $start", start.any { it in 1L..30L })
            assertTrue("izlenmiş eski yok: $start", start.any { it in 31L..60L })
            assertTrue("hiç izlenmemiş yok: $start", start.any { it in 61L..90L })
        }
    }

    @Test
    fun firstDay_clipsShorterThan3SecondsAndScreenRecordingsRarelyLead() {
        val good = (1L..50L).map { item(it) }
        val junk = (51L..75L).map { item(it, durationMs = 1_000) } + (76L..100L).map { item(it, path = "Movies/ScreenRecord") }
        val lead = (0 until 200).count { seed -> order(junk + good, seed = seed).first() > 50L }
        assertTrue("200 açılışın $lead tanesi çöple başladı", lead < 40)
    }

    @Test
    fun differentEveryTime() {
        val items = (1L..50L).map { item(it) }
        assertNotEquals(order(items, seed = 1), order(items, seed = 2))
    }

    @Test
    fun emptyAndSingleListsAreFine() {
        assertEquals(emptyList<Long>(), order(emptyList()))
        assertEquals(listOf(1L), order(listOf(item(1))))
    }

    // --- Şeritten açma

    @Test
    fun startingAt_continuesWithTheNeighbourThenWrapsAround() {
        val list = (1L..5L).map { item(it) }
        assertEquals(listOf(3L, 4L, 5L, 1L, 2L), startingAt(list, list[2]).map { it.id })
    }

    @Test
    fun startingAt_videoNotInTheListComesFirst() {
        val list = (1L..3L).map { item(it) }
        assertEquals(listOf(9L, 1L, 2L, 3L), startingAt(list, item(9)).map { it.id })
    }
}
