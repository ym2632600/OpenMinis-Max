# Glass reference analysis (60fps.design liquid-glass)

Source: the 6 videos on https://60fps.design/shots/filter/liquid-glass, downloaded and sampled frame by frame, key frames viewed at full size (Dec 1). Earlier work read thumbnails only; that was the mistake behind the gradient backdrop.

## What the references actually show
| Video | Glass element | Measured look |
|---|---|---|
| Netflix tab bar | Floating pill, rounded ends, inset from screen edges | Dark, near-neutral grey-black, translucent with light blur of content behind. No colour gradient. Selected tab = a slightly lighter pill inside. Hairline edge, soft depth. |
| Tennis app back / menu | Small circular buttons floating over text | White, nearly opaque, soft diffuse shadow, no border colour. No gradient. |
| Tennis app bottom controls | Circle (+, keyboard) and a black pill (mic) | Same: white circles with soft shadow; black pill with a thin white ring. Content blurs behind them. |
| Quartr text lens | Magnifier | Clear lens that magnifies text under it, thin light rim. Not a bar. |
| Circle wallet, Wabi blob | Colour appears only inside the content (card art, blob) | Colour belongs to content, never to the glass or the page. |

## Rules derived (replace earlier guesses)
1. The page behind glass is a flat neutral colour. No gradient of any kind. Colour comes only from content passing under the glass.
2. Glass is small floating shapes (pill, circle), inset from the edges, not full-width tinted bars.
3. Light mode: glass is white, high opacity, soft shadow. Dark mode: glass is near-black grey, translucent, hairline light edge.
4. No hue in tint, edge or shadow.
5. Blur is light; text behind stays suggestible, not milky.

## Plan, one step at a time (one release at the end)
1. Backdrop: replace the three-stop gradient with one flat colour. Done in code.  Check: light and dark screenshots.
2. Home and chat top bar: from full-width tinted bar to the reference treatment (white or dark-grey, soft shadow, hairline). Screenshot each.
3. Floating controls (back, menu, send, bottom bar) as circles and pills per rules 2 and 3. One screen at a time.
4. Full gate, ask for go-ahead, one release.
Limits: no real device, no frame time. The Quartr lens style is not built.
