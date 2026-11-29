package com.openminis.app.deeplink

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Models often pluralise the deep-link host (`minis://sessions/<id>`).
 * Before the alias, that URL parsed as Unknown, fell through to sandbox-file
 * resolution in ChatLinkResolver, and opened as a missing file. The upstream
 * beta accepts both hosts; so do we.
 */
@RunWith(RobolectricTestRunner::class)
class DeepLinkHandlerTest {

    @Test
    fun `singular session host opens the session`() {
        val action = DeepLinkHandler.parse(Uri.parse("minis://session/abc123"))
        assertEquals(DeepLinkAction.OpenSession("abc123"), action)
    }

    @Test
    fun `plural sessions host opens the session`() {
        val action = DeepLinkHandler.parse(Uri.parse("minis://sessions/abc123"))
        assertEquals(DeepLinkAction.OpenSession("abc123"), action)
    }

    @Test
    fun `plural sessions host with a resource path opens the html preview`() {
        val action = DeepLinkHandler.parse(Uri.parse("minis://sessions/abc123/site/index.html?title=Demo"))
        assertEquals(DeepLinkAction.OpenHtmlPreview("abc123", "/site/index.html", "Demo"), action)
    }

    @Test
    fun `unknown host stays unknown`() {
        assertTrue(DeepLinkHandler.parse(Uri.parse("minis://nope/abc")) is DeepLinkAction.Unknown)
    }
}
