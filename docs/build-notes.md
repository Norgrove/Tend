# Phase 1 build notes

What was built, what to look at, and what still needs the Pixel. Written 29 November 2026.

## Project

| Module | What's in it |
| --- | --- |
| `:core:rules` | Pure Kotlin: schedule, next up, wake ramp, comeback, week strip, nudges, and every line of copy (`Copy.kt`). 52 unit tests. |
| `:core:design` | `TendTheme`, the generated tokens, bundled fonts, grain, springs, haptics, icons and the core components. |
| `:core:data` | Room (`DayPattern`, `WakeRamp`, `Anchor`, `Activity`, `Profile`), the repository, Health Connect sleep reading, seed data, export and import. |
| `:app` | Navigation 3, Today, the options sheet, New habit, first-run setup, Settings, workers, notifications. Roborazzi screenshots in `app/screenshots/`. |
| `:baselineprofile` | The Baseline Profile generator and the startup and Today-scroll Macrobenchmarks. |

`:widget` isn't created yet: it arrives with the widgets in phase 2.

### Commands

- `./gradlew :core:rules:test` runs the rules tests
- `./gradlew :app:testDebugUnitTest` runs the Today, view-model and screenshot tests
- `./gradlew :app:recordRoborazziDebug` / `verifyRoborazziDebug` record or check the screenshots
- `./gradlew generateTendTokens` regenerates the tokens. It also runs on every build, so the code can't drift from `tokens.json`
- `./gradlew :app:installDebug` installs on the Pixel
- `./gradlew :app:generateBaselineProfile` generates the profile on the connected Pixel

## Versions

Checked on 29 November 2026. Where a newer stable release than the build plan's existed, I used it.

| Part | Plan | Used |
| --- | --- | --- |
| Kotlin | 2.2+ | 2.4.21 |
| Android Gradle Plugin | — | 9.5.3 (built-in Kotlin) |
| Gradle | — | 9.9.3 |
| Compose BOM | 2026.11.01 | 2026.11.01 |
| Material 3 | 1.5.0 | 1.5.0 |
| Navigation 3 | 1.2.0 | 1.2.2 |
| Room | — | 2.8.5 |
| Hilt | — | 2.60.1 |
| WorkManager | — | 2.12.0 |
| Health Connect | — | 1.1.0 |
| Roborazzi / Robolectric | — | 1.79.0 / 4.18.1 |

`compileSdk` is 37.1 and `targetSdk` is 37, with `minSdk` at 34. The build reads Maven Central through Google's mirror first, because the plain Maven Central host was unreliable from the build machine.

## Decisions to review

These follow the brief, but the brief left room, so please check them.

