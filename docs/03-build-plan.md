# Tend — build plan

Live version: https://claude.ai/artifact/9Aw3a6DBQHdcfARtgPdA5b (29 November 2026)

## Summary

Tend is a native Android app, built in five phases, each one usable on its own. It's written in Kotlin with Jetpack Compose and Material 3 Expressive, and styled with the Tend design system. Motion is spring-based throughout and haptics are deliberate.

The bar: it should feel like a calm, well-made 2026 app. Every tap answers with motion and touch, nothing jumps, and nothing shouts. The Tend design system (`../design-system/`) is the source of truth for style; this plan adds how things move and respond.

1. **The core loop:** Today, anchors, Done, wake time from Health Connect, the wake ramp.
2. **Widgets and capture:** Next up, This week, and the capture stack.
3. **Week and Sennight:** the routine, upkeep, the weekly review, the comeback.
4. **Projects and seasons:** projects, steps, waiting and resting states, seasons.
5. **AI, last and optional:** sorting captures, drafting project steps, the Sennight reflection.

## Stack and project setup

The app is Compose-only, targets Android 17 (API 37), and uses the current stable libraries. Android 17 put the View toolkit and View-based Jetpack libraries into maintenance mode, so there's no reason to touch them.

| Part | Choice | Notes |
| --- | --- | --- |
| Language | Kotlin 2.2 or newer | Coroutines and Flow throughout |
| UI | Compose BOM 2026.11.01 | Needs Kotlin 2.2 and compileSdk 37.1 |
| Components | Material 3 1.5.0 | Stable in that release, with the newer expressive components |
| Theme | `MaterialExpressiveTheme`, with Tend's motion scheme | Tend colours, type and shapes plugged in. App-wide motion is `MotionScheme.standard()`; expressive springs only for the three moments in Motion system |
| Navigation | Navigation 3, 1.2.0 | Stable September 2026, with better predictive back |
| Database | Room | The local source of truth |
| Background work | WorkManager, plus exact alarms only where needed | Daily rules, due dates, Sennight prep |
| Widgets | Glance 1.2 | Stable August 2026 |
| Health | Health Connect client, read sleep only | Wake time and regularity |
| Dependency injection | Hilt | |
| Tests | JUnit for rules, Roborazzi screenshot tests, Compose UI tests | |

- **minSdk 34.** It's a personal app on a current Pixel, and Health Connect is built into Android 14 and up.
- **Modules:** `:app`, `:core:design` (theme, tokens, components), `:core:data` (Room, repositories), `:core:rules` (pure Kotlin, no Android, fully unit tested), `:widget`. AI arrives later as `:core:ai`.
- **Tokens become code:** a small Gradle task generates `TendColors.kt`, `TendType.kt`, `TendShapes.kt` and `TendSpacing.kt` from `design-system/tokens.json`, so the build and the design system can't drift apart.
- Check the versions above against the latest stable releases when you start; they were current on 29 November 2026.

## Styling

Tend follows Material 3 Expressive in structure and behaviour, but with its own palette, type and texture. The design system's README and `tokens.json` are the rules. This section is how they map onto Compose.

| Area | How it's built |
| --- | --- |
| Colour | A fixed Tend colour scheme, light and dark, generated from the tokens. Wallpaper-based dynamic colour is off, because the greens and the warm tertiary carry meaning. Dark mode follows the system. |
| Type | Young Serif for display and headlines, Figtree for everything else, both bundled in `res/font` so they work offline. Seven sizes only: 36, 32, 28, 24, 16, 14, 12. Respect the user's font scale up to 200%, and test at that size. |
| Shape | M3 corner tokens, each with one job. Buttons use Material 3's pressed shapes, so corners tighten slightly on press. |
| Spacing | Generated constants: 8 within a group, 16 between cards, 32 between sections, 24 top, 16 screen margin, 88 clearance under the capture button. |
| Surfaces | Tonal, not shadowed. Shadows only on the capture button and sheets. To-do rows are white with an outline. Done rows sit on `surface-container-highest` with no outline. |
| Grain | One static noise texture, drawn once as a tiled shader over the background at 3.5% opacity (3% in dark). It never animates and never sits on top of text. |
| Edge to edge | Draw behind the status and navigation bars, with insets handled per screen. The nav bar colour continues under the gesture area. |
| Icons | Rounded, 1.8 stroke to match the screens. The selected nav icon swaps to a filled version with a cross-fade. |
| Large screens | Android 17 removes the opt-out for orientation limits on large screens. So content caps at 560dp wide and centres, rather than stretching. |

Polish rules that apply everywhere:

