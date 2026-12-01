package com.openminis.app.ui.chat

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.components.decorativePhase
import com.openminis.app.ui.components.rememberDecorativeTick
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val BLOB_POINTS = 7
internal const val BLOB_MIN_RADIUS = 0.62f
internal const val BLOB_MAX_RADIUS = 1.0f

/**
 * D2: radius of each of the [BLOB_POINTS] control points at [phase] (0..1), as a fraction
 * of the blob's outer radius. Each point is its own phase-offset sine, so the outline
 * wobbles like a drop of liquid instead of scaling uniformly. Always inside
 * [BLOB_MIN_RADIUS]..[BLOB_MAX_RADIUS]; at a fixed phase the result is the static blob
 * shown for reduced motion. Pure, so it is unit tested.
 */
internal fun blobRadii(phase: Float, out: FloatArray = FloatArray(BLOB_POINTS)): FloatArray {
    val mid = (BLOB_MIN_RADIUS + BLOB_MAX_RADIUS) / 2f
    val amp = (BLOB_MAX_RADIUS - BLOB_MIN_RADIUS) / 2f
    for (i in 0 until BLOB_POINTS) {
        val speed = 1 + (i % 3)
        val a = 2.0 * PI * (phase * speed + i.toFloat() / BLOB_POINTS)
        out[i] = mid + amp * sin(a).toFloat()
    }
    return out
}

/** Reduced motion: animator scale 0 or a touch-exploration screen reader is on. */
internal fun thinkingBlobStatic(context: Context): Boolean {
    if (animationsDisabled(context)) return true
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    return am?.isTouchExplorationEnabled == true
}

/**
 * D2: the "agent is thinking" blob. One solid, single-colour shape (no gradient, no new
 * hue) drawn from the shared decorative clock. It is decorative: the visible
 * "<name> is thinking" label next to it is the accessible name, so it adds no semantics.
 * It exists only while the typing row is composed, and stands still under reduced motion.
 */
@Composable
internal fun ThinkingBlob(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val static = remember(context) { thinkingBlobStatic(context) }
    val tick = if (static) null else rememberDecorativeTick()
    val radii = remember { FloatArray(BLOB_POINTS) }
    val path = remember { Path() }
    Canvas(modifier = modifier.size(size).graphicsLayer()) {
        val phase = if (tick == null) 0.25f else decorativePhase(tick.value, 2400)
        blobRadii(phase, radii)
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val n = BLOB_POINTS
        // Closed smooth outline: quadratic curves between edge midpoints, control at each point.
        fun px(i: Int) = c.x + r * radii[i % n] * cos(2.0 * PI * (i % n) / n).toFloat()
        fun py(i: Int) = c.y + r * radii[i % n] * sin(2.0 * PI * (i % n) / n).toFloat()
        path.reset()
        path.moveTo((px(n - 1) + px(0)) / 2f, (py(n - 1) + py(0)) / 2f)
        for (i in 0 until n) {
            path.quadraticTo(px(i), py(i), (px(i) + px(i + 1)) / 2f, (py(i) + py(i + 1)) / 2f)
        }
        path.close()
        drawPath(path, color)
    }
}
