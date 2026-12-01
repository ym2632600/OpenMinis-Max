package com.openminis.app.ui.theme

import com.openminis.app.ProductionSources
import org.junit.Assert.assertTrue
import org.junit.Test

/** Without a fallback tint a bar that cannot blur was fully see-through (CI screenshots, 3c5e203). */
class GlassFallbackTintTest {
    @Test fun `glass bar style sets a frosted fallback tint`() {
        val src = ProductionSources.read("ui/theme/Glass.kt")
        assertTrue(src.contains("fallbackTint = HazeTint(containerColor.copy(alpha = if (light) 0.94f else 0.92f))"))
    }
}