- Young Serif headings at 28 and up are pulled in 1dp so their capitals line up with Figtree text.
- Numbers that change (times, counts) use Figtree's tabular figures, so they don't jitter while animating.
- No text truncation in the core flows. Long text wraps.

## Motion system

All motion is springs from Material's motion scheme, never hand-tuned durations. The app runs on the calm `MotionScheme.standard()`. The bouncier expressive springs are kept for three moments only: ticking something done, the comeback, and finishing Sennight. Material splits springs into spatial ones (position, size, shape) and effects ones (colour, opacity), and Tend uses them the same way.

| What moves | Spec | Feel |
| --- | --- | --- |
| Colour, opacity, fills | `defaultEffectsSpec` | No bounce, settles quickly |
| Small things: ticks, chips, discs | `fastSpatialSpec` | Snappy, tiny overshoot |
| Cards, rows, sheets | `defaultSpatialSpec` | Settled |
| Screen-sized moves | `slowSpatialSpec` | Unhurried |
| Done, comeback, Week sorted | Expressive `fastSpatialSpec` | One visible bounce, then still |

**Rules**

- **Everything can be interrupted.** Springs carry their speed, so tapping Done twice quickly reverses smoothly instead of restarting.
- **Enter slower than exit.** Things arrive with a fade and an 8dp rise. They leave with a quicker fade and no movement.
- **Lists stagger by 30ms**, for the first five items only, and only the first time a screen opens in a session.
- **Nothing moves on its own.** No idle loops, pulsing or shimmer. Motion only ever answers something you did, or a moment like a comeback.
- **Smooth at 120Hz.** Animate through `graphicsLayer` and lambdas so frames don't recompose. A Macrobenchmark checks that Today stays smooth.

**Navigation**

- **Switching tabs** cross-fades with a 2% scale, so it feels like the same app changing view, not a page sliding away.
- **Opening a project** uses a shared element: the step row on Today grows into the project's Next step card (Navigation 3 inside a `SharedTransitionLayout`). Back reverses it.
- **Predictive back** on every pushed screen and sheet. As you swipe, the screen shrinks to about 90%, its corners round to 28, and the screen behind brightens. Let go to complete it, or cancel and it springs back.
- **Sheets** rise with `defaultSpatialSpec` and follow your finger when dragged.

**Reduced motion:** when the system's remove-animations setting is on, every spatial move becomes a cross-fade, and the comeback and Week sorted moments become a still image. Haptics stay.

## Micro-interactions, screen by screen

Each interaction pairs one motion with at most one haptic. Celebration is small and quick, and it comes from the thing you just did, not from confetti.

**Today**

| Moment | Motion | Haptic |
| --- | --- | --- |
| Tick a row done | The ring fills from the centre with one expressive bounce, then the tick draws itself in. The row fades from white to the soft grey and its outline fades out. | Confirm |
| Untick | The same in reverse, at effects speed, with no bounce. | Toggle off |
| Done on the hero | The button's corners tighten on press, then it gathers into a ring at the card's right edge (one expressive bounce) and the tick draws in; the cue and second button step back and the label reads "Done · 9:02". After a short beat the card folds down into the anchor's row and the tick drops into the row's ring, landing with one small bounce. At the same time the next anchor's row lifts out of the list into the hero, and its empty ring opens out into the new Done button. Unticking a row above the hero plays it in reverse. Today's disc grows an arc for each Done until the day fills. | Confirm |
| Last anchor of the day | When the tick lands, today's disc in the week strip fills and gives one small pop (1.0 → 1.1 → 1.0), and "All done for today" rises into the hero. | A second, softer tick 120ms after the landing |
| Ten-minute version | The cue cross-fades to "Ten minutes. Still counts." Nothing else moves. | Light tick |
| Long-press a row | The row eases down to 98%, then the options sheet rises from the bottom. | Long press |
| Comeback | The orange card opens to full height, and the flower's petals bloom one after another, 40ms apart. Today's disc becomes the heart. It fades away the next time you open the app. | Confirm, then a soft double tick |

**Capture**

| Moment | Motion | Haptic |
| --- | --- | --- |
| Tap the capture button | The button grows into the capture sheet (a container transform), and the keyboard rises in step with it. | None |
| Save a thought | The sheet closes, and a small dot appears once on the Week tab, showing where the thought went. | Confirm |
| Close without saving | The sheet falls back into the button. If you'd typed anything, it's kept as a draft. | None |

**Navigation bar**

| Moment | Motion | Haptic |
| --- | --- | --- |
| Switch tab | The indicator pill stretches across to the new tab, the icon cross-fades to its filled version, and the label goes semibold. | None |

