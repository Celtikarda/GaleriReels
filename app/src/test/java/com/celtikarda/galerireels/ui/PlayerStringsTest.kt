package com.celtikarda.galerireels.ui

import com.celtikarda.galerireels.R
import com.celtikarda.galerireels.TestStrings
import com.celtikarda.galerireels.str
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStringsTest {

    @Test
    fun turkishWatchLine() {
        TestStrings.use("tr")
        assertEquals("İlk kez izliyorsun", watchLine(false, 1))
        assertEquals("12. kez izliyorsun", watchLine(false, 12))
        assertEquals("3. kez bakıyorsun", watchLine(true, 3))
    }

    @Test
    fun englishWatchLine() {
        TestStrings.use("en")
        assertEquals("Watched 12 times", watchLine(false, 12))
        assertEquals("First time viewing", watchLine(true, 1))
    }

    @Test
    fun pillLabels() {
        TestStrings.use("tr")
        assertEquals("Otomatik", nextPillLabel(true))
        assertEquals("Sıradaki", nextPillLabel(false))
        TestStrings.use("en")
        assertEquals("Auto", nextPillLabel(true))
        assertEquals("Up next", nextPillLabel(false))
    }

    @Test
    fun everyNewStringExistsInBothLanguages() {
        val ids = listOf(
            R.string.player_next, R.string.player_auto,
            R.string.auto_next_on, R.string.auto_next_off,
            R.string.watch_first, R.string.watch_nth,
            R.string.view_first, R.string.view_nth,
            R.string.mute_action, R.string.unmute_action,
            R.string.auto_next_pill_desc
        )
        for (lang in listOf("tr", "en")) {
            TestStrings.use(lang)
            for (id in ids) {
                val text = if (id == R.string.watch_nth || id == R.string.view_nth) str(id, 2)
                else if (id == R.string.auto_next_pill_desc) str(id, "x") else str(id)
                assertTrue("$lang $id", text.isNotBlank())
            }
        }
    }
}
