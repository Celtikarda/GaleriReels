package com.celtikarda.galerireels.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class MediaModeSelectorColorsTest {
    @Test
    fun bothStatesReadableOnBackground() {
        for (selected in listOf(true, false)) {
            val ratio = contrast(mediaModeTextColor(selected), Makara.Black)
            assertTrue("selected=$selected: $ratio", ratio >= 4.5)
        }
    }
}
