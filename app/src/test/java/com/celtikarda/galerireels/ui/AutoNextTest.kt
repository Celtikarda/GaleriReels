package com.celtikarda.galerireels.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoNextTest {
    @Test
    fun `video bitince ayar aciksa siradakine gecer`() {
        assertTrue(movesOnByItself(isPhoto = false, autoAdvance = true, inFlow = false))
        assertFalse(movesOnByItself(isPhoto = false, autoAdvance = false, inFlow = false))
    }

    @Test
    fun `elle gelinen fotograf yerinde durur`() {
        assertFalse(movesOnByItself(isPhoto = true, autoAdvance = true, inFlow = false))
    }

    @Test
    fun `otomatik gecisin getirdigi fotografta akis surer`() {
        assertTrue(movesOnByItself(isPhoto = true, autoAdvance = true, inFlow = true))
    }

    @Test
    fun `ayar kapaliyken akistaki fotograf da durur`() {
        assertFalse(movesOnByItself(isPhoto = true, autoAdvance = false, inFlow = true))
    }
}
