package com.openminis.app.telegram

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Defaults and persistence of the bridge's encrypted-store record. */
@RunWith(RobolectricTestRunner::class)
class TelegramBridgeStoreTest {

    private lateinit var store: TelegramBridgeStore

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("TelegramBridgeStoreTest", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = TelegramBridgeStore(prefs)
    }

    @Test
    fun `defaults are disabled, unconfigured and unpaired`() {
        assertFalse(store.enabled)
        assertEquals("", store.botToken)
        assertEquals(0L, store.allowedUserId)
        assertEquals(0L, store.lastUpdateId)
        assertEquals("", store.sessionId)
        assertFalse(store.voiceRepliesEnabled)
        assertFalse(store.configured)
    }

    @Test
    fun `every field persists`() {
        store.enabled = true
        store.botToken = "123:ABC"
        store.allowedUserId = 777L
        store.lastUpdateId = 41L
        store.sessionId = "sess-1"
        store.voiceRepliesEnabled = true
        assertTrue(store.enabled)
        assertEquals("123:ABC", store.botToken)
        assertEquals(777L, store.allowedUserId)
        assertEquals(41L, store.lastUpdateId)
        assertEquals("sess-1", store.sessionId)
        assertTrue(store.voiceRepliesEnabled)
        assertTrue(store.configured)
    }

    @Test
    fun `the token is trimmed on save and configured follows it`() {
        store.botToken = "   "
        assertEquals("", store.botToken)
        assertFalse(store.configured)
        store.botToken = "  123:ABC  "
        assertEquals("123:ABC", store.botToken)
        assertTrue(store.configured)
    }
}
