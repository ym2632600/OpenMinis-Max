package com.openminis.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoulIconCropTest {
    @Test fun `unzoomed crop is the centred square`() {
        val c = cropSquare(400, 200, 1f, 0f, 0f, 100f)
        assertEquals(200, c.side)
        assertEquals(100, c.left)
        assertEquals(0, c.top)
    }

    @Test fun `zoom shrinks the square and it stays inside the bitmap`() {
        val c = cropSquare(400, 200, 2f, 5000f, -5000f, 100f)
        assertEquals(100, c.side)
        assertTrue(c.left >= 0 && c.left + c.side <= 400)
        assertTrue(c.top >= 0 && c.top + c.side <= 200)
    }

    @Test fun `panning right shows the left part of the image`() {
        val a = cropSquare(400, 200, 2f, 0f, 0f, 100f)
        val b = cropSquare(400, 200, 2f, 20f, 0f, 100f)
        assertTrue(b.left < a.left)
    }

    @Test fun `zoom is clamped`() {
        val c = cropSquare(300, 300, 99f, 0f, 0f, 100f)
        assertEquals(60, c.side)
    }
}
