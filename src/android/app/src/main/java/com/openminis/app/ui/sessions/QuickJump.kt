package com.openminis.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openminis.app.R

/** What a quick-jump row opens: a fixed app action, or one chat. */
internal enum class QuickJumpKind { ACTION, CHAT }

/**
 * One row of the quick-jump sheet. [key] is stable per target (an action id or
 * a session id) so rows keep their identity while the query changes.
 */
internal data class QuickJumpEntry(
    val key: String,
    val kind: QuickJumpKind,
    val title: String,
    val icon: ImageVector,
    val subtitle: String? = null,
    val onSelect: () -> Unit,
)

/** How many chats an empty query lists (the most recent ones, as given). */
internal const val QUICK_JUMP_EMPTY_QUERY_CHATS = 8

/** Upper bound on chat rows for a typed query, so a long history stays cheap. */
internal const val QUICK_JUMP_MAX_CHAT_RESULTS = 30

/**
 * Filters and ranks quick-jump rows for [query]. Every whitespace-separated
 * token must appear in the title or subtitle, case-insensitively. Rows whose
 * title starts with the first token rank first, then rows with a word that
 * starts with it, then the rest; ties keep the caller's order (the caller
 * passes chats newest first). Actions always come before chats. A blank query
 * lists every action and the newest [QUICK_JUMP_EMPTY_QUERY_CHATS] chats.
 */
internal fun filterQuickJump(entries: List<QuickJumpEntry>, query: String): List<QuickJumpEntry> {
    val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val actions = entries.filter { it.kind == QuickJumpKind.ACTION }
    val chats = entries.filter { it.kind == QuickJumpKind.CHAT }
    if (tokens.isEmpty()) return actions + chats.take(QUICK_JUMP_EMPTY_QUERY_CHATS)

    fun rank(e: QuickJumpEntry): Int? {
        val title = e.title.lowercase()
        val haystack = title + " " + (e.subtitle ?: "").lowercase()
        if (tokens.any { it !in haystack }) return null
        val first = tokens.first()
        return when {
            title.startsWith(first) -> 0
            title.split(Regex("[\\s_\\-/.]+")).any { it.startsWith(first) } -> 1
            first in title -> 2
            else -> 3
        }
    }

    fun ranked(list: List<QuickJumpEntry>): List<QuickJumpEntry> =
        list.mapIndexedNotNull { i, e -> rank(e)?.let { Triple(it, i, e) } }
            .sortedWith(compareBy({ it.first }, { it.second }))
            .map { it.third }

    return ranked(actions) + ranked(chats).take(QUICK_JUMP_MAX_CHAT_RESULTS)
}

/**
 * A search-first sheet for jumping to a chat or an app action without
 * scrolling. Opens with the keyboard up; Search/Enter opens the top row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickJumpSheet(
    entries: List<QuickJumpEntry>,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val results = remember(entries, query) { filterQuickJump(entries, query) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    // [QJ-05] The keyboard opens with the sheet, so start at the large detent: at medium the
    // keyboard would cover the result rows. The user can still drag down to medium.
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(Unit) {
        // The sheet's own show() runs first and would cancel an immediate expand(), so wait for
        // it to settle at the medium detent, then go to large.
        kotlinx.coroutines.delay(350)
        sheetState.expand()
    }

    fun open(entry: QuickJumpEntry) {
        onDismiss()
        entry.onSelect()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // [QJ-01] The system sheet is only a transparent host; the visible sheet is the inset
        // floating surface below (Apple: sheets float inset from the screen edges).
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
      Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
            .navigationBarsPadding(),
        shape = RoundedCornerShape(34.dp),
        // Glass themes make the scheme's surfaces translucent; a sheet full of
        // text must stay opaque or the screen behind shows through the rows.
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
      ) {
        Column {
        // [QJ-02] Medium + large detents with a grabber, as Apple's search sheets.
        BottomSheetDefaults.DragHandle(modifier = Modifier.align(Alignment.CenterHorizontally))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.quickjump_menu),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = onDismiss) {
                    // [QJ-04] Circular neutral close button (iOS 26 style); the sheet is its own
                    // window, so a sampled-glass surface is not possible here.
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.common_close),
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CircleShape)
                            .padding(8.dp),
                    )
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                // [QJ-03] Filled capsule search field, no outline.
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                ),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.quickjump_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.common_clear))
                    } }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let(::open) }),
            )
            Spacer(Modifier.size(8.dp))
            if (results.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                    Text(
                        stringResource(R.string.quickjump_no_results),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        stringResource(R.string.quickjump_try_another),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    TextButton(onClick = { query = "" }) {
                        Text(stringResource(R.string.common_clear))
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 420.dp).padding(bottom = 16.dp)) {
                    val firstOfKind = results.filterIndexed { i, e -> i == 0 || results[i - 1].kind != e.kind }
                        .map { "${it.kind}:${it.key}" }.toSet()
                    items(results, key = { "${it.kind}:${it.key}" }) { entry ->
                        Column {
                            if ("${entry.kind}:${entry.key}" in firstOfKind) {
                                Text(
                                    stringResource(
                                        if (entry.kind == QuickJumpKind.ACTION) R.string.quickjump_actions
                                        else R.string.quickjump_chats,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .clickable(role = Role.Button) { open(entry) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start,
                            ) {
                                Icon(
                                    entry.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                        .padding(9.dp).size(20.dp),
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        entry.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    entry.subtitle?.let {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        }
      }
    }
}
