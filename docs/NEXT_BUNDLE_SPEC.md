# Next bundle: fixed spec per item

Approved by the owner on Dec 1 (WhatsApp 1:01 PM): short fade-in for new chat rows, round category avatars, and a Recent Used section in the model picker. He also said a missing feature may be built from scratch if done properly: study the existing wiring, check sources and references, and use other AI help when unsure. Same method as the glass work: one item at a time, spec first, screenshot in light and dark, full 6,378-test gate, one release at the end. No per-item releases.

## Item 1: Round avatars (corrected Dec 1 after reading the code)
- Correction: the session-list category avatar is ALREADY a 44 dp CircleShape with 18 % tint (SessionListScreen, since the open-source import). The earlier version of this item said Android drew rounded squares; that was wrong and is withdrawn.
- What the beta release notes call "round avatars + crop screen" is the assistant (Soul) avatar: today agent/SoulIcon.kt clips it to a rounded square (CORNER_RADIUS_FRACTION 0.22, documented as deliberately not a circle for the 18 dp chat header) and encode() silently centre-crops to a square.
- Spec: draw the Soul avatar as a circle everywhere it is drawn (chat header, rows, share export, overlays, bubble) and add a crop step after picking so the user chooses the framing, which removes the reason the old rule gave. Stored form (96 px PNG data URI) is unchanged, so synced values and backups stay compatible. Tests that pin CORNER_RADIUS_FRACTION are updated to keep their guarantee (consistent clip across surfaces).
- Check: screenshots light/dark of the header, a row and Soul settings; the existing tests stay.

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
