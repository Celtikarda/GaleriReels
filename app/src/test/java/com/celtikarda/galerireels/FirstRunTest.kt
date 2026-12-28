package com.celtikarda.galerireels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstRunTest {
    private fun next(vararg seen: PlayerHint, isPhoto: Boolean = false, speedOnRight: Boolean = true) =
        nextHint(seen.toSet(), isPhoto, speedOnRight)

    @Test
    fun hintsComeOneByOneInOrder() {
        assertEquals(PlayerHint.SWIPE, next())
        assertEquals(PlayerHint.LIKE, next(PlayerHint.SWIPE))
        assertEquals(PlayerHint.SPEED, next(PlayerHint.SWIPE, PlayerHint.LIKE))
        assertNull(next(PlayerHint.SWIPE, PlayerHint.LIKE, PlayerHint.SPEED))
    }

    @Test
    fun speedHintWaitsForAVideo() {
        assertNull(next(PlayerHint.SWIPE, PlayerHint.LIKE, isPhoto = true))
        assertEquals(PlayerHint.LIKE, next(PlayerHint.SWIPE, isPhoto = true))
    }

    @Test
    fun speedHintIsSkippedWhenTheRightEdgeDoesSomethingElse() {
        assertNull(next(PlayerHint.SWIPE, PlayerHint.LIKE, speedOnRight = false))
    }

    @Test
    fun startsWithVideosUnlessThereAreOnlyPhotos() {
        assertEquals(MediaMode.VIDEOS, startMode(videos = 1, photos = 900))
        assertEquals(MediaMode.PHOTOS, startMode(videos = 0, photos = 3))
    }

    @Test
    fun folderIsAskedOnlyWhenThereIsSomethingToKeep() {
        assertFalse(worthBackingUp(likes = 0, watched = 9))
        assertTrue(worthBackingUp(likes = 1, watched = 1))
        assertTrue(worthBackingUp(likes = 0, watched = 10))
    }

    @Test
    fun newUserSeesTheHints() {
        assertFalse(initialTutorialSeen(stored = null, mediaModeAsked = false))
    }

    @Test
    fun userFromAnOlderVersionDoesNotSeeThem() {
        assertTrue(initialTutorialSeen(stored = null, mediaModeAsked = true))
    }

    @Test
    fun pickingAMediaTypeDoesNotCutTheHintsShort() {
        assertFalse(initialTutorialSeen(stored = false, mediaModeAsked = true))
        assertTrue(initialTutorialSeen(stored = true, mediaModeAsked = false))
    }

    @Test
    fun achievementsAreCelebratedBeforeTheFolderQuestion() {
        assertTrue(achievementsReady(setupCompleted = false, oldBackup = false))
        assertTrue(achievementsReady(setupCompleted = true, oldBackup = true))
    }

    @Test
    fun achievementsWaitForAnOldBackup() {
        assertFalse(achievementsReady(setupCompleted = false, oldBackup = true))
    }
}
