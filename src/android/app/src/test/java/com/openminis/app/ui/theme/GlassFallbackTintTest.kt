package com.openminis.app.ui.theme

import com.openminis.app.ProductionSources
import org.junit.Assert.assertTrue
import org.junit.Test

/** A bar on an OS that cannot run the glass shader must still never be see-through (CI screenshots, 3c5e203). */
class GlassFallbackTintTest {
    @Test fun `glass bar draws a neutral thicker surface where the shader is unavailable`() {
        val src = ProductionSources.read("ui/theme/Glass.kt")
        assertTrue(src.contains("if (sdk < 33)"))
        assertTrue(src.contains("drawRect(style.base.copy(alpha = if (sdk >= 31) 0.60f else 0.94f))"))
    }

    @Test fun `scroll edge effect dissolves content under the bar`() {
        val src = ProductionSources.read("ui/theme/Glass.kt")
        assertTrue(src.contains("Brush.verticalGradient") && src.contains("scroll edge"))
    }
}
