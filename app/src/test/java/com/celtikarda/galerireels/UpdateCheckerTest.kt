package com.celtikarda.galerireels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private val apks = listOf("GaleriReels-2.4-arm64-v8a.apk", "GaleriReels-2.4-armeabi-v7a.apk")

    @Test
    fun telefonaUyanApkSecilir() {
        // 64-bit telefon 32-bit'i de çalıştırabilir ama önce kendi mimarisi
        assertEquals(0, UpdateChecker.pickApk(apks, listOf("arm64-v8a", "armeabi-v7a", "armeabi")))
        assertEquals(1, UpdateChecker.pickApk(apks, listOf("armeabi-v7a", "armeabi")))
        // Sıra GitHub'da değişse de doğru dosya
        assertEquals(1, UpdateChecker.pickApk(apks.reversed(), listOf("arm64-v8a")))
    }

    @Test
    fun eskiTekApkVeEslesmeyenDurumlar() {
        assertEquals(0, UpdateChecker.pickApk(listOf("GaleriReels-2.3.apk"), listOf("arm64-v8a")))
        assertEquals(0, UpdateChecker.pickApk(apks, listOf("x86_64")))
        assertNull(UpdateChecker.pickApk(emptyList(), listOf("arm64-v8a")))
    }

    @Test
    fun yeniSurumTanınır() {
        assertTrue(UpdateChecker.isNewer("1.3", "1.2"))
        assertTrue(UpdateChecker.isNewer("1.10", "1.9"))
        assertTrue(UpdateChecker.isNewer("1.2.1", "1.2"))
        assertTrue(UpdateChecker.isNewer("2.0", "1.9.9"))
    }

    @Test
    fun ayniYaDaEskiSurumYeniSayilmaz() {
        assertFalse(UpdateChecker.isNewer("1.2", "1.2"))
        assertFalse(UpdateChecker.isNewer("1.2", "1.2.0"))
        assertFalse(UpdateChecker.isNewer("1.1", "1.2"))
        assertFalse(UpdateChecker.isNewer("0.9", "1.0"))
    }
}
