package com.celtikarda.galerireels.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarTest {
    @Test
    fun normalPhoneUsesTheDesignedWidths() {
        val fit = fitBar(labelDp = 58f, maxDp = 336f)
        assertEquals(130f, fit.activeDp)
        assertEquals(58f, fit.idleDp)
        assertEquals(320f, fit.totalDp)
    }

    @Test
    fun tabsAfterTheActiveOneMakeRoomForItsName() {
        val fit = fitBar(58f, 336f)
        assertEquals(listOf(8f, 138f, 196f, 254f), (0..3).map { fit.leftOf(it, active = 0) })
        assertEquals(listOf(8f, 66f, 124f, 182f), (0..3).map { fit.leftOf(it, active = 3) })
    }

    @Test
    fun narrowScreenAndBigTextStillFitWithTouchableTabs() {
        for (width in listOf(296f, 336f, 369f)) for (label in listOf(58f, 78f)) {
            val fit = fitBar(label, width)
            assertTrue("$width/$label idle ${fit.idleDp}", fit.idleDp >= 44f)
            assertTrue("$width/$label total ${fit.totalDp}", fit.totalDp <= width)
        }
    }

    @Test
    fun longWordShrinksOnlyWhenItWouldBreak() {
        assertEquals(1f, wordScale(60, 60f))
        assertEquals(1f, wordScale(60, 0f))
        assertTrue(90 * wordScale(90, 60f) < 60f)
    }
}
