# UI renewal audit and decisions (2026-12-01)

Source: `docs/UI_RENEWAL_PROMPT.md`, sent by the owner (WhatsApp, 3:51 PM; "follow the prompt" 3:57 PM; the Fabee and Kate references were his own requests on Nov 30, 9:18 and 9:30 PM).
Rule used throughout: add nothing that has no real state behind it, change no behavior.

| Item | Decision | Why |
|---|---|---|
| D1 docs | Done | References pinned, scope reversal recorded. |
| D2 thinking blob | Built | `ThinkingBlob.kt`. One solid colour, shared decorative clock, static under reduced motion or a touch-exploration screen reader. The label stays the accessible name. Unverified: frame time on a real device. |
| D3 bar reveal | Built for one surface | Usage share bars (`UsageStatsScreen`): fill once, start to end (mirrored in RTL), 320 ms ease, no overshoot, plays once per row even after scroll-away. The percentage is text beside the bar. Finance not changed: its bars are not part of this pass (at most two surfaces allowed; one was enough to prove the pattern). |
| D4 command pills | Built | `ComposerCommandPills.kt`. Only skill and MCP rows (fill-only), max 4, plus "More..." that opens the existing slash menu. Built-in action commands are deliberately excluded: a stray tap must not clear or compact. Pill-to-tag slide animation not built (optional, visual only). |
| D5 attachment picker | Not built | The system media picker and camera launchers already work and are source-pinned. A new sheet would change the entry without improving what is attached. No real progress signal exists for attachments, so no badge (honesty rule). |
| D6 status pill language | Not built | `FloatingToolStatusBar` is heavily source-pinned. Risk outweighs value. |
| D7 surface core capabilities | No Settings change; D4 covers chat | Settings already groups Skills, Memory, MCP, Usage, Activity log, Consent each one tap from the root under named sections. A second "Capabilities" group would duplicate rows and reorder pinned screens without helping discovery. In chat, the skills and MCP servers now appear as pills (D4). The per-session Skills, Memory and MCP sheets already have chat entries. |
| D8 | Built | Fade-in, circular assistant avatar with a crop step, Recent Used. |
| D9 | Built | Floating capsule top bars (home, chat). |
| D10 | Audit, no change | See GLASS_SPEC "D10 audit record". |
| D11 | Honoured | Blob is the only loop; no refraction claims. |
| D12 | Pending | Matrix capture and full gate. |
