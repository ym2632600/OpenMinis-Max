package com.openminis.app.telegram

import android.content.Context
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The bridge flow end to end: MockWebServer plays Telegram, a plain
 * SharedPreferences backs the store, and the agent hook, voice pipeline and
 * typing bubble are fakes. Covers the owner gate, pairing hint, /new
 * rotation, the typing bubble's lifetime, chunking, and the voice-note path.
 */
@RunWith(RobolectricTestRunner::class)
class TelegramBridgeTest {

    private lateinit var server: MockWebServer
    private lateinit var store: TelegramBridgeStore

    private val updatesQueue = ArrayDeque<String>()

    /** Every sendMessage text Telegram received, in order. */
    private fun sentTexts(): List<String> {
        val texts = ArrayList<String>()
        while (true) {
            val r = server.takeRequest(200, TimeUnit.MILLISECONDS) ?: break
            if (r.path!!.startsWith("/botT/sendMessage")) {
                texts += JSONObject(r.body.readUtf8()).getString("text")
            }
        }
        return texts
    }

    @Before
    fun setUp() {
        val context: Context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("TelegramBridgeTest", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = TelegramBridgeStore(prefs)

        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path ?: return MockResponse().setResponseCode(404)
                return when {
                    path.startsWith("/botT/getUpdates") ->
                        MockResponse().setBody(updatesQueue.removeFirstOrNull() ?: """{"ok":true,"result":[]}""")
                    path.startsWith("/botT/sendMessage") ->
                        MockResponse().setBody("""{"ok":true,"result":{"message_id":1}}""")
                    path.startsWith("/botT/sendChatAction") ->
                        MockResponse().setBody("""{"ok":true,"result":true}""")
                    path.startsWith("/botT/sendVoice") || path.startsWith("/botT/sendAudio") ->
                        MockResponse().setBody("""{"ok":true,"result":{"message_id":2}}""")
                    path.startsWith("/botT/getFile") ->
                        MockResponse().setBody("""{"ok":true,"result":{"file_path":"voice/f.oga","file_size":9}}""")
                    path.startsWith("/file/botT/") -> MockResponse().setBody("ogg-bytes")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
    }

    @After
    fun tearDown() = server.shutdown()

    private fun enqueueUpdate(updateId: Long, fromId: Long, chatId: Long, text: String? = null, voice: Boolean = false) {
        val msg = StringBuilder("""{"message_id":1,"from":{"id":$fromId},"chat":{"id":$chatId}""")
        if (text != null) msg.append(""","text":${JSONObject.quote(text)}""")
        if (voice) msg.append(""","voice":{"file_id":"VF","duration":3,"mime_type":"audio/ogg"}""")
        msg.append("}")
        updatesQueue += """{"ok":true,"result":[{"update_id":$updateId,"message":$msg}]}"""
    }

    /** Every Bot API path Telegram received, in order. */
    private fun sentPaths(): List<String> {
        val paths = ArrayList<String>()
        while (true) {
            val r = server.takeRequest(200, TimeUnit.MILLISECONDS) ?: break
            paths += r.path!!
        }
        return paths
    }

    private class Agent(
        val reply: String = "REPLY",
        var sessions: Int = 0,
    ) {
        val prompts = ArrayList<Pair<String, String>>()
        val newSession: suspend () -> String = { "session-${++sessions}" }
        val promptRunner: suspend (String, String) -> String = { s, t -> prompts += s to t; reply }
    }

    private fun strings() = TelegramBridge.Strings(
        welcome = { id -> "WELCOME $id" },
        pairingHint = { id -> "PAIR $id" },
        newChat = "NEWCHAT",
        textOnly = "TEXTONLY",
        error = "ERROR",
        noProvider = "NOPROVIDER",
        voiceUnsupported = "VOICE-UNSUPPORTED",
        voiceFailed = "VOICE-FAILED",
        stylePrefix = "P|",
    )

    private fun bridge(
        agent: Agent,
        typing: suspend (Long) -> Unit = {},
        typingTickMs: Long = TelegramBridge.TYPING_TICK_MS,
        voiceDecoder: (ByteArray) -> ByteArray? = { null },
        transcriber: suspend (ByteArray) -> String? = { null },
        voiceOut: (suspend (String) -> TelegramBridge.VoiceAudio?)? = null,
    ) = TelegramBridge(
        store = store,
        api = TelegramApi(OkHttpClient(), "T", server.url("/").toString().trimEnd('/')),
        newSession = agent.newSession,
        promptRunner = agent.promptRunner,
        strings = strings(),
        voiceDecoder = voiceDecoder,
        transcriber = transcriber,
        voiceOut = voiceOut,
        typing = typing,
        typingTickMs = typingTickMs,
    )

    @Test
    fun `voice replies on - a voice note follows the text bubbles`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "hi")
        val agent = Agent(reply = "hello back")
        bridge(
            agent,
            voiceOut = { TelegramBridge.VoiceAudio("ogg-bytes".toByteArray(), "audio/ogg", "reply.ogg", asVoiceNote = true) },
        ).pollOnce(0)
        val paths = sentPaths()
        assertTrue(paths.any { it.startsWith("/botT/sendMessage") })
        assertTrue("the spoken copy rides after the text", paths.any { it.startsWith("/botT/sendVoice") })
    }

