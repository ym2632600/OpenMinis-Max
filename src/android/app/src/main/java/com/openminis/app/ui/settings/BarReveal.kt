package com.openminis.app.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.openminis.app.ui.chat.thinkingBlobStatic

internal const val BAR_REVEAL_MS = 320

/**
 * D3: pixel width of a bar fill at reveal [progress] (0..1). The final width is the TRUE
 * value (share of the track, with a visible sliver for tiny non-zero values) and progress
 * only scales it down, so the bar is never longer than the truth at any moment.
 */
internal fun barFillWidth(trackWidth: Float, share: Float, sliver: Float, progress: Float): Float {
    if (share <= 0f) return 0f
    val full = (trackWidth * share).coerceAtLeast(sliver).coerceAtMost(trackWidth)
    return full * progress.coerceIn(0f, 1f)
}

/**
 * D3: a 0..1 reveal that plays ONCE per [key] (saved across scroll-away and rotation, so it
 * never replays), uses a no-overshoot ease, and jumps straight to 1 under reduced motion.
 */
@Composable
internal fun rememberBarReveal(key: String): Float {
    val context = LocalContext.current
    var played by rememberSaveable(key) { mutableStateOf(false) }
    val reduced = remember(context) { thinkingBlobStatic(context) }
    val anim = remember { Animatable(if (played || reduced) 1f else 0f) }
    LaunchedEffect(key) {
        if (!played && !reduced) {
            anim.animateTo(1f, tween(BAR_REVEAL_MS, easing = FastOutSlowInEasing))
        }
        played = true
    }
    return anim.value
}
