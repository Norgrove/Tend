# Phase 1 brief: the core loop

The first build: Today, anchors, Done, wake time from Health Connect and the wake ramp, plus the minimum setup and settings around them. When this phase is done, Jake can run his day from Today for a week without touching code.

## In scope

- Project setup, `TendTheme`, the tokens-to-Kotlin task and core components (see `03-build-plan.md`)
- Today: the three states in `../screens/renders/` — `Main.png` (morning), `TodayDark.png` (evening, dark), `Comeback.png`
- The long-press options sheet: `AnchorSheet.png`
- New habit: `Setup.png` (also used during first-run setup)
- First-run setup (not designed yet — see Design gaps)
- Settings (not designed yet — see Design gaps)
- Room: week pattern, anchors, activity log
- Rules engine in `:core:rules`: next up, wake ramp, comeback, nudges
- Health Connect: read sleep sessions to get wake time
- Notifications: one channel for nudges

## Out of scope

Widgets, the capture sheet and thoughts (phase 2). The Week tab, Sennight and upkeep (phase 3). Projects and seasons (phase 4). AI (phase 5). The nav bar shows all three tabs from day one; Week and Projects show a calm placeholder until their phase.

The driving row on Today ("Driving · Check you have a provisional licence") belongs to phase 4. Leave it out for now.

## Seed data: Jake's real week

Put this in as the default during first-run setup, all editable.

**Week pattern**

| Day | Type | Wake target | Notes |
| --- | --- | --- | --- |
| Mon | Home | Ramp (starts 8:00) | |
| Tue | Office | 6:30 | Cycles in, about an hour each way |
| Wed | Office | 6:30 | Cycles in |
| Thu | Home | Ramp | |
| Fri | Home | Ramp | |
| Sat, Sun | Weekend | Within an hour of the home-day target | |

**Anchors**

| Anchor | Cue ("When I…") | Days | Smallest version | State |
| --- | --- | --- | --- | --- |
| Gym | finish lunch | Mon, Thu, Fri | 10 minutes | Active |
| Read | get into bed | Every day | One page | Active |
| Wind down | it's 22:30 | Every day | Phone away | Active |
| Pack for tomorrow | finish dinner | Mon, Tue | Just the cycling kit | Active |
| Touch rugby | (Wednesday evening) | Wed | — | Paused until January 2027 |

"Woke up" is not an anchor. It's a row filled in from Health Connect each morning.

## Data (Room)

Sketches; adjust as needed, but keep the names.

```kotlin
@Entity data class DayPattern(@PrimaryKey val weekday: Int, val type: DayType, val fixedWake: LocalTime?) // OFFICE, HOME, WEEKEND
@Entity data class WakeRamp(@PrimaryKey val id: Int = 0, val homeTarget: LocalTime, val goal: LocalTime = LocalTime.of(6, 30), val lastStepped: LocalDate?)
@Entity data class Anchor(@PrimaryKey val id: Long, val name: String, val cue: String, val cueTime: LocalTime?, val days: Set<DayOfWeek>, val smallest: String, val pausedUntil: LocalDate?, val sortOrder: Int)
@Entity data class Activity(@PrimaryKey val id: Long, val anchorId: Long?, val kind: ActivityKind, val at: Instant, val via: Via, val smallest: Boolean)
// ActivityKind: DONE, UNDONE, WOKE, REST_DAY, SWAPPED. Via: APP, WIDGET, HEALTH, NOTIFICATION
```

Never delete Activity rows. Unticking writes UNDONE and the screen shows the latest state.

## Rules (`:core:rules`, pure Kotlin, fully unit tested)

**Next up.** The hero shows the first anchor scheduled today that's not done, not rested and not swapped, in cue-time order. Before an anchor's time it says "Next up · 12:30"; for bedtime anchors it says "Next up · tonight". When everything's done, the hero shows a quiet "All done for today" with no button.

