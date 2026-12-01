package com.openminis.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewRowFadeTest {
    @Test fun `only a new newest row in a populated list fades`() {
        assertTrue(shouldFadeNewRow(alreadySeen = false, isNewestItem = true, listHadRows = true, animationsEnabled = true))
        assertFalse(shouldFadeNewRow(true, true, true, true))
        assertFalse(shouldFadeNewRow(false, false, true, true))
        assertFalse(shouldFadeNewRow(false, true, false, true))
    }

    @Test fun `animation scale zero never fades`() {
        assertFalse(shouldFadeNewRow(false, true, true, false))
    }

    @Test fun `fade is short and alpha only`() {
        assertTrue(NEW_ROW_FADE_MS in 150..200)
        val src = com.openminis.app.ProductionSources.read("ui/chat/NewRowFade.kt")
        assertFalse(src.contains("offset") || src.contains("translation") || src.contains("scale"))
        val screen = com.openminis.app.ProductionSources.read("ui/chat/ChatScreen.kt")
        assertEquals(true, screen.contains("rememberNewRowAlpha("))
    }
}
