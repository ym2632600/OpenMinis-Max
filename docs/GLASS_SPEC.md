# Glass: fixed spec per element

Single source for the glass work in the one collected bundle. Every glass change is made from this table, one element at a time, never from a free-form tweak. Reference: only https://60fps.design/shots/filter/liquid-glass (Circle, Netflix, Wabi, Craft, Quartr thumbnails). Library: Haze 1.6.10 (dev.chrisbanes.haze), already in the app. Reading of the reference is from thumbnails; the motion videos were not played.

## Rules that apply to every element
1. Neutral only. No preset hue, no blue/pink/purple gradient. Colour comes from the content behind the glass.
2. Light and dark are both specified and both captured.
3. Text contrast is never reduced: glass tint alpha stays at the level in Glass.kt.
4. Floating surfaces get a hairline edge and a soft shadow so they read as lifted; flat list rows do not.
5. No claim of refraction or "liquid" motion. Blur, translucency, edge and shadow only.
6. RTL: edges and shadows are symmetric, nothing hard-coded left/right.
7. Before an API of Haze is used, check its 1.6.10 source or docs. Do not guess a parameter.
8. Done means: a CI screenshot in light and dark, Arabic and English where capturable, inspected, plus the full unit gate.

## Elements
| Element | Glass role | Spec | Status |
|---|---|---|---|
| Window backdrop | Neutral base | Neutral grey tones, no hue (Theme.kt) | done d180427 |
| Floating bars (home, chat) | Floating, blur list | Existing Haze blur + hairline lower edge drawn in glassBar (Haze 1.6.10 has no border or shadow option: style has only background, tints, blur radius, noise) | edge in code, awaiting screenshot |
| Quick jump sheet | Modal sheet | Stays opaque. A ModalBottomSheet is its own window, so Haze cannot blur the home behind it, and a translucent version was already caught as unreadable in a CI screenshot. Real glass here would need a non-modal in-window overlay, a larger change with no way to verify it on a device | decision: no change |
| Settings, list rows | Flat | No glass; keep opaque surfaces for legibility | decision: no change |
| Chat composer | Input surface | Already a distinct rounded surface in both themes (checked in screenshots); no extra effect added | decision: no change |
| Bottom/other bars | Floating | Same edge + shadow recipe as home top bar | check per screen |

## Open limits
No real device, no TalkBack pass, no frame-time measurement. Chat motion ideas from the Fabee and Kate Deyneka pages were deferred (Nov 30 9:34 PM) and are now in scope as D2 to D6 of the UI renewal prompt (Dec 1). Glass renewal is D9 to D12.

## D9/G7 record (2026-12-01)
- D9: home and chat top bars are inset floating capsules (12 dp side inset, 28 dp corners, neutral soft shadow, closed 0.5 dp rim, static light line on the top inner edge in light mode only). Off level is unchanged. Settings bars stay full width (not in D9 scope).
- G7 (Strong blur radius): read Haze 1.6.10 source (haze/src/androidMain/.../RenderEffect.android.kt). It does not clamp the radius; it calls RenderEffect.createBlurEffect and rethrows IllegalArgumentException if the platform rejects the value. Strong is 32 dp, about 112 px at density 3.5; no platform rejection is documented at that size, but this is unverified on real devices.

## D10 audit record (2026-12-01)
Floating controls checked in code against the references (white circles with a soft shadow, a dark pill):
- Home New Chat and Search FABs: already circles with a soft neutral shadow (pinned by SessionListFabShadowTest). No change.
- Back and menu buttons in the home and chat top bars: now sit inside the D9 capsule. No separate treatment, so they are not drawn twice.
- Composer round buttons (attach, slash, mic, send): sit inside the composer's own opaque surface, not over a blurred backdrop. Adding glass or a shadow there would be decoration without the blur behind it (rule: do not add glass to look advanced). No change.
- Chat floating tool status pill and scroll button: not over a glassBackdrop in the current code path, so no glass added. Left as is until a screenshot shows a reason.

## Current engine (2026-12-02, supersedes the Haze lines above, which stay as history)

Haze is gone. Glass is an in-app Liquid Glass surface in `ui/theme/Glass.kt`:

- `glassBackdrop()` records the content subtree once into one shared `GraphicsLayer` (`GlassBackdrop`) and draws that layer to the screen, with the scroll-edge fade applied once. Only the newest screen that carries the modifier records into the shared layer.
- Each bar is a sibling above the content. `glassBar(style)` records its own patch of the layer (patch plus padding, opaque base underneath) and renders it through blur, then the AGSL lens (edge bend, adaptive veil, rim). API 31-32: blur plus a 0.60 base surface. Below API 31: a 0.94 opaque base.
- Levels (blur dp / bevel dp / strength / veil): Subtle 3 / 18 / 0.55 / 0.16, Standard 8 / 22 / 0.8 / 0.28, Strong 16 / 26 / 1.0 / 0.40. Strong blur is 16 dp (older text said 32 dp).
- Glass is neutral: no hue, no gradient. Only the control and navigation layer is glass. The quick jump sheet and dialogs are separate windows and stay opaque; settings rows stay flat.

### Capture lesson (CI, 12a1ad1)
`ContentDrawScope.drawContent()` paints into the canvas of its own scope (the screen). Calling it inside `GraphicsLayer.record { }` left the layer holding only hand-drawn shapes: the glass sampled an empty layer and showed a flat colour. The fix points the node's scope at the layer canvas for that one call and restores it. How it was proven: a probe drew the whole backdrop layer at 17% inside the capsule, and pixel means inside the capsule over six scroll frames were identical before the fix and varied with the content after it. Measure the capsule interior with real content under it; a green build and a thumbnail do not prove it.

### Unverified
Frame time, real-device look, TalkBack, and API 31-32 and 26-30 captures are not verified on hardware.
