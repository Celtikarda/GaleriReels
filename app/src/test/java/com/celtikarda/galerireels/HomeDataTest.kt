package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.YearMonth

class HomeDataTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private fun item(id: Long) = VideoItem(
        id = id, key = "VID_$id|1000", name = "VID_$id.mp4", sizeBytes = 1_000, favorite = false, uri = dummyUri,
        dateMillis = id, durationMs = 60_000, albumId = "DCIM/Camera", albumName = "Camera",
        albumPath = "DCIM/Camera", mimeType = null, width = 0, height = 0, isPhoto = false,
    )

    private val a = item(1)
    private val b = item(2)

    /** Her çağrıda aynı içerik, yeni nesneler: arka planda yeniden hesaplanmış gibi */
    private fun data(views: Int = 1) = HomeData(
        mode = MediaMode.VIDEOS,
        counts = mapOf(MediaMode.VIDEOS to 2, MediaMode.PHOTOS to 0, MediaMode.ALL to 2),
        collections = listOf(Album(Album.ALL, "Tüm videolar", 2, a)),
        folders = listOf(Album("DCIM/Camera", "Camera", 2, a)),
        hiddenCount = 0,
        recap = MonthlyRecap(YearMonth.of(2026, 12), views, 1, 0L, 1, 0L, 0, emptyList(), null),
        yearRecap = null,
        memories = listOf(b), today = emptyList(),
        reels = listOf(MonthReel(YearMonth.of(2026, 12), listOf(a, b))),
        mosaic = listOf(MosaicTile(a, views, TileSize.BIG)),
        mostLiked = listOf(a),
        years = listOf(2026, 2025),
        recent = listOf(RecentItem(a, views)),
        freeable = 1_000L,
    )

    @Test
    fun sameContentKeepsTheOldObject() {
        val old = data()
        assertSame(old, data().reusing(old))
    }

    @Test
    fun onlyChangedPartsAreNew() {
        val old = data(views = 1)
        val merged = data(views = 2).reusing(old)
        // Değişmeyen bölümler aynı nesne: ana ekran onları yeniden kurmaz
        assertSame(old.reels, merged.reels)
        assertSame(old.collections, merged.collections)
        assertSame(old.folders, merged.folders)
        assertSame(old.memories, merged.memories)
        assertSame(old.mostLiked, merged.mostLiked)
        assertSame(old.years, merged.years)
        assertSame(old.counts, merged.counts)
        // İzlenince değişenler yeni
        assertNotSame(old.mosaic, merged.mosaic)
        assertEquals(2, merged.mosaic.single().views)
        assertEquals(2, merged.recent.single().views)
        assertEquals(2, merged.recap.totalViews)
        assertEquals(data(views = 2), merged)
    }
}
