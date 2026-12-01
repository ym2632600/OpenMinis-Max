# Next bundle: fixed spec per item

Approved by the owner on Dec 1 (WhatsApp 1:01 PM): short fade-in for new chat rows, round category avatars, and a Recent Used section in the model picker. He also said a missing feature may be built from scratch if done properly: study the existing wiring, check sources and references, and use other AI help when unsure. Same method as the glass work: one item at a time, spec first, screenshot in light and dark, full 6,378-test gate, one release at the end. No per-item releases.

## Item 1: Circular session category avatars
- Contract that already exists: src/shared/design/category-colors.md says every platform's session-list category avatar is a 44 pt circle, tinted at 18 % (35 % on the open row), glyph in the icon colour. Android currently draws a rounded square, so this is aligning Android to the shared contract, not a new identity.
- Spec: 44 dp circle, tints and icon colours from that table (light and dark), glyph size unchanged, RTL unaffected. Row layout, text and click targets unchanged.
- Check: home screenshots light/dark Arabic with sample rows; the existing category_avatars_stay_readable style contrast test must stay green; source-shape tests that pin SessionListScreen strings are checked before editing.

## Item 2: Recent Used section in the model picker
- Not present in the repo (ChatModelPickerSheet has provider sections and Model Groups only). Built from scratch.
- Spec: remember the last 5 distinct models the user picked (small preference store, no network, no private data beyond model ids already on the device). Show a "Recent Used" section at the top only when the search box is empty and at least one remembered model still exists in the current config; stale ids are skipped. Selecting a row behaves exactly like selecting it in its provider section. Strings added in English and Arabic.
- Check: unit tests for the store (ordering, dedupe, cap of 5, missing model skipped), screenshot of the picker with sample models, full gate.

## Item 3: Short fade-in for new chat rows
- Not present (no item animation in the chat list). Built from scratch, deliberately small.
- Spec: new rows only, 150 to 200 ms fade, no movement, so reading anchor and scroll-follow logic are untouched; off when the system animation scale is 0; never replays for rows already on screen or when scrolling back.
- Check: the chat scroll/anchor tests stay green; emulator screenshots can only show the final state, so smoothness stays unverified on a real device and is stated that way in the release notes.

## Not in this bundle
Thinking-blob replacement and command pills: history, earlier decision was "not built". Reversed 2026-12-01 by the owner (he asked for the Fabee and Kate Deyneka references to be applied, WhatsApp Nov 30 9:18 and 9:30 PM, "start the deferred items" Nov 30 11:28 PM, then sent the UI renewal prompt Dec 1 3:51 PM). Now in scope as D2 to D6 of the UI renewal prompt. Real-device testing: waiting on his A/B/C answer.
