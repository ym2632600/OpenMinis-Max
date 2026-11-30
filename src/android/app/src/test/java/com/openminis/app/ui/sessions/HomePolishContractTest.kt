package com.openminis.app.ui.sessions

import com.openminis.app.ProductionSources
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source contracts only; emulator screenshots still own layout verification. */
class HomePolishContractTest {
    private val home = ProductionSources.read("ui/sessions/SessionListScreen.kt")
    private val quick = ProductionSources.read("ui/sessions/QuickJump.kt")

    @Test fun `quick jump has a direct named toolbar entry and explicit dismissal`() {
        assertTrue(home.contains("IconButton(onClick = { showQuickJump = true })"))
        assertTrue(quick.contains("IconButton(onClick = onDismiss)"))
        assertTrue(quick.contains("stringResource(R.string.common_close)"))
        assertTrue(quick.contains("Icons.AutoMirrored.Filled.KeyboardArrowRight"))
    }

    @Test fun `landing keeps growing text and a scroll escape on small screens`() {
        val landing = home.substringAfter("private fun OnboardingLanding(").substringBefore("// ─── Edit Title")
        assertTrue(landing.contains(".verticalScroll(rememberScrollState())"))
        assertTrue(landing.contains("Modifier.weight(1f).heightIn(min = 56.dp)"))
        assertFalse(landing.contains(".height(56.dp)"))
        assertTrue(landing.contains(".heightIn(min = 48.dp)"))
    }

    @Test fun `empty search offers guidance and a clear action`() {
        assertTrue(quick.contains("R.string.quickjump_try_another"))
        assertTrue(quick.contains("R.string.common_clear"))
        assertTrue(quick.contains("trailingIcon = if (query.isNotEmpty())"))
    }

    @Test fun `sheet stays opaque and its results yield space to keyboard and title`() {
        assertTrue(quick.contains("surfaceContainerHigh.copy(alpha = 1f)"))
        assertTrue(quick.contains(".weight(1f, fill = false)"))
        assertTrue(quick.contains(".imePadding()"))
        assertTrue(quick.contains(".heightIn(min = 60.dp)"))
    }
}
