package com.celtikarda.galerireels

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DataFolderTest {
    @Before
    fun turkce() = TestStrings.use("tr")

    @Test
    fun folderNameSaysWhereItReallyIs() {
        val expected = "Telefon hafızası › Documents › GaleriReels"
        assertEquals(expected, DataFolder.readablePath("primary:Documents/GaleriReels"))
        assertEquals(expected, DataFolder.readablePath("home:GaleriReels"))
        assertEquals("SD kart › Yedek", DataFolder.readablePath("1A2B-3C4D:Yedek"))
    }
}
