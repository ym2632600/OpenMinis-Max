package com.openminis.app.ui.theme

import com.openminis.app.ProductionSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * C16 glass-theme wiring, backed by the Haze library. The glass bars float
 * over content that is captured as their blur backdrop; with the glass
 * setting off every new modifier is a no-op and the old layout is untouched.
 * These source anchors keep that contract from drifting: a regression here
 * either breaks the frosted look or leaks the glass layout into the default
 * theme.
 */
class GlassThemeWiringTest {

    /** The app module directory (where build.gradle.kts lives). */
    private fun moduleRoot(): File {
        var dir: File? = ProductionSources.mainRoot()
        while (dir != null) {
            if (File(dir, "build.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        error("build.gradle.kts not found above ${ProductionSources.mainRoot()}")
    }

    @Test fun `both haze artifacts are pinned at the same version`() {
        val gradle = File(moduleRoot(), "build.gradle.kts").readText()
        val core = Regex("""dev\.chrisbanes\.haze:haze:([0-9.]+)""").find(gradle)?.groupValues?.get(1)
        val materials = Regex("""dev\.chrisbanes\.haze:haze-materials:([0-9.]+)""").find(gradle)?.groupValues?.get(1)
        assertTrue("haze dependency declared", core != null)
        assertTrue("haze-materials dependency declared", materials != null)
        assertEquals("haze and haze-materials move together", core, materials)
    }

    @Test fun `the theme provides the shared haze state only while glass is on`() {
        val theme = ProductionSources.read("ui/theme/Theme.kt")
        assertTrue(theme.contains("LocalHazeState provides (if (glassEffect) hazeState else null)"))
        assertTrue(theme.contains("remember { dev.chrisbanes.haze.HazeState() }"))
    }

    @Test fun `the glass modifiers are exact no-ops without the state`() {
        val glass = ProductionSources.read("ui/theme/Glass.kt")
        assertTrue("null default", glass.contains("compositionLocalOf<HazeState?> { null }"))
        assertTrue(glass.contains("if (s != null) hazeSource(state = s) else this"))
        assertTrue("blur only with glass on", glass.contains("if (s != null) {") && glass.contains("hazeEffect(state = s, style = style)"))
        assertTrue("exact no-op without glass", glass.contains("} else this"))
        assertTrue("hairline edge drawn neutral from onSurface", glass.contains("colorScheme.onSurface.copy(alpha = 0.10f)") && glass.contains("drawBehind"))
    }

    @Test fun `settings bars float over a captured backdrop in glass mode only`() {
        val settings = ProductionSources.read("ui/settings/SettingsComponents.kt")
        assertTrue("glass branch gated on the local", settings.contains("if (glassHaze != null) {"))
        assertTrue("backdrop captured", settings.contains(".glassBackdrop()"))
        assertTrue("bars blurred", settings.contains(".glassBar(barStyle)"))
        assertTrue("bars transparent so the blur shows", settings.contains("containerColor = Color.Transparent"))
        assertTrue("non-glass Scaffold path kept", settings.contains("Scaffold("))
    }

    @Test fun `chat bar floats over the list and goes transparent in glass mode`() {
        val chat = ProductionSources.read("ui/chat/ChatScreen.kt")
        assertTrue("bar hoisted", chat.contains("val chatTopBar: @Composable () -> Unit = {"))
        assertTrue("docked only without glass", chat.contains("topBar = { if (glassHaze == null) chatTopBar() }"))
        assertTrue("floating bar", chat.contains(".glassBar(chatGlassBarStyle)"))
        assertTrue("list feeds the blur", chat.contains(".glassBackdrop()"))
        assertTrue("list top padding grows by the bar height", chat.contains("chatGlassBarHeight.toDp()"))
        assertTrue(
            "bar transparent only with glass",
            chat.contains("containerColor = if (glassHaze != null) Color.Transparent else ChatColors.background.copy(alpha = 0.92f)"),
        )
    }

    @Test fun `session list bar floats in glass mode only`() {
        val sessions = ProductionSources.read("ui/sessions/SessionListScreen.kt")
        assertTrue("bar hoisted", sessions.contains("val sessionsTopBar: @Composable () -> Unit = {"))
        assertTrue("docked only without glass", sessions.contains("topBar = { if (glassHaze == null) sessionsTopBar() }"))
        assertTrue("floating bar", sessions.contains(".glassBar(sessionsGlassBarStyle)"))
        assertTrue("content feeds the blur", sessions.contains(".glassBackdrop()"))
        assertTrue("content kept clear of the floating bar", sessions.contains("sessionsGlassBarHeight.toDp()"))
    }
}
