package com.openminis.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * C16 glass theme plumbing, backed by the Haze library (dev.chrisbanes.haze,
 * the standard backdrop-blur library for Compose).
 *
 * [MinisTheme] provides a shared [HazeState] only while Settings > Appearance
 * > Glass is not Off; everywhere else this local is null and both modifiers
 * below are exact no-ops, so the default theme's layout and drawing are
 * untouched.
 *
 * With Haze the bars float over the scrolling content and blur it for real
 * on API 31+; older devices draw the style's translucent tint instead, which
 * reads the same way minus the blur.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Glass intensity, mirroring the upstream beta's four levels (Off / Subtle /
 * Standard / Strong). Stored as [code] in SharedPreferences.
 */
enum class GlassLevel(val code: String) {
    OFF("off"),
    SUBTLE("subtle"),
    STANDARD("standard"),
    STRONG("strong");

    companion object {
        fun fromCode(code: String?): GlassLevel =
            entries.firstOrNull { it.code == code } ?: OFF
    }
}

/** The active glass level; [GlassLevel.OFF] outside a glass [MinisTheme]. */
val LocalGlassLevel = compositionLocalOf { GlassLevel.OFF }

private const val GLASS_LEVEL_EASE_MS = 220

/** Captures this subtree as the backdrop that [glassBar] bars sample. */
fun Modifier.glassBackdrop(): Modifier = composed {
    val s = LocalHazeState.current
    if (s != null) hazeSource(state = s) else this
}

/** True inside a [glassPillFrame]: the bar is a capsule, so [glassBar] skips its straight lower hairline. */
val LocalGlassPill = compositionLocalOf { false }

/** Corner radius of the floating glass capsule (60fps liquid-glass references, GLASS_SPEC D9). */
private val GlassPillRadius = 28.dp

/**
 * D9: turns a full-width glass bar into an inset floating capsule. Order matters:
 * status-bar inset and side inset first (outside the shape), then a neutral soft
 * shadow drawn only outside the shape, the clip, and a closed hairline rim.
 * A light top line was tried and removed: it showed as a stray band in the CI
 * screenshot. Nothing animates and nothing is tinted: no hue, no gradient.
 * Symmetric in LTR and RTL.
 */
fun Modifier.glassPillFrame(): Modifier = composed {
    val shape = RoundedCornerShape(GlassPillRadius)
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    val rim = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    this
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .drawBehind {
            // Soft neutral shadow drawn only OUTSIDE the capsule, so a translucent
            // glass fill never shows a shadow through itself.
            val r = GlassPillRadius.toPx()
            val outline = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r, r))
            }
            clipPath(outline, androidx.compose.ui.graphics.ClipOp.Difference) {
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.TRANSPARENT
                        setShadowLayer(8.dp.toPx(), 0f, 2.dp.toPx(), Color.Black.copy(alpha = if (dark) 0.35f else 0.14f).toArgb())
                    }
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
                }
            }
        }
        .clip(shape)
        .border(0.5.dp, rim, shape)
}

/** Draws the frosted blur + tint of [style] behind a bar floating over a [glassBackdrop]. */
fun Modifier.glassBar(style: HazeStyle): Modifier = composed {
    val s = LocalHazeState.current
    if (s != null) {
        // Hairline lower edge so the floating bar reads as a separate layer
        // (the 60fps liquid-glass reference). Neutral: the theme's own text
        // colour at low alpha, so it works in light and dark. Haze has no
        // border option, so it is drawn here; flat when glass is off.
        val edge = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
        val pill = LocalGlassPill.current
        hazeEffect(state = s, style = style).drawBehind {
            if (!pill) {
                val y = size.height - 0.5.dp.toPx()
                drawLine(edge, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
        }
    } else this
}

/**
 * The bar style for the active [LocalGlassLevel]: per-level blur radius and
 * tint alpha over [containerColor]. Standard reproduces the look the single
 * glass toggle always had (HazeMaterials.thin: 24dp blur, 0.60/0.65 tint);
 * Subtle halves the blur and lifts the tint; Strong pushes the blur past the
 * beta's largest radius (30dp) with a heavier tint so text stays readable.
 */
@Composable
fun glassBarStyle(containerColor: Color): HazeStyle {
    val light = containerColor.luminance() >= 0.5f
    val (targetRadius, targetAlpha) = when (LocalGlassLevel.current) {
        GlassLevel.SUBTLE -> 12.dp to if (light) 0.50f else 0.60f
        GlassLevel.STRONG -> 32.dp to if (light) 0.72f else 0.78f
        else -> 24.dp to if (light) 0.60f else 0.65f
    }
    // Switching level eases the blur and tint instead of snapping. The first
    // composition starts at the target, so nothing animates on screen entry.
    val radius by animateDpAsState(targetRadius, tween(GLASS_LEVEL_EASE_MS), label = "glassBlur")
    val alpha by animateFloatAsState(targetAlpha, tween(GLASS_LEVEL_EASE_MS), label = "glassTint")
    return HazeStyle(
        blurRadius = radius,
        backgroundColor = containerColor,
        tint = HazeTint(containerColor.copy(alpha = alpha)),
        // When the platform cannot blur (API < 31, software rendering such as the CI
        // emulator, some power modes) Haze draws only this tint. It used to be
        // unset, so the bar was fully see-through and message text ran crisp
        // across the capsule (seen in the 3c5e203 CI screenshots). A frosted,
        // nearly opaque neutral fill keeps the bar legible without a blur.
        fallbackTint = HazeTint(containerColor.copy(alpha = if (light) 0.94f else 0.92f)),
    )
}
