package com.openminis.app.telegram

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.openminis.app.R
import com.openminis.app.debug.HeadlessChatRunner
import com.openminis.app.logging.AppLogger
import com.openminis.app.speech.ProviderSpeechRecognitionEngine
import com.openminis.app.speech.RecognitionError
import com.openminis.app.speech.SpeechRecognitionEngine
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Foreground service hosting the Telegram bot long-poll loop. Enabled from
 * Settings > Telegram; started by MinisApp.onCreate (and the boot receiver)
 * whenever the store says enabled.
 *
 * Type mediaPlayback rather than dataSync for the same reason as
 * AgentForegroundService (see its manifest comment): the bridge must outlive
 * the 6 h/day dataSync budget - it is a long-lived listener, and Android
 * offers no fitting type for it.
 *
 * The agent hook is HeadlessChatRunner.prompt(wait=true): the same entry
 * point scheduled tasks use, so a Telegram message lands in a real Minis
 * session (visible in the app) and the reply text comes back here.
 */
class TelegramBridgeService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
        val store = TelegramBridgeStore.get(this)
        if (!store.enabled || !store.configured) {
            AppLogger.info(TAG, "[Telegram] service started but bridge disabled/unconfigured - stopping")
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch {
            val bridge = TelegramBridge(
                store = store,
                api = TelegramApi(TelegramApi.longPollClient(), store.botToken),
                newSession = { HeadlessChatRunner.ensureSession(this@TelegramBridgeService) },
                promptRunner = { sessionId, text ->
                    val r = HeadlessChatRunner.prompt(
                        context = this@TelegramBridgeService,
                        sessionId = sessionId,
                        text = text,
                        wait = true,
                        timeoutMs = PROMPT_TIMEOUT_MS,
                    )
                    when {
                        r.status == "Error" -> throw RuntimeException(r.responseText ?: "error")
                        r.responseText.isNullOrBlank() -> getString(R.string.telegram_reply_error)
                        else -> r.responseText
                    }
                },
                strings = TelegramBridge.Strings(
                    welcome = { id -> getString(R.string.telegram_reply_welcome, id) },
                    pairingHint = { id -> getString(R.string.telegram_reply_pairing, id) },
                    newChat = getString(R.string.telegram_reply_new_chat),
                    textOnly = getString(R.string.telegram_reply_text_only),
                    error = getString(R.string.telegram_reply_error),
                    noProvider = getString(R.string.telegram_reply_no_provider),
                    voiceUnsupported = getString(R.string.telegram_reply_voice_unsupported),
                    voiceFailed = getString(R.string.telegram_reply_voice_failed),
                    stylePrefix = STYLE_PREFIX,
                ),
                voiceDecoder = { ogg -> TelegramVoiceDecoder.oggToWav(ogg) },
                transcriber = { wav -> transcribeVoice(wav) },
                voiceOut = if (store.voiceRepliesEnabled) {
                    { text -> synthesizeVoiceReply(text) }
                } else {
                    null
                },
                log = { AppLogger.info(TAG, "[Telegram] $it") },
            )
            AppLogger.info(TAG, "[Telegram] bridge poll loop starting")
            bridge.runLoop { store.enabled && store.configured }
            AppLogger.info(TAG, "[Telegram] poll loop ended - stopping service")
            ServiceCompat.stopForeground(this@TelegramBridgeService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_STICKY
    }

    /** App swiped away: stop politely; MinisApp.onCreate restarts on next launch. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /**
     * One voice note through the provider speech engine's retained-audio path
     * (no microphone involved - the audio came from Telegram). Returns null on
     * failure or timeout; the bridge turns that into the failed copy.
     */
    private suspend fun transcribeVoice(wav: ByteArray): String? =
        withTimeoutOrNull(TRANSCRIBE_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val engine = ProviderSpeechRecognitionEngine(applicationContext)
                cont.invokeOnCancellation { runCatching { engine.cancel() } }
                engine.transcribeRetained(wav, Locale.getDefault(), object : SpeechRecognitionEngine.Listener {
                    override fun onPartial(text: String) {}
                    override fun onFinal(text: String) {
                        if (cont.isActive) cont.resume(text)
                    }
                    override fun onError(error: RecognitionError, message: String?) {
                        AppLogger.info(TAG, "[Telegram] voice transcribe failed: $error ${message.orEmpty()}")
                        if (cont.isActive) cont.resume(null)
                    }
                })
            }
        }

    /**
     * The reply spoken into an Ogg/Opus voice note (or an M4A audio file on
     * phones that cannot encode Opus). Null at any failure - the bridge then
     * simply stays text-only for that reply.
     */
    private suspend fun synthesizeVoiceReply(text: String): TelegramBridge.VoiceAudio? {
        val wav = TelegramTts.synthesize(applicationContext, text) ?: return null
        val pcm = TelegramVoiceSynth.wavToPcm(wav) ?: return null
        TelegramVoiceSynth.pcmToOggOpus(pcm)?.let {
            return TelegramBridge.VoiceAudio(it, "audio/ogg", "reply.ogg", asVoiceNote = true)
        }
        return TelegramVoiceSynth.pcmToM4a(pcm)?.let {
            TelegramBridge.VoiceAudio(it, "audio/mp4", "reply.m4a", asVoiceNote = false)
        }
    }

    private fun notification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(getString(R.string.telegram_notif_title))
            .setContentText(getString(R.string.telegram_notif_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent())
            .build()

    private fun openAppIntent(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        private const val TAG = "TelegramBridge"
        const val CHANNEL_ID = "telegram_bridge"
        private const val NOTIFICATION_ID = 4302
        private const val PROMPT_TIMEOUT_MS = 5 * 60 * 1000L
        private const val TRANSCRIBE_TIMEOUT_MS = 90 * 1000L

        /**
         * Steers the model toward chat-style answers on Telegram: short and
         * natural, in the owner's own language, like a message from a person
         * rather than a document. English on purpose - it instructs the model,
         * the owner never sees it.
         */
        private const val STYLE_PREFIX =
            "[This message arrives through a Telegram chat bridge. Reply the way " +
                "a person chats: short, natural, in the sender's language, no " +
                "headings or markdown. Split nothing yourself; long replies are " +
                "handled for you.]\n\n"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, TelegramBridgeService::class.java))
            } catch (e: Exception) {
                AppLogger.error(TAG, "[Telegram] could not start service (${e.javaClass.simpleName}): ${e.message}")
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TelegramBridgeService::class.java))
        }

        /** Starts or stops the service to match the store; call after any setting change. */
        fun sync(context: Context) {
            val store = TelegramBridgeStore.get(context)
            if (store.enabled && store.configured) start(context) else stop(context)
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.telegram_notif_channel),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
    }
}
