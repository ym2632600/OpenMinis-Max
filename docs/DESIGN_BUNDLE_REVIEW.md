# Native visual bundle review

Working scope, 2026-11-30. This is one collected work item, not a release per screen. 1.26 remains the published version while the bundle is checked.

## Scope and identity

Improve the home/setup entry, Quick jump and their nearby settings consistency. Keep the existing chat rendering, color roles, typography system, optional glass levels and all fork features. Round avatars and Recent Used remain outside this work pending the owner's decision. No imported web kit or dependency is needed.

## Findings and changes

| Surface | Finding | Change / decision | Evidence required |
| --- | --- | --- | --- |
| Setup landing | Three equally weighted cards make the next action less obvious. Centered copy and sparkle icon read as a generic welcome screen. | Start-aligned text, chat glyph, one grouped panel, quiet unavailable steps and a tinted active step. Preserve actual setup gating and growing text. | EN/AR, light/dark, glass, large text, scroll to restore. |
| Home toolbar | Quick jump is hidden inside a Shell menu. | Add a named search icon while retaining the existing menu route. | Direct entry works, toolbar fits narrow RTL screen. |
| Quick jump | No heading or visible dismissal; results compete with keyboard space. | Heading and close action, opaque sheet, clear row grouping, keyboard-aware scrolling. | Keyboard shown/hidden, Arabic mirror, dark contrast. |
| Search recovery | A no-match label alone does not explain the next step. | Short guidance and explicit Clear, plus field-level Clear while typing. | Filter real sample-history rows, no-results and clear recovery. |
| Settings | Root title weight differs from shared settings pages. | Match the established semibold title. Do not replace the settings architecture. | Root and child screenshots. |
| Populated history | Empty-install screenshots do not prove history or search behavior. | Add disposable emulator-only sample rows, clearly labeled as samples. No user data or network provider. | Actual Room-backed history and filtered-result screenshots. |

## Checks so far

- Debug APK and quick UI/search/accessibility test classes passed. The first full gate ran 6,378 tests and found one clock-dependent fixture in ProviderEditsTest: separate snapshots used the current time for creation, so equal settings could compare unequal across a millisecond boundary. The fixture now uses a fixed creation time; no assertion or production comparison was removed. Full rerun required.
- Inspected real screenshots of home in English, Arabic, plain and glass themes.
- Inspected real Arabic dark home and Quick jump with mirrored chevrons and close action.
- Large Arabic text grows without clipping step text; restore is below the fold and reachable by scrolling. A scrolled decorative icon can leave the viewport, which is expected scrolling rather than clipped text.
- Inspected actual Room-backed sample history, filtered chat results, no-results guidance and Clear recovery in dark Arabic UI. Samples are marked as emulator-only, not user conversations.
- The first Arabic Quick jump screenshot was on the wrong screen. Corrected the navigation and verified the new shot, rather than treating file existence as success.
- Chat rendering is intentionally unchanged. No real-device interaction, TalkBack session or frame-time measurement has been performed; screenshots cannot establish those.

## Release discipline

Collect the related findings and changes first. A debug build is review evidence, not a release. Do not tag each refinement. Before one final release: inspect the completed screenshot matrix, keep all tests, run the full gate, verify the signed APK and write accurate New / Improved / Fixed notes. Do not claim an app-wide redesign, a complete accessibility audit or superiority to Apple from this bounded pass.

## Glass update and final verification

- Glass backdrop is now neutral grey in light and dark. The earlier preset blue/pink/mint and indigo/purple gradient was removed, following the 60fps liquid-glass reference (docs/GLASS_SPEC.md).
- Floating glass bars (home, chat) have a neutral hairline lower edge, drawn in glassBar because Haze 1.6.10 has no border or shadow option. Inspected in light and dark Arabic screenshots.
- Decisions, not code: the Quick jump sheet stays opaque (separate modal window, cannot be blurred by Haze, an earlier translucent version was unreadable) and the chat composer is unchanged.
- GlassThemeWiringTest: the line that pinned the old glassBar string was split into three assertions covering the same guarantees plus the edge. No test was removed.
- Full verification (6,378 tests, signed build, publish=false) passed on main 4212449.
- Not verified: real device, TalkBack, frame time, English glass screenshots (the emulator would not switch back to English), the reference videos themselves (only the pages' text and thumbnails were read). Round avatars and Recent Used untouched. Chat motion ideas from the Fabee and Kate Deyneka references are deferred.
