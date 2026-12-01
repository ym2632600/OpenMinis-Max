# Design references for OpenMinis-Max

Reviewed 2026-11-30. Start with [the Compose guidelines](DESIGN_GUIDELINES.md). This is a source index, not a list of installed dependencies. No gallery subscription or paid integration is required by these documents.

## Written references read for this pass

| Reference | Source and revision evidence | Useful ideas | Limits |
| --- | --- | --- | --- |
| Taste Skill, design-taste-frontend 2.5.1 | [Source document](https://github.com/Leonxlnx/taste-skill/blob/main/skills/taste-skill/SKILL.md). GitHub content blob `7dc7a9fed097364515581a28ec45ef955620eede` at review time. | A consistent system, aligned content, real product material, rendered checks at different sizes. | A company-website workflow. Its palette deals, hero recipes, required motion moments and browser scripts are not adopted for Android. |
| Anthropic Frontend Design | [Source document](https://github.com/anthropics/skills/blob/main/skills/frontend-design/SKILL.md). GitHub content blob `a5333457c414d20d625f307df945842c0952ecc3` at review time. | Subject-specific choices, hierarchy with meaning, plain action labels, restraint, self-critique. | General frontend guidance, not a Compose component system. A call for distinctive typography is not permission to replace this app's typography. |

These links track `main` and can change. The blob identifiers record what was read, not a promise that the links stay frozen. The guidelines are an original project-specific synthesis, not copied source, assets, scripts or an installed skill. No external hooks or package commands were run.

The sources differ on motion: Taste mandates several website effects, while Anthropic favors restraint. For this app, motion should explain a task or state change, not satisfy a website quota. Neither source overrides the app's established identity or the owner's instructions.

## Mobile reference directory

The public home pages below were checked during this pass. Individual gallery screens and full flows were **not** visually studied in this pass. Treat the suggested uses as research leads, not endorsements of unseen designs. Access restrictions can change; do not assume an existing free account provides full flow or animation access.

| Source | Look for when the task calls for it | How to use it here |
| --- | --- | --- |
| [60fps.design](https://60fps.design) | Short interactions and motion references. | Inspect a specific clip, then identify what the motion explains. Recreate only the useful behavior with Compose, not the entire visual effect. |
| [Mobbin](https://mobbin.com) | Real app screens and flows. | Compare entry, action, feedback and recovery for a relevant chat or settings flow. Free and paid access differ. |
| [Refero](https://refero.design) | Screens, flows and UI patterns. | Find a reference for a named task rather than choosing an unrelated attractive screen. Verify whether the result is mobile or web. |
| [Appshots](https://appshots.design) | App screens and flow examples. | Look for complete states and transitions, not just the polished first screen. Some content requires access beyond the public page. |
| [Appllama](https://appllama.io) | iOS app flows and product examples. | Separate a transferable interaction from iOS-only controls and monetization tactics. |
| [ScreensDesign](https://screensdesign.com) | App recordings and flow references. | Inspect an actual recording before making a motion claim. Do not assume paid recordings or integrations are available. |
| [Appkittie](https://appkittie.com) | App-market and product research. | Secondary context, not a source of Android UI implementation rules. Revenue estimates do not prove a design is good. |

Account setup and paid access are outside this index. Do not add account emails, login links, credentials or private screenshots to the repository.

## Capture a useful reference

For each future UI task, add a small entry to its change description:

- Exact screen/clip URL, product, platform and date inspected.
- The task and the state shown, including an error or empty state when relevant.
- The specific decision worth studying, and why it helps OpenMinis-Max.
- What will not be copied: brand, assets, signature styling and platform-only behavior.
- The corresponding existing Compose component and verification plan.

If access is blocked, record the gap. Do not describe a gallery's marketing claims as an inspected flow. Prefer two relevant, understood references to a long list of unexplored links.

## First native visual pass, 1.27

Inspected the visible Lemonade chat-flow preview in [Mobbin's chatting collection](https://mobbin.com/search/apps/ios?content_type=flows&sort=popularity&filter=flowActions.Chatting+%26+Sending+Messages) and the actual [Voicenotes onboarding screens on Refero](https://refero.design/apps/search?app_id[id][]=315), 2026-11-30. These are collection/app URLs, not permanent links to an individual frame. Some additional flows are paid and were not inspected.

Useful decisions: make the next task visually clearer than the unavailable tasks; keep copy aligned to a common reading edge; put the work ahead of decoration. Applied as one grouped setup panel with a tinted current step, a start-aligned heading, and a direct Quick jump entry. The sheet now has explicit dismissal and a scrollable action list that yields to the keyboard. Existing theme colors, chat layout and glass choices remain. No assets, branding, avatars or paywall patterns were copied. The app still needs real-device feedback; gallery resemblance is not a quality test.

## UI renewal references (2026-12-01)
- Fabee, shopping list generation: https://60fps.design/community/fabee-ai-nutrition-coach-shopping-list-generation-interaction . Status: page text read, video not played. Not copied: any asset, brand, or card design.
- Kate Deyneka, mobile product demo: https://60fps.design/community/kate-deyneka-mobile-product-demo-animation . Status: page text read, X post not readable, video not played. Not copied: any asset or screen.
- 60fps liquid-glass shots: https://60fps.design/shots/filter/liquid-glass . Status: all 6 videos downloaded and sampled frame by frame on 2026-12-01 (see GLASS_REFERENCE_ANALYSIS.md).
- Apple App Store glass treatment: named by the owner as a benchmark in the prompt he sent. Status: not independently inspected by this agent; behaviour geometry only, no assets.
- x.com/maxinspo: not inspected, X blocks automated reads. Nothing is attributed to it; the owner can send screenshots or post links.