    @Test
    fun `voice replies off - the bridge stays text-only`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "hi")
        bridge(Agent(reply = "hello back")).pollOnce(0)
        val paths = sentPaths()
        assertTrue(paths.any { it.startsWith("/botT/sendMessage") })
        assertTrue(paths.none { it.startsWith("/botT/sendVoice") || it.startsWith("/botT/sendAudio") })
    }

    @Test
    fun `a non-ogg voice reply goes out as an audio attachment`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "hi")
        bridge(
            Agent(reply = "hello back"),
            voiceOut = { TelegramBridge.VoiceAudio("aac".toByteArray(), "audio/mp4", "reply.m4a", asVoiceNote = false) },
        ).pollOnce(0)
        val paths = sentPaths()
        assertTrue(paths.any { it.startsWith("/botT/sendAudio") })
        assertTrue(paths.none { it.startsWith("/botT/sendVoice") })
    }

    @Test
    fun `a synth failure never eats the text reply`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "hi")
        bridge(
            Agent(reply = "hello back"),
            voiceOut = { throw RuntimeException("no tts engine") },
        ).pollOnce(0)
        assertEquals(listOf("hello back"), sentTexts())
    }

    @Test
    fun `error copy is not spoken`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "hi")
        bridge(
            Agent(reply = "ERROR"),
            voiceOut = { TelegramBridge.VoiceAudio("ogg".toByteArray(), "audio/ogg", "reply.ogg", asVoiceNote = true) },
        ).pollOnce(0)
        val paths = sentPaths()
        assertTrue(paths.any { it.startsWith("/botT/sendMessage") })
        assertTrue(paths.none { it.startsWith("/botT/sendVoice") })
    }

    @Test
    fun `owner message is answered through one session with the style prefix`() = runBlocking {
        store.allowedUserId = 7
        store.sessionId = "existing"
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "hi")
        val agent = Agent(reply = "hello back")
        bridge(agent).pollOnce(0)
        assertEquals(listOf("existing" to "P|hi"), agent.prompts)
        assertEquals(listOf("hello back"), sentTexts())
        assertEquals(41, store.lastUpdateId)
    }

    @Test
    fun `a stranger gets nothing, not even an error`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 8, chatId = 99, text = "hi")
        val agent = Agent()
        bridge(agent).pollOnce(0)
        assertTrue(agent.prompts.isEmpty())
        assertTrue(sentTexts().isEmpty())
        assertEquals("cursor still advances past the stranger", 41, store.lastUpdateId)
    }

    @Test
    fun `unpaired start returns the pairing hint with the sender id`() = runBlocking {
        enqueueUpdate(updateId = 41, fromId = 555, chatId = 99, text = "/start")
        bridge(Agent()).pollOnce(0)
        assertEquals(listOf("PAIR 555"), sentTexts())
    }

    @Test
    fun `paired start welcomes and unpaired text is ignored`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "/start")
        val agent = Agent()
        bridge(agent).pollOnce(0)
        assertTrue("no prompt for /start", agent.prompts.isEmpty())
        assertEquals(listOf("WELCOME 7"), sentTexts())

        store.allowedUserId = 0
        enqueueUpdate(updateId = 42, fromId = 555, chatId = 99, text = "hello?")
        bridge(agent).pollOnce(0)
        assertTrue(agent.prompts.isEmpty())
        assertTrue("plain text while unpaired stays unanswered", sentTexts().isEmpty())
    }

    @Test
    fun `new rotates the session and the next prompt uses it`() = runBlocking {
        store.allowedUserId = 7
        store.sessionId = "old"
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "/new")
        enqueueUpdate(updateId = 42, fromId = 7, chatId = 99, text = "again")
        val agent = Agent()
        bridge(agent).pollOnce(0)
        bridge(agent).pollOnce(0)
        assertEquals("session-1", store.sessionId)
        assertEquals(listOf("session-1" to "P|again"), agent.prompts)
        assertEquals(listOf("NEWCHAT", "REPLY"), sentTexts())
    }

    @Test
    fun `a long reply is split at line boundaries`() = runBlocking {
        store.allowedUserId = 7
        val long = buildString { repeat(40) { append("line $it\n") } }
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "go")
        bridge(Agent(reply = long.repeat(200))).pollOnce(0)
        val texts = sentTexts()
        assertTrue("expected several bubbles, got ${texts.size}", texts.size > 1)
        assertTrue(texts.all { it.length <= TelegramBridge.MAX_CHUNK })
        assertEquals(
            "each newline cut drops exactly the one separator character",
            long.repeat(200).length - (texts.size - 1),
            texts.joinToString("").length,
        )
    }

    @Test
    fun `chunk keeps short text whole and prefers newlines`() {
        assertEquals(listOf("short"), TelegramBridge.chunk("short"))
        val two = "a".repeat(3000) + "\n" + "b".repeat(3000)
        val parts = TelegramBridge.chunk(two, max = 3800)
        assertEquals(2, parts.size)
        assertEquals("a".repeat(3000), parts[0])
        assertEquals("b".repeat(3000), parts[1])
    }

    @Test
    fun `typing bubble lives exactly as long as the prompt`() = runTest {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "think")
        val gate = CompletableDeferred<String>()
        val typingCalls = ArrayList<Long>()
        val agent = Agent()
        val b = TelegramBridge(
            store = store,
            api = TelegramApi(OkHttpClient(), "T", server.url("/").toString().trimEnd('/')),
            newSession = agent.newSession,
            promptRunner = { _, _ -> gate.await() },
            strings = strings(),
            typing = { typingCalls += it },
        )
        val job = launch { b.pollOnce(0) }
        advanceTimeBy(TelegramBridge.TYPING_TICK_MS * 3 + 1)
        assertEquals("typing at 0 and every tick", 4, typingCalls.size)
        assertTrue(typingCalls.all { it == 99L })
        gate.complete("done")
        advanceUntilIdle()
        job.join()
        assertEquals("the bubble dies with the prompt", 4, typingCalls.size)
        assertEquals(listOf("done"), sentTexts())
    }

    @Test
    fun `a voice note is transcribed and answered like text`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, voice = true)
        val agent = Agent(reply = "voice answer")
        bridge(
            agent,
            voiceDecoder = { ogg ->
                assertEquals("ogg-bytes", String(ogg))
                byteArrayOf(1, 2, 3)
            },
            transcriber = { wav ->
                assertTrue(wav.contentEquals(byteArrayOf(1, 2, 3)))
                "spoken words"
            },
        ).pollOnce(0)
        assertEquals(1, agent.prompts.size)
        assertEquals("P|spoken words", agent.prompts[0].second)
        assertEquals(listOf("voice answer"), sentTexts())
    }

    @Test
    fun `a voice note this phone cannot decode gets the unsupported copy`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, voice = true)
        val agent = Agent()
        bridge(agent, voiceDecoder = { null }).pollOnce(0)
        assertTrue(agent.prompts.isEmpty())
        assertEquals(listOf("VOICE-UNSUPPORTED"), sentTexts())
    }

    @Test
    fun `a transcription failure gets the failed copy`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, voice = true)
        val agent = Agent()
        bridge(agent, voiceDecoder = { byteArrayOf(9) }, transcriber = { null }).pollOnce(0)
        assertTrue(agent.prompts.isEmpty())
        assertEquals(listOf("VOICE-FAILED"), sentTexts())
    }

    @Test
    fun `a prompt failure answers with the error copy and a provider miss with its own`() = runBlocking {
        store.allowedUserId = 7
        enqueueUpdate(updateId = 41, fromId = 7, chatId = 99, text = "boom")
        enqueueUpdate(updateId = 42, fromId = 7, chatId = 99, text = "boom2")
        var n = 0
        val agent = Agent()
        val b = TelegramBridge(
            store = store,
            api = TelegramApi(OkHttpClient(), "T", server.url("/").toString().trimEnd('/')),
            newSession = agent.newSession,
            promptRunner = { _, _ ->
                n++
                if (n == 1) throw RuntimeException("generic") else throw RuntimeException("no_provider_resolved_in_5s")
            },
            strings = strings(),
            typing = {},
        )
        b.pollOnce(0)
        b.pollOnce(0)
        assertEquals(listOf("ERROR", "NOPROVIDER"), sentTexts())
    }
}
