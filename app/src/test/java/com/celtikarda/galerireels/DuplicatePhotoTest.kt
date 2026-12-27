package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Test

/** Temizlik "kopya" dediğini sildirir: dosya boyutu tesadüfen aynı olan başka bir fotoğraf kopya sayılmamalı */
class DuplicatePhotoTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private fun photo(id: Long, size: Long, at: Long) = VideoItem(
        id = id, key = "IMG_$id.jpg|$size", name = "IMG_$id.jpg", sizeBytes = size, favorite = false, uri = dummyUri,
        dateMillis = at, durationMs = 0, albumId = "a", albumName = "Camera", albumPath = "a", mimeType = null,
        width = 100, height = 100, isPhoto = true,
    )

    private val day = 24L * 60 * 60 * 1000
    private val first = photo(1, 150_000, 1_700_000_000_000L)
    private val later = photo(2, 150_000, 1_700_000_000_000L + 90 * day)

    private fun extras(hashes: Map<String, Long>) =
        DuplicateFinder.selectExtraPhotoCopies(listOf(first, later), hashes, emptySet()).map { it.id }

    @Test
    fun sameSizeButDifferentPicture_isNotACopy() {
        assertEquals(emptyList<Long>(), extras(mapOf(first.key to 0L.inv(), later.key to 1L)))
    }

    @Test
    fun sameSizeWithoutAnyFingerprint_isNotACopy() {
        assertEquals(emptyList<Long>(), extras(emptyMap()))
    }

    @Test
    fun sameSizeAndSamePicture_isACopy() {
        assertEquals(listOf(2L), extras(mapOf(first.key to 0x0F0F0F0FL, later.key to 0x0F0F0F0FL)))
    }
}
