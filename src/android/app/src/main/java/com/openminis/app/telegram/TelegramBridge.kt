package com.openminis.app.telegram

import java.io.IOException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The bridge engine: polls the bot, maps the owner's messages to one Minis
 * chat session, brings the agent's reply back. Everything Android (the
 * HeadlessChatRunner hook, string resources, the voice decode/transcribe
 * pipeline) is injected, so the whole flow is unit-testable with fakes.
 *
 * Access rule: only [TelegramBridgeStore.allowedUserId] is served. While it is
 * 0 (not paired), /start from anyone gets the pairing hint with their own id
 * back - that leaks nothing (the id is public to whoever talks to the bot)
 * and lets the owner read their id off the bot itself. Everyone else is
 * ignored silently: no replies, no oracle about whether the bot is live.
 *
 * The feel mirrors a normal chat: a typing bubble while the agent works,
 * short natural replies (the style prefix steers the model that way), long
 * answers split into bubbles, voice notes transcribed and answered like text.
 */
class TelegramBridge(
    private val store: TelegramBridgeStore,
    private val api: TelegramApi,
    private val newSession: suspend () -> String,
    /** Runs one prompt through the agent; returns the assistant's reply text. */
    private val promptRunner: suspend (sessionId: String, text: String) -> String,
    private val strings: Strings,
    /**
     * Ogg/Opus voice note -> 16 kHz mono PCM16 WAV, or null when this phone
     * cannot decode it (the owner then gets the unsupported copy).
     */
    private val voiceDecoder: (ByteArray) -> ByteArray? = { null },
    /** WAV -> transcript, or null when transcription is unavailable or failed. */
    private val transcriber: suspend (ByteArray) -> String? = { null },
    /**
     * Voice replies: reply text -> encoded audio for Telegram, or null when
     * the phone cannot produce one (no TTS engine, no encoder). Null itself
     * (the default) keeps the bridge text-only; the service passes a real
     * synthesizer only while the owner has voice replies switched on.
     */
    private val voiceOut: (suspend (text: String) -> VoiceAudio?)? = null,
    /**
     * The busy signal while the agent works; defaults to Telegram's "typing"
     * chat action, failures swallowed - a bubble must never take down the
     * reply it only decorates. Tests inject a recorder.
     */
    private val typing: suspend (chatId: Long) -> Unit = { chatId ->
        runCatching { api.sendChatAction(chatId) }
    },
    /** How often the typing bubble is re-sent (Telegram holds it ~5 s). */
    private val typingTickMs: Long = TYPING_TICK_MS,
    private val log: (String) -> Unit = {},
) {

    /** Localizable bot copy, injected by the service; tests pass literals. */
    class Strings(
        val welcome: (Long) -> String,
        val pairingHint: (Long) -> String,
        val newChat: String,
        val textOnly: String,
        val error: String,
        val noProvider: String,
        val voiceUnsupported: String,
        val voiceFailed: String,
        /**
         * Prepended to every owner message before it reaches the model: steers
         * it toward short, natural chat-style replies in the owner's language.
         * Ends with its own separator from the caller.
         */
        val stylePrefix: String,
    )

    /** One spoken reply, encoded for Telegram: a real voice note (Ogg/Opus) or a plain audio file. */
    data class VoiceAudio(val bytes: ByteArray, val mimeType: String, val filename: String, val asVoiceNote: Boolean) {
        override fun equals(other: Any?): Boolean =
            other is VoiceAudio && bytes.contentEquals(other.bytes) && mimeType == other.mimeType &&
                filename == other.filename && asVoiceNote == other.asVoiceNote
        override fun hashCode(): Int = bytes.contentHashCode()
    }

    private var backoffMs = 0L

    /**
     * One poll round: fetch updates since the cursor, handle each, persist
     * the cursor. Returns the number of updates seen. Long-polls for
     * [timeoutSec] seconds (0 in tests).
     */
    suspend fun pollOnce(timeoutSec: Int): Int {
        val updates = api.getUpdates(store.lastUpdateId + 1, timeoutSec)
        for (u in updates) {
            if (u.updateId > store.lastUpdateId) store.lastUpdateId = u.updateId
            runCatching { handle(u) }.onFailure {
                log("handle update ${u.updateId} failed: ${it.javaClass.simpleName}: ${it.message}")
            }
        }
        backoffMs = 0
        return updates.size
    }

    /**
     * The long-poll loop. Network failures back off (2s doubling to 60s);
     * a 401 (bad/revoked token) stops the loop - the owner must fix the
     * token, and retrying would just get the account rate-limited.
     */
    suspend fun runLoop(isActive: () -> Boolean) {
        while (isActive()) {
            try {
                pollOnce(timeoutSec = LONG_POLL_SEC)
            } catch (e: TelegramApi.ApiException) {
                if (e.errorCode == 401) {
                    log("bot token rejected (401) - stopping until the token is fixed")
                    return
                }
                backoff(e)
            } catch (e: IOException) {
                backoff(e)
            }
            if (backoffMs > 0 && isActive()) delay(backoffMs)
        }
    }

    private fun backoff(e: IOException) {
        backoffMs = if (backoffMs == 0L) 2_000L else (backoffMs * 2).coerceAtMost(60_000L)
        log("poll failed (${e.javaClass.simpleName}: ${e.message}) - retry in ${backoffMs / 1000}s")
    }

    private suspend fun handle(u: TelegramApi.TgUpdate) {
        val m = u.message ?: return
        val from = m.from ?: return
        val owner = store.allowedUserId
        if (owner != 0L && from.id != owner) {
            log("ignored stranger id=${from.id} username=${from.username}")
            return
        }
        val text = m.text
        when {
            m.voice != null -> handleVoice(m, owner)
            text == null -> {
                if (owner == 0L) return
                api.sendMessage(m.chatId, strings.textOnly)
            }
            text.trim() == CMD_START -> {
                if (owner == 0L) {
                    api.sendMessage(m.chatId, strings.pairingHint(from.id))
                } else {
                    api.sendMessage(m.chatId, strings.welcome(from.id))
                }
            }
            text.trim() == CMD_NEW -> {
                if (owner == 0L) return
                store.sessionId = newSession()
                api.sendMessage(m.chatId, strings.newChat)
            }
            else -> {
                if (owner == 0L) return
                answer(m.chatId, text)
            }
        }
    }

    /** Runs [text] through the agent and sends the reply, chunked. */
    private suspend fun answer(chatId: Long, text: String) {
        val session = store.sessionId.ifBlank { newSession().also { store.sessionId = it } }
        val reply = runPrompt(chatId, session, text)
        for (chunk in chunk(reply)) api.sendMessage(chatId, chunk)
        sendVoiceReply(chatId, reply)
    }

    /**
     * The spoken copy rides after the text bubbles, so a slow or failed
     * synthesizer never delays or eats the written reply. Error copy is not
     * spoken - a voice note saying "something went wrong" reads worse than
     * the sentence. Every failure is logged and swallowed: the text already
     * landed.
     */
    private suspend fun sendVoiceReply(chatId: Long, reply: String) {
        val synth = voiceOut ?: return
        if (reply == strings.error || reply == strings.noProvider) return
        val spoken = TelegramVoiceSynth.voiceText(reply) ?: return
        runCatching { api.sendChatAction(chatId, ACTION_RECORD_VOICE) }
        val audio = try {
            synth(spoken)
        } catch (e: Exception) {
            log("voice synth failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        } ?: return
        runCatching {
            if (audio.asVoiceNote) api.sendVoice(chatId, audio.bytes)
            else api.sendAudio(chatId, audio.bytes, audio.filename, audio.mimeType)
        }.onFailure { log("voice reply send failed: ${it.javaClass.simpleName}: ${it.message}") }
    }

    /**
     * One prompt with the typing bubble held up for its duration. The bubble
     * dies the moment the reply is ready; its own failures are ignored.
     */
    private suspend fun runPrompt(chatId: Long, sessionId: String, text: String): String =
        coroutineScope {
            val typer = launch {
                while (true) {
                    typing(chatId)
                    delay(typingTickMs)
                }
            }
            try {
                runCatching { promptRunner(sessionId, strings.stylePrefix + text) }.getOrElse {
                    log("prompt failed: ${it.javaClass.simpleName}: ${it.message}")
                    if (it.message == "no_provider_resolved_in_5s") strings.noProvider else strings.error
                }
            } finally {
                typer.cancel()
            }
        }

    /**
     * A voice note from the owner: download, decode, transcribe, then answer
     * the transcript exactly like typed text. Every failure mode gets its own
     * honest reply - never silence.
     */
    private suspend fun handleVoice(m: TelegramApi.TgMessage, owner: Long) {
        if (owner == 0L) return
        val voice = m.voice ?: return
        typing(m.chatId)
        val ogg = try {
            api.downloadFile(api.getFile(voice.fileId).filePath)
        } catch (e: IOException) {
            log("voice download failed: ${e.message}")
            api.sendMessage(m.chatId, strings.voiceFailed)
            return
        }
        val wav = try {
            voiceDecoder(ogg)
        } catch (e: Exception) {
            log("voice decode failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
        if (wav == null) {
            api.sendMessage(m.chatId, strings.voiceUnsupported)
            return
        }
        val transcript = try {
            transcriber(wav)
        } catch (e: Exception) {
            log("voice transcribe threw: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
        if (transcript.isNullOrBlank()) {
            api.sendMessage(m.chatId, strings.voiceFailed)
            return
        }
        answer(m.chatId, transcript)
    }

    companion object {
        const val CMD_START = "/start"
        const val CMD_NEW = "/new"
        const val LONG_POLL_SEC = 50
        const val TYPING_TICK_MS = 4_000L
        const val ACTION_RECORD_VOICE = "record_voice"

        /** Telegram's hard cap is 4096 UTF-16 units; leave headroom. */
        const val MAX_CHUNK = 3800

        /** Splits [text] into <= [MAX_CHUNK] pieces, preferring line boundaries. */
        fun chunk(text: String, max: Int = MAX_CHUNK): List<String> {
            if (text.length <= max) return listOf(text)
            val out = ArrayList<String>((text.length / max) + 1)
            var rest = text
            while (rest.length > max) {
                var cut = rest.lastIndexOf('\n', max).takeIf { it > max / 2 } ?: max
                out += rest.substring(0, cut)
                rest = rest.substring(cut).trimStart('\n')
            }
            if (rest.isNotEmpty()) out += rest
            return out
        }
    }
}
