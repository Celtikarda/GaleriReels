package com.celtikarda.galerireels

import java.time.LocalDate
import java.time.Month
import java.time.MonthDay

/*
 * Ana ekrandaki kış efektinin hesapları. Android'e dokunmaz, SnowPileTest ile denenir.
 */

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

/**
 * Ekranın altında biriken kar: [columns] sütun, her biri en fazla [maxHeight]. Düşen tane
 * sütununa ve iki yanındaki ikişer sütuna azalarak eklenir, böylece yığın tepecikler halinde yumuşak durur.
 */
class SnowPile(val columns: Int, val maxHeight: Float) {

    private val heights = FloatArray(columns)

    fun heightAt(col: Int): Float = heights[col]

    fun set(col: Int, height: Float) {
        heights[col] = height.coerceIn(0f, maxHeight)
    }

    fun land(col: Int, amount: Float) {
        if (col !in 0 until columns) return
        add(col, amount)
        add(col - 1, amount * 0.6f)
        add(col + 1, amount * 0.6f)
        add(col - 2, amount * 0.3f)
        add(col + 2, amount * 0.3f)
    }

    private fun add(col: Int, amount: Float) {
        if (col !in 0 until columns) return
        heights[col] = (heights[col] + amount).coerceAtMost(maxHeight)
    }

    /** [from, to) sütunlarını temizler, toplanan kar miktarını döndürür */
    fun plow(from: Int, to: Int): Float {
        var cleared = 0f
        for (c in from.coerceAtLeast(0) until to.coerceAtMost(columns)) {
            cleared += heights[c]
            heights[c] = 0f
        }
        return cleared
    }

    /** Ortalama yükseklik %70'e ulaştıysa küreme aracı çağrılır */
    val full: Boolean get() = heights.average() >= maxHeight * 0.7f

    fun reset() = heights.fill(0f)
}
