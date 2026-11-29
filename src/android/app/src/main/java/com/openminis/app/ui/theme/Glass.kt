package com.openminis.app.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * C16 glass theme plumbing, backed by the Haze library (dev.chrisbanes.haze,
 * the standard backdrop-blur library for Compose).
 *
 * [MinisTheme] provides a shared [HazeState] only while Settings > Appearance
 * > Glass is on; everywhere else this local is null and both modifiers below
 * are exact no-ops, so the default theme's layout and drawing are untouched.
 *
 * The old C16 approach only made surfaces translucent over a static window
 * gradient - pretty, but bars sat flat on the gradient with no depth, and any
 * busy content behind them hurt readability. With Haze the bars float over
 * the scrolling content and blur it for real on API 31+; older devices draw
 * the style's translucent tint instead, which reads the same way minus the
 * blur.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/** Captures this subtree as the backdrop that [glassBar] bars sample. */
fun Modifier.glassBackdrop(): Modifier = composed {
    val s = LocalHazeState.current
    if (s != null) hazeSource(state = s) else this
}

/** Draws the frosted blur + tint of [style] behind a bar floating over a [glassBackdrop]. */
fun Modifier.glassBar(style: HazeStyle): Modifier = composed {
    val s = LocalHazeState.current
    if (s != null) hazeEffect(state = s, style = style) else this
}
