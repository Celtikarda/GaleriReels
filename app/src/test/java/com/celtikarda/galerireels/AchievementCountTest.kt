package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementCountTest {
    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private fun video(id: Long, albumId: String) = VideoItem(
        id = id,
        key = "v$id.mp4|100",
        name = "v$id.mp4",
        sizeBytes = 100L,
        favorite = false,
        uri = dummyUri,
        dateMillis = id * 1000L,
        durationMs = 5_000L,
        albumId = albumId,
        albumName = albumId,
        albumPath = albumId,
        mimeType = "video/mp4",
        width = 1080,
        height = 1920,
    )

    @Test
    fun unlockedCount_ignoresRemovedIds() {
        // 1.4'te kaldırılan rozetlerin id'leri eski kayıtlarda kalır; sayılmamalı ("13 / 8 açıldı" hatası)
        val saved = mapOf(achievements[0].id to 1L, achievements[1].id to 2L, "streak_7" to 3L, "views_100" to 4L)
        assertEquals(2, unlockedCount(saved))
    }

    @Test
    fun foldersAll_ignoresHiddenFolders() {
        val cam = video(1L, "cam")
        val wa = video(2L, "wa")
        val secret = video(3L, "secret")
        val visibleFolders = listOf(
            Album("cam", "Camera", 1, cam),
            Album("wa", "WhatsApp", 1, wa),
        )
        val visibleVideos = listOf(cam, wa)
        // Gizli klasör izlenmemiş olsa bile tüm görünür klasörler izlenince başarım açılır
        val (visited, total) = folderAchievementCounts(setOf(cam.key, wa.key), visibleVideos, visibleFolders)
        assertEquals(2L, visited)
        assertEquals(2L, total)
        val foldersAll = achievements.first { it.id == "folders_all" }
        assertTrue(foldersAll.isUnlocked(AchievementInput(2, 0, 0, visited, total, 0)))

        // Yalnız gizli klasördeki video izlendiyse görünür klasörlere sayılmaz
        val (visitedOnlyHidden, _) = folderAchievementCounts(setOf(cam.key, secret.key), visibleVideos, visibleFolders)
        assertEquals(1L, visitedOnlyHidden)
        assertFalse(foldersAll.isUnlocked(AchievementInput(2, 0, 0, visitedOnlyHidden, total, 0)))
    }
}
