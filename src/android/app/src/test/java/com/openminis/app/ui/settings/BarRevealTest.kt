package com.openminis.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarRevealTest {
    @Test fun `final width is the true share and progress never exceeds it`() {
        assertEquals(50f, barFillWidth(200f, 0.25f, 4f, 1f), 0.001f)
        var p = 0f
        while (p <= 1f) { assertTrue(barFillWidth(200f, 0.25f, 4f, p) <= 50f + 0.001f); p += 0.05f }
        assertEquals(0f, barFillWidth(200f, 0.25f, 4f, 0f), 0.001f)
    }
    @Test fun `tiny share keeps a sliver, zero stays empty, overshoot input is clamped`() {
        assertEquals(4f, barFillWidth(200f, 0.001f, 4f, 1f), 0.001f)
        assertEquals(0f, barFillWidth(200f, 0f, 4f, 1f), 0.001f)
        assertEquals(50f, barFillWidth(200f, 0.25f, 4f, 3f), 0.001f)
        assertEquals(200f, barFillWidth(200f, 2f, 4f, 1f), 0.001f)
    }
    @Test fun `usage share bar uses the reveal, no spring`() {
        val src = com.openminis.app.ProductionSources.read("ui/settings/UsageStatsScreen.kt")
        assertTrue(src.contains("rememberBarReveal("))
        val b = com.openminis.app.ProductionSources.read("ui/settings/BarReveal.kt")
        assertTrue(!b.contains("spring("))
    }
}
