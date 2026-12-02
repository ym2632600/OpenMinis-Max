package com.openminis.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMathTest {
    @Test fun bevelIsCappedAtHalfTheShortSide() {
        assertEquals(20f, GlassMath.bevelPx(500f, 300, 40), 0.001f)
    }

    @Test fun bevelNeverReachesZeroBecauseTheShaderDividesByIt() {
        assertTrue(GlassMath.bevelPx(0f, 300, 40) >= 1f)
        assertTrue(GlassMath.bevelPx(-5f, 0, 0) >= 1f)
    }

    @Test fun normalBevelPassesThrough() {
        assertEquals(22f, GlassMath.bevelPx(22f, 300, 120), 0.001f)
    }
}
