package com.celtikarda.galerireels

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** videoUnplayable: her eleman bir görüntü kanalının ExoPlayer'da çözülebilir olup olmadığı */
class TrackSupportTest {

    @Test
    fun mjpegAviWithoutDecoder_needsVlc() {
        assertTrue(videoUnplayable(listOf(false)))
    }

    @Test
    fun oneSupportedVideoTrack_staysOnExo() {
        assertFalse(videoUnplayable(listOf(false, true)))
    }

    @Test
    fun noVideoTracksYet_doesNothing() {
        assertFalse(videoUnplayable(emptyList()))
    }
}
