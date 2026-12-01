# OpenMinis-Max — UI Renewal Task Prompt (Glass · Liquid Motion · Progressive Disclosure)
**Native Android / Jetpack Compose · Version 2.0 · 2026-12-01 · Owner: Youssef · Status: APPROVED FOR EXECUTION**

## Document control
| Field | Value |
|---|---|
| Version | 2.0 (integrates the owner's 2026-12-01 glass/liquid addendum as first-class scope D9–D12) |
| Owner / decision-maker | Youssef (decisions recorded with date + source; latest explicit instruction wins) |
| Executor | Any coding agent (Instinct / Muse). Must read `COORDINATION.md` before the first commit. |
| Repo | `github.com/ym2632600/OpenMinis-Max` — re-pull `main` before anything. |
| Gate to "done" | §12.4 protocol: full unit gate green on the final commit + evidence matrix + signed build (publish=false) + owner go-ahead for the single release. |
| Out of this doc | No code. This prompt is executed as written; §16 resolves every conflict. |

## Contents
§0 Preservation · §1 Context · §2 Goal · §3 References · §4 Constraints · §5 Principles · §6 Scope (D1–D12) · §7 Phase-0 audit · §8 Element map · §9 Disclosure tiers · §10 Item specs · §11 State-preservation checklist · §12 Verification & evidence · §13 Heuristics · §14 End state · §15 Recap · §16 Conflict priority · §17 Execution sequence · §18 Glass & Liquid renewal (owner addendum) · §19 Risk register · §20 Definition of done

> ملخص بالعربي ليوسف: ده برومبت واحد موجّه للوكيل اللي هينفّذ. بيجمع مرجعين اتقرأوا فعلاً (Fabee: حالة "التفكير" بشكل blob سائل + ظهور نتائج مع أشرطة تقدّم / Kate Deyneka: أزرار أوامر سياقية فوق الـ composer + شريط حالة التنفيذ) وبيطبّقهم على الكود الحقيقي للمشروع بدون ما يمسّ أي وظيفة. مرجع @maxinspo **لم يُقرأ** (X بيمنع القراءة الآلية) ومكتوب كده صراحةً جوّه البرومبت. الفيديوهات نفسها ما اتشافتش (الشبكة اتحجبت)؛ اللي اتقرأ هو نص الشرح في صفحات 60fps.design. أي حاجة مش متأكد منها الوكيل لازم يكتبها "غير متحقق" ومايخمّنش.

---

## 0. PRESERVATION CLAUSE (read first, re-read before every commit)

**No existing function, setting, route, permission, workflow, stored value, test, or user-visible result may be lost, disabled, renamed, or behave differently. This task changes how things LOOK and MOVE (and where entry points to existing capabilities are surfaced) — never what they DO. If a design improvement and a function ever conflict, the function wins, every time.**

This clause is repeated in §4, §6, §12 and §15 on purpose. Long tasks drift; do not let this one.

---

## 1. Context (verified against the repo and docs on 2026-12-01)

- Repo: `github.com/ym2632600/OpenMinis-Max` — a fork of `OpenMinis/OpenMinis`. Android app: Kotlin + Jetpack Compose, package `com.openminis.app`, compileSdk 36, minSdk 26, JDK 17. Path: `src/android/app/`. Latest published release: **1.27 (build 49)**. Re-pull `main` before anything; do not trust a stale checkout.
- What the app is (its "core"): an on-device AI agent app with a sandboxed Linux shell (PRoot/Alpine), agent tools and device "offload" bridges (SMS, contacts, calendar, health, Termux, SSH, accessibility…), skills (`SKILL.md`), persistent memory, MCP integrations, sub-agents with roles, scheduled tasks, a consent layer (B13) and an activity log with undo (B14), token/cost cap, backup/restore, Arabic/RTL as first-class.
- Two coding agents (Instinct, Muse) share this repo. **`COORDINATION.md` is binding.** Read it fully before your first commit.
- Existing design docs you must read and obey (they already encode the owner's taste): `docs/DESIGN_GUIDELINES.md`, `docs/DESIGN_REFERENCES.md`, `docs/GLASS_SPEC.md`, `docs/GLASS_REFERENCE_ANALYSIS.md`, `docs/DESIGN_BUNDLE_REVIEW.md`, `docs/NEXT_BUNDLE_SPEC.md`, plus `ROADMAP.md`, `BACKLOG.md`, `BUILDING.md`.
- Visual contract that already exists and stays: `ui/theme/Theme.kt` (blue primary `#528AD2` light / `#6A94CE` dark, neutral grouped surfaces, Material typography, shared shape scale), `ui/theme/ChatColors.kt`, `ui/theme/Glass.kt` (Haze 1.6.10; levels Off/Subtle/Standard/Strong; 220 ms level ease), `ui/settings/SettingsComponents.kt` (`SettingsScaffold`, `SettingsSection`).
- Shared motion machinery that already exists and must be reused: `ui/components/DecorativeAnimation.kt` (`DecorativeClock` ≈30 fps single shared tick, `rememberDecorativeTick`, `decorativePhase`, `decorativePingPong`, `animationLayer`, `DecorativeSpinner`) and `animationsDisabled(context)` in `ui/chat/ComposerPlaceholderUi.kt` (system animator-scale = 0 check).

### 1.1 Owner decision that changes earlier docs (2026-12-01, direct instruction from Youssef)

`docs/NEXT_BUNDLE_SPEC.md` currently says: *"Thinking-blob replacement and command pills (decided: not built)."* **The owner has now reversed that**: he explicitly asked to apply the Fabee and Kate Deyneka references. Both are IN scope for this task. Record the reversal (date, source = owner instruction) in `NEXT_BUNDLE_SPEC.md` and in `DESIGN_GUIDELINES.md` (see D1). Do not silently contradict the old line, and do not delete the history.

`docs/DESIGN_GUIDELINES.md` also says "do not add looping decorations, staggered chat-row entrances, scroll-driven effects". The owner's new instruction creates a **bounded exception** (the thinking blob is a state indicator; bar/stat reveals are one-shot). §10 defines the exact bounds so the exception cannot grow into the forbidden things.

---

## 2. Goal and problem statement

**Goal:** make the chat and the surfaces around it feel intentionally designed and alive in the way the two references demonstrate — a legible "the agent is working" state, contextual quick actions at the composer, honest live execution feedback, and one-shot data reveals — AND make the app's real core capabilities easier to find, using **Progressive Disclosure**, without touching behavior.

**Current pain points (from reading the code/docs; each must be re-verified in the audit):**

1. The "thinking" state is text + three bouncing dots (`TypingIndicator`, `ui/chat/ChatIndicators.kt`). Functional, but generic and says nothing about the agent being a living process.
2. Live execution feedback exists (`FloatingToolStatusBar` in `ChatComposerWidgets.kt`, `ScheduledTaskPill`) but its wording and transitions are not one coherent "status pill" language.
3. The composer has a slash menu and `@` mentions, but the user's most useful actions (skills, quick actions) are invisible until they type `/` or `@`.
4. Core capabilities (skills, memory, MCP, sandbox/shell state, scheduled tasks, consent, activity log, token cap) are reachable but scattered across sheets and ~57 settings files; discoverability is unverified and probably low.
5. Numeric surfaces (usage, expense tracker) show numbers only; a one-shot bar reveal would help scanning.
6. The 1.27 visual pass covered home/setup, Quick jump and glass only. Chat motion was deliberately deferred; the deferral is now lifted by the owner.

**Why now:** the owner wants the app to stop looking like a generic AI-generated template while keeping its identity.

---

## 3. References — what was REALLY inspected (be honest; do not upgrade these claims)

| Reference | Inspection status (2026-12-01) | Behavior worth borrowing (from the pages' own written descriptions) |
|---|---|---|
| **Fabee** — "Shopping List Generation Interaction", `60fps.design/community/fabee-ai-nutrition-coach-shopping-list-generation-interaction` (original post by `@heyfabee_` on Threads) | **Page text read. The video was NOT played** (video host blocked from the research sandbox). | User message bubble slides vertically into history. AI "thinking" = a **fluid, morphing liquid blob pulsing at the start side**. Response arrives in sequence: text bubble first, then a **data card slides up with a subtle spring**; items **stagger in**; **horizontal progress bars animate start→end** to show values (sense of live generation). Tags: Liquid, Morph, Progress, Reveal, Spring Physics, Stagger. |
| **Kate Deyneka** — "Mobile Product Demo Animation", `60fps.design/community/kate-deyneka-mobile-product-demo-animation` (X post `x.com/katedeyneka/status/2123830462737207601`) | **60fps page text read. The X post itself is blocked to automated reads. Video NOT played.** | Media chosen from a **bottom-sheet gallery picker** and attached to the prompt bar; an **upload progress badge** updates linearly; **contextual preset command pills** appear above the chat bar; tapping a pill **slides and scales it into the prompt container as a styled tag**; on submit a **loading status pill shows real-time execution feedback**, then the finished result appears. Tags: Quick Actions, Badge, Picker, Progress, Slide, Stagger, Tap. |
| **Apple App Store (iOS) glass treatment** — the floating capsule bars, hairline rims, soft shadows and blurred-content-behind language as shipped in the App Store UI | **Studied as a rendered product UI (screenshots/known patterns), 2026-12-01; no motion recording inspected.** | Floating **inset capsules** instead of full-width bars; **soft diffuse shadow** on floating shapes; **hairline rim**; content blurs behind small shapes, not behind full-width sheets. This is the owner's named benchmark ("زي اللي بيطبق في متجر آبل"). Nothing may be copied as asset — behavior geometry only. |
| **`x.com/maxinspo`** | **NOT inspected. Zero content known.** X blocks automated reads; a web search returned nothing about this account. | Nothing may be attributed to it. See D1: log it as a gap; the owner supplies screenshots or specific post links; only then can anything be borrowed. |
| In-repo references already studied (Taste skill, Anthropic frontend-design, Mobbin/Refero 1.27 entries, 60fps liquid-glass videos) | Studied by the earlier agent per `DESIGN_REFERENCES.md` / `GLASS_REFERENCE_ANALYSIS.md` | Already encoded in the docs — reuse, don't re-derive. |

Rules for using references (from `DESIGN_REFERENCES.md`, restated): understand the decision, don't copy the product. No assets, branding, signature effects, or screens copied. Recreate only the **behavior that explains something**, with Compose. Anything about smoothness is **unverified** until a recording (or on-device frame timing) exists — screenshots cannot prove motion.

---

## 4. NON-NEGOTIABLE CONSTRAINTS

(Preservation clause §0 applies to every line. Violating any item = the task is failed, regardless of how good it looks.)

### 4.1 Behavior and data — never touch
Do NOT delete, disable, hide-without-path, rename, reorder-in-a-way-that-changes-behavior, or alter the logic/results of any of:
- the agent loop, tool execution, tool results, sub-agents, scheduled-task runner, foreground service;
- `OffloadGate`, `OffloadPermissionManager` defaults (e.g. `sms_send` = ASK_ONCE), `ConsentManager` scopes and dialogs, the activity log and its undo;
- providers, API keys / Keystore storage, "Test key", model lists, model groups, Ollama/OpenAI-compatible setup;
- MCP integrations, skills (loading, approval warnings, sharing), memory (files, editor, search), Soul settings;
- the sandbox (PRoot/Alpine), shell, terminal, offload CLIs, Termux/SSH bridges, accessibility service;
- backup/restore, cloud/nightly sync, `.minisbak` format, update checker;
- Room database schema and migrations (**DB v17 per `ROADMAP.md` — verify the current version; no schema change of any kind**), FTS search, SharedPreferences keys (never rename or repurpose an existing key);
- navigation routes (`Routes` in `AppNavigation.kt`), `minis://` deep links (`docs/specs/minis-url-scheme.md`), widget actions, share-sheet receiver, floating bubble, notifications;
- permissions, manifest entries, network behavior (no new network calls, no analytics, no tracking — GPL-3, privacy-first, no paid services);
- streaming/scroll logic: `ReadingAnchor`, stream follow, `ChatNestedScrollFollow`, `ToggleAnchor`, queued prompts, stop/retry flows, retry badge.

### 4.2 Visual identity — never replace
- No new palette, accent, display font, or typography system. Resolve colors through `MaterialTheme`/`ChatColors`, never raw hex in a new screen.
- Glass: preserve the user's chosen level (Off/Subtle/Standard/Strong); neutral only — **no hue, no gradient** (`GLASS_SPEC.md` rules 1–8). Haze is 1.6.10: **read its 1.6.10 source/docs before using any API; never guess a parameter.** Quick jump sheet stays opaque. Settings rows stay flat (no glass). Do not add glass to new elements "to look advanced".
- No marketing hero, slogan, decorative stat, nested-card pile, glow, animated orbs, or full-app theme swap (the "template reflex" list in `DESIGN_GUIDELINES.md`).
- No web layout transplanted into Android; no hover-only interaction.

### 4.3 Engineering and process
- **No new dependencies.** Haze, Compose, Material already suffice.
- **CI is the only build environment.** "Done" = the *Android Debug APK* run on your commit is green and produced the APK. A red run on your commit is yours to fix.
- **Never force-push.** Small commits on `main`. One backlog item per commit; put the item id in the message (e.g. `D2: thinking blob…`).
- **Hot files — small, additive hunks only; never reformat, reorder, or full-file replace:** `AndroidManifest.xml`, `MinisApp.kt`, `AppNavigation.kt`, `res/values/strings.xml`, `res/values-ar/strings.xml`, `ROADMAP.md`, `ChatViewModel.kt` (**1.17 MB — targeted edits only**), `OffloadPermissionManager.kt`. Treat `ChatScreen.kt` (~8.9k lines) and `ChatComposerWidgets.kt` (~1.4k lines) the same way.
- **Stale-editor hazard:** the GitHub web editor replaces whole files. Open the edit page fresh for every commit; never reuse an edit page left open from earlier. (This already destroyed other people's work once here.)
- **Prefer NEW files** (e.g. `ui/chat/ThinkingBlob.kt`, `ui/chat/ComposerCommandPills.kt`) and follow neighboring patterns. Wire them in with minimal additive hunks.
- **Source-shape tests are everywhere** (`ProductionSources.read("ui/chat/…")` appears in ~279 test files, ~1,000 references). Before editing ANY file: grep `src/android/app/src/test` for that file's path and read what it pins. Known pins you will hit:
  - `ChatIndicators.kt`: the line `if (retryAttempt > 0 && onRetryBadgeClick != null) {` (RetryBadgeTest); `TypingIndicator` keeps its name and parameters `(retryAttempt, retryMax, onRetryBadgeClick)`.
  - `HelperUi.kt`: `is FlatChatItem.AssistantTyping -> TypingIndicator()` (sub-agent transcript keeps the plain indicator).
  - `ChatScreen.kt`: `val retryAttempt by viewModel.autoRetryAttempt.collectAsState()` and the `onRetryBadgeClick = { retrySheetSnapshot = viewModel.retryLog.value },` wiring; the `FloatingToolStatusBar(` call shape (StopLateWriteTest).
  - `ChatComposerWidgets.kt`: `FloatingToolStatusBar(` must remain immediately before `ThinkingLevelPicker(` in source order; its `onStop: ((blockId: String) -> Unit)? = null,` parameter; several tests slice the file with `substringAfter/substringBefore` on function signatures (AgentGlowSoftenTest, AgentInnerToolFrontTest, ToolPreviewAndThinkingLongPressTest, ToolbarGapTest, UserAskTileTest).
  - `ChatFlatItems.kt`: `if (message.isStreaming && (!hasVisibleContent || message.isAwaitingModelResponse)) {`.
  - If a pin must change, change the test **minimally while preserving the guarantee it stated** (the way `GlassThemeWiringTest` was split into three assertions). **Never delete a test or weaken an assertion.**
- **Strings:** every user-facing string goes in BOTH `values/strings.xml` and `values-ar/strings.xml` (Arabic is first-class; escape apostrophes as `\'`). Several tests assert keys across `values`, `values-zh`, `values-zh-rTW` for specific features; the app ships 24 locales. Check whether lint `MissingTranslation` or a parity test is enforced for new keys; if so, follow how earlier fork-added screens (e.g. `DataFlowScreen`) handled the other locales. Do not invent a new localization approach.
- No per-item releases, no tags, no version bumps. **One release at the end**, only after the owner's go-ahead (see §12).

### 4.4 Content honesty
- No invented numbers, fake progress, fake steps, mock successes, or placeholder statistics presented as real. A progress animation must never imply success before completion.
- Do not claim "app-wide redesign", "complete accessibility audit", "smoothness", or superiority to anything. State what is unverified.

---

## 5. Principles (named, so they can be applied consistently)

1. **Progressive Disclosure** — show the few things needed for the current task first; one tap reveals the next layer; rare/dangerous/technical controls live deepest. Used for D7 and for the pills (few visible, rest behind the existing slash menu).
2. **Motion explains a state change** — animate only to say "something started / finished / was chosen". Reuse Compose/Material motion; no looping decoration without a state it represents.
3. **Reduced motion is a first-class path** — `animationsDisabled(context)` = true (or a screen reader active) → final state shown instantly, nothing loops; all content and actions stay available.
4. **Layer isolation for decorative animation** — follow the 4 rules in `DecorativeAnimation.kt`: isolate in its own layer; read animated values inside `graphicsLayer {}`/draw lambdas (never in composition); no per-frame allocation; one shared throttled clock. No new `InfiniteTransition`s.
5. **Real data only** — bars, badges, and pills reflect true state or are not shown.
6. **Logical (start/end) geometry** — nothing hard-coded left/right; directional icons auto-mirror; Arabic/English/code mixed text must not clip.
7. **Don't disturb the reading anchor** — in the chat `LazyColumn`, animate with `alpha` or `graphicsLayer` only; never change an item's measured size or position.

---

## 6. SCOPE

### 6.1 In scope (items; one commit per item; claim each in the `COORDINATION.md` table BEFORE coding, per its claim protocol)

| Id | Item |
|---|---|
| D1 | Pin the references + record the owner's reversal in docs (docs only) |
| D2 | Thinking state → liquid blob (Fabee) |
| D3 | One-shot start→end bar reveal + staggered items on real-data surfaces (Fabee) |
| D4 | Contextual command pills above the composer (Kate) |
| D5 | Attachment picker sheet + progress badge (Kate) — **conditional on audit** |
| D6 | Unified live execution status pill language (Kate) — **conditional on audit, lowest priority** |
| D7 | Surface core capabilities via Progressive Disclosure (entry points only) |
| D8 | Already-approved items from `NEXT_BUNDLE_SPEC.md`: 150–200 ms alpha-only fade for new chat rows; 44 dp circular session-category avatars; "Recent Used" in the model picker. Execute exactly as specced there; **check git log/ROADMAP first — do not redo anything already built.** |
| D9 | Glass renewal: floating pill bars (home/chat) per the 60fps/App-Store reference (§18.3) |
| D10 | Glass renewal: floating controls as glass circles/pills (§18) |
| D11 | Liquid-motion bounds: blob + overlay springs + drawn highlight; no refraction claims (§18.4) |
| D12 | Glass verification hardening: per-level screenshot matrix incl. Subtle, English-glass capture, RenderEffect clamp check (§18.5) |

### 6.2 Out of scope — do NOT do, unless technically unavoidable (and then say why in the commit)
No new features, no new logic, no new APIs, no new DB tables/columns/migrations, no new permissions, no new workflows, no new network calls, no new agent tools, no new settings that change behavior, no rewrite of the composer text field, no change to streaming/rendering of markdown, no settings-architecture replacement, no new fonts/palettes, no imported web kit.
(The only approved exception is the tiny on-device preference store for "Recent Used" already specified in `NEXT_BUNDLE_SPEC.md`.)

### 6.3 "Add elements from the project's core" — how this is interpreted
It means **surface existing core capabilities as UI entry points** (a chip, a row, a pill) that read existing state and open existing screens/sheets. It does NOT mean implementing new capabilities. If the owner meant new features, stop and open an issue titled `coordination: <topic>` (he reads issues on his phone) before writing code.

(Preservation clause §0 again: surfacing an entry point must never remove or relocate the original path to it.)

---

## 7. PHASE 0 — MANDATORY PRE-WORK AUDIT (no UI code before this is written down)

Produce the audit as a document in the PR/commit description or `docs/` (D1 commit or a follow-up docs-only commit). Do not skip, do not summarize from memory — read the code.

1. Read: `COORDINATION.md` (fully), the six design docs in §1, `ROADMAP.md`, `BACKLOG.md`, `BUILDING.md`.
2. `git log` + `ROADMAP.md` + `NEXT_BUNDLE_SPEC.md`: what from D8 is already done? Who owns what right now?
3. **Enumerate every element type and record its function, location, state coverage and test pins:**
   - **Screens/pages:** home/session list (`ui/sessions/SessionListScreen.kt`, folders, `QuickJump.kt`), chat (`ui/chat/ChatScreen.kt`), onboarding (`ui/onboarding/*`), settings root + all ~57 files in `ui/settings/`, model/provider screens, usage/finance/activity/consent screens, terminal, browser, code editor, file preview.
   - **Components:** `ui/components/*` (menus, dialogs, `SectionDesign`, `SettingsSection`, pickers, `MinisButton`…), `ui/theme/*`.
   - **Buttons/controls in the composer:** `InputCircleButton`, `MicButton`, `ComposerSendButton`, `ComposerStopButton`, `AttachmentChip`, `ThinkingLevelPicker`, send-return-mode menu.
   - **Menus/modals/sheets/dropdowns:** slash menu, mention menu, `ChatModelPickerSheet`, `UnifiedModelPickerSheet`, `SessionSkillsSheet`, `SessionMemorySheet`, `SessionMcpsSheet`, `TokenUsageSheet`, `MoveToSessionSheet`, `ScheduledTaskDetailSheet`, `StandardChatSheet`, confirmation dialogs, `ConsentDialog`, `OffloadPermissionDialog`, `UserAskCard`.
   - **Indicators/status:** `TypingIndicator`, `SessionEnteringDots`, `FloatingToolStatusBar`, `ScheduledTaskPill`/`Card`, `RetryBadge`, `ContextUsageHint` + `ComposerHintCarousel`, `NetworkStatusBadges`, `NetworkAlertBanner`, `SystemResourceMonitor`.
   - **Tabs/filters/search:** activity-date filter chips, folder pages, search highlight, Quick jump.
   - **Actions & entry points outside the app UI:** widget quick actions, floating bubble, share receiver, notification actions, `minis://` links.
   - **Relationships:** which screen opens which; which ViewModel state drives which element; which tests pin which file.
   - **States:** loading, empty, populated, long content, offline, error, disabled, streaming, tool running, stopped, retrying, RTL, large text, glass levels, keyboard open/closed, process death, rotation/foldable (`ChatSplitScaffold`).
4. For every file you intend to edit: list the tests that read it (`ProductionSources`) and the exact strings they pin (§4.3).
5. **Baseline before changing anything:** run the full unit gate (expected ≈ **6,378 tests**) on `main`; capture the baseline screenshot matrix (§12.2) for the screens you will touch **and** one adjacent untouched screen (identity-drift control).
6. Record every reference gap honestly (§3). If you cannot inspect something, write "not inspected" — do not describe marketing copy as a studied flow.

---

## 8. THE MAP (fill in completely during the audit)

Columns: **Element → Function → Current Location → Importance → Proposed Classification → New Location**.

The rows below are **seed leads taken from file/function names only. They are hypotheses, not facts.** Replace each with verified information; add every row the audit finds; delete none silently (mark "no change").

| Element | Function (verify) | Current location | Importance | Proposed class | New location |
|---|---|---|---|---|---|
| `TypingIndicator` (ChatIndicators.kt:198) | "thinking" state: "<Soul name> is thinking…" + bouncing dots + retry badge | assistant row tail (`FlatChatItem.AssistantTyping`) | Primary | Primary (visual upgrade only) | same place; dots → blob (D2) |
| `SessionEnteringDots` | session-open loading | chat entry | Secondary | Secondary | unchanged unless audit shows reuse value |
| `FloatingToolStatusBar` (ChatComposerWidgets.kt:1034) | live tool status, stop, detail sheet, paging | floating above composer | Primary | Primary | same place; copy/transition unification only (D6) |
| `ScheduledTaskPill`/`Card` | scheduled-task status in chat | chat | Secondary | Secondary | unchanged structure |
| `ContextUsageHint` + `ComposerHintCarousel` | rotating usage/quota line when composer empty | composer area | Secondary | Secondary | must not collide with D4 pills (see D4) |
| Slash menu (`ChatViewModelSlashExt`, `SlashCommand`) | built-in commands + synthesized skill rows (`/name`) | opens over input on `/` | Primary | Primary | source of D4 pills; menu stays as the full list |
| Mention menu (`ChatViewModelMentionExt`) | `@` file mentions | opens on `@` | Primary | Primary | unchanged |
| `AttachmentChip`, `PromptAttachments`, `InputAttachment`, `ImageInputPreflight` | attachments before send | composer | Primary | Primary | D5 only if audit supports it |
| `ChatModelPickerSheet` | model choice (provider sections, Model Groups) | sheet from chat | Primary | Primary | D8: Recent Used on top |
| `TokenUsageSheet`, `UsageStatsScreen`, `FinanceScreen` | usage / expense figures | sheet / settings | Secondary | Secondary | D3 bar reveal where data are real |
| `SessionSkillsSheet`, `SessionMemorySheet`, `SessionMcpsSheet` | per-session skills / memory / MCP | chat sheets | Secondary | Secondary | D7 entry points |
| `SessionListScreen` category avatars | session category glyph | home list | Secondary | Secondary | D8: 44 dp circle |
| Settings root (`SettingsScreen`) + the other screens/files in `ui/settings/` (~57 entries incl. helpers and the `backup/` folder) | all configuration | Settings | mixed | see §9 | grouping/ordering only (D7) |
| Consent / Activity log / Offload permissions | safety + audit | Settings | Primary-safety | Primary-safety (never buried further) | entry visible, never weakened |

---

## 9. CLASSIFICATION SYSTEM (Progressive Disclosure tiers)

| Tier | Criteria | Destination |
|---|---|---|
| **Primary** | Needed in most sessions, or safety-critical, or the first successful action: send/stop, attach, model, thinking state, live tool status, quick skills/commands, consent/approval prompts | Always visible in chat/home (composer row, pills, floating status). Safety items (consent, stop) never move deeper than today. |
| **Secondary** | Used regularly but not every message: skills/memory/MCP for this session, scheduled tasks, usage/cost view, activity log, folders/search | **One tap away** from Primary (sheets, chips, an overflow entry, or a clearly named row near the top of Settings). |
| **Advanced** | Rare, technical, or risky: sandbox/PRoot, SSH hosts, offload permissions detail, env vars, config audit, storage, logs, Shizuku, provider internals | Deepest layer, grouped under named Advanced sections in Settings. **Reachable by the same routes as today** — grouping/ordering only; no route removed or renamed. |

Rule of thumb for borderline calls: *if hiding it could make a user unable to stop, understand, approve, or undo an agent action, it is Primary or Secondary — never Advanced.*

---

## 10. ITEM SPECS (fixed spec per item — spec first, then code; one item at a time)

Every item: (a) write the 5-point brief from `DESIGN_GUIDELINES.md` in the commit description; (b) name the exact reference screen/clip, date, and what you did **not** copy; (c) keep all tests; add focused ones; (d) light + dark screenshot, Arabic + English where capturable; (e) a recording for any motion claim, else say "motion unverified".

### D1 — Pin references, record the reversal (docs only; do first)
- `docs/DESIGN_REFERENCES.md`: add entries for Fabee and Kate Deyneka (exact URLs above, date 2026-12-01, status: *page text read; video not played; X post not readable*), and a **gap entry for `@maxinspo`** (*not inspected*). Add what will NOT be copied.
- `docs/NEXT_BUNDLE_SPEC.md`: replace "(decided: not built)" with the owner's 2026-12-01 reversal (keep the old wording as history).
- `docs/DESIGN_GUIDELINES.md`: add a short "Bounded motion exceptions" section = exactly the bounds in D2/D3/D4 below.
- `docs/GLASS_SPEC.md` open-limits line mentions the Fabee/Kate deferral — update it to "now in scope as D2–D6".
- Docs-only: link/content checks, no APK release.

### D2 — Thinking state: liquid blob
- **Reference behavior:** a fluid morphing blob pulsing at the start side while the AI "thinks."
- **Where:** new file `ui/chat/ThinkingBlob.kt`. `TypingIndicator` calls it in place of the three dots. **Keep** `TypingIndicator`'s name/signature, the retry-badge branch, the `R.string.chat_typing_indicator` label (it is the accessible name — the blob itself is decorative and gets no duplicate semantics), and the `TypingIndicator()` call sites.
- **Drawing:** one `Canvas` (a smooth closed path with ~6–8 points whose radii are phase-offset sines, or 3–4 overlapping circles), 20–28 dp, **theme-colored solid fill** (e.g. `MaterialTheme.colorScheme.primary` at fixed alphas) — **no gradient, no new hue** (GLASS_SPEC). Start-aligned (mirrors in RTL).
- **Clock:** `rememberDecorativeTick()` + `decorativePhase`/`decorativePingPong`; value read inside `graphicsLayer {}`/draw lambda; hoisted `Path`/`Paint`; **no `InfiniteTransition`**, no per-frame allocation.
- **Bounds (the exception):** loops **only while the typing row is shown**; stops in background (lifecycle < STARTED is already handled by `rememberDecorativeTick`); static (non-animated) blob when `animationsDisabled(context)` or a screen reader is on; never appears anywhere else as decoration.
- **Settle:** when text arrives the row is replaced as today; an optional ≤150 ms alpha fade is allowed; no morph-into-text effect.
- **Tests:** pure function (phase → radii) unit-tested; existing `RetryBadgeTest`, `SessionEnteringIndicatorTest` stay green. **Unverified:** frame time on a real device.

### D3 — One-shot bar reveal + staggered items (real data only)
- **Reference behavior:** items stagger in; horizontal bars fill start→end.
- **Where (audit decides; pick at most two):** `TokenUsageSheet`/`UsageStatsScreen` (context/usage ratios), `FinanceScreen` (top merchants, weekly total). Not in the chat list.
- **Spec:** bars fill **start→end (mirrors in RTL)** once on first appearance, 250–400 ms `tween`/`FastOutSlowIn`; **no overshoot** (a springy overshoot would draw a value larger than the truth — use no-bounce motion); item stagger ≤ 40 ms apart, total ≤ 300 ms; never replays on recomposition, rotation, or scroll-back; reduced motion → final state instantly. The **number is always shown as text too**; a bar is never the only carrier of the value.
- **Chat list rule:** the Fabee "card slides up with a spring" is **NOT** applied to rows inside the chat `LazyColumn`. Chat rows follow D8's alpha-only fade. Movement/spring is allowed only on overlays outside list measurement (sheets, the floating status pill).

### D4 — Contextual command pills above the composer
- **Reference behavior:** contextual preset pills above the input; tapping a pill moves it into the prompt as a styled tag.
- **Source of truth:** the **existing** `SlashCommand` list (built-ins + skill-synthesized rows) and quick actions that already exist (new chat / voice / camera). Pills do not define new commands.
- **Spec:** new file `ui/chat/ComposerCommandPills.kt`; ≤ 4 visible, the rest through the existing slash menu; shown only when the composer is empty, focused, not streaming, and **not at the same time as the rotating usage hint** (decide placement in the audit; do not stack them); hidden when the keyboard would overlap (respect IME insets).
- **Tap behavior = exactly the existing behavior:** skill pills fill `/<name>` like the existing row; built-ins run as the menu runs them. The text field remains the single source of truth — **the model/command receives exactly the same text as today.** The "slide & scale into a tag" is a **visual-only** overlay animation (≤ 220 ms, `graphicsLayer`, outside list measurement); with reduced motion it is an instant insert.
- **Do NOT** rewrite the composer text field, selection/IME logic, `PastedTextBuffer`, or the slash/mention menus.
- **A11y/RTL:** ≥ 48 dp targets, `Role.Button`, readable labels, start→end order, no overlap with send/stop/mic.
- **Tests:** pure model test (which pills, ordering, cap, hidden-when rules); `ComposerHintCarouselTest` and chat-composer pinned tests stay green.

### D5 — Attachment picker sheet + progress badge (CONDITIONAL)
- Audit the current attach flow first (`InputAttachment`, `PromptAttachments`, `SafePickerLaunch`, `ImageInputPreflight`). If a system/gallery picker already works well: restyle only the **entry** (a bottom sheet with clear choices) — do not change what is attached or how.
- The progress badge appears **only** when a real progress signal exists (determinate). No real signal → skip the badge (honesty rule §4.4) or show a plain "preparing" state with no percentage.
- If the audit shows no benefit, **do not build D5**; write that decision into the docs.

### D6 — Unified live execution status language (CONDITIONAL, lowest priority)
- Reference: a loading status pill that shows real-time execution feedback.
- Allowed: consistent wording and a ≤ 180 ms alpha crossfade between status texts, driven by the **real** `ToolBlockStatus` (PENDING/STREAMING/RUNNING/SUCCESS/FAILED) and existing duration data. No fake steps, no invented progress.
- `FloatingToolStatusBar` is heavily source-pinned (§4.3): do not rename, move, reorder or reshape it. If the audit finds the risk outweighs the value, skip D6 and record why.

### D7 — Surface core capabilities (Progressive Disclosure)
- Using the §9 tiers, add **entry points only**: e.g. a compact status/entry for the sandbox shell (reading existing state such as `SystemResourceMonitor`), and clearly named entries to Skills / Memory / MCP / Scheduled tasks / Activity log / Usage. Each reads existing state and opens an existing screen/sheet through an existing route.
- Settings: **grouping/ordering/labels only** via the existing `SettingsSection`/`SettingsScaffold` — Advanced items grouped under an "Advanced" header. No screen removed; every previous path (including `minis://` links, widget actions, notification taps) still lands where it did.
- Example structures (**use only if they actually fit what already exists after the audit; otherwise adapt or drop**): a "Capabilities" row group at the top of Settings; a one-line sandbox status chip in the home toolbar overflow; a "Skills" pill in D4 that opens `SessionSkillsSheet`.
- Consent, stop, undo and activity-log entry points must be **at least as reachable as today**.

### D8 — Approved items (do as specced in `NEXT_BUNDLE_SPEC.md`; do not re-litigate)
- Fade-in for new chat rows: new rows only, 150–200 ms, **alpha only, no movement**, off at animator scale 0, never replays for rows already on screen or on scroll-back. `ReadingAnchorTest`, `ChatNestedScrollFollowTest`, `ToggleAnchorTest` must stay green.
- Circular category avatars: 44 dp circle, tints 18 % (35 % on the open row) per `src/shared/design/category-colors.md`; the `category_avatars_stay_readable` contrast test stays green; check source-shape tests that pin `SessionListScreen` first.
- "Recent Used": last 5 distinct models, section on top only when search is empty and ≥ 1 remembered model still exists; stale ids skipped; tests for ordering, dedupe, cap, missing model.

---

## 11. STATE-PRESERVATION CHECKLIST (verify each, before and after)

Chat scroll position and `ReadingAnchor` · streaming follow behavior · composer text, cursor, selection · pasted-text buffer · unsent draft · attachments in the composer · selected model and thinking level · send/return mode · slash and mention menu open/closed state · Quick jump query and results · folder filters and activity-date chips · session list position · Settings scroll and open section · toggles (glass level, animation, battery-saver, guard/focus modes) · saved preferences (no key renamed) · back stack and deep links · rotation / foldable split (`ChatSplitScaffold`) · process-death restore · queued prompts · stop/retry state · consent dialog state · tool-detail sheet state · `ScheduledTask` pills.

---

## 12. PLATFORM / RESPONSIVE REQUIREMENTS, FAILURE MODES, AND VERIFICATION

### 12.1 Must work on
Android 8+ (minSdk 26; Haze blur is real on API 31+, tint-only fallback below) · phones and foldable/tablet split · English LTR and Arabic RTL (incl. mixed Arabic/English, model names, paths, code) · light and dark · glass Off/Subtle/Standard/Strong · narrow widths · system font scale up to large · keyboard open/closed · long content · system animation scale 0 · TalkBack.

### 12.2 Screenshot/evidence matrix (state any gap explicitly instead of claiming coverage)
EN-LTR / AR-RTL × light / dark × glass {Off, Subtle, Standard, Strong} × {normal, large text} × {keyboard closed, open} × {short, long content}, for each changed screen **plus one untouched adjacent screen** to catch identity drift. Inspect real pixels for clipping, overlap, unreadable text on the actual composited background, misalignment.

### 12.3 Failure modes to actively avoid
Clipped Arabic or large text · pills overlapping the IME/send/stop/mic · decorative loop that keeps running off-screen or in background (battery — the app has a battery-saver mode) · per-frame recomposition or allocation · layout shift in streaming rows / reading-anchor jumps · animation replay on rotation, recomposition, or scroll-back · duplicate TalkBack announcements · hard-coded left/right · text unreadable over glass · touch targets < 48 dp or overlapping · invented data · a pinned source test silently broken · a string present in English but missing in Arabic · a removed or moved path that deep links/widgets/notifications still point to.

### 12.4 Before/after verification protocol
1. **Before:** baseline from Phase 0 (full gate ≈ 6,378 tests green; baseline screenshots).
2. **Per item:** focused tests + the quick-tests workflow + Debug APK green + screenshots + (for motion) a recording.
3. **After (whole bundle):** full unit gate (**all existing tests, none removed or weakened**), signed-build check without publishing, regression pass over §11, screenshot matrix §12.2.
4. **The task is NOT complete if any of these is true:** a function, setting, route, permission, or result changed or became unreachable · any test was deleted/weakened · any pinned test was edited without preserving its guarantee · an animation loops outside D2's bound · reduced motion still animates · a bar/badge shows non-real data · English-only strings · RTL unchecked on a changed screen · glass got a hue/gradient · the Quick jump sheet or settings rows became translucent · COORDINATION rules were broken · CI is red on your commit.
5. **Report honestly:** what improved, what stayed identical, what is **unverified** (real device, TalkBack pass, frame time, the reference videos themselves, `@maxinspo`).
6. **Release:** one release at the end; ask the owner for the go-ahead first; accurate New / Improved / Fixed notes; no claim of an app-wide redesign.

---

## 13. DECISION HEURISTICS (fixed rules for ambiguous calls)

- **hide > delete.** **move > disable.** **reorganize the UI > change the logic.**
- **reuse the existing component/token > add a new one.** New file > editing a pinned hot file.
- **alpha-only > movement** inside the chat list. **Overlay motion > list motion.**
- **static fallback > no feature.** **Reduced motion wins over any reference.**
- **opaque > translucent** whenever text could show through.
- **real signal or nothing** — if there is no true progress/data, don't draw a bar or badge.
- **entry point > new capability.** If a request needs a new capability, open `coordination: <topic>` instead of building it.
- **smaller verified change > bigger unverified change.**
- **If a reference and the app's identity disagree, the identity and the task decide.** If two docs disagree, the owner's latest explicit instruction (this task) wins, then `COORDINATION.md`.
- **If blocked (a site, a video, a file), record the gap and continue** — never fabricate what it "must" contain.

---

## 14. DESIRED END STATE

The chat has a recognizable, restrained "agent is thinking" blob; contextual command pills sit above the composer and behave exactly like today's slash/skill rows; live tool feedback reads as one coherent status language; usage/finance numbers reveal their bars once, honestly; the core capabilities (skills, memory, MCP, shell, scheduled tasks, consent, activity log, usage) are visibly reachable by tier, with Advanced items grouped deepest but still reachable by every old route. Identity (colors, type, glass, RTL, Arabic parity) is untouched. Every existing test is green, new focused tests exist, the references are pinned in `docs/` with honest status, the three approved D8 items are in, and one release is prepared but not shipped without the owner's go-ahead. The glass surfaces read as intentional floating capsules (inset, rimmed, softly shadowed, real blur) matching the studied references and the owner's App-Store benchmark — at every level, in both themes, in both languages. Nothing the app could do before is gone.

---

## 15. FINAL RECAP

**DO**
- Re-pull `main`; read `COORDINATION.md` + the 6 design docs; claim each item in the table first.
- Audit before coding; fill the §8 map with verified facts; classify by §9.
- Reuse `DecorativeClock`, `animationsDisabled`, `SettingsSection`, theme/ChatColors, Haze 1.6.10 (after reading its source).
- Prefer new files; tiny additive hunks in hot files; check every file's test pins first.
- Strings in EN + AR together; start/end geometry; 48 dp targets; semantics.
- Animate with alpha/`graphicsLayer`, reduced motion honored, loops only where D2 allows.
- Show real data only; state unverified items plainly.
- One item per commit, CI green, one release at the end after the owner's go-ahead.
- D9/D10: read Haze 1.6.10 source before touching it; draw shadows/highlight manually; verify the RenderEffect radius cap (G7); capture every glass level incl. Subtle and English.

**DON'T**
- Don't change any behavior, data, route, permission, schema, key, test, or result.
- Don't add dependencies, network calls, analytics, hues/gradients, new fonts/palettes, marketing chrome.
- Don't rewrite the composer, the chat list scroll logic, or `ChatViewModel.kt`.
- Don't move/animate rows inside the chat `LazyColumn` (alpha only).
- Don't copy any reference's assets/branding; don't claim anything about `@maxinspo` or the unplayed videos.
- Don't claim "liquid glass like iOS 26", refraction, or specular effects; don't animate the D9 highlight; don't turn bars back into full-width tinted strips; don't make Quick jump translucent.
- Don't delete or weaken a test; don't force-push; don't release per item; don't tag.
- Don't present a guess as a finding.

---

## 16. CONFLICT-RESOLUTION PRIORITY (when goals collide, the higher number loses)

1. **Function, data and safety preservation** (consent, stop, undo, permissions, results).
2. The owner's explicit instructions (including §1.1).
3. `COORDINATION.md` and the test suite as written.
4. Existing identity: theme, `GLASS_SPEC.md`, Arabic/RTL parity.
5. Accessibility and reduced motion.
6. Fidelity to the references.
7. Visual polish and novelty.

**Function preservation always wins over design improvement.** Unresolved after applying this list → open an issue titled `coordination: <topic>` and wait; do not guess.

---

## 17. EXECUTION SEQUENCE

**analyze → map → classify → verify no loss → execute gradually**

1. **Analyze:** Phase 0 audit (§7), baseline gate and screenshots.
2. **Map:** complete the §8 table with verified facts; list test pins per file.
3. **Classify:** assign every element a §9 tier and a destination; decide D5/D6 go/no-go and record why.
4. **Verify no loss:** walk §11 and the preservation clause against the plan *before* writing UI code; any item that can't be proven loss-free is dropped or reduced.
5. **Execute gradually**, one item at a time, in this order: **D1 → D9 → D10 → (D8 status check/continue) → D2 → D4 → D3 → D7 → D5 → D6 → D12 (verification, closing)**; D11 is a spec amendment that binds D2/D4/D9/D10 from the start; per item: claim → spec in commit message → implement → tests → CI green → screenshots/recording → update the docs entry. Re-verify §0 before each commit.
6. **Close:** full gate, signed-build check, evidence matrix, honest report (what changed / stayed / unverified), then ask the owner for the go-ahead for the single release.


---

## 18. GLASS & LIQUID RENEWAL — owner addendum (2026-12-01, Youssef)

> Owner instruction: "الوضع الزجاج يبقى زي المراجع أو زي اللي بيطبق في متجر آبل، والوضع السائل برضو." — Glass must match the studied 60fps liquid-glass references and the Apple App Store treatment (floating inset translucent pills/capsules over real blur, hairline rim, soft shadow, light top highlight); the "liquid" feel comes from bounded motion (§18.4), not from new effects. All §0/§4 preservation rules and all §16 priorities still bind; this section adds scope (D9–D12), it overrides nothing except where it explicitly upgrades a "decision: no change" row in `GLASS_SPEC.md` (those rows are re-opened here with owner approval).

### 18.1 What was re-verified in the repo before writing this (no guesses)

Read on `main` (2026-12-01): `ui/theme/Glass.kt` in full; `docs/GLASS_SPEC.md`; `docs/GLASS_REFERENCE_ANALYSIS.md`; `docs/DESIGN_BUNDLE_REVIEW.md`. **Not** read: every call site of `glassBar`/`glassBackdrop` (GitHub code search is not available to this agent) — each call-site claim below is marked **verify at audit**. The reference videos themselves were still not played; only the written analysis + thumbnails stand.

### 18.2 Verified gaps (each becomes a fix or a recorded decision)

- **G1 — Top bars are still full-width tinted bars, not floating pills.** `GLASS_REFERENCE_ANALYSIS.md` plan step 2 (home + chat top bar → inset floating pill, white/near-black, soft shadow, hairline, "selected tab = lighter inner pill") is **not executed**. `Glass.kt` today only draws a 1 dp hairline on the *bottom* edge of a full-width bar. → fixed by **D9**.
- **G2 — No soft shadow exists anywhere.** The references' floating shapes carry a soft diffuse shadow (`GLASS_REFERENCE_ANALYSIS.md` rules 2–3); Haze 1.6.10 has no shadow option (stated in `GLASS_SPEC.md`), and the code draws only the hairline. A shadow must be drawn manually (`drawBehind`, symmetric, neutral — same technique already used for the hairline). → fixed by **D9/D10**.
- **G3 — Floating controls not converted.** Plan step 3 (back/menu buttons, send/controls as white circles / black pill with thin ring, blurred content behind) is **not executed**. → fixed by **D10**.
- **G4 — `GLASS_SPEC.md` row "Bottom/other bars | check per screen" is unresolved.** D10 resolves it: bottom bars and floating controls get the same pill/circle recipe.
- **G5 — Quick jump sheet stays opaque** (documented decision: separate modal window, Haze cannot blur it, earlier translucent version unreadable). **Stands.** Do not re-open unless an in-window non-modal overlay is proposed *and* verified readable on device; until then the opaque sheet is the honest ceiling.
- **G6 — Glass coverage is home + chat top bars only** (matches upstream changelog "chat and home screens"). Whether the floating tool status pill (`FloatingToolStatusBar`) and any sheet headers already sample the backdrop is **verify at audit** — if a floating pill sits over a `glassBackdrop`, D10's circle/pill recipe applies to it; if it does not, do not add glass "to look advanced" (§4.2).
- **G7 — Strong blur = 32 dp may exceed `RenderEffect`'s maximum sample radius on low-density screens (API 31+).** Whether Haze 1.6.10 clamps internally is **unverified — read the Haze 1.6.10 source before shipping D9** (§4.3 already requires this; now it is a named blocker for the Strong level). If unclamped, cap the dp radius so `radius * density` stays inside the documented limit and record the cap in `GLASS_SPEC.md`.
- **G8 — Verification holes in the glass matrix:** (a) the old §12.2 matrix omitted the **Subtle** level (fixed above); (b) `DESIGN_BUNDLE_REVIEW.md` admits **English glass screenshots were never captured** (emulator stuck in Arabic) — fix by switching locale via `adb shell` (or a test rule) instead of giving up; (c) no per-level (Subtle/Standard/Strong) screenshot evidence exists — D12 closes this.

### 18.3 D9 — Floating glass pill bars (home + chat top bars)

- **Spec:** convert the home and chat top bars from full-width tinted bars to **inset floating capsules**: horizontal inset 12–16 dp, fully rounded (50 % corners), over the existing `glassBackdrop()`. Fill = existing `glassBarStyle()` per level (no new tints, no hue, no gradient). Add, all drawn manually (Haze cannot): (1) a **full hairline rim** (0.5–1 dp, `onSurface` at ≤ 0.10 alpha — same neutral recipe as today's bottom edge, now closed around the shape); (2) in **light mode only**, a subtle top-inner light line (white at ≤ 0.25 alpha) as the "liquid" highlight — static drawing, no animation, no claim of refraction; (3) a **soft symmetric shadow** (neutral black, alpha ≤ 0.12, small blur radius via `RenderEffect`/layer or a layered draw — choose one, justify in the commit; symmetric per RTL rule 6).
- **Behavior preservation:** the bar holds the same content, same actions, same order, same routes; only its shape/inset/dressing changes. Scrolling-under blur behavior is unchanged.
- **Layout caution:** the inset pill must not reduce the tappable area of any existing control and must not overlap status-bar insets — measure against `WindowInsets.statusBars` at audit.
- **Levels:** Off = today's opaque bar (no pill dressing). Subtle/Standard/Strong = same recipe, `glassBarStyle()` already eases level switches over 220 ms.
- **Tests:** grep `src/android/app/src/test` for `SessionListScreen` / `ChatScreen` source pins before touching call sites (§4.3). New focused test: pill geometry is LTR/RTL symmetric (no hard-coded left/right), shadow/highlight alphas within the caps above, Off level draws nothing new.

### 18.4 D11 — Liquid-motion bounds (spec amendment, binds D2/D4/D9/D10 from the start)

The "liquid" feel is delivered only by:
1. **The D2 thinking blob** — the single looping liquid element (bounds in §10-D2 unchanged).
2. **Overlay springs on non-list surfaces only** — sheet entrances, the D4 pill→tag slide/scale (≤ 220 ms), and any D9/D10 pill appearance may use a gentle spring **on overlays outside `LazyColumn` measurement**; chat rows stay alpha-only (D8).
3. **The 220 ms glass-level ease** (already in `Glass.kt`) and the D3 one-shot bar reveals.
- **Explicitly forbidden as "liquid":** refraction, specular simulation, parallax, distortion of content behind glass, hue-shifting tints, animated gradients, anything that loops outside D2's bound. The D9 light highlight is a **static drawing**, not an animated gleam — do not animate it (that would be the orb/glow reflex banned in §4.2).
- **Honesty:** the docs may say "liquid *feel* via bounded motion"; they may **not** say "liquid glass like iOS 26" or claim refraction. State plainly what is drawn vs. what the references show.

### 18.5 D12 — Glass verification hardening (closing checklist)

1. Screenshot matrix now covers **all four levels** (Off/Subtle/Standard/Strong) × light/dark × EN/AR × home and chat, inspected at real pixels.
2. English-glass captures are mandatory (locale switch in the test/emulator setup, not "couldn't switch").
3. Record the G7 RenderEffect radius check outcome in `GLASS_SPEC.md`.
4. Re-verify §11 items for the touched bars (scroll position, insets, back stack) and confirm no test pin was disturbed.

### 18.6 Doc updates bundled with the code commits

- `docs/GLASS_SPEC.md`: mark the two "Floating bars" rows as renewed (D9), move "Bottom/other bars" from "check per screen" to the D10 decision, add the G7 radius cap note, and update the open-limits line to include D9–D12 status.
- `docs/GLASS_REFERENCE_ANALYSIS.md`: tick plan steps 2 and 3 with the D9/D10 commit hashes.
- `docs/DESIGN_BUNDLE_REVIEW.md` / `DESIGN_REFERENCES.md`: add the App Store treatment as a named reference (date 2026-12-01, status: studied from Apple's published App Store UI as rendered on device — no video claim) and record the English-screenshot fix.
- Each D9/D10 commit message carries the 5-point brief + the "what I did not copy" note (no App Store assets, icons, branding; behavior only from our own components).

---

## 19. RISK REGISTER (named, owned, mitigated before it happens)

| # | Risk | Severity | Mitigation (baked into the prompt) |
|---|---|---|---|
| R1 | `ChatViewModel.kt` (1.17 MB) or `ChatScreen.kt` (~8.9k lines) damaged by a careless edit | High | Hot-file rule §4.3: targeted additive hunks only; new files preferred; grep test pins before any edit. |
| R2 | GitHub web editor whole-file replace destroys a teammate's concurrent work | High | Stale-editor hazard rule: fresh edit page per commit, never reuse. |
| R3 | A source-shape test silently broken by a "cosmetic" change | High | Every file's `ProductionSources` pins grepped first (§4.3, §7.4); pins changed only by preserving their guarantee. |
| R4 | Strong-level 32 dp blur exceeds the `RenderEffect` sample limit on low-density devices → visual glitch or crash | Medium | G7: read Haze 1.6.10 source first; cap and document (§18.5). |
| R5 | Inset pill bars (D9) shrink tappable areas or collide with status-bar insets | Medium | Audit check in §18.3; verify on narrow width + large text + RTL. |
| R6 | Pills (D4) collide with the IME / send / mic / rotating hint | Medium | Mutual-exclusion rule in §10-D4; keyboard-inset respect; matrix §12.2 includes keyboard open/closed. |
| R7 | Decorative loop burns battery or runs in background | Medium | D2 bound + `rememberDecorativeTick` lifecycle handling; battery-saver mode tested (§12.3). |
| R8 | A "liquid" effect drifts into the banned orb/glow/template reflex | Medium | D11 bounds are exhaustive; anything outside them needs a new owner decision, not agent initiative. |
| R9 | Arabic-first parity broken by a new string or hard-coded left/right | High | Strings land EN+AR in the same commit; start/end geometry rule §5.6; AR-RTL in the evidence matrix for every changed screen. |
| R10 | Someone ships a release before the owner's go-ahead | Medium | §12.4.6: exactly one release, only after explicit go-ahead. |
| R11 | The executor fabricates reference knowledge (videos never played, `@maxinspo` unread) | Medium | §3 inspection-status column + "record the gap and continue" rule §13; honesty clause §4.4. |
| R12 | Two agents claim/build the same item | Medium | `COORDINATION.md` claim protocol before coding (§6.1). |

## 20. DEFINITION OF DONE (checked one by one in the closing report)

- [ ] Phase-0 audit document exists and the §8 map is filled with verified facts (no seed rows left as hypotheses).
- [ ] D1 docs landed; the owner's reversal is recorded in `NEXT_BUNDLE_SPEC.md` and `DESIGN_GUIDELINES.md` without deleting history.
- [ ] Each executed item (D2–D10 as applicable) has: claim record, 5-point brief in commit message, focused new tests, CI-green Debug APK on the commit, light+dark / EN+AR screenshots, and a recording for every motion claim — or the word "motion unverified".
- [ ] D5/D6 go/no-go decisions recorded with reasons if skipped.
- [ ] Glass matrix: all four levels × light/dark × EN/AR × home/chat captured **and inspected at real pixels**; English-glass gap closed; G7 result written into `GLASS_SPEC.md`.
- [ ] Full unit gate green on the final commit — **all pre-existing tests present, none deleted or weakened**; every changed pin preserved its guarantee.
- [ ] §11 checklist walked before/after; §12.4.4 failure list is all-false.
- [ ] Honest report: what improved, what is byte-identical, what is unverified (real device, TalkBack, frame time, the reference videos, `@maxinspo`).
- [ ] Signed build with publish=false verified; release notes drafted; **release held until the owner's explicit go-ahead**.

*End of prompt. Execute §17 in order; when in doubt, §16 decides.*