1. **Bedtime anchors come last.** Today orders by cue time. "Get into bed" has no clock time, so it sorts after 22:30, which puts Wind down before Read. That matches `TodayDark.png`. `Main.png` shows Read first.
2. **A good morning is up by the target plus 15 minutes, or earlier.** Waking earlier always counts, which is why "6:52 · lovely" works on an 8:00 day. Weekends allow an hour.
3. **The ramp only counts mornings since its last step.** After moving to 7:30, it needs five fresh home weekdays (about two weeks with three home days a week) before it can move again. With fewer than five days of data it holds: no guessing.
4. **The ramp is checked on Sunday from 20:00.** If the phone missed it, the next open catches up.
5. **Wind down never nudges.** Its 22:30 cue falls inside quiet hours (22:30–7:00), so by the rules it stays silent. Read has no clock time, so it doesn't nudge either. Only Gym and Pack nudge today.
6. **Pack for tomorrow is set to 19:30**, the typical time for "after dinner". The brief didn't give one. Lock-the-bike defaults to 8:30.
7. **The hero's second button.** Timed smallest versions get "10 min version". Tapping it cross-fades the cue to "Ten minutes. Still counts." and the next Done logs it as the smallest version. The other anchors get "Swap day", which opens the options sheet. `TodayDark.png` shows "Later" for Wind down, which the brief doesn't describe.
8. **Swap chips** are Tonight (when it isn't already an evening anchor), the next day it isn't scheduled, and Sunday. A swapped or rested row shows in the done style with a calendar or moon icon instead of a ring. Tapping it brings the anchor back.
9. **Rest days and swaps are part of the plan.** They don't fill a day, don't empty it, and don't count towards a comeback.
10. **Wake asides rotate by date**: "lovely", "right on plan", "a good start", "nice and easy". The last two are new and need your OK.
11. **Health Connect wake time** is the latest sleep session ending between 4:00 and 11:00. It's read when the app opens and hourly in the background, once you've granted background reading. After 11:00 a session counts as a nap.
12. **"Set your watch to 7:30"** shows for the week after a step until it's ticked. Its second line is "Four good mornings out of five", which explains the decision.
13. **The selected nav icon fills**, as the build plan says. The renders show the outline version.
14. **The capture button is hidden** until phase 2. A button that does nothing felt worse than a gap.
15. **New habits are named after the action** ("Go to the gym"), because the New habit screen has no name field. Existing anchors keep their names.
16. **Notification permission** is asked when you tap "Open Today" at the end of setup.

## Design gaps, built calmly (please review)

- **First-run setup:** Hello → your week (Home, Office or Weekend chips per day) → your anchors (the seed list, each opens New habit) → sleep (one line, then the Health Connect dialog, or "Not now") → "You're set." with the flower blooming. It uses the flow frame. There's no close button, because there's nothing to close back to on first run. Screenshots: `app/screenshots/FirstRun-*`.
- **Settings:** grouped lists for Your week, Anchors, Sleep, Notifications, Export and About. Export writes one JSON file; import replaces everything after a confirmation. Screenshots: `app/screenshots/Settings-*`.
- **Week and Projects:** the tab title on Today's baseline, plus "Coming soon: your weekly review" and "Coming soon: your bigger goals".
- **All done for today:** the hero becomes a quiet card with "Rest is part of the plan." and no button. Screenshots: `app/screenshots/AllDone-*`.
- **Editing an anchor:** the New habit screen, titled with the anchor's name and with "Save" as its button. Pausing an anchor and deleting one aren't in phase 1. Rugby's pause comes from the seed.

## Matching the renders

`app/screenshots/` has every screen in light, dark and 200% text, at the renders' 390×844 size. Main, the evening and the comeback match their renders to within a pixel or two at element edges. The differences that remain are deliberate or data-driven:

- **Row order and comeback content** follow the rules, not the renders' sample data. For example, the comeback render shows Monday and Tuesday filled, but by the rule a comeback needs two empty days, so the screenshot fixture leaves Tuesday and Wednesday empty.
- **Chips are 48dp apart** rather than 44, so every chip keeps a full touch target.
- **At 200% text** the hero's buttons stack, and the greeting drops "Good" when it would wrap, as the brief asks.
- **Young Serif line height:** in the test renderer, Compose won't shrink a line below the font's natural height, so single-line serif titles clamp themselves to the design's line box. On a device where Compose honours the line height, that clamp does nothing.

## Still needs the Pixel

These can't be checked from the build machine. They're the remaining items on the phase 1 "done when" list.

- Install and first-run setup on the phone, including the Health Connect dialog and its background-reading permission
- A wake time appearing after a night with the watch
- Nudges arriving at cue time, silently, and nothing buzzing on the watch overnight
- The feel of the springs and haptics, at full speed and with animations removed
- TalkBack: every row reads as one item with its state and action, plus a custom "Options" action for long press
- Predictive back on pushed screens. It shrinks towards 90% and fades, but the corner rounding to 28 isn't done yet
- Generating the Baseline Profile (`./gradlew :app:generateBaselineProfile`) and running the Macrobenchmarks

## The Done handover (added 30 November 2026)

Done used to swap the hero's content in place, so you couldn't see where the anchor went. It's now a handover, built from the prototype Jake approved (https://claude.ai/artifact/HdACQo4UqHZvNPpMM5MH2a):

1. **Tick.** The Done button gathers into a ring at the card's right edge and the tick draws in. For a beat the card reads "Done · 9:02 / Gym ✓".
2. **Drop.** The card folds into the anchor's row; the tick drops into the row's ring with one small bounce.
3. **Rise.** The next anchor lifts out of the list into the hero, its empty ring opening into the new Done button.

- How it's built: `today/Handover.kt`. Today keeps showing the earlier state while copies fly between the two measured layouts in an overlay; the real hero and row stay hidden until something lands on them. Springs are the motion scheme's (expressive only for the tick and its drop).
- Unticking a row above the hero runs the same in reverse. The last anchor folds in and "All done for today" rises up. Today's disc and the comeback answer when the card lands, not at the tap.
- Animations off: a plain cross-fade, as before.
- Haptics: unchanged, one Confirm per tap. The last-of-day second tick now comes 120ms after the landing.
- **New, for review:** today's disc has a thin arc that grows with each Done until the day fills. It isn't in the design system; it's two lines to remove if it doesn't earn its place.
- The build plan's Today table (`03-build-plan.md`) is updated here. The live build-plan artifact still has the old wording.
- Tests: `HandoverTest` steps the clock through Done, the last anchor and an untick, in light and dark, and keeps key frames in `app/screenshots/Handover-*`. Add `-Ptend.film` to write every frame to `app/build/film`.

## Phase 2: widgets and capture (30 November 2026)

What's new:

- **Capture.** The capture button is back on Today and Week. It grows into the capture sheet (a container transform), and the keyboard rises with it. Save thought puts a dot on the Week tab once. Closing without saving keeps the draft.
- **Week** lists the thoughts waiting for Sennight, newest first, with no counts (Jake's choice). Sorting them comes with Sennight in phase 3.
- **Thoughts** are a new Room record. Database version 2 has a tested migration from version 1, and the export format is now 2 (version 1 files still import).
- **Widgets** live in a new `:widget` module on Glance 1.2.0:
  - **Next up** (2×2, or 4×2 when stretched). Done works without opening the app: the button turns into the tick at once, the Done saves via WIDGET, then the widget moves on. Once today is done, it shows tomorrow's first anchor with no button.
  - **Capture stack** (2×2). Tapping the blank top card opens a small capture window with the keyboard up. Saved thoughts show only as up to two cards of depth behind it.
  - **This week** (4×2). The seven circles, the heart on comeback days, and the same progress arc as Today (Jake's choice). There's no "Sennight Sunday" line until phase 3 (Jake's choice). Tapping it opens Tend.
- **Keeping widgets current.** The widgets follow the data whenever anything changes, and a scheduled refresh runs at each anchor's time and just after midnight. Nothing polls. On Android 15 and up, the widget picker shows real previews.

Decisions to review:

1. **The widget line is shorter than the hero's**: "10 minutes counts", as in `HomeScreen.png`. In the small Next up widget it stays on one line, with an ellipsis if it's long, so it never runs under Done. The full line is on Today and read by TalkBack.
2. **Glance can only use system fonts**, so widget text uses small layouts that load Tend's bundled Young Serif and Figtree.
3. **This week opens Today**, as its README says. The build plan says Week, but in phase 2 Week only lists thoughts.
4. **Widget backgrounds and circles are shape drawables**, so they stay round even where outline clipping isn't available.
5. **Haptics are unchanged.** Widgets add none beyond the launcher's, as the build plan says. Saving in the capture window is a Confirm.

### Revised after Jake's first look

- **The capture stack now reads as a stack of cards.** Two cards always peek out behind the top one, stepping back in tone (light: white, then pale green, then green; dark: three greens, each card with a fine edge so it shows on a dark wallpaper). Because there are always two, the stack never hints at how many thoughts are waiting. This replaces "up to two cards, by how many are saved". The top card has a cursor before "New thought", so it reads as a place to write.
- **The capture window is the stack, enlarged.** You write on the top card. On save, "Saved. It's in the app for your Sennight." shows, then your card sinks into the stack and a fresh blank card drops on top before the window closes.
- **Thoughts can be edited and cleared before Sennight.** Tap a thought on Week to edit it in the same card, or tap Clear. Clearing shows "Cleared" with Undo. A cleared thought is marked, not deleted, like everything else in Tend.
- **The card lifts off the widget (0.2.4).** Tapping the capture stack lifts its top card from where it sits on the home screen into the editor, as the keyboard rises. Saving carries the thought back to the widget, tucks it under the stack and drops a fresh card on top. Closing without saving puts the card back. This needs the launcher to say where the widget was tapped, so the stack uses its own tap layer with a mutable PendingIntent: Glance's clicks are immutable and lose that position. Without it, the stack rises into place under the editor instead, then steps down on save, and the keyboard goes before the window fades.
- **Widget text in Tend's fonts (0.2.7).** Launchers inflate widget layouts in a restricted context that ignores an app's own fonts, so on the phone every widget showed the system sans. Widget text is now drawn in Young Serif and Figtree into a small image, sized to the room it has, tinted day or night by the launcher, and following the phone's text size. Screenshot tests couldn't catch this, since they render with the app's own fonts.
- **This week can be one row (0.2.7).** One row tall it shows just the circles; taller, "This week" and the flower sit above them. On Next up's wide layout the words stop short of Done, so a long title wraps instead of running under the button.
- **Widgets fitted to every size (0.2.8).** A review sheet (`./gradlew :widget:testDebugUnitTest -Ptend.crit`, written to `widget/build/crit`) renders each widget at every Pixel size, with its hardest real content, light and dark, at 100% and 200% text. From it:
  - Next up fits its words to its real size (Exact, not two buckets). The title steps down the type scale (32, 28, 24) rather than breaking a word or cutting off; the label's time is always kept, with its dot staying on the first line when it wraps; the supporting line goes first when space runs out. Words always sit at the top; Done goes across the bottom when narrow, or bottom right from 260dp, with the words wrapping short of it if they'd meet.
  - This week's circles size to the room, with air between them, up to 44dp when there's height. "This week" and the flower sit at the top. By night the card is a deep green (#16221C) instead of the near-black lowest surface, which read as a hole on the home screen.
  - The capture stack's placeholder can wrap to two lines at large text sizes.
- **Swipe to clear.** Swipe a thought towards the left: a quiet "Clear" shows behind it (the soft secondary colour, never red), one light tick marks the point of no return, and the row closes up before the thought is cleared, with Undo. TalkBack gets a "Clear" action on each thought.

Still needs the Pixel:

- Placing each widget, and resizing Next up to 4×2
- Done from the widget
- Capture from the widget, with the keyboard coming up, and whether the launcher passes the widget's position (the lift) or not (the fallback)
- Widget previews in the picker
- Widgets moving on at an anchor's time and at midnight

Tests: `WidgetStatesTest`, `WidgetScreenshotTest` (each widget rendered as a launcher would, in light and dark, kept in `widget/screenshots/`), `CaptureTest` (the button growing into the sheet, then the Week dot), `MigrationTest`, and new copy tests.

## Phase 3: Week and Sennight (1 December 2026)

Jake's answers before starting: phase 2 merged first (PR #3); in phase 3 a thought can be given a day, made upkeep, kept for next week, or cleared (project and season options join in phase 4); the Sunday notification comes at 17:00.

What's built:

- **Rules (`:core:rules`, tests first):** `Upkeep` (due = last done + interval, shows a week ahead, never overdue: "Due now"), `LooseEnds` and `Refs` (ticks for things that aren't anchors), `Sennight` (the week's kind summary with no zeros, packing for next week's office days, the anchors whose days are worth choosing, the wake time and why, and the "Week sorted" line). Anchors can have days chosen for one week (`weekDays`), and `Schedule` honours them.
- **Data (Room v3, tested migration, backup format 3):** `UpkeepItem`, `LooseEndItem`, `CheckIn`, `AnchorWeek`. The migration adds the haircut (every 6 weeks, booked ahead). Manscaping was added too until Jake took it out (Room v5 puts it away; new installs never get it).
- **Week tab (Week.png):** the dates, the warm Sennight card ("Start early" before Sunday, "Start" on Sunday, "Week sorted" with the summary once done), Your routine (wake up, anchors, upkeep, resting anchors last) with Add for a habit or upkeep, and thoughts waiting.
- **Upkeep editor:** what, how often, last done (or "Not sure"), booked ahead. Existing upkeep can be put away (kept in history, no longer shown).
- **Sennight (Sennight-0 to 7):** the opening with the week's facts, how it felt, what helped, packing, upkeep and loose ends, next week (each anchor's days, the wake time with its reason, ±15 minutes), and Week sorted with "Talk it through with Claude" (the share sheet; nothing leaves the phone unless Jake shares it). Finishing saves the check-in, next week's days and the wake time, and counts this Sunday's ramp check as done.
- **Today:** loose ends given today, and upkeep that's due (ticked by hand; booked upkeep arrives as a loose end on the day it's booked for). Ticking a booked haircut resets the haircut's clock.
- **Sunday notification:** 17:00, silent, its own channel, skipped once Sennight is done; tapping it opens Sennight.

### Design gaps, built calmly (please review)

- **Sorting thoughts** has no render. It opens from "N thoughts to sort" in Upkeep and loose ends: each thought as a card with Give it a day (then next week's days), Make it upkeep (then how often), Keep for next week, and Clear.
- **Booking upkeep:** Book opens next week's days inline; the chosen day becomes a loose end on Today. The button then reads "Booked".
- **Upkeep with no last-done date** (the haircut, since Tend wasn't told) counts as due now, so it shows in Sennight to book. Set a real date in the upkeep editor if you'd rather.
- **Next week lists every anchor with chosen days,** so Pack for tomorrow appears under Gym. The render shows only Gym. Tell me if Pack for tomorrow should follow the office days instead.
- **The SennightStep README** describes a sheet with tertiary progress; the renders show a full-screen flow with green progress. I followed the renders.
- **Week sorted on the Week card** shows the saved summary; the card loses its button until next week.

Still needs the Pixel: the Sunday notification arriving silently at 17:00 (and on the watch), the share sheet to the Claude app, and two real Sennights (the phase 3 gate).

## Phase 4: Projects and seasons (1 December 2026)

Started at Jake's word straight after phase 3 ("get phase 4 done too"), so the phase 3 gate (two Sennights) and this one are lived with together. Nothing is seeded: Learn to drive, the sabbatical and the extension build are told to Tend through project setup and the season editor, as the architecture says.

What's built:

- **Rules (tests first):** `Projects` (targets that follow a pinned season, "By April" labels, "Roughly when by?" choices including "during my sabbatical", one-or-two on the go, the third-project prompt, waiting with a nudge date, the monthly resting check-in, steps given a day), `Seasons` (time off turns office days into home days and holds the wake time; away pauses anchors; busy puts the smallest version first; "starts in about 8 weeks" for Sennight), and `Timeline` (months from now to the last thing, 4 to 12, bars as shares of the axis).
- **Data (Room v4, tested migration, backup format 4):** `Project`, `Step`, `Season`.
- **Projects tab (ProjectsTab.png):** "N on the go", active and waiting cards with the next step, Up next (and resting), Ahead (the seasons on a timeline, then each season to edit), Done. With nothing yet: a calm card to start one.
- **Project screen (Project-0/1, ProjectWaiting):** target, name and why; the one next step with Done and Waiting on it; waiting shows what it's on, since when, It's arrived and Nudge; the shape of it (the project's stretch, done so far in dark green, then the seasons alongside); Done so far; If it gets hard. The menu rests, starts, puts in Up next, or marks finished. With no next step, "What's next?" asks for one.
- **Project setup (ProjectSetup-0 to 4):** what, roughly when, the best bit, what might get in the way (each with a ready if-then plan), the first step, then the plan (editable). Starting a third shows the kind prompt: keep it in Up next, or start it anyway.
- **Season editor:** what, kind (time off, busy, away, fresh start), from and until, settled or maybe.
- **The cascade:** Sennight's project step (Sennight-5) gives the next step a day or marks it already done; on that day it shows on Today (tick it there) and in Week's new "Planned this week". Resting projects get a monthly "Pick it back up". "Anything coming up?" mentions seasons starting soon, asks "Still on for…?" monthly for maybes, and adds a season. Sorting a thought can now make it a project (in Up next) or a season.

### Design gaps, built calmly (please review)

- **A first-step screen** was added to setup (the renders show the first step on the plan without asking for it).
- **Obstacles are generic** ("Finding the time", "Booking things feels like a faff", "Losing steam", "Something else", plus "The <busy season> takes over"). The render's project-specific ones ("Nerves about getting behind the wheel") need a template or AI (phase 5).
- **The shape of it** draws the project as one lane, from when it started to its target. The render groups steps into lanes ("Admin", "Course and test"); steps here have no groups or dates yet.
- **Seasons are listed under the Ahead timeline** to edit them; the render shows only the timeline.
- **ProjectResting.png** reads as a Sennight step for a project with booked dates and "Still on for April?". Here, resting projects get "Pick it back up" in the project step, and maybe seasons get "Still on for…?" in "Anything coming up?".
- **A busy season skips "What helped?"** in Sennight, so it asks for less. Away weeks don't yet skip Sennight.
- **Tapping a step on Today** ticks it; it doesn't open the project yet.

## Phase 5: Claude, optional (1 December 2026)

Off by default. Tend works fully with it off, and nothing changes on screen until a key is saved and the switch is on.

- **`:core:ai`** uses the official Anthropic Java SDK (`com.anthropic:anthropic-java` 3.15.0, newer than any version in the docs). Calls go straight from the phone to the Claude API; this is the only network use, so the app now has the INTERNET permission.
- **The key** is entered in Settings → Claude (a hidden field), encrypted with a key held in the Android Keystore, never exported (backup format 5 leaves it out), never shown again. Remove deletes it.
- **Models, as the architecture names them:** Claude Haiku 5.5 for sorting suggestions and rechecks, Claude Sonnet 5.5 for project drafts and the Sennight reflection. Sonnet calls opt into server-side refusal fallbacks (`fallbacks: "default"`), so a declined request is retried on a suitable model.
- **The context pack** (week pattern, wake target, seasons ahead, projects on the go, notes about you) goes with every call, and Settings → Claude → What Claude sees shows it exactly. It never includes the activity log, wake times or thoughts beyond the one in hand. Every prompt carries the language guide.
- **Spend:** each reply's tokens and searches are priced and kept by month; Settings shows "about $0.12 this month". A monthly limit ($1, $2 by default, or $5) stops calls before they happen once reached. Set a limit in the Claude Console too.
- **Sorting suggestions (Sennight):** opening Sort your thoughts asks Claude once; each card shows "Claude suggests: Wednesday · Before Wednesday's game" with Use it, which does exactly what tapping that choice would.
- **Project drafts (setup):** "Ideas from Claude" on the obstacles step and "Draft the steps with Claude" on the first-step screen. Claude searches the web and returns 4 to 10 steps, each with its source and the day it was checked, plus obstacles specific to the project with if-then plans. The review screen is the only place the whole plan is visible: untick any; Start saves the kept ones, in order, with their sources.
- **Sennight reflection:** "A thought from Claude" on Week sorted: one observation, one gentle suggestion. Kept with the week's check-in only if you tap Keep it.
- **Rechecking facts:** a step with a source always shows "gov.uk · checked 3 Dec". Over a month old, with Claude on, "Look again" asks Claude to check; "Use this" or "Mark as checked today" saves it.
- **Room v6** (tested migration): notes about you, a step's source and checked date, the kept reflection, and monthly usage.
- **Release build:** R8 keeps the SDK and Jackson (`core/ai/consumer-rules.pro`); the release APK builds.

Tested without the network: the jobs against a fake Claude (parsing, limits, usage), and the real SDK against a local stand-in server (the request body, schema, web search, fallbacks header, refusal, a wrong key). **Not yet tried against the real API**: that needs your key on the phone.

### Please review

- **The Claude settings screen** has no render: a short line on what Claude does, the switch, the key, the monthly limit, notes about you, and what Claude sees.
- **Two lines explain rather than comfort:** "From the Claude Console. Set a monthly spend limit there too." and "Claude rests once this month's use reaches it. Expect about 40 cents." They seemed worth keeping, since money is involved.
- **Suggestions are asked for when sorting opens,** not as each thought is saved, so it's one call per Sennight.

## Tests

- `:core:rules`: 52 tests covering the wake ramp (good week steps once, mixed week holds, never past 6:30, office days fixed, no guessing), next up, comeback, week strip, nudges and quiet hours, and copy (including a check for banned words).
- `:core:data`: export and import round-trip through a fresh database; the latest wake time wins.
- `:app`: the Today builder against the renders' states, seven fast taps on one row (all logged in order, the screen settles right), and 24 screenshot checks.
