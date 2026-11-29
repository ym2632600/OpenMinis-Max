package com.openminis.app.telegram

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.openminis.app.speech.TtsLocaleResolver
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Renders the bot's reply to a WAV with the system TTS engine, without
 * touching the speaker: TextToSpeech.synthesizeToFile writes straight to a
 * file. A fresh engine per note keeps the bridge independent from the app's
 * read-aloud player (TextToSpeechManager), and the speaking language follows
 * the same rule the in-app read-aloud uses (TtsLocaleResolver: the chosen
 * app language first, then script, then the system locale).
 */
object TelegramTts {

    /** Mirrors TextToSpeechManager: a device with no engine may never answer. */
    private const val INIT_TIMEOUT_MS = 4_000L
    private const val SYNTH_TIMEOUT_MS = 60_000L

    /**
     * The reply as WAV bytes, or null when the phone has no TTS engine, the
     * resolved language has no voice data, or the engine times out. Callers
     * treat null as "stay text-only" - never an error shown to the owner.
     */
    suspend fun synthesize(context: Context, text: String): ByteArray? =
        withTimeoutOrNull(INIT_TIMEOUT_MS + SYNTH_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                var tts: TextToSpeech? = null
                val tmp = File.createTempFile("tgtts", ".wav")

                fun done(bytes: ByteArray?) {
                    tmp.delete()
                    runCatching { tts?.shutdown() }
                    if (cont.isActive) cont.resume(bytes)
                }

                cont.invokeOnCancellation {
                    runCatching { tts?.shutdown() }
                    tmp.delete()
                }

                tts = TextToSpeech(context.applicationContext) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        done(null)
                        return@TextToSpeech
                    }
                    val engine = tts
                    if (engine == null) {
                        done(null)
                        return@TextToSpeech
                    }
                    val locale = TtsLocaleResolver.resolve(text, savedAppLanguageTag(context))
                    // < 0: language unsupported or its voice data missing.
                    if (engine.isLanguageAvailable(locale) < 0) {
                        done(null)
                        return@TextToSpeech
                    }
                    engine.setLanguage(locale)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            done(runCatching { tmp.readBytes() }.getOrNull())
                        }
                        @Deprecated("deprecated in the framework")
                        override fun onError(utteranceId: String?) {
                            done(null)
                        }
                        override fun onError(utteranceId: String?, errorCode: Int) {
                            done(null)
                        }
                    })
                    if (engine.synthesizeToFile(text, Bundle(), tmp, "tg-voice-reply") != TextToSpeech.SUCCESS) {
                        done(null)
                    }
                }
            }
        }

    /** The saved in-app language tag, or null when following the system (same source as TextToSpeechManager). */
    private fun savedAppLanguageTag(context: Context): String? = runCatching {
        context.applicationContext
            .getSharedPreferences(
                com.openminis.app.ui.settings.PREF_APPEARANCE,
                Context.MODE_PRIVATE,
            )
            ?.getString(com.openminis.app.ui.settings.KEY_LANGUAGE, "")
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()
}
