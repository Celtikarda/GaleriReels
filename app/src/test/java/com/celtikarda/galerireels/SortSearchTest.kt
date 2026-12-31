package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SortSearchTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private fun millis(date: String): Long =
        LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun item(
        id: Long,
        name: String = "VID_$id.mp4",
        date: String = "2026-11-01",
        size: Long = 1_000,
        durationMs: Long = 60_000,
        album: String = "Camera",
        path: String = "DCIM/Camera",
    ) = VideoItem(
        id = id, key = "$name|$size", name = name, sizeBytes = size, favorite = false, uri = dummyUri,
        dateMillis = millis(date), durationMs = durationMs, albumId = path, albumName = album,
        albumPath = path, mimeType = null, width = 0, height = 0,
    )

    @Test
    fun sort_newestOldestLargestLongest() {
        val a = item(1, date = "2024-01-01", size = 300, durationMs = 10_000)
        val b = item(2, date = "2026-01-01", size = 100, durationMs = 90_000)
        val c = item(3, date = "2025-01-01", size = 200, durationMs = 50_000)
        val list = listOf(a, b, c)
        val none: (VideoItem) -> Int = { 0 }
        assertEquals(listOf(b, c, a), sortVideos(list, SortOrder.NEWEST, none))
        assertEquals(listOf(a, c, b), sortVideos(list, SortOrder.OLDEST, none))
        assertEquals(listOf(a, c, b), sortVideos(list, SortOrder.LARGEST, none))
        assertEquals(listOf(b, c, a), sortVideos(list, SortOrder.LONGEST, none))
    }

    @Test
    fun sort_mostWatched_tieGoesToNewer() {
        val a = item(1, date = "2024-01-01")
        val b = item(2, date = "2026-01-01")
        val c = item(3, date = "2025-01-01")
        val views = mapOf(1L to 5, 2L to 0, 3L to 0)
        assertEquals(listOf(a, b, c), sortVideos(listOf(c, b, a), SortOrder.MOST_WATCHED, { views.getValue(it.id) }))
    }

    @Test
    fun sort_shuffleKeepsEveryItem() {
        val list = (1L..20L).map { item(it) }
        assertEquals(list.map { it.id }.sorted(), sortVideos(list, SortOrder.SHUFFLE, { 0 }).map { it.id }.sorted())
    }

    @Test
    fun fold_ignoresCaseAndTurkishLetters() {
        assertEquals(foldForSearch("sarki"), foldForSearch("ŞARKI"))
        assertEquals(foldForSearch("istanbul"), foldForSearch("İSTANBUL"))
        assertEquals(foldForSearch("igdir"), foldForSearch("Iğdır"))
        assertEquals("vid 2024 mp4", foldForSearch("VID_2024.mp4"))
    }

    @Test
    fun search_matchesNameFolderAndAllWords() {
        val dogum = item(1, name = "Doğum günü.mp4", album = "WhatsApp Video", path = "Android/media/com.whatsapp/WhatsApp Video")
        val tatil = item(2, name = "tatil_deniz.mp4", album = "Camera")
        val other = item(3, name = "VID_3.mp4", album = "Download", path = "Download")
        val list = listOf(dogum, tatil, other)
        assertEquals(listOf(dogum), searchVideos(list, "DOGUM"))
        assertEquals(listOf(dogum), searchVideos(list, "whatsapp gunu"))
        assertEquals(listOf(tatil), searchVideos(list, "deniz camera"))
        assertEquals(emptyList<VideoItem>(), searchVideos(list, "deniz whatsapp"))
        assertEquals(listOf(other), searchVideos(list, "download"))
    }

    @Test
    fun search_yearMatchesCaptureDate() {
        val old = item(1, name = "a.mp4", date = "2024-06-01")
        val new = item(2, name = "b.mp4", date = "2026-06-01")
        assertEquals(listOf(old), searchVideos(listOf(old, new), "2024", ZoneOffset.UTC))
    }

    @Test
    fun search_blankQueryGivesNothing() {
        assertTrue(searchVideos(listOf(item(1)), "   ").isEmpty())
    }

    // --- Varsayılan sıra

    @Test
    fun startOrder_neverPickedMeansForYou() {
        assertEquals(SortOrder.FOR_YOU, startSortOrder(saved = null, shuffled = true))
    }

    @Test
    fun startOrder_pickedOrderIsKept() {
        assertEquals(SortOrder.SHUFFLE, startSortOrder(saved = "SHUFFLE", shuffled = true))
        assertEquals(SortOrder.LARGEST, startSortOrder(saved = "LARGEST", shuffled = false))
        // 2.1 öncesinde "yeniden eskiye" seçen
        assertEquals(SortOrder.NEWEST, startSortOrder(saved = null, shuffled = false))
    }

    @Test
    fun orderForAlbum_keepsAddedOrderForPlaylistsAndSortsFolders() {
        val oldest = item(1, name = "a.mp4", date = "2024-01-01", size = 100)
        val newest = item(2, name = "b.mp4", date = "2026-01-01", size = 500)
        val middle = item(3, name = "c.mp4", date = "2025-01-01", size = 300)
        val addedOrder = listOf(oldest, newest, middle)

        // Kendi listesi küresel sıra ne olursa olsun eklenme sırasını korur
        assertEquals(
            addedOrder,
            orderForAlbum(Album.PLAYLIST_PREFIX + "p1", addedOrder, SortOrder.NEWEST, viewsOf = { 0 }),
        )
        assertEquals(
            addedOrder,
            orderForAlbum(Album.PLAYLIST_PREFIX + "p1", addedOrder, SortOrder.LARGEST, viewsOf = { 0 }),
        )
        // Normal klasör seçili küresel sıraya göre dizilir
        assertEquals(
            listOf(newest, middle, oldest),
            orderForAlbum("camera_bucket", addedOrder, SortOrder.NEWEST, viewsOf = { 0 }),
        )
    }
}
