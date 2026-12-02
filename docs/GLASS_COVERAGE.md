# Glass coverage (2026-12-02)

Rule (Apple, WWDC25 219 and HIG Materials): glass is for the control and navigation layer only. Content (lists, rows, cards, text) stays flat and scrolls under the glass. No glass on glass. Sheets, dialogs, menus and pickers are separate windows: they cannot blur the screen behind them, so they keep a plain neutral surface (v5.0 S20 is the owner checkpoint for sheets).

Evidence: CI emulator (API 33, 320x640), strong level, light theme, English. Frames come from `.github/scripts/ui-smoke.sh` (`60-cov-*` top, `61-cov-*-scrolled`). Real device, frame time and TalkBack are unverified.

## Screens with the glass top bar (floating capsule, content runs under it)

| Screen | Route / how reached | Frame | Status |
|---|---|---|---|
| Home (sessions) | launcher | 50-53 home-content | verified (blur of rows under the bar, title legible) |
| Chat | session row | 56-g, 58-g chat scrolled | verified (blur of text and code block) |
| Shared settings scaffold (39 screens) | see list below | 60/61-cov-settings-* | capsule and content-under-bar verified on About, Skills, Storage, Sub Agents, Appearance, Logs |

Scaffold screens (all use `SettingsScaffold`): providers list, provider detail, add provider, add custom model, model entry detail, MCP integrations, Ollama setup, Shizuku, SSH hosts, environment variables, data flow, logs, usage, about, agent tools, appearance, backup and restore (5 screens), soul settings, memory, network, shadow voice, telegram, finance, consent, sub agents, offload permission, activity log, skills, storage, container DNS, config audit detail.

Captured by deep link: about, agents, appearance, background*, dns, environments, logs, memory, model-groups*, mount-external*, network, providers, rootfs*, scheduled*, shared-folders*, skills, storage, usage. (* = has its own bar, see next table, still plain.)

Known limits: Settings home by deep link showed Home in the smoke's first frame (likely first-launch timing after the seed, not confirmed as a routing bug). `scrollable = false` scaffold users now start under the capsule through `LocalGlassTopInset` (Storage uses LazyColumn contentPadding; Logs and Restore browse a leading spacer; their pinned controls sit below the bar).

## Screens with their own top bar (glass through GlassScaffold / GlassTopAppBar)

`ui/theme/GlassScaffold.kt` is a drop-in for `Scaffold` and `TopAppBar`: identical with glass off; with glass on the bar is the floating capsule and content runs under it (`LocalGlassTopInset` gives the first row its clearance). Converted: settings home, model groups and detail, add models to group, shared folders and detail, mounted folders and detail, system permissions, background settings, Minis skills browser, scheduled tasks, task runs, task edit, onboarding model selection, mirror settings, rootfs management, file browser. Verified frames (emulator): background, model groups, mount external, shared folders, rootfs, scheduled tasks, network (contact sheet `cov_own`), Storage and Logs (`cov_ns`).

## Chat composer

With glass on the composer is a glass card (28 dp corner, same neutral material) floating over the list. The list alone is the backdrop; the composer reports no height to its Column and is placed over the list bottom, and its measured height feeds the list bottom padding, the tool bar, and the scroll buttons. Verified light and dark (contact sheet `comp`). Glass off: layout unchanged.

## Stay as they are, by rule

- All list rows and content cards: flat.
- Quick jump sheet: opaque (owner rule).
- Dialogs, dropdown menus, pickers, bottom sheets (about 100 files): separate windows, no blur possible.
- Terminal, code editor, markdown, image viewers: content surfaces.

## Not covered yet

- Floating scroll buttons (small circular controls over the chat list): left opaque on purpose. They are drawn inside the backdrop subtree, so glass on them would sample itself (glass on glass). Making them glass needs them hoisted out as siblings of the list; deferred, low value.
- FilePreview, CodeEditor and Terminal: content surfaces, deliberately not wrapped.
- Frames for sheets and dialogs (they need data or navigation the smoke script does not reach).
- Real device, TalkBack, frame time, API 31-32 and below.
