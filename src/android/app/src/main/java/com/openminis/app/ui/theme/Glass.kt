package com.openminis.app.ui.theme

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass (Apple's material, WWDC25 "Meet Liquid Glass" + HIG Materials),
 * built from scratch for Compose with no library. One optical surface, not a
 * stack of effects:
 *  - lensing: the edge band bends and concentrates the light behind it;
 *  - adaptive: the amount of luminosity shift follows what is behind the glass
 *    (more content contrast = more shift), so it stays as clear as legibility allows;
 *  - highlights: a lit rim that follows the silhouette, brighter toward the light;
 *  - scroll edge effect: content dissolves into the background as it nears the
 *    top, so titles stay clear (applied in [glassBackdrop]);
 *  - used only for the floating navigation/control layer, never for content.
 *
 * Android 13+ (AGSL RuntimeShader) gets the full surface. Android 12 gets blur
 * plus a thicker neutral surface, below 12 an opaque thin surface: the same idea
 * as Apple's "reduce transparency" fallback, because the platform cannot do more.
 *
 * [MinisTheme] provides a [GlassBackdrop] only while Settings > Appearance >
 * Glass is not Off; everywhere else this local is null and the modifiers below
 * are exact no-ops, so the default theme's layout and drawing are untouched.
 */
class GlassBackdrop(val layer: GraphicsLayer) {
    /** Window position of the captured subtree, so each glass surface can sample its own patch. */
    var origin by mutableStateOf(Offset.Zero)

    /**
     * Screens that capture into this layer, newest last. The layer is shared by the whole theme,
     * so only the newest capturing screen may record into it: a screen kept composed underneath
     * (or leaving) would otherwise overwrite the visible screen's content.
     */
    val owners = androidx.compose.runtime.mutableStateListOf<Any>()
}

val LocalGlassBackdrop = compositionLocalOf<GlassBackdrop?> { null }

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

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

/** Per-level look of the glass surface; all values neutral (no hue, no gradient). */
@Immutable
class GlassStyle(
    val base: Color,
    val blurDp: Float,
    val bevelDp: Float,
    val strength: Float,
    val veil: Float,
)

/** True inside a [glassPillFrame]: the bar is a capsule (rounded), otherwise a rectangle. */
val LocalGlassPill = compositionLocalOf { false }

/** Corner radius of the floating glass capsule. */
private val GlassPillRadius = 28.dp

/** Blur padding around the sampled patch so edge pixels blur against real content, not a clamp. */
private val GlassSamplePad = 28.dp

/**
 * Captures this subtree as the backdrop [glassBar] surfaces sample, and applies
 * Apple's scroll edge effect: content softly dissolves into the background at
 * the top so a floating bar and its title stay clear.
 */
fun Modifier.glassBackdrop(): Modifier = composed {
    val b = LocalGlassBackdrop.current
    if (b == null) this else {
        val bg = androidx.compose.material3.MaterialTheme.colorScheme.background
        val ownerId = remember { Any() }
        androidx.compose.runtime.DisposableEffect(b, ownerId) {
            b.owners.add(ownerId)
            onDispose { b.owners.remove(ownerId) }
        }
        val statusPx = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
        val fadePx = statusPx + with(LocalDensity.current) { 84.dp.toPx() }
        this
            .onGloballyPositioned { b.origin = it.positionInRoot() }
            .drawWithContent {
                // Compose's own capture pattern: the content is recorded once into the backdrop
                // layer and that layer is what reaches the screen; the glass bars replay the same
                // layer. (Recording a second drawContent() beside the on-screen draw left the layer
                // empty on device, CI measurements 447daf8.)
                // Scroll edge effect: nearly opaque over the status-bar strip (content must not read
                // behind the clock and icons), easing into the original soft ramp under the capsule.
                val sbPx = statusPx.coerceAtMost(fadePx * 0.5f)
                val rampStart = ((sbPx + 10.dp.toPx()) / fadePx).coerceIn(0.05f, 0.9f)
                val edge = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to bg.copy(alpha = 0.95f),
                        (sbPx / fadePx).coerceIn(0f, rampStart) to bg.copy(alpha = 0.9f),
                        rampStart to bg.copy(alpha = 0.55f * (1f - rampStart)),
                        1f to bg.copy(alpha = 0f),
                    ),
                    startY = 0f,
                    endY = fadePx,
                )
                if (b.owners.lastOrNull() == ownerId) {
                    val outer = this
                    b.layer.record(this, layoutDirection, IntSize(size.width.toInt(), size.height.toInt())) {
                        // The node's drawContent() paints into the canvas of the scope it belongs to,
                        // which is the screen's, not this layer's: so point that scope at the layer's
                        // canvas for the duration of the call (the pattern Kyant0/AndroidLiquidGlass
                        // wraps in its recordLayer helper). Without it the layer stayed empty.
                        val screenCanvas = outer.drawContext.canvas
                        outer.drawContext.canvas = this.drawContext.canvas
                        try {
                            outer.drawContent()
                        } finally {
                            outer.drawContext.canvas = screenCanvas
                        }
                        drawRect(brush = edge, size = Size(size.width, fadePx))
                    }
                    drawLayer(b.layer)
                } else {
                    drawContent()
                }
            }
    }
}