**Week and Sennight**

| Moment | Motion | Haptic |
| --- | --- | --- |
| Next step | The content slides 24dp sideways with a fade, and the next progress segment fills. Back reverses both. | Segment tick |
| Pick a mood or option | The card eases to 97% on press, fills, and a tick appears. | Toggle on |
| Packing checkbox | The box fills and the tick draws in. | Toggle on / off |
| Wake-time stepper | The time rolls like a slot, one digit at a time. Holding a button repeats, getting faster. At the earliest or latest allowed time, it gives a small shake. | Segment tick each step; Reject at the limit |
| Week sorted | The flower blooms, the title rises in, and the summary fades in line by line. | Confirm |

**Thoughts (phase 6)**

| Moment | Motion | Haptic |
| --- | --- | --- |
| Tap a card | The card grows into the opened thought (a container transform). | None |
| Keep in Sennight | The card shrinks towards the Projects tab, like the dot after saving a thought. | Confirm |
| Let go | The card fades and the grid closes up on a spring, with Undo. | Light tick |
| Search by colour | The grid reflows to the matching cards on a spring. | None |

**Projects**

| Moment | Motion | Haptic |
| --- | --- | --- |
| Open a project from Today | The step row grows into the project's Next step card (a shared element). | None |
| Step done | Tick, then the step slides up and away and the next one rises in. "Done so far" opens with the new row. | Confirm |
| Waiting on it | The card fades from green to the quiet waiting grey, and the hourglass turns over once. | Light tick |
| Start a third project | A gentle sheet asks whether to rest one first. It never blocks. | None |
| Start project | The setup's first-step card shrinks into its place on the Projects tab. | Confirm |

## Haptics and sound

