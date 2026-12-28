package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class DailyReelTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private val now = 1_800_000_000_000L
    private val today = LocalDate.parse("2026-12-27")

    private fun item(id: Long, durationMs: Long = 20_000) = VideoItem(
        id = id, key = "k$id", name = "VID_$id.mp4", sizeBytes = 1_000, favorite = false, uri = dummyUri,
        dateMillis = now - id * 1_000, durationMs = durationMs,
        albumId = "DCIM/Camera", albumName = "Camera", albumPath = "DCIM/Camera", mimeType = null, width = 0, height = 0,
    )

    private val gallery = (1L..40L).map { item(it) }

    private fun pick(
        visible: List<VideoItem> = gallery, previous: DailyPicks? = null, day: LocalDate = today, seed: Int = 1,
        tasteOf: (VideoItem) -> Taste = { Taste() },
    ) = pickDaily(visible, previous, day, tasteOf, now, Random(seed))

    @Test
    fun picksTenDifferentItems() {
        val picks = pick()
        assertEquals(today, picks.day)
        assertEquals(10, picks.keys.toSet().size)
    }

    @Test
    fun staysTheSameAllDayEvenAfterWatching() {
        val morning = pick()
        val evening = pick(previous = morning, seed = 2) { if (it.key in morning.keys) Taste(views = 3, lastViewedAt = now) else Taste() }
        assertEquals(morning, evening)
    }

    @Test
    fun nextDayBringsNoneOfYesterdays() {
        val first = pick()
        val second = pick(previous = first, day = today.plusDays(1), seed = 2)
        assertEquals(10, second.keys.size)
        assertTrue(second.keys.none { it in first.keys })
    }

    @Test
    fun longVideosAreLeftOut() {
        val list = (1L..15L).map { item(it, durationMs = 3 * 60_000L) } + (16L..60L).map { item(it, durationMs = 3 * 60_000L + 1) }
        val picks = pick(visible = list)
        assertEquals(10, picks.keys.size)
        assertTrue(picks.keys.all { it.drop(1).toLong() <= 15 })
    }

    @Test
    fun aShortReelIsToppedUpWhenMoreItemsArrive() {
        val partial = pick(visible = gallery.take(4))
        assertEquals(4, partial.keys.size)
        val full = pick(previous = partial)
        assertEquals(partial.keys, full.keys.take(4))
        assertEquals(10, full.keys.toSet().size)
    }

    @Test
    fun deletedOrHiddenPicksAreReplacedTheSameDay() {
        val morning = pick()
        val gone = morning.keys.take(7).toSet()
        val later = pick(visible = gallery.filter { it.key !in gone }, previous = morning, seed = 2)
        assertEquals(morning.keys.drop(7), later.keys.take(3))
        assertEquals(10, later.keys.toSet().size)
        assertTrue(later.keys.none { it in gone })
    }

    @Test
    fun onlyLongVideosMakeNoReel() {
        val long = (1L..25L).map { item(it, durationMs = 10 * 60_000L) }
        assertEquals(0, dailyPool(long).size)
        assertEquals(30, dailyPool(long + (31L..60L).map { item(it) }).size)
    }

    @Test
    fun fewShortVideosAmongLongOnesAreNotRepeatedEveryDay() {
        val mixed = (1L..25L).map { item(it, durationMs = 10 * 60_000L) } + (31L..33L).map { item(it) }
        assertEquals(emptyList<VideoItem>(), dailyReel(emptyList(), mixed, pick(visible = mixed)))
    }

    @Test
    fun memoriesComeFirstAndTheRestIsFilledToTen() {
        val memories = listOf(gallery[30], gallery[31])
        val reel = dailyReel(memories, gallery, pick())
        assertEquals(memories, reel.take(2))
        assertEquals(10, reel.distinctBy { it.id }.size)
        assertEquals(10, reel.size)
    }

    @Test
    fun aMemoryThatIsAlsoPickedShowsOnce() {
        val picks = DailyPicks(today, gallery.take(10).map { it.key })
        val reel = dailyReel(listOf(gallery[0]), gallery, picks)
        assertEquals(gallery.take(10), reel)
    }

    @Test
    fun manyMemoriesNeedNoFilling() {
        assertEquals(gallery.take(12), dailyReel(gallery.take(12), gallery, pick()))
    }

    @Test
    fun smallGalleryShowsOnlyMemories() {
        val small = gallery.take(DAILY_MIN_GALLERY - 1)
        assertEquals(listOf(small[3]), dailyReel(listOf(small[3]), small, pick(visible = small)))
        assertEquals(emptyList<VideoItem>(), dailyReel(emptyList(), small, pick(visible = small)))
    }

    @Test
    fun deletedOrHiddenItemsDropOut() {
        val picks = DailyPicks(today, gallery.take(10).map { it.key })
        assertEquals(gallery.subList(5, 10), dailyReel(emptyList(), gallery.drop(5), picks))
    }

    @Test
    fun picksSurviveSaving() {
        val picks = DailyPicks(today, listOf("a b.mp4|12", "ç.mp4|3"))
        assertEquals(picks, DailyPicks.decode(picks.encode()))
        assertEquals(DailyPicks(today, emptyList()), DailyPicks.decode(DailyPicks(today, emptyList()).encode()))
        assertNull(DailyPicks.decode(null))
        assertNull(DailyPicks.decode("bozuk"))
    }
}