/**
 * Turns a full-width glass bar into an inset floating capsule: status-bar and
 * side inset first (outside the shape), a soft neutral shadow drawn only outside
 * the shape, then the clip. The rim is part of the glass surface itself.
 * Symmetric in LTR and RTL.
 */
fun Modifier.glassPillFrame(): Modifier = composed {
    val shape = RoundedCornerShape(GlassPillRadius)
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    this
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .drawBehind {
            val r = GlassPillRadius.toPx()
            val outline = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, r, r))
            }
            clipPath(outline, ClipOp.Difference) {
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.TRANSPARENT
                        setShadowLayer(12.dp.toPx(), 0f, 3.dp.toPx(), Color.Black.copy(alpha = if (dark) 0.38f else 0.16f).toArgb())
                    }
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
                }
            }
        }
        .clip(shape)
}

/**
 * Frame for a bottom floating glass surface (the chat composer): the same neutral outer
 * shadow and clip as [glassPillFrame], without the status-bar and side insets (the caller
 * owns its own padding). Pair with `glassBar(style, cornerDp = GlassPillRadius.value)`.
 */
fun Modifier.glassCardFrame(): Modifier = composed {
    val shape = RoundedCornerShape(GlassPillRadius)
    val dark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    this
        .drawBehind {
            val r = GlassPillRadius.toPx()
            val outline = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, r, r))
            }
            clipPath(outline, ClipOp.Difference) {
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.TRANSPARENT
                        setShadowLayer(12.dp.toPx(), 0f, 3.dp.toPx(), Color.Black.copy(alpha = if (dark) 0.38f else 0.16f).toArgb())
                    }
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
                }
            }
        }
        .clip(shape)
}

/** Corner radius shared by the glass capsule and the glass composer card, in dp. */
val GlassCapsuleCornerDp: Float get() = GlassPillRadius.value

/** Holds the last built effect so it is rebuilt only when its inputs change. */
private class GlassEffectCache {
    var key: List<Any>? = null
    var effect: androidx.compose.ui.graphics.RenderEffect? = null
    /** The AGSL shader, compiled once per surface and only re-parameterised afterwards (RuntimeShader, API 33+). */
    var shader: Any? = null
    /** True once the shader failed to compile or apply on this device: the surface uses blur plus the thicker neutral base. */
    var shaderFailed = false
}

/** Pure helpers for the lens parameters, kept free of Android types so they are unit tested on the JVM. */
internal object GlassMath {
    /** The bevel band in px: never below 1 (the shader divides by it) and never more than half the short side. */
    fun bevelPx(requestedPx: Float, w: Int, h: Int): Float {
        val half = minOf(w, h) * 0.5f
        return requestedPx.coerceAtMost(half).coerceAtLeast(1f)
    }
}

/**
 * The liquid glass surface: samples the patch of the [glassBackdrop] behind this
 * bar into its own layer and renders it through the glass effect. Exact no-op
 * without a backdrop (glass Off).
 */
