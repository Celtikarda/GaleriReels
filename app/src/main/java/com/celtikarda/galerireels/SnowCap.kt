package com.celtikarda.galerireels

import java.time.LocalDate
import java.time.Month
import java.time.MonthDay
import kotlin.math.max
import kotlin.math.min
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

    private val drips = FloatArray(columns)

    init {
        val rnd = Random(seed)
        mounds(rnd, limits, radius = 4f, spread = 5f, low = 0.35f)
        mounds(rnd, drips, radius = 1.8f, spread = 2f, low = 0.15f)
        for (c in 0 until columns) {
            val fromEdge = min(c + 0.5f, columns - c - 0.5f)
            val edge = sqrt(min(1f, fromEdge / EDGE_COLUMNS))
            limits[c] = maxHeight * edge * (0.25f + 0.75f * limits[c])
            drips[c] = maxHeight * edge * 0.5f * drips[c]
        }
        reset()
    }

    /** Yan yana, boyu ve genişliği değişen yuvarlak tümsekler (0..1) */
    private fun mounds(rnd: Random, out: FloatArray, radius: Float, spread: Float, low: Float) {
        var center = -rnd.nextFloat() * radius
        while (center < columns + radius) {
            val r = radius + rnd.nextFloat() * spread
            val h = low + (1f - low) * rnd.nextFloat()
            for (c in 0 until columns) {
                val d = (c + 0.5f - center) / r
                if (d > -1f && d < 1f) out[c] = max(out[c], h * sqrt(1f - d * d))
            }
            center += r * (1.1f + rnd.nextFloat() * 0.6f)
        }
    }

    fun heightAt(col: Int): Float = heights[col]

    fun limitAt(col: Int): Float = limits[col]

    /** Karın kartın üstüne sarkan ucu; [maxHeight]'in en çok yarısı */
    fun dripAt(col: Int): Float = drips[col]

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
        const val START = 0.6f
        /** Karın köşelere doğru inceldiği sütun sayısı */
        private const val EDGE_COLUMNS = 3.5f
    }
}