Tend is silent and touch-led. Haptics use Compose's built-in feedback types, which follow the system's haptics setting automatically. No custom vibration patterns, and no sound anywhere (there's a light sleeper at home).

| Tend moment | Feedback type | Used for |
| --- | --- | --- |
| Confirm | `HapticFeedbackType.Confirm` | Done, saving a thought, finishing a step or Sennight |
| Toggle on / off | `ToggleOn` / `ToggleOff` | Choices, checkboxes, unticking |
| Segment tick | `SegmentTick` | Sennight steps, the wake-time stepper |
| Reject | `Reject` | Hitting a limit, like the earliest wake time |
| Long press | `LongPress` | Opening a row's options |
| Light tick | `ContextClick` | Small confirmations, like the ten-minute version or waiting on |

- **At most one haptic per tap.** The only exceptions are the last anchor of the day and the comeback, which get a soft second tick.
- **Notifications** use one channel per kind (nudges, Sennight, project nudges). All have no sound, a single soft vibration, and quiet hours from 22:30 to 7:00. Check on the Pixel Watch that nothing buzzes overnight.
- **No haptics from widgets** beyond what the launcher gives by default.

## Widgets and watch

Three Glance widgets carry most of the day-to-day use. Widgets can't run custom animation, so they feel quick by updating instantly and leaving the transitions to the launcher.

| Widget | Sizes | Behaviour |
| --- | --- | --- |
| Next up | 2×2, 4×2 (responsive) | Shows the next anchor with a Done button. Tapping Done shows the tick immediately, saves in the background, then the widget moves on to the next anchor. |
| Capture stack | 2×2 | The top card is always empty. Tapping it opens a small capture window with the keyboard up, since widgets can't take text. Saving refreshes the stack, and up to two cards show behind as depth. |
| This week | 4×2 | The week strip, with the heart on comeback days, and when Sennight is. Tapping opens Week. |

- **Look:** Tend colours, not wallpaper colours. The corner radius follows the launcher's widget radius, and there's a full dark version.
- **Previews:** use Glance's generated previews, so the widget picker shows the real next anchor.
- **Updates:** whenever the data changes, at midnight, and when an anchor's time arrives. No polling.

**Watch:** v1 builds nothing for the watch. The alarm is the Pixel Watch 4's own Smart Wake, and Tend reads wake time from Health Connect. A watch widget could come later through Glance Wear, but it's still in alpha, so it's out of scope for now.

## Phases

Each phase ends with a gate: you live with it before the next one starts.

1. **The core loop** → gate: use it daily for two weeks
2. **Widgets and capture** → gate: use it daily for two weeks
3. **Week and Sennight** → gate: two Sennights done
4. **Projects and seasons** → gate: the driving project running in it
5. **AI, optional**
6. **Visual thoughts** → gate: a month of keeping things, with Tend still feeling light

**Phase 1: The core loop** (detailed brief: `04-phase-1-brief.md`)

- [ ] Project setup: modules, version catalogue, Compose BOM, Hilt, the tokens-to-Kotlin Gradle task
- [ ] `TendTheme`: colour schemes, type, shapes, spacing, grain, motion scheme
- [ ] Core components: the hero card, anchor rows (to-do and done), the week strip, the nav bar, the capture button, section headings, grouped lists
- [ ] Room: week pattern, anchors, activity log
- [ ] First-run setup: week pattern, the first anchors, Health Connect permission
- [ ] Today, with all its micro-interactions, the long-press sheet and the comeback
- [ ] The rules engine: next up, the wake ramp, the comeback, nudges
- [ ] Reading wake time from Health Connect
- [ ] Settings: week pattern, sleep access, export

*Done when:* Today can be used from morning to night for a week without touching code, and it passes the quality bar.

**Phase 2: Widgets and capture**

- [ ] The capture sheet and thoughts in Room
- [ ] The Next up, Capture stack and This week widgets, with generated previews

*Done when:* most days can be run from the home screen.

**Phase 3: Week and Sennight**

- [ ] The Week tab: the Sennight card, your routine, new habit
- [ ] Upkeep: intervals, due windows, ticking off
- [ ] Sennight: all steps, including sorting thoughts, packing, next week and the wake time
- [ ] Sunday notification

*Done when:* two real Sennights are done, with the plans landing on Today.

**Phase 4: Projects and seasons**

- [ ] Projects tab, project setup, the project screen, waiting and resting states
- [ ] Seasons: added in setup and in Sennight, pinned to projects, shown on the timeline
- [ ] Steps cascading: given a day in Sennight, shown on Today
- [ ] The two-project limit and its prompt

*Done when:* the driving project is running in Tend.

**Phase 5: AI, optional**

- [ ] `:core:ai`: the API key in encrypted storage, a context pack readable in Settings, a spend limit
- [ ] Sorting suggestions for thoughts in Sennight, then project drafts with sources, then the Sennight reflection

*Done when:* AI saves typing, and switching it off loses nothing.

**Phase 6: Visual thoughts** (detailed brief: `05-phase-6-brief.md`)

- [ ] Photos and links in a thought: share to Tend, and Add photo in the capture sheet
- [ ] Keep in Sennight, and "Keep for next week" renamed "Next week"
- [ ] Thoughts under Projects, the Thoughts grid with search by words and colour, and a thought opened
- [ ] Kept thoughts on their project, and one thing coming back in Sennight now and then
- [ ] Export as a zip with the photos; phone-to-phone transfer includes them

*Done when:* keeping something takes one tap in Sennight, and Today and Week look exactly as they did.

## Quality bar

A phase is only done when it passes all of these.

- **Accessibility:** every control has a TalkBack label that says its state ("Gym, 12:30, not done. Double tap to mark done"). Touch targets are 48dp or more. Colour is never the only signal, so done always has a tick. Everything works at 200% font size and with animations removed.
- **Contrast:** the token pairs are audited to WCAG AA, grain included. Anything new gets checked the same way.
- **Performance:** a Baseline Profile ships for startup and Today. Macrobenchmark tests check that the app opens quickly and Today scrolls without dropped frames on the Pixel.
- **Rules engine tests:** plain unit tests cover the wake ramp (good weeks, bad weeks, office days, time-off seasons), upkeep due dates, comeback detection, and the two-project limit.
- **Screenshot tests:** Roborazzi captures every screen in light, dark and 200% text, and each one is compared by eye against `../screens/renders/` before it's accepted.
- **Data:** Room migrations are tested. Export and import of a single file round-trips cleanly.
- **Privacy:** no analytics and no network calls, except the optional AI in phase 5.

## Sources

- What's new in the Jetpack Compose November '26 release — https://developer.android.com/blog/posts/jetpack-compose-november-2026-release
- Android 17 is here — https://android-developers.googleblog.com/2026/06/Android-17.html
- The first beta of Android 17 — https://android-developers.googleblog.com/2026/02/the-first-beta-of-android-17.html
- Navigation 3 releases — https://developer.android.com/jetpack/androidx/releases/navigation3
- Navigation with shared elements — https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation
- Glance releases — https://developer.android.com/jetpack/androidx/releases/glance
- Glance Wear releases — https://developer.android.com/jetpack/androidx/releases/glance-wear
- Androidify: delightful UI with Compose — https://android-developers.googleblog.com/2025/05/androidify-building-delightful-ui-with-compose.html
- How Gratitude's widgets boosted retention — https://android-developers.googleblog.com/2026/05/how-gratitude-widgets-boosted-user-retention-25-percent.html
