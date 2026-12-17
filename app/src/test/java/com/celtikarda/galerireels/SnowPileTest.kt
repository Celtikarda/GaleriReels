package com.celtikarda.galerireels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SnowPileTest {

    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun season_dates() {
        assertEquals(Season.NONE, seasonOf(d("2026-11-30")))
        assertEquals(Season.SNOW, seasonOf(d("2026-12-01")))
        assertEquals(Season.SNOW, seasonOf(d("2026-12-30")))
        assertEquals(Season.NEW_YEAR, seasonOf(d("2026-12-31")))
        assertEquals(Season.NEW_YEAR, seasonOf(d("2027-01-01")))
        assertEquals(Season.SNOW, seasonOf(d("2027-01-02")))
        assertEquals(Season.SNOW, seasonOf(d("2027-01-31")))
        assertEquals(Season.NONE, seasonOf(d("2027-02-01")))
    }

    @Test
    fun land_addsToColumnAndCapsAtMax() {
        val pile = SnowPile(columns = 10, maxHeight = 5f)
        pile.land(col = 3, amount = 2f)
        assertEquals(2f, pile.heightAt(3), 0.001f)
        repeat(10) { pile.land(3, 2f) }
        assertEquals(5f, pile.heightAt(3), 0.001f)
    }

    @Test
    fun land_spreadsALittleToNeighbours() {
        val pile = SnowPile(columns = 10, maxHeight = 5f)
        pile.land(5, 2f)
        assertTrue(pile.heightAt(4) > 0f)
        assertTrue(pile.heightAt(6) > 0f)
        assertTrue(pile.heightAt(4) < pile.heightAt(5))
    }

    @Test
    fun land_ignoresOutOfRangeColumns() {
        val pile = SnowPile(columns = 4, maxHeight = 5f)
        pile.land(-1, 2f)
        pile.land(9, 2f)
        assertEquals(0f, (0 until 4).sumOf { pile.heightAt(it).toDouble() }.toFloat(), 0.001f)
    }

    @Test
    fun plow_clearsRangeAndReturnsAmount() {
        val pile = SnowPile(columns = 6, maxHeight = 10f)
        for (c in 0 until 6) pile.set(c, 3f)
        val cleared = pile.plow(0, 3)
        assertEquals(9f, cleared, 0.001f)
        assertEquals(0f, pile.heightAt(2), 0.001f)
        assertEquals(3f, pile.heightAt(4), 0.001f)
    }

    @Test
    fun full_whenMeanReaches70Percent() {
        val pile = SnowPile(columns = 4, maxHeight = 10f)
        for (c in 0 until 4) pile.set(c, 6.9f)
        assertFalse(pile.full)
        pile.set(0, 10f)
        assertTrue(pile.full)
    }
}
