package com.openminis.app.ui.chat

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import com.openminis.app.ProductionSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerCommandPillsTest {
    private fun row(id: String, skill: Boolean = false, mcp: Boolean = false) =
        SlashCommand(id, Icons.Outlined.Build, id, "", isSkill = skill, isMcp = mcp)

    private fun show(
        empty: Boolean = true, focused: Boolean = true, streaming: Boolean = false,
        menu: Boolean = false, hint: Boolean = false, attach: Boolean = false,
    ) = shouldShowCommandPills(empty, focused, streaming, menu, hint, attach)

    @Test fun `shown only on an empty focused composer with nothing competing`() {
        assertTrue(show())
        assertFalse(show(empty = false))
        assertFalse(show(focused = false))
        assertFalse(show(streaming = true))
        assertFalse(show(menu = true))
        assertFalse(show(hint = true))
        assertFalse(show(attach = true))
    }

    @Test fun `only fill rows become pills, built-ins never, capped at four, order kept`() {
        val rows = listOf(row("compact"), row("clear"), row("a", skill = true), row("b", mcp = true),
            row("c", skill = true), row("d", skill = true), row("e", skill = true))
        assertEquals(listOf("a", "b", "c", "d"), commandPillRows(rows).map { it.id })
        assertTrue(commandPillRows(listOf(row("compact"))).isEmpty())
    }

    @Test fun `pill tap goes through the existing slash dispatcher and the full menu`() {
        val src = ProductionSources.read("ui/chat/ChatScreen.kt")
        val pills = src.substringAfter("// D4: contextual command pills").substringBefore("// Attachment thumbnails inside the box")
        assertTrue(pills.contains("viewModel.executeSlashCommand(cmd, inputText)"))
        assertTrue(pills.contains("viewModel.showSlashMenuOverInput(inputText)"))
    }
}
