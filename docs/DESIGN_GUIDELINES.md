# OpenMinis-Max: Compose design guidelines

Status: project guidance, not a redesign. Added 2026-11-30 after review of the references in [DESIGN_REFERENCES.md](DESIGN_REFERENCES.md).

## Design for the work, not for a screenshot

OpenMinis-Max is a native Android chat and on-device tool app. Its screens help someone read, write, choose a model, inspect a tool action and change a setting. Those tasks should explain every visual choice. A screen that could be relabeled as any AI startup without changing its structure has not been designed specifically enough.

The owner's direction is to improve the app without losing its identity and without the generic look of a beginner AI-generated design. This document turns that direction into review criteria. It does not authorize a new visual identity or the still-undecided round avatars and Recent Used model section.

## Keep the existing visual contract

Use the existing implementation as the baseline, not a palette or layout selected by a reference website:

- `src/android/app/src/main/java/com/openminis/app/ui/theme/Theme.kt`: blue primary accents, neutral grouped surfaces, Material typography and the shared shape scale. Current light primary is `#528AD2`; dark primary is `#6A94CE`. These are existing values, not a new palette proposal.
- `ui/theme/ChatColors.kt`: chat-specific colors. Resolve roles through the theme and palette rather than copying raw hex values into a new screen.
- `ui/settings/SettingsComponents.kt`: `SettingsScaffold`, `SettingsSection` and shared rows. Reuse them before creating another settings pattern.
- `ui/theme/Glass.kt` and the theme's glass treatment: optional Off, Subtle, Standard and Strong levels. Preserve the user's choice. Do not add glass everywhere to make a screen seem more advanced.

Paths beginning `ui/` above are relative to `src/android/app/src/main/java/com/openminis/app/`.

Existing rounded groups and the optional glass gradient are deliberate parts of this app. Do not remove them merely because a reference dislikes rounded cards or lavender. Equally, their presence is not a reason to put every paragraph in a new card.

## A small brief before a UI change

Record these points in the change description before writing UI code:

1. The actual task, current friction and the first successful action.
2. The relevant existing screen/component and what must remain unchanged.
3. One or two inspected reference flows, with the exact screen or clip link and the behavior worth borrowing. If none was inspected, say so.
4. A short explanation of hierarchy, spacing and motion. Explain each departure from the app's current pattern.
5. The states to test and the screenshots that will demonstrate improvement.

Use references to understand a decision, not to copy a product's assets, screen, branding or signature effect. A gallery home page is discovery, not evidence that a flow was studied.

## Native implementation rules

### Hierarchy and layout

- Keep the user's task and content ahead of decorative chrome. Chat text and tool results need room; headers and oversized cards must earn their height.
- Use an obvious primary action for the current task. Keep secondary actions available without giving every action equal visual weight.
- Reuse neighboring spacing, typography and shape roles. Add a shared token only when a repeated need exists; do not invent a separate miniature design system for each screen.
- Use `start`/`end` alignment and padding. Let text determine its height. Avoid fixed text heights that clip Arabic, translations or large fonts.
- Group settings by meaning. Use a divider, background or label only when it communicates structure or state. Numbering belongs to a real sequence, not decoration.
- Preserve list position, input, selection and focus through state changes where appropriate. Visual polish must not make the app harder to resume.

### Content and states

- Write concrete action labels and keep vocabulary consistent across the button, progress state and result. Avoid promotional copy inside work screens.
- Empty states explain the next useful action. Errors identify the failed operation and an available recovery step. A progress animation must not imply success before completion.
- Specify loading, empty, populated, long-content, offline, error and disabled states where applicable. Never present invented usage numbers, testimonials or mock successes as real data.
- Keep English and Arabic strings together in the resources. Check mixed Arabic/English text, model names, paths and code, not just isolated Arabic labels.

### Accessibility and RTL