fun Modifier.glassBar(style: GlassStyle, cornerDp: Float? = null): Modifier = composed {
    val b = LocalGlassBackdrop.current
    if (b == null) this else {
        val pill = LocalGlassPill.current
        var pos by remember { mutableStateOf(Offset.Zero) }
        val layer = rememberGraphicsLayer()
        val cache = remember { GlassEffectCache() }
        val rimColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        this
            .onGloballyPositioned { pos = it.positionInRoot() }
            .drawWithContent {
                val w = size.width.toInt()
                val h = size.height.toInt()
                val padPx = GlassSamplePad.toPx()
                val pad = padPx.toInt()
                val radius = cornerDp?.dp?.toPx() ?: if (pill) GlassPillRadius.toPx() else 0f
                val sdk = Build.VERSION.SDK_INT
                if (sdk >= 31) {
                    layer.record(this, layoutDirection, IntSize(w + 2 * pad, h + 2 * pad)) {
                        // Opaque theme base under the sampled patch, so gaps in the content never read as holes.
                        drawRect(style.base)
                        translate(pad - (pos.x - b.origin.x), pad - (pos.y - b.origin.y)) { drawLayer(b.layer) }
                    }
                    val key = listOf(w, h, pad, radius, style.base, style.blurDp, style.bevelDp, style.strength, style.veil, sdk >= 33)
                    if (cache.key != key) {
                        val blurPx = style.blurDp.dp.toPx()
                        val lens = if (sdk >= 33 && !cache.shaderFailed) {
                            runCatching { buildLiquidEffect(cache, style, w, h, pad, radius, blurPx, this) }
                                .onFailure { cache.shaderFailed = true }
                                .getOrNull()
                        } else null
                        cache.effect = lens
                            ?: PlatformRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP).asComposeRenderEffect()
                        cache.key = key
                    }
                    layer.renderEffect = cache.effect
                }
                val outline = Path().apply {
                    addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
                }
                clipPath(outline) {
                    if (sdk >= 31) {
                        // Opaque theme base on screen under the glass: whatever the live list draws
                        // behind the capsule must never read through it as crisp text.
                        drawRect(style.base)
                        translate(-padPx, -padPx) { drawLayer(layer) }
                    }
                    if (sdk < 33) {
                        // No shader on this OS: Apple's reduce-transparency analogue, a thicker neutral surface.
                        drawRect(style.base.copy(alpha = if (sdk >= 31) 0.60f else 0.94f))
                    }
                    if (sdk >= 33 && cache.shaderFailed) {
                        // The shader failed on this device: same thicker neutral surface (blur only).
                        drawRect(style.base.copy(alpha = 0.60f))
                    }
                }
                if (sdk < 33 || (sdk >= 33 && cache.shaderFailed)) {
                    drawPath(outline, rimColor, style = androidx.compose.ui.graphics.drawscope.Stroke(0.5.dp.toPx()))
                }
                drawContent()
            }
    }
}

@RequiresApi(33)
private fun buildLiquidEffect(
    cache: GlassEffectCache,
    style: GlassStyle,
    w: Int,
    h: Int,
    pad: Int,
    radius: Float,
    blurPx: Float,
    density: androidx.compose.ui.unit.Density,
): androidx.compose.ui.graphics.RenderEffect {
    val shader = (cache.shader as? RuntimeShader) ?: RuntimeShader(LIQUID_GLASS_AGSL).also { cache.shader = it }
    val bevel = GlassMath.bevelPx(with(density) { style.bevelDp.dp.toPx() }, w, h)
    shader.setFloatUniform("size", w.toFloat(), h.toFloat())
    shader.setFloatUniform("pad", pad.toFloat())
    shader.setFloatUniform("radius", radius)
    shader.setFloatUniform("bevel", bevel)
    shader.setFloatUniform("strength", style.strength)
    shader.setFloatUniform("veil", style.veil)
    shader.setFloatUniform("base", style.base.red, style.base.green, style.base.blue)
    shader.setFloatUniform("dark", if (style.base.luminance() < 0.5f) 1f else 0f)
    shader.setFloatUniform("lightDir", -0.70f, -0.70f)
    val blur = PlatformRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
    val lens = PlatformRenderEffect.createRuntimeShaderEffect(shader, "content")
    // The blur runs first (inner), the lens then bends the blurred light.
    return PlatformRenderEffect.createChainEffect(lens, blur).asComposeRenderEffect()
}

