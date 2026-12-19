package com.celtikarda.galerireels

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SeasonTest {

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
}
