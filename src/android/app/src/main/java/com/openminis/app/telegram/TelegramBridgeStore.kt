package com.openminis.app.telegram

import android.content.Context
import android.content.SharedPreferences
import com.openminis.app.util.EncryptedPrefsFactory

/**
 * Settings and cursor state for the Telegram bot bridge. One encrypted store
 * (the bot token is a secret; the rest rides along). Mirrors iOS's pattern of
 * keeping integration credentials out of plain preferences.
 *
 * The bridge answers exactly one Telegram user - the owner, identified by
 * their numeric Telegram user id. Until that id is set the bridge replies to
 * /start with the sender's id (so the owner can read theirs off the bot) and
 * does nothing else; afterwards everyone else is silently ignored.
 */
class TelegramBridgeStore internal constructor(private val prefs: SharedPreferences) {

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(v) = prefs.edit().putBoolean(KEY_ENABLED, v).apply()

    var botToken: String
        get() = prefs.getString(KEY_TOKEN, "") ?: ""
        set(v) = prefs.edit().putString(KEY_TOKEN, v.trim()).apply()

    /** Numeric Telegram user id of the owner; 0 = not paired yet. */
    var allowedUserId: Long
        get() = prefs.getLong(KEY_ALLOWED_USER_ID, 0L)
        set(v) = prefs.edit().putLong(KEY_ALLOWED_USER_ID, v).apply()

    /** getUpdates cursor: the last update id already handled. */
    var lastUpdateId: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_ID, 0L)
        set(v) = prefs.edit().putLong(KEY_LAST_UPDATE_ID, v).apply()

    /** The Minis chat session the owner's Telegram chat currently maps to. */
    var sessionId: String
        get() = prefs.getString(KEY_SESSION_ID, "") ?: ""
        set(v) = prefs.edit().putString(KEY_SESSION_ID, v).apply()

    /**
     * Voice replies: the bot also answers with a voice note it speaks
     * (system TTS rendered to a file, never played aloud). Off by default.
     */
    var voiceRepliesEnabled: Boolean
        get() = prefs.getBoolean(KEY_VOICE_REPLIES, false)
        set(v) = prefs.edit().putBoolean(KEY_VOICE_REPLIES, v).apply()

    val configured: Boolean get() = botToken.isNotBlank()

    companion object {
        private const val PREFS_FILE = "telegram_bridge"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_TOKEN = "bot_token"
        private const val KEY_ALLOWED_USER_ID = "allowed_user_id"
        private const val KEY_LAST_UPDATE_ID = "last_update_id"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_VOICE_REPLIES = "voice_replies"

        @Volatile private var instance: TelegramBridgeStore? = null

        fun get(context: Context): TelegramBridgeStore =
            instance ?: synchronized(this) {
                instance ?: TelegramBridgeStore(
                    EncryptedPrefsFactory.safeCreate(context.applicationContext, PREFS_FILE),
                ).also { instance = it }
            }

        /** Test hook: drop the cached singleton (tests pass their own prefs). */
        internal fun resetForTest() { instance = null }
    }
}
