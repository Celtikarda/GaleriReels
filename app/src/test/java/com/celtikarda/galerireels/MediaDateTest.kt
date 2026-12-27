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
        whatsAppDate(name, ZoneOffset.UTC)?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }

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
    fun ignoresImpossibleDates() {
        assertNull(day("VID-20211399-WA0003.mp4"))
    }
}
