package com.openminis.app.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.theme.ChatColors

/** At most this many command pills are shown; everything else stays in the "/" menu. */
internal const val COMMAND_PILLS_MAX = 4

/**
 * D4: when the pills row may show. Only on an empty, focused composer with nothing else
 * competing: no running turn, no open slash menu, no pending usage hint (it lives in the
 * same place), no attachments.
 */
internal fun shouldShowCommandPills(
    composerEmpty: Boolean,
    focused: Boolean,
    streaming: Boolean,
    slashMenuOpen: Boolean,
    usageHintPresent: Boolean,
    hasAttachments: Boolean,
): Boolean = composerEmpty && focused && !streaming && !slashMenuOpen && !usageHintPresent && !hasAttachments

/**
 * D4: which existing slash rows become pills. Only rows that merely FILL the composer
 * (skills and MCP servers), never built-ins that act on tap (compact, clear, ...): a
 * stray tap on a pill must not do anything the user did not see. Order is the slash
 * menu's own order, capped at [COMMAND_PILLS_MAX].
 */
internal fun commandPillRows(rows: List<SlashCommand>): List<SlashCommand> =
    rows.filter { it.isSkill || it.isMcp }.take(COMMAND_PILLS_MAX)

/**
 * D4: the pills row. Tapping a row pill calls [onPick] (the host runs the existing
 * executeSlashCommand, so the text is exactly what the slash menu would put in); the
 * trailing "/" pill opens the existing full menu via [onMore]. Hidden when no rows.
 */
@Composable
internal fun ComposerCommandPills(
    rows: List<SlashCommand>,
    onPick: (SlashCommand) -> Unit,
    onMore: () -> Unit,
) {
    if (rows.isEmpty()) return
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(rows, key = { it.id }) { cmd ->
            CommandPill(label = "/" + cmd.title, onClick = { onPick(cmd) })
        }
        item(key = "more") {
            CommandPill(label = stringResource(R.string.cmd_pills_more), onClick = onMore)
        }
    }
}

@Composable
private fun CommandPill(label: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = ChatColors.inputIconBg,
        border = BorderStroke(0.5.dp, ChatColors.inputIconBorder),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                color = ChatColors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
