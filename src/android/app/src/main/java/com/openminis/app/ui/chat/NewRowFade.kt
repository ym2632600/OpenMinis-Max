package com.openminis.app.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

internal const val NEW_ROW_FADE_MS = 180

/**
 * D8 fade-in for a newly added chat row. Alpha only: nothing about the row's size
 * or position changes, so the reading anchor and scroll follow are untouched.
 *
 * A row fades only when it is the newest item, the list already had rows when it
 * was first shown, and animations are on. Rows that were on screen, rows loaded
 * with the history, and rows scrolled back into view never fade. The returned
 * Animatable is read inside a graphicsLayer lambda, not in composition.
 */
internal fun shouldFadeNewRow(
    alreadySeen: Boolean,
    isNewestItem: Boolean,
    listHadRows: Boolean,
    animationsEnabled: Boolean,
): Boolean = !alreadySeen && isNewestItem && listHadRows && animationsEnabled

@Composable
internal fun rememberNewRowAlpha(
    key: String,
    seenKeys: MutableSet<String>,
    isNewestItem: Boolean,
    animationsEnabled: Boolean,
): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val fade = remember(key) {
        shouldFadeNewRow(
            alreadySeen = seenKeys.contains(key),
            isNewestItem = isNewestItem,
            listHadRows = seenKeys.isNotEmpty(),
            animationsEnabled = animationsEnabled,
        )
    }
    val alpha = remember(key) { Animatable(if (fade) 0f else 1f) }
    LaunchedEffect(key) {
        seenKeys.add(key)
        if (fade) alpha.animateTo(1f, tween(NEW_ROW_FADE_MS))
    }
    return alpha
}
