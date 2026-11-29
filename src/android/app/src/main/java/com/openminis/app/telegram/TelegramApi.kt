package com.openminis.app.telegram

import com.openminis.app.network.NetworkHttp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Minimal Telegram Bot API client: long-poll getUpdates, sendMessage,
 * sendChatAction, getMe, and voice-note download (getFile + the file
 * endpoint). Pure JVM + OkHttp + org.json so unit tests can drive it with
 * MockWebServer. Long polling means no webhook, no server, no public URL -
 * the phone itself is the client, which is exactly what this app needs.
 */
class TelegramApi(
    private val http: OkHttpClient,
    private val token: String,
    private val baseUrl: String = "https://api.telegram.org",
) {

    data class TgUser(val id: Long, val firstName: String?, val username: String?)

    /** A voice note attached to a message (Telegram sends Ogg/Opus). */
    data class TgVoice(val fileId: String, val durationSec: Int, val mimeType: String?)

    data class TgMessage(
        val messageId: Long,
        val chatId: Long,
        val from: TgUser?,
        val text: String?,
        val voice: TgVoice?,
    )

    data class TgUpdate(val updateId: Long, val message: TgMessage?)

    /** The file endpoint locator returned by getFile. */
    data class TgFile(val filePath: String, val fileSize: Long)

    /** Telegram rejected the call (bad token, blocked bot, ...). */
    class ApiException(message: String, val errorCode: Int? = null) : IOException(message)

    private fun url(method: String) = "$baseUrl/bot$token/$method"

    private fun get(method: String, query: String): JSONObject {
        val req = Request.Builder().url("${url(method)}?$query").get().build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
                ?: throw IOException("Telegram $method: non-JSON response (HTTP ${resp.code})")
            if (!json.optBoolean("ok")) {
                throw ApiException(
                    "Telegram $method failed: ${json.optString("description", "HTTP ${resp.code}")}",
                    json.optInt("error_code", resp.code),
                )
            }
            return json
        }
    }

    private fun post(method: String, payload: JSONObject): JSONObject {
        val body = payload.toString().toRequestBody(JSON_MEDIA)
        val req = Request.Builder().url(url(method)).post(body).build()
        http.newCall(req).execute().use { resp ->
            val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                ?: throw IOException("Telegram $method: non-JSON response (HTTP ${resp.code})")
            if (!json.optBoolean("ok")) {
                throw ApiException(
                    "Telegram $method failed: ${json.optString("description", "HTTP ${resp.code}")}",
                    json.optInt("error_code", resp.code),
                )
            }
            return json
        }
    }

    fun getMe(): TgUser {
        val r = get("getMe", "").getJSONObject("result")
        return TgUser(
            id = r.getLong("id"),
            firstName = r.optString("first_name").ifBlank { null },
            username = r.optString("username").ifBlank { null },
        )
    }

    /**
     * One getUpdates round. [offset] = last handled update id + 1;
     * [timeoutSec] is the long-poll hold (0 for a short poll).
     */
    fun getUpdates(offset: Long, timeoutSec: Int): List<TgUpdate> {
        val json = get("getUpdates", "offset=$offset&timeout=$timeoutSec&allowed_updates=%5B%22message%22%5D")
        val arr = json.getJSONArray("result")
        return (0 until arr.length()).mapNotNull { i ->
            val u = arr.optJSONObject(i) ?: return@mapNotNull null
            val m = u.optJSONObject("message")
            TgUpdate(
                updateId = u.getLong("update_id"),
                message = m?.let {
                    val from = it.optJSONObject("from")
                    val voice = it.optJSONObject("voice")
                    TgMessage(
                        messageId = it.getLong("message_id"),
                        chatId = it.getJSONObject("chat").getLong("id"),
                        from = from?.let { f ->
                            TgUser(
                                id = f.getLong("id"),
                                firstName = f.optString("first_name").ifBlank { null },
                                username = f.optString("username").ifBlank { null },
                            )
                        },
                        text = it.optString("text").ifBlank { null },
                        voice = voice?.let { v ->
                            TgVoice(
                                fileId = v.getString("file_id"),
                                durationSec = v.optInt("duration"),
                                mimeType = v.optString("mime_type").ifBlank { null },
                            )
                        },
                    )
                },
            )
        }
    }

    /** Sends one text message; throws [ApiException] on a Telegram error. */
    fun sendMessage(chatId: Long, text: String) {
        post(
            "sendMessage",
            JSONObject()
                .put("chat_id", chatId)
                .put("text", text)
                .put("disable_web_page_preview", true),
        )
    }

    /**
     * Shows the owner a "typing..." bubble. Telegram holds it for about five
     * seconds, so a busy bridge re-sends it on a tick. Best-effort by design:
     * the caller wraps it in runCatching - a failed bubble must never take
     * down the reply it only decorates.
     */
    fun sendChatAction(chatId: Long, action: String = "typing") {
        post("sendChatAction", JSONObject().put("chat_id", chatId).put("action", action))
    }

    /**
     * Sends the reply as a real voice note (Ogg/Opus): it lands in the chat
     * with the round voice-note player, exactly like one the owner recorded.
     */
    fun sendVoice(chatId: Long, ogg: ByteArray) {
        upload("sendVoice", chatId, "voice", ogg, "reply.ogg", "audio/ogg")
    }

    /**
     * Player-style audio fallback (e.g. AAC/M4A on phones that cannot encode
     * Opus): same spoken reply, a plainer bubble.
     */
    fun sendAudio(chatId: Long, audio: ByteArray, filename: String, mimeType: String) {
        upload("sendAudio", chatId, "audio", audio, filename, mimeType)
    }

    /** One multipart/form-data upload carrying a chat id and a single file part. */
    private fun upload(method: String, chatId: Long, field: String, bytes: ByteArray, filename: String, mimeType: String) {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chatId.toString())
            .addFormDataPart(field, filename, bytes.toRequestBody(mimeType.toMediaType()))
            .build()
        val req = Request.Builder().url(url(method)).post(body).build()
        http.newCall(req).execute().use { resp ->
            val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                ?: throw IOException("Telegram $method: non-JSON response (HTTP ${resp.code})")
            if (!json.optBoolean("ok")) {
                throw ApiException(
                    "Telegram $method failed: ${json.optString("description", "HTTP ${resp.code}")}",
                    json.optInt("error_code", resp.code),
                )
            }
        }
    }

    /** Resolves a voice note's file id to its download locator. */
    fun getFile(fileId: String): TgFile {
        val r = get("getFile", "file_id=$fileId").getJSONObject("result")
        return TgFile(
            filePath = r.getString("file_path"),
            fileSize = r.optLong("file_size", -1L),
        )
    }

    /** Downloads a resolved file from Telegram's file endpoint. */
    fun downloadFile(filePath: String): ByteArray {
        val req = Request.Builder().url("$baseUrl/file/bot$token/$filePath").get().build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Telegram file download: HTTP ${resp.code}")
            return resp.body?.bytes() ?: throw IOException("Telegram file download: empty body")
        }
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        /**
         * Client tuned for long polling: the read timeout must outlive the
         * hold. Bot API traffic follows Settings > Network like every other
         * app request (NetworkCoverageTest enforces the accounting).
         */
        fun longPollClient(base: OkHttpClient = OkHttpClient()): OkHttpClient =
            NetworkHttp.client(NetworkHttp.DEFAULT_TAG, base).newBuilder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(70, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build()
    }
}
