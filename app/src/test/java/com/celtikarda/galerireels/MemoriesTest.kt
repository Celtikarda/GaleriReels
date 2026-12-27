package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** "Tarihte bugün" yılbaşında: yıl sayısı değişti diye birkaç günlük video "1 yıl önce" olmaz */
class MemoriesTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private fun item(id: Long, date: String) = VideoItem(
        id = id, key = "k$id", name = "VID_$id.mp4", sizeBytes = 1_000, favorite = false, uri = dummyUri,
        dateMillis = LocalDate.parse(date).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), durationMs = 60_000,
        albumId = "a", albumName = "Camera", albumPath = "a", mimeType = null, width = 0, height = 0,
    )

    private fun found(today: String, vararg items: VideoItem) = Memories.find(items.toList(), LocalDate.parse(today)).map { it.id }

    @Test
    fun newYear_daysOldVideoIsNotAMemory() {
        assertEquals(emptyList<Long>(), found("2027-01-01", item(1, "2026-12-31"), item(2, "2026-12-30")))
    }

    @Test
    fun newYear_lastYearsNewYearsEveIsAMemory() {
        assertEquals(listOf(1L), found("2027-01-01", item(1, "2025-12-31")))
    }

    @Test
    fun newYear_yearsAgoCountsTheAnniversaryNotTheCalendarYear() {
        assertEquals(1, Memories.yearsAgo(item(1, "2025-12-31"), LocalDate.parse("2027-01-01")))
        assertEquals(3, Memories.yearsAgo(item(1, "2023-12-31"), LocalDate.parse("2027-01-02")))
        assertEquals(2, Memories.yearsAgo(item(1, "2024-06-10"), LocalDate.parse("2026-06-12")))
    }

    @Test
    fun yearEnd_januaryVideoOfThisYearCountsAsOneYear() {
        val video = item(1, "2026-01-01")
        assertEquals(listOf(1L), found("2026-12-31", video))
        assertEquals(1, Memories.yearsAgo(video, LocalDate.parse("2026-12-31")))
    }
}
