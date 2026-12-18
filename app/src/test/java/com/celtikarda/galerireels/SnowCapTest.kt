package com.celtikarda.galerireels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SnowCapTest {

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

    private fun cap(seed: Int = 1) = SnowCap(seed, columns = 20, maxHeight = 7f)

    @Test
    fun cap_startsThinAndStaysWithinMax() {
        for (seed in 0 until 200) {
            val cap = cap(seed)
            for (c in 0 until cap.columns) {
                assertTrue(cap.limitAt(c) > 0f && cap.limitAt(c) <= 7f)
                assertTrue(cap.dripAt(c) in 0f..3.5f)
                assertEquals(cap.limitAt(c) * SnowCap.START, cap.heightAt(c), 0.001f)
            }
        }
    }

    @Test
    fun cap_sameCardSameShape_otherCardOtherShape() {
        val a = List(20) { cap(5).heightAt(it) }
        assertEquals(a, List(20) { cap(5).heightAt(it) })
        assertNotEquals(a, List(20) { cap(6).heightAt(it) })
    }

    @Test
    fun cap_thinsTowardsCorners() {
        for (seed in 0 until 200) {
            val cap = cap(seed)
            val mean = (0 until 20).map { cap.limitAt(it) }.average()
            assertTrue(cap.limitAt(0) < mean)
            assertTrue(cap.limitAt(19) < mean)
        }
    }

    @Test
    fun land_growsColumnAndNeighboursUpToLimit() {
        val cap = cap()
        val before = cap.heightAt(10)
        val beforeNext = cap.heightAt(11)
        cap.land(10, 0.3f)
        assertEquals(before + 0.3f, cap.heightAt(10), 0.001f)
        assertEquals(beforeNext + 0.18f, cap.heightAt(11), 0.001f)
        repeat(100) { cap.land(10, 1f) }
        assertEquals(cap.limitAt(10), cap.heightAt(10), 0.001f)
    }

    @Test
    fun land_ignoresOutOfRangeColumns_andResetThins() {
        val cap = cap()
        val before = List(20) { cap.heightAt(it) }
        cap.land(-1, 2f)
        cap.land(20, 2f)
        assertEquals(before, List(20) { cap.heightAt(it) })
        cap.land(10, 2f)
        cap.reset()
        assertEquals(before, List(20) { cap.heightAt(it) })
    }
}
