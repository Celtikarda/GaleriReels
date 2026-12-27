package com.celtikarda.galerireels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** WhatsApp dosyalarında çekim tarihi yok; galeri "telefona eklendiği gün"ü verir, telefon değişince hepsi aynı gün olur */
class MediaDateTest {

    private fun day(name: String): LocalDate? =
        whatsAppDate(name, addedMs = 0L, ZoneOffset.UTC)?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }

    @Test
    fun readsTheDayFromWhatsAppNames() {
        assertEquals(LocalDate.of(2021, 12, 24), day("VID-20211224-WA0003.mp4"))
        assertEquals(LocalDate.of(2019, 6, 1), day("IMG-20190601-WA0017.jpg"))
    }

    @Test
    fun leavesOtherNamesAlone() {
        assertNull(day("VID_20211224_101010.mp4"))
        assertNull(day("tatil.mp4"))
    }

    @Test
    fun keepsTheRealArrivalTimeOnTheSameDay() {
        val arrived = Instant.parse("2026-12-27T20:15:00Z").toEpochMilli()
        assertEquals(arrived, whatsAppDate("VID-20261227-WA0003.mp4", arrived, ZoneOffset.UTC))
    }

    @Test
    fun usesTheNameWhenTheFileWasMovedLater() {
        val moved = Instant.parse("2026-12-27T20:15:00Z").toEpochMilli()
        val date = Instant.ofEpochMilli(whatsAppDate("VID-20211224-WA0003.mp4", moved, ZoneOffset.UTC)!!)
        assertEquals(LocalDate.of(2021, 12, 24), date.atZone(ZoneOffset.UTC).toLocalDate())
    }

    @Test
    fun ignoresImpossibleDates() {
        assertNull(day("VID-20211399-WA0003.mp4"))
    }
}
