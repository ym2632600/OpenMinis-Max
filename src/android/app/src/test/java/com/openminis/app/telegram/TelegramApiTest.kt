package com.openminis.app.telegram

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * Bot API client against MockWebServer: update parsing, sendMessage's body,
 * and the ok:false error path.
 */
class TelegramApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: TelegramApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = TelegramApi(OkHttpClient(), "TEST-TOKEN", server.url("/").toString().trimEnd('/'))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `getUpdates parses messages and keeps the request shape`() {
        server.enqueue(
            MockResponse().setBody(
                """{"ok":true,"result":[
                    {"update_id":41,"message":{"message_id":7,"from":{"id":111,"first_name":"You","username":"u1"},"chat":{"id":222},"text":"hello"}},
                    {"update_id":42,"message":{"message_id":8,"chat":{"id":222}}},
                    {"update_id":43}
                ]}""",
            ),
        )
        val updates = api.getUpdates(offset = 40, timeoutSec = 0)
        assertEquals(3, updates.size)
        assertEquals(41, updates[0].updateId)
        assertEquals(111, updates[0].message!!.from!!.id)
        assertEquals("u1", updates[0].message!!.from!!.username)
        assertEquals(222, updates[0].message!!.chatId)
        assertEquals("hello", updates[0].message!!.text)
        assertNull("no text key means null, not empty", updates[1].message!!.text)
        assertNull(updates[1].message!!.from)
        assertNull(updates[2].message)
        val path = server.takeRequest().path!!
        assertTrue(path, path.startsWith("/botTEST-TOKEN/getUpdates?"))
        assertTrue(path, path.contains("offset=40"))
        assertTrue(path, path.contains("timeout=0"))
    }

    @Test
    fun `sendMessage posts chat id and text as json`() {
        server.enqueue(MockResponse().setBody("""{"ok":true,"result":{"message_id":9}}"""))
        api.sendMessage(222, "hi there")
        val r = server.takeRequest()
        assertEquals("/botTEST-TOKEN/sendMessage", r.path)
        val body = r.body.readUtf8()
        assertTrue(body, body.contains("\"chat_id\":222"))
        assertTrue(body, body.contains("\"text\":\"hi there\""))
    }

    @Test
    fun `sendVoice posts the ogg as a multipart voice note`() {
        server.enqueue(MockResponse().setBody("""{"ok":true,"result":{"message_id":10}}"""))
        api.sendVoice(222, "OggS-payload".toByteArray())
        val r = server.takeRequest()
        assertEquals("/botTEST-TOKEN/sendVoice", r.path)
        assertTrue(r.getHeader("Content-Type")!!.startsWith("multipart/form-data"))
        val body = r.body.readUtf8()
        assertTrue(body, body.contains("name=\"chat_id\""))
        assertTrue(body, body.contains("222"))
        assertTrue(body, body.contains("name=\"voice\"; filename=\"reply.ogg\""))
        assertTrue(body, body.contains("OggS-payload"))
    }

    @Test
    fun `sendAudio posts the file as a multipart audio attachment`() {
        server.enqueue(MockResponse().setBody("""{"ok":true,"result":{"message_id":11}}"""))
        api.sendAudio(7, "m4a-bytes".toByteArray(), "reply.m4a", "audio/mp4")
        val r = server.takeRequest()
        assertEquals("/botTEST-TOKEN/sendAudio", r.path)
        val body = r.body.readUtf8()
        assertTrue(body, body.contains("name=\"chat_id\""))
        assertTrue(body, body.contains("name=\"audio\"; filename=\"reply.m4a\""))
        assertTrue(body, body.contains("m4a-bytes"))
    }

    @Test
    fun `a telegram error becomes ApiException with the code`() {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"ok":false,"error_code":401,"description":"Unauthorized"}"""))
        try {
            api.getUpdates(0, 0)
            fail("expected ApiException")
        } catch (e: TelegramApi.ApiException) {
            assertEquals(401, e.errorCode)
            assertTrue(e.message!!, e.message!!.contains("Unauthorized"))
        }
    }

    @Test
    fun `getMe reads the bot identity`() {
        server.enqueue(MockResponse().setBody("""{"ok":true,"result":{"id":999,"first_name":"Minis","username":"minis_bot"}}"""))
        val me = api.getMe()
        assertEquals(999, me.id)
        assertEquals("minis_bot", me.username)
    }

    @Test
    fun `getUpdates parses a voice note`() {
        server.enqueue(
            MockResponse().setBody(
                """{"ok":true,"result":[
                    {"update_id":50,"message":{"message_id":10,"from":{"id":111},"chat":{"id":222},
                     "voice":{"file_id":"VOICE-FILE-ID","file_unique_id":"u1","duration":4,"mime_type":"audio/ogg","file_size":12345}}}
                ]}""",
            ),
        )
        val updates = api.getUpdates(offset = 49, timeoutSec = 0)
        val voice = updates[0].message!!.voice!!
        assertEquals("VOICE-FILE-ID", voice.fileId)
        assertEquals(4, voice.durationSec)
        assertEquals("audio/ogg", voice.mimeType)
        assertNull(updates[0].message!!.text)
    }

    @Test
    fun `sendChatAction posts the typing action`() {
        server.enqueue(MockResponse().setBody("""{"ok":true,"result":true}"""))
        api.sendChatAction(222)
        val r = server.takeRequest()
        assertEquals("/botTEST-TOKEN/sendChatAction", r.path)
        val body = r.body.readUtf8()
        assertTrue(body, body.contains("\"chat_id\":222"))
        assertTrue(body, body.contains("\"action\":\"typing\""))
    }

    @Test
    fun `getFile resolves the file path and size`() {
        server.enqueue(MockResponse().setBody("""{"ok":true,"result":{"file_id":"F","file_unique_id":"u","file_size":4321,"file_path":"voice/file_9.oga"}}"""))
        val f = api.getFile("VOICE-FILE-ID")
        assertEquals("voice/file_9.oga", f.filePath)
        assertEquals(4321L, f.fileSize)
        val path = server.takeRequest().path!!
        assertTrue(path, path.startsWith("/botTEST-TOKEN/getFile?"))
        assertTrue(path, path.contains("file_id=VOICE-FILE-ID"))
    }

    @Test
    fun `downloadFile fetches bytes from the file endpoint`() {
        server.enqueue(MockResponse().setBody("fake-ogg-bytes"))
        val bytes = api.downloadFile("voice/file_9.oga")
        assertEquals("fake-ogg-bytes", String(bytes))
        assertEquals("/file/botTEST-TOKEN/voice/file_9.oga", server.takeRequest().path)
    }
}
