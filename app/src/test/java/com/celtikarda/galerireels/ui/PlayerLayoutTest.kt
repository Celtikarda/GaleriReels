package com.celtikarda.galerireels.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLayoutTest {

    @Test
    fun densityThresholds() {
        assertEquals(PlayerDensity.REGULAR, playerDensity(917f))
        assertEquals(PlayerDensity.REGULAR, playerDensity(560f))
        assertEquals(PlayerDensity.COMPACT, playerDensity(559f))
        assertEquals(PlayerDensity.COMPACT, playerDensity(360f))
        assertEquals(PlayerDensity.TIGHT, playerDensity(359f))
    }

    @Test
    fun photoRailHasNoSpeed() {
        assertEquals(
            listOf(RailAction.LIKE, RailAction.SHARE, RailAction.LOCK),
            railActions(isPhoto = true, deleting = false)
        )
        assertEquals(
            listOf(RailAction.LIKE, RailAction.SHARE, RailAction.SPEED, RailAction.LOCK),
            railActions(isPhoto = false, deleting = false)
        )
        assertEquals(
            listOf(RailAction.DELETE, RailAction.LIKE, RailAction.SHARE, RailAction.SPEED, RailAction.LOCK),
            railActions(isPhoto = false, deleting = true)
        )
    }

    @Test
    fun phonePortraitFitsEverything() {
        val m = playerMetrics(PlayerDensity.REGULAR)
        val fit = fitRail(railActions(false, true), railBudgetDp(917f, 24f, 48f, m), m)
        assertTrue(fit.overflow.isEmpty())
    }

    @Test
    fun deleteModeOnShortLandscapeOverflowsLockFirst() {
        val m = playerMetrics(PlayerDensity.COMPACT)
        val fit = fitRail(railActions(false, true), 240f, m)
        assertEquals(
            listOf(RailAction.DELETE, RailAction.LIKE, RailAction.SHARE, RailAction.SPEED),
            fit.shown
        )
        assertEquals(listOf(RailAction.LOCK), fit.overflow)
    }

    @Test
    fun tightNeverDropsLikeOrDelete() {
        val m = playerMetrics(PlayerDensity.TIGHT)
        val fit = fitRail(railActions(false, true), 50f, m)
        assertEquals(listOf(RailAction.DELETE, RailAction.LIKE), fit.shown)
    }

    @Test
    fun frameNumberPads() {
        assertEquals("0001", frameNumber(1))
        assertEquals("0214", frameNumber(214))
        assertEquals("1284", frameNumber(1284))
        assertEquals("12345", frameNumber(12345))
    }

    @Test
    fun watchOrdinalIsStableAcrossTheCount() {
        assertEquals(12, watchOrdinal(views = 11, countedNow = false))
        assertEquals(12, watchOrdinal(views = 12, countedNow = true))
        assertEquals(1, watchOrdinal(views = 0, countedNow = false))
    }

    @Test
    fun pillHiddenOnLastAndInDeleteMode() {
        assertFalse(pillShown(hasNext = false, deleting = false))
        assertFalse(pillShown(hasNext = true, deleting = true))
        assertTrue(pillShown(hasNext = true, deleting = false))
    }
}
