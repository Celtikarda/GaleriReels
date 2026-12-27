package com.celtikarda.galerireels.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.celtikarda.galerireels.MosaicCell
import com.celtikarda.galerireels.TestStrings
import com.celtikarda.galerireels.TileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeMotionTest {
    @Test
    fun videoLandsWhereThePlayerShowsIt() {
        // Dikey ekran: yatay video ortada bant, dikey video tam boy
        assertEquals(Rect(0f, 896.25f, 1080f, 1503.75f), fitInside(16f / 9f, Size(1080f, 2400f)))
        assertEquals(Rect(0f, 240f, 1080f, 2160f), fitInside(9f / 16f, Size(1080f, 2400f)))
        // Yatay ekranda dikey video
        val wide = fitInside(9f / 16f, Size(2400f, 1080f))
        assertEquals(1080f, wide.height)
        assertEquals(1200f, wide.center.x)
    }

    @Test
    fun imageAlwaysCoversTheFrame() {
        assertEquals(Size(320f, 180f), coverSize(Size(1920f, 1080f), Size(100f, 180f)))
        assertEquals(177.78f, coverSize(Size(1080f, 1920f), Size(100f, 170f)).height, 0.01f)
        // Boyutu bilinmeyen resim alanı doldurur, sıfıra bölünmez
        assertEquals(Size(100f, 50f), coverSize(Size(0f, 0f), Size(100f, 50f)))
    }

    private val big = MosaicCell(0, 0) to TileSize.BIG
    private val tall = MosaicCell(2, 0) to TileSize.TALL

    @Test
    fun swappedTilesStartFromTheirOldPlaces() {
        val shifts = mosaicShifts(mapOf(1L to big, 2L to tall), mapOf(2L to big, 1L to tall))
        assertEquals(TileShift(dx = 1.5f, dy = 0f, scale = kotlin.math.sqrt(0.5f)), shifts[2L])
        assertEquals(-1.5f, shifts.getValue(1L).dx)
    }

    @Test
    fun nothingMovesWhenOrderIsSameOrListIsDifferent() {
        val same = mapOf(1L to big, 2L to tall)
        assertTrue(mosaicShifts(same, same).isEmpty())
        // Medya modu değişti: ortak kutu yok
        assertTrue(mosaicShifts(same, mapOf(8L to big, 9L to tall)).isEmpty())
        assertTrue(mosaicShifts(emptyMap(), same).isEmpty())
    }

    @Test
    fun menuStatusTexts() {
        TestStrings.use("tr")
        assertEquals("Kapalı", abLoopText(null))
        assertEquals("A 0:05, B'yi seç", abLoopText(5_000L to null))
        assertEquals("0:05 - 0:12", abLoopText(5_000L to 12_000L))
        assertEquals(15, sleepMinutesLeft(900_000L, 0L))
        assertEquals(1, sleepMinutesLeft(10_000L, 9_999L))
        assertEquals(2, sleepMinutesLeft(60_001L, 0L))
        TestStrings.use("en")
        assertEquals("A 0:05, pick B", abLoopText(5_000L to null))
    }
}
