package com.openminis.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentModelsTest {
    @Test fun `newest first and no duplicates`() {
        assertEquals(listOf("b", "a"), RecentModels.push(listOf("a", "b"), "b"))
        assertEquals(listOf("c", "a", "b"), RecentModels.push(listOf("a", "b"), "c"))
    }

    @Test fun `keeps at most five`() {
        var l = emptyList<String>()
        for (id in listOf("1", "2", "3", "4", "5", "6", "7")) l = RecentModels.push(l, id)
        assertEquals(listOf("7", "6", "5", "4", "3"), l)
    }

    @Test fun `blank id is ignored`() {
        assertEquals(listOf("a"), RecentModels.push(listOf("a"), " "))
    }

    @Test fun `source wiring keeps the picker recording and showing recents only without a search`() {
        val src = com.openminis.app.ProductionSources.read("ui/chat/ChatModelPickerSheet.kt")
        assertEquals(true, src.contains("RecentModels.record("))
        assertEquals(true, src.contains("query.isEmpty() && recentEntries.isNotEmpty()"))
    }
}
