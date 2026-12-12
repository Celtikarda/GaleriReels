package com.celtikarda.galerireels.ui

import com.celtikarda.galerireels.initialTutorialSeen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialTest {
    @Test
    fun newUserSeesTheTutorial() {
        assertFalse(initialTutorialSeen(stored = false, mediaModeAsked = false))
    }

    @Test
    fun updatingUserSkipsTheTutorial() {
        // Kurulumu çoktan bitirmiş (medya türü sorulmuş) kullanıcı ilk kez açmıyor
        assertTrue(initialTutorialSeen(stored = false, mediaModeAsked = true))
    }

    @Test
    fun seenFlagIsKept() {
        assertTrue(initialTutorialSeen(stored = true, mediaModeAsked = false))
    }

    @Test
    fun threeCardsInOrder() {
        assertEquals(listOf("0001", "0002", "0003"), tutorialCards.map { it.number })
        assertEquals(listOf(TutorialArt.SWIPE, TutorialArt.TAP, TutorialArt.GROW), tutorialCards.map { it.art })
    }
}
