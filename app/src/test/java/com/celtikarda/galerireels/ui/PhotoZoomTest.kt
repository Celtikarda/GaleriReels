package com.celtikarda.galerireels.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoZoomTest {
    private val page = Size(1000f, 2000f)

    private fun state(ratio: Float = 0.5f) = PhotoZoomState().also { it.ratio = ratio }

    @Test
    fun pinch_keepsPointUnderFingers() {
        val s = state()
        val finger = Offset(700f, 1300f)
        val fromCenter = finger - Offset(500f, 1000f)
        s.transform(finger, Offset.Zero, 2f, page)
        // Parmağın altındaki nokta büyüyünce de aynı yerde kalır
        assertEquals(fromCenter.x, fromCenter.x * s.scale + s.offset.x, 0.01f)
        assertEquals(fromCenter.y, fromCenter.y * s.scale + s.offset.y, 0.01f)
    }

    @Test
    fun scale_staysBetweenOneAndMax() {
        val s = state()
        s.transform(Offset(500f, 1000f), Offset.Zero, 50f, page)
        assertEquals(PHOTO_MAX_SCALE, s.scale, 0f)
        s.transform(Offset(500f, 1000f), Offset.Zero, 0.001f, page)
        assertEquals(1f, s.scale, 0f)
        assertEquals(Offset.Zero, s.offset)
    }

    @Test
    fun pan_stopsAtPhotoEdge() {
        val s = state()
        s.transform(Offset(500f, 1000f), Offset.Zero, 2f, page)
        s.transform(Offset(500f, 1000f), Offset(9999f, -9999f), 1f, page)
        assertEquals(Offset(500f, -1000f), s.offset)
    }

    @Test
    fun pan_widePhotoShorterThanPage_staysCenteredVertically() {
        // 2:1 fotoğraf 1000x500 sığar; 2 katında 2000x1000, hâlâ sayfadan kısa
        val s = state(ratio = 2f)
        s.transform(Offset(500f, 1000f), Offset.Zero, 2f, page)
        s.transform(Offset(500f, 1000f), Offset(300f, 300f), 1f, page)
        assertEquals(Offset(300f, 0f), s.offset)
    }

    @Test
    fun zoomed_onlyWhenVisiblyLarger() {
        val s = state()
        assertFalse(s.zoomed)
        s.transform(Offset(500f, 1000f), Offset.Zero, 1.5f, page)
        assertTrue(s.zoomed)
        s.reset()
        assertFalse(s.zoomed)
        assertEquals(Offset.Zero, s.offset)
    }
}