- Use Material controls and Compose semantics for name, role, value and state. Name meaningful icon-only actions; decorative icons should not create duplicate speech.
- Aim for at least 48 dp interactive targets, with enough separation to avoid wrong taps. A large hit area must not overlap another control.
- Keep logical focus order, visible focus and keyboard operation. Check TalkBack rather than relying only on a source scan.
- Use auto-mirrored directional icons. Do not mirror logos or non-directional symbols. Code and paths need their own appropriate direction within an RTL screen.
- Check readable contrast against the actual composited background, including Strong glass. Keeping a text color unchanged does not prove contrast is unchanged when the background changes.

### Motion and glass

- Animate to explain a user's action or a state change: opening a sheet, changing a glass level or confirming a selection. Keep content readable and controls usable during the transition.
- Reuse Compose and Material motion patterns. The existing 220 ms glass blur/tint easing is a baseline for that specific behavior, not a required duration for every animation.
- Respect the system animation setting. Content and actions must remain available when animation is disabled. Do not add looping decorations, staggered chat-row entrances, scroll-driven effects or mandatory splash delays.
- Use an opaque container when overlapping text would otherwise show through a sheet. The 1.26 quick-jump transparency fix is a concrete regression case to retain.
- Do not claim smoothness from a still image. Check interaction or a recording; inspect frame timing on a device when performance is the claim.

## Reject the template reflex

Ask what each element does before adding it. Usually reject these unless the task gives a specific reason:

- a marketing hero, slogan or decorative statistic in a work screen;
- a new display font, random accent or full-app palette swap just to look different;
- repeated nested cards, identical shadows and decorative borders with no grouping meaning;
- gradients, glow, animated orbs or glass added independently of the chosen app theme;
- labels, badges, arrows or numbered markers that add no information;
- a web layout transplanted into Android, or a hover-only interaction with no touch equivalent.

The aim is appropriate and recognizable, not unusual for its own sake. Simplicity alone is not evidence of quality: the task still needs to be clear, complete and comfortable to use.

## Evidence required before calling a UI change done

- Compare before/after screenshots of the changed flow, with the same content and state. Also inspect an adjacent unchanged screen for identity drift.
- Cover English LTR and Arabic RTL, light/dark themes, default and relevant glass levels, narrow layouts, large text, keyboard open/closed and long content as applicable. State any missing coverage instead of claiming a complete audit.
- Inspect actual pixels for clipping, overlap, unreadable backgrounds and inconsistent alignment. Inspect a recording for any motion claim.
- Exercise the primary action, dismissal/back, recovery and repeat entry. Test semantics, focus and touch targets separately from visual review.
- Keep existing unit tests and add focused regression tests. Run the debug APK workflow for implementation changes; any release still requires the full release gate and signed APK verification. A documentation-only change needs link and content checks, not a new APK release.
- Summarize what improved, what stayed the same and what remains unverified. A green build alone does not prove a design is good.

## What was taken from the references

From Taste: one coherent system, consistent edges, real product content and checking rendered results at more than one size. From Anthropic Frontend Design: choices grounded in the subject, meaningful structure, plain copy, restrained motion and self-critique.

Not adopted: website hero recipes, randomly assigned palettes or fonts, full-screen marketing sections, compulsory animation moments, shaders, photo quotas, browser-only checkers or web dependencies. These are reference documents, not installed or executable project policy. Where the two references disagree, the product task and the existing Android identity decide.

## Bounded motion exceptions (2026-12-01, owner instruction)
The rule above against looping decorations and staggered entrances has these exceptions only:
- Thinking blob (D2): loops only while the typing row is shown; static when animations are disabled or a screen reader is on; no gradient, no new hue.
- Bar reveal and item stagger (D3): one shot on first appearance, 250 to 400 ms, no overshoot, real data only, never inside the chat list.
- Command pills (D4): visual slide and scale up to 220 ms on an overlay outside list measurement; the text sent is unchanged.
Chat list rows stay alpha-only (D8). Anything beyond these bounds needs a new owner decision.

## Update 2026-12-02
"Shaders" above is superseded for glass only: one AGSL surface (`LIQUID_GLASS_AGSL` in `ui/theme/Glass.kt`) renders the floating bars on API 33+. It is not used for content, backgrounds or decoration. See `docs/GLASS_SPEC.md`, "Current engine".
