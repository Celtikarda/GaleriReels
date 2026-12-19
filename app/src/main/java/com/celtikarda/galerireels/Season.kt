package com.celtikarda.galerireels

import java.time.LocalDate
import java.time.Month
import java.time.MonthDay

/** Ana ekrandaki kış efektinin mevsimi */
enum class Season { NONE, SNOW, NEW_YEAR }

/** Aralık ve Ocak kar; 31 Aralık ve 1 Ocak'ta kara ek olarak konfeti */
fun seasonOf(date: LocalDate): Season {
    val md = MonthDay.from(date)
    return when {
        md == MonthDay.of(12, 31) || md == MonthDay.of(1, 1) -> Season.NEW_YEAR
        date.month == Month.DECEMBER || date.month == Month.JANUARY -> Season.SNOW
        else -> Season.NONE
    }
}
