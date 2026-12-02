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

Known limits: `scrollable = false` scaffold users (Storage, Logs, Restore browse) keep top/bottom padding around their list, so their list is clipped at the bar edge instead of running under it. Settings home by deep link showed Home in the smoke frame (first launch after a seed; not yet confirmed as a routing bug).

## Screens with their own top bar (NOT glass yet)

Settings home, model groups and detail, add models to group, shared folders and detail, mounted folders and detail, system permissions, background settings, Minis skills browser, scheduled tasks, task runs, task edit, onboarding model selection, rootfs management, mirror settings, file browser, file preview, code editor, terminal, chat helper screens. Reason: each builds its own Scaffold and TopAppBar. Plan: one shared glass bar wrapper, one commit per group, frame per screen.

## Stay as they are, by rule

- All list rows and content cards: flat.
- Quick jump sheet: opaque (owner rule).
- Dialogs, dropdown menus, pickers, bottom sheets (about 100 files): separate windows, no blur possible.
- Terminal, code editor, markdown, image viewers: content surfaces.

## Not covered yet

- Chat composer and floating buttons (composer sits inside the list column; needs a restructure so it is a sibling of the backdrop subtree).
- Frames for sheets and dialogs (they need data or navigation the smoke script does not reach).
