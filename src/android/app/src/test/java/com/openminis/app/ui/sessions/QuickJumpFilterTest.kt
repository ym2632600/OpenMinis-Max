package com.openminis.app.ui.sessions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import com.openminis.app.ProductionSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickJumpFilterTest {
    private fun e(key: String, kind: QuickJumpKind, title: String, subtitle: String? = null) =
        QuickJumpEntry(key, kind, title, Icons.Outlined.Search, subtitle) {}

    private val actions = listOf(
        e("settings", QuickJumpKind.ACTION, "Settings"),
        e("terminal", QuickJumpKind.ACTION, "Shell Terminal"),
    )
    private val chats = (1..12).map { e("c$it", QuickJumpKind.CHAT, "Chat $it notes") }

    @Test
    fun `blank query lists every action then only the newest chats`() {
        val out = filterQuickJump(actions + chats, "  ")
        assertEquals(actions.map { it.key } + chats.take(QUICK_JUMP_EMPTY_QUERY_CHATS).map { it.key }, out.map { it.key })
    }

    @Test
    fun `every token must match and case is ignored`() {
        val all = actions + listOf(
            e("a", QuickJumpKind.CHAT, "Trip budget"),
            e("b", QuickJumpKind.CHAT, "Budget for the trip to Cairo"),
            e("c", QuickJumpKind.CHAT, "Budget only"),
        )
        assertEquals(listOf("a", "b"), filterQuickJump(all, "TRIP budget").map { it.key })
    }

    @Test
    fun `prefix beats word start beats substring and ties keep caller order`() {
        val all = listOf(
            e("sub", QuickJumpKind.CHAT, "xxnotesxx"),
            e("word", QuickJumpKind.CHAT, "my notes"),
            e("pre1", QuickJumpKind.CHAT, "notes A"),
            e("pre2", QuickJumpKind.CHAT, "notes B"),
        )
        assertEquals(listOf("pre1", "pre2", "word", "sub"), filterQuickJump(all, "notes").map { it.key })
    }

    @Test
    fun `actions come before chats and the subtitle also matches`() {
        val all = listOf(
            e("chat", QuickJumpKind.CHAT, "Shell tips"),
            e("terminal", QuickJumpKind.ACTION, "Shell Terminal"),
            e("sub", QuickJumpKind.CHAT, "Untitled", subtitle = "shell"),
        )
        assertEquals(listOf("terminal", "chat", "sub"), filterQuickJump(all, "shell").map { it.key })
    }

    @Test
    fun `typed queries cap the chat rows and no match returns nothing`() {
        val many = (1..80).map { e("m$it", QuickJumpKind.CHAT, "match $it") }
        assertEquals(QUICK_JUMP_MAX_CHAT_RESULTS, filterQuickJump(many, "match").size)
        assertTrue(filterQuickJump(actions + chats, "zzz").isEmpty())
    }

    @Test
    fun `the home screen wires the sheet through the shell menu`() {
        val screen = ProductionSources.read("ui/sessions/SessionListScreen.kt")
        assertTrue(screen.contains("showQuickJump = true"))
        assertTrue(screen.contains("QuickJumpSheet(entries = quickJumpEntries, onDismiss = { showQuickJump = false })"))
        assertTrue(screen.contains("onSessionClickGuarded(session.id)"))
    }
}
