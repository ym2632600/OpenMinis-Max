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
| Quick jump sheet | Floating sheet | Translucent surface over blurred home, hairline top edge, soft shadow | to do |
| Settings, list rows | Flat | No glass; keep opaque surfaces for legibility | decision: no change |
| Chat composer | Floating input | Hairline edge + soft shadow only, no extra blur | to do |
| Bottom/other bars | Floating | Same edge + shadow recipe as home top bar | check per screen |

## Open limits
No real device, no TalkBack pass, no frame-time measurement. Chat motion ideas from the Fabee and Kate Deyneka pages are deferred until the single release is done (his decision, 9:34 PM).
