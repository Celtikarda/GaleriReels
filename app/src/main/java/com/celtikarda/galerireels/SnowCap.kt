package com.celtikarda.galerireels

import java.time.LocalDate
import java.time.Month
import java.time.MonthDay
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * Ana ekrandaki kış efektinin hesapları. Android'e dokunmaz, SnowCapTest ile denenir.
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
 * Bir kartın üst kenarındaki kar: [columns] sütun, en kalın yeri [maxHeight]. Tümseklerin yeri
 * [seed]'e bağlıdır, yani aynı kartta hep aynı, kartlar arasında farklı. Kar ince başlar
 * ([START]), düşen taneler her sütunu kendi sınırına kadar kalınlaştırır; köşelere doğru incelir.
 */
class SnowCap(seed: Int, val columns: Int, val maxHeight: Float) {

    private val limits = FloatArray(columns)
    private val heights = FloatArray(columns)

    init {
        val rnd = Random(seed)
        val wide = rnd.nextFloat() * TWO_PI
        val narrow = rnd.nextFloat() * TWO_PI
        val wideStep = 0.45f + rnd.nextFloat() * 0.2f
        val narrowStep = 1.0f + rnd.nextFloat() * 0.4f
        for (c in 0 until columns) {
            val bumps = 0.68f + 0.22f * sin(wide + c * wideStep) + 0.1f * sin(narrow + c * narrowStep)
            val fromEdge = min(c + 0.5f, columns - c - 0.5f)
            limits[c] = maxHeight * bumps * sqrt(min(1f, fromEdge / EDGE_COLUMNS))
        }
        reset()
    }

    fun heightAt(col: Int): Float = heights[col]

    fun limitAt(col: Int): Float = limits[col]

    /** Tane [col] sütununa konar, iki yanındaki ikişer sütuna da azalarak yayılır */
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
        heights[col] = (heights[col] + amount).coerceAtMost(limits[col])
    }

    /** Baştaki ince kar (savrulduktan sonra dönüşte) */
    fun reset() {
        for (c in 0 until columns) heights[c] = limits[c] * START
    }

    companion object {
        const val START = 0.5f
        /** Karın köşelere doğru inceldiği sütun sayısı */
        private const val EDGE_COLUMNS = 3f
        private const val TWO_PI = 2f * PI.toFloat()
    }
}
