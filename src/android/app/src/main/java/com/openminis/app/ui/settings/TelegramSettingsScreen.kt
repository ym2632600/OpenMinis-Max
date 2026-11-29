package com.openminis.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.openminis.app.R
import com.openminis.app.telegram.TelegramBridgeService
import com.openminis.app.telegram.TelegramBridgeStore

/**
 * Settings > Telegram bot. The owner pastes the bot token from @BotFather
 * and their numeric Telegram user id (the bridge serves that id only), and
 * flips the switch. Changes apply immediately: [TelegramBridgeService.sync]
 * starts or stops the poll loop.
 */
@Composable
fun TelegramSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { TelegramBridgeStore.get(context) }

    var enabled by remember { mutableStateOf(store.enabled) }
    var voiceReplies by remember { mutableStateOf(store.voiceRepliesEnabled) }
    var token by remember { mutableStateOf(store.botToken) }
    var userId by remember { mutableStateOf(store.allowedUserId.takeIf { it != 0L }?.toString() ?: "") }

    SettingsScaffold(
        title = stringResource(R.string.telegram_settings_title),
        onBack = onBack,
    ) {
        Text(
            text = stringResource(R.string.telegram_settings_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
        SettingsRow(
            title = stringResource(R.string.telegram_enable),
            subtitle = stringResource(
                if (enabled && token.isNotBlank()) R.string.telegram_status_on else R.string.telegram_status_off,
            ),
            showChevron = false,
            showDivider = true,
            minHeight = 72.dp,
            trailing = {
                Switch(
                    checked = enabled,
                    onCheckedChange = { on ->
                        enabled = on
                        store.enabled = on
                        TelegramBridgeService.sync(context)
                    },
                )
            },
        )
        SettingsRow(
            title = stringResource(R.string.telegram_voice_replies),
            subtitle = stringResource(R.string.telegram_voice_replies_subtitle),
            showChevron = false,
            showDivider = true,
            minHeight = 72.dp,
            trailing = {
                Switch(
                    checked = voiceReplies,
                    onCheckedChange = { on ->
                        voiceReplies = on
                        store.voiceRepliesEnabled = on
                        TelegramBridgeService.sync(context)
                    },
                )
            },
        )
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = token,
                onValueChange = {
                    token = it.trim()
                    store.botToken = it
                    TelegramBridgeService.sync(context)
                },
                label = { Text(stringResource(R.string.telegram_token_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = userId,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(12)
                    userId = digits
                    store.allowedUserId = digits.toLongOrNull() ?: 0L
                },
                label = { Text(stringResource(R.string.telegram_user_id_label)) },
                supportingText = { Text(stringResource(R.string.telegram_user_id_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}