**Wake time.** Each morning, read the most recent sleep session from Health Connect that ended after 4:00. Its end time becomes "Woke up 6:52" (an Activity of kind WOKE). If there's no data by 11:00, the row just doesn't appear. No guessing.

**Good morning.** A home weekday where the wake time was within 15 minutes of the target.

**Wake ramp.** Evaluated every Sunday night. If at least 4 of the last 5 home weekdays were good mornings, the home-day target moves 30 minutes earlier (8:00 → 7:30 → 7:00 → 6:30), and never earlier than 6:30. Otherwise it stays. It never moves later on its own. Office days are fixed at 6:30. In phase 1, when it moves, Monday's Today shows one extra row: "Set your watch to 7:30", ticked when done. (In phase 3 this moves into Sennight.)

**Comeback.** If two or more scheduled days in a row had nothing done, the next Done triggers the comeback card for the rest of that day. Today's disc in the week strip becomes the heart. The card is gone the next time the app opens on a later day.

**Week strip.** A day is filled when all its scheduled anchors are done (the ten-minute version counts in full). Rest days and swapped anchors don't count against it. Empty days stay empty: no red, no crosses, no zeros.

**Nudges.** One notification per anchor at its cue time if it's not done, never during quiet hours (22:30–7:00), no sound. Copy is the same warm line as the hero ("Gym after lunch. Ten minutes still counts."). Tapping Done on the notification logs it (via NOTIFICATION).

## Today: behaviour

- Rows are in cue-time order. Done rows stay where they are and switch to the done style (soft grey, no outline, filled tick). They don't jump to the bottom.
- Tapping a row's ring toggles it. Tapping the hero's Done marks the hero anchor done, and the next one moves into the hero.
- The hero's second button is the smallest version ("10 min version", "Swap day" for Read). Choosing the smallest version logs a full Done with `smallest = true`.
- Long-press any row → the options sheet: Do the ten-minute version / Swap to another day (chips: Tonight, a day, Sunday) / Change the cue / Make today a rest day.
- Greeting by time: "Good morning, Jake" before 12:00, "Good afternoon, Jake" until 18:00, then "Good evening, Jake". If the greeting would wrap at the current font size, drop "Good".
- Small warm asides on the wake row are allowed and rotate gently ("6:52 · lovely", "7:58 · right on plan"). Only when the wake time was good. Otherwise just the time.
- All micro-interactions and haptics: `03-build-plan.md`, Micro-interactions → Today.

## Design gaps (build these calmly, then show Jake)

- **First-run setup:** use the flow frame (back on the left, close on the right, progress bar between them, one full-width button at the bottom). Steps: Hello (one warm line) → your week (the pattern above, as day chips) → your anchors (the seed list, each editable with the New habit screen) → sleep access (why in one line, then the system Health Connect dialog) → "You're set" with the flower.
- **Settings:** a pushed screen with grouped lists: Your week, Sleep (Health Connect status), Notifications, Export, About. Same type and spacing rules.
- **Week and Projects placeholders:** the tab title, plus one calm line ("Coming soon: your weekly review").

## Done when

- [ ] Jake can install it on his Pixel and complete first-run setup
- [ ] Today matches `Main.png`, `TodayDark.png` and `Comeback.png` in light and dark, side by side
- [ ] Every Today micro-interaction and haptic in the build plan works, and survives fast repeated taps
- [ ] Wake time appears from Health Connect after a night wearing the watch
- [ ] Wake ramp unit tests pass: good week steps once, mixed week holds, never past 6:30, office days fixed
- [ ] Comeback triggers after two empty days and clears the next day
- [ ] Nudges arrive at cue time, silently, never in quiet hours
- [ ] Passes the quality bar: TalkBack, 200% text, animations off, contrast, a Baseline Profile
- [ ] Roborazzi screenshots for every Today state, light and dark, checked by eye against the renders