/**
 * Liquid glass in AGSL. Neutral: it only moves light that is already there and
 * adds white/black highlights, never a hue. Edge band bends the sampled point
 * inward (lensing); the veil pulls toward the theme background in proportion to
 * the content contrast behind (adaptive luminosity); a thin hairline plus a
 * light-facing specular ring define the silhouette.
 */
private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float pad;
uniform float radius;
uniform float bevel;
uniform float strength;
uniform float veil;
uniform float3 base;
uniform float dark;
uniform float2 lightDir;

float sdRR(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}

half4 main(float2 fc) {
    float2 hs = size * 0.5;
    float2 p = fc - (float2(pad) + hs);
    float d = sdRR(p, hs, radius);
    float inner = -d;
    float2 g = float2(
        sdRR(p + float2(1.0, 0.0), hs, radius) - sdRR(p - float2(1.0, 0.0), hs, radius),
        sdRR(p + float2(0.0, 1.0), hs, radius) - sdRR(p - float2(0.0, 1.0), hs, radius));
    float2 n = g / max(length(g), 0.0001);

    float t = clamp(1.0 - inner / bevel, 0.0, 1.0);
    float bend = smoothstep(0.0, 1.0, t);
    bend = bend * bend;
    float2 src = fc - n * bend * bevel * 0.9 * strength;
    half4 c = content.eval(src);

    float luma = dot(c.rgb, half3(0.299, 0.587, 0.114));
    float baseLuma = dot(base, float3(0.299, 0.587, 0.114));
    float contrast = abs(luma - baseLuma);
    float v = clamp(veil * (0.4 + contrast * 0.8), 0.0, 0.85);
    c.rgb = mix(c.rgb, half3(base), half(v));

    float facing = 0.5 + 0.5 * dot(n, normalize(lightDir));
    float spec = pow(facing, 3.0) + 0.35 * pow(1.0 - facing, 3.0);
    float hair = 1.0 - smoothstep(0.0, 1.1, inner);
    float ring = smoothstep(0.0, 1.0, inner) * (1.0 - smoothstep(1.0, 3.2, inner));
    float lift = bend * (dark > 0.5 ? 0.06 : 0.035);
    if (dark > 0.5) {
        c.rgb += half3(half(hair * 0.16 + ring * spec * 0.55 + lift));
    } else {
        c.rgb *= half(1.0 - hair * 0.12);
        c.rgb += half3(half(ring * spec * 0.85 + lift));
    }
    c.rgb = clamp(c.rgb, half3(0.0), half3(1.0));
    return c;
}
"""

/**
 * The glass style for the active [LocalGlassLevel], over [containerColor]
 * (the theme background): per-level blur, lens depth, lens strength and
 * adaptive veil. Switching level eases the values instead of snapping.
 */
@Composable
fun glassBarStyle(containerColor: Color): GlassStyle {
    val (blur, bevel, strength, veil) = when (LocalGlassLevel.current) {
        GlassLevel.SUBTLE -> listOf(3f, 18f, 0.55f, 0.16f)
        GlassLevel.STRONG -> listOf(16f, 26f, 1.0f, 0.40f)
        else -> listOf(8f, 22f, 0.8f, 0.28f)
    }
    val ease = tween<Float>(GLASS_LEVEL_EASE_MS)
    val blurA by animateFloatAsState(blur, ease, label = "glassBlur")
    val bevelA by animateFloatAsState(bevel, ease, label = "glassBevel")
    val strengthA by animateFloatAsState(strength, ease, label = "glassLens")
    val veilA by animateFloatAsState(veil, ease, label = "glassVeil")
    // The theme background is translucent while glass is on (glassify); the glass surface itself needs an
    // opaque neutral base, or the live list shows through the capsule as crisp text (CI diagnostics 0487bdb).
    return GlassStyle(containerColor.copy(alpha = 1f), blurA, bevelA, strengthA, veilA)
}
