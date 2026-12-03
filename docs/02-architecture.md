# Tend — architecture and data

Live version: https://claude.ai/artifact/XiY67JXNsTXHMC19JetJV7 (29 November 2026)

## How Tend knows things

A fresh install knows nothing about the user. Everything Tend shows comes from one of three places, and each needs a clear way in.

- **Told:** facts only the user knows: office days, the sabbatical, the extension, why driving matters. These come in through setup, Sennight and the capture stack.
- **Observed:** things the app sees happen: a tap on Done, a wake time from Health Connect, a step marked waiting. Logged automatically.
- **Looked up:** knowledge from outside, like the steps to a UK driving licence. A template or AI drafts it, and the user approves it before it's saved.

**The rule:** nothing appears on screen unless its source is in the database. If a screen needs a fact Tend can't trace, it asks for it, or the screen doesn't show it.

| What a screen shows | Source | How it gets in |
| --- | --- | --- |
| Woke up 6:52 | Observed | Sleep record from the watch, read through Health Connect |
| Pack on Monday and Tuesday nights | Told | Week pattern at setup: office days |
| Rugby off until January | Told | Anchor paused with an end date |
| Haircut due, every 6 weeks | Told, then observed | Upkeep set up once, then each tick resets the clock |
| Sabbatical in April | Told | A season, added at setup or in Sennight |
| Extension from February | Told | A season |
| The driving steps | Looked up | AI draft or template, approved by the user |
| Why: being able to just go | Told | Project setup |

## Data model

Ten record types cover everything in the designs. All of them live on the phone, and the activity log is the only one that grows on its own.

| Record | What it is | Key fields | Example |
| --- | --- | --- | --- |
| Week pattern | The normal week, per weekday | Office or home, wake target, commute | Tue and Wed: office, cycle, 6:30 |
| Anchor | A habit tied to a cue | Cue, action, smallest version, days, paused until | When I finish lunch, I'll go to the gym |
| Upkeep | One action that repeats on a schedule | Every N days, last done, due window | Haircut every 6 weeks |
| Thought | A one-off capture, in words, a photo or a link | Text, created, turned into; from phase 6 a photo, a link, the project it's tagged to | Check when touch rugby restarts |
| Project | A goal with an end | Why, target date, if-it-gets-hard plan, state | Learn to drive, by April |
| Step | One action inside a project | Order, text, hint, state, waiting on, nudge date, source | Check you have a provisional licence |
| Season | A stretch of life with dates | Name, start, end, kind, confirmed | Sabbatical, April 2027 |
| Check-in | One Sennight | Week, mood, what helped, what got in the way, choices made | Week of 30 November |
| Activity | Something that happened | What, when, how (tap, widget, health) | Gym done, 12:41, widget |
| Note about me | Free-text context | Text, added | Husband is a light sleeper: alarms on the watch only |

- **Steps are stored in full but shown one at a time.** The plan exists so Tend can count what's left and plan backwards. The screen hides it.
- **States, not deletions.** Projects can be active, waiting, resting or done. Anchors can be paused until a date. Nothing gets deleted because life got busy.

## Where everything lives

Three tabs, ordered by time span: Today, Week, Projects. Each thing has one home, where you edit it, and cascades down to the smaller tabs as a reflection.

| Tab | Job | Home of | Also shows |
| --- | --- | --- | --- |
| Today | Doing | Nothing | Today's anchors, a project step planned for today, upkeep due |
| Week | Planning and reflecting | Sennight, the routine (anchors and upkeep), thoughts waiting to be sorted, a way into the Thoughts gallery (phase 6) | Steps given a day this week |
| Projects | Bigger goals | Active projects (one recommended, two allowed), Up next, finished, seasons, the Thoughts gallery (phase 6) | Nothing |

Settings, behind the gear on Today, holds what's set once: week pattern, sleep access, AI, notes about me, export.

- **One way in, one place to sort.** The capture button (on Today and Week), the widget and, from phase 6, sharing to Tend only ever make a thought. Sennight is the only place thoughts are sorted: into a step, an upkeep item, a project, a season, or the bin. From phase 6 every thought not cleared also lives in the Thoughts gallery, sorted or not. Before then, a thought can be edited or cleared from Week (cleared is a state, with Undo). Habits and projects can also be started from their own tab.
- **How a step cascades:** a project's next step lives in Projects. Sennight gives it a day, so it shows in Week. On that day it appears on Today, and tapping it opens the project.

## Seasons: storing life context

A season is a named stretch with dates and a kind, and the kind changes how the app behaves.

| Kind | Example | What changes |
| --- | --- | --- |
| Time off | Sabbatical, April | Every day counts as a home day. Projects pinned to it come forward. Wake times are held, not stepped. |
| Busy | Extension build, from February | Sennight asks for less. New projects are offered a later start. Anchors suggest their smallest version first. |
| Away | A holiday | Anchors pause. Nothing is due. Sennight skips that week. |
| Fresh start | New year, a birthday, after a season ends | Sennight offers a reset, since new beginnings make change easier to start. |

Rugby being off until January isn't a season: it's one anchor paused with an end date.

**How seasons get in:** setup asks "Anything big coming up in the next year?"; Sennight ends with an optional "Anything coming up?"; a thought can be turned into a season with one tap (AI can suggest it). Calendar reading is off for now (the calendar is shared).

**How they come back out:** a project can be pinned to a season ("by April" is stored as "during the sabbatical", so if the sabbatical moves, the project re-plans). Sennight mentions a season when it starts within about eight weeks, or when a project depends on it. If a season is still marked "maybe", Sennight asks once a month whether it's confirmed.

## Where project steps come from

1. **Write your own, as you go.** Setup asks only for the first step. Each Done asks "What's next?" Works offline, no AI, no template.
2. **Templates.** A small library written once as a file in the app. Quick and free, but facts go stale.
3. **AI draft.** Goal, date and linked season go in; Claude searches the web and drafts steps, each with a source link and a "checked on" date.

- **The review screen is the only place the whole plan is visible.** Whatever drafted it, the user reads it once, edits, reorders or deletes, then approves. After that it hides behind the next step, reachable from the project menu as "See the whole plan".
- **Facts that go stale get rechecked.** A step with a time-sensitive fact carries its checked-on date. When it comes up and the check is over a month old, Tend offers to look again (or just shows the date and link without AI).
- **AI suggests, the user decides.** Nothing AI drafts is saved, scheduled or sent until approved.

## The rules engine

Everything about timing and scheduling is plain code, no AI: predictable, free and offline. Thresholds are starting guesses to tune.

| Rule | How it works |
| --- | --- |
| Wake ramp | Office days stay at 6:30. On home weekdays the target moves 30 minutes earlier only after about 4 good mornings out of 5. Weekends stay within an hour. A time-off season holds the current time. |
| Alarm | The Pixel Watch 4's own Smart Wake alarm, on vibration only, so it never touches the phone. When the ramp moves, Sennight says so and the user changes the alarm on the watch. Tend reads the actual wake time from Health Connect. |
| Next up | The first undone anchor whose time is now or coming next. |
| Nudges | At most one per anchor, at its cue time, with quiet hours respected. |
| Upkeep | Due date = last done + interval. Shows up in the due window, never as overdue. |
| Projects on Today | One next step per active project. Waiting and resting projects don't count as active. One active project is the default, two is fine, and starting a third shows a gentle nudge to rest one first. Waiting projects stay hidden until their nudge date. Resting ones only appear in Sennight, once a month. |
| Comeback | After a few missed days, the next Done gets the comeback card, not a reset counter. |
| Sennight agenda | A fixed order, and each part only shows if it has something in it: how the week felt, what helped, sorting thoughts, packing for office days, upkeep due, the project step or resting check-in, at most once a month one thought left unsorted in the gallery, to keep or let go (phase 6), next week, anything coming up. |

## Where AI helps, and where it doesn't

AI handles language and outside knowledge, never timing, counting or anything that acts on its own. Tend works fully with AI switched off.

| Job | What it does | Model | How often |
| --- | --- | --- | --- |
| Sorting captures | Suggests where each new thought should go, ready to confirm in Sennight | Haiku | A few a day |
| Drafting a project | Searches the web and drafts steps with sources, for review | Sonnet with web search | A few a year |
| Sennight reflection | Reads the week's log and answers, then offers one observation and one gentle suggestion | Sonnet | Weekly |
| Rechecking a fact | Looks up a stale fact when its step comes up | Haiku with web search | Now and then |

**How the AI knows about the sabbatical:** the app tells it. Every call carries a short context pack built from the database: week pattern, current and upcoming seasons, notes about me, and the project or week in question. Claude remembers nothing between calls; the pack is all it knows, and it's readable in Settings.

**AI never:** sets alarms, schedules nudges or moves dates; saves anything unapproved; writes to the shared calendar or sends anything to anyone; breaks the language guide (kind, no shame, no streaks, no grind — in every prompt).

## Tech stack (summary)

Native Android, everything on the phone. The database is the source of truth: screens, widgets, the scheduler and the AI client read from it; only the rules engine and the user's approvals write to it. See `03-build-plan.md` for versions.

- Phone app: screens and widgets → rules engine → local database (Room). Scheduler (WorkManager) for nudges. Sleep reader (Health Connect). AI client (optional) → Claude API.
- Pixel Watch 4: Smart Wake on vibration; records sleep into Health Connect.
- Backup: Android backup to Google, plus a single exported file.

## Privacy, keys and backups

- **Storage:** local database on the phone; nothing syncs unless exported.
- **AI calls:** straight from the phone to the Claude API, with the key in Android's encrypted storage and a monthly spend limit set in the Claude Console. (If the app were ever shared, the key would move to a tiny server.)
- **What gets sent:** only the context pack and the item in hand, never the whole log.
- **Sleep data:** read-sleep-only permission. Used to steer the wake ramp; never shown as scores, never judges a bad night.
- **Backups:** Android's built-in backup (the database only) plus a manual export. From phase 6 the export is one zip with the photos, and phone-to-phone transfer includes them.
- **Links:** never fetched. A shared link keeps only the title and address the sharing app hands over.

## What the Claude API would cost

About 40 US cents a month (roughly $5 a year) at this usage. Prices per million tokens: Haiku 5.5 $0.10 in / $0.50 out; Sonnet 5.5 $2 in / $10 out; web search $10 per 1,000 searches. Token counts are estimates.

| Job | Calls a month | Per call | Model | Cost a month |
| --- | --- | --- | --- | --- |
| Sorting captures | 150 | 2,000 in, 100 out | Haiku | $0.04 |
| Sennight reflection | 4 | 8,000 in, 600 out | Sonnet | $0.10 |
| Drafting a project | 1 | 40,000 in, 3,000 out, 8 searches | Sonnet | $0.19 |
| Rechecking a fact | 2 | 15,000 in, 500 out, 2 searches | Haiku | $0.04 |
| **Total** | | | | **about $0.37** |

## Open questions

- **Watch alarm:** decided — Smart Wake on vibration, wake time from Health Connect. Still to test: whether Tend can set the Smart Wake time itself, or the user changes it by hand when Sennight says.
- **Active projects:** decided — one recommended, two allowed, a kind prompt for a third, never blocks.
- **Where projects live:** decided — their own tab, third in the Today, Week, Projects ladder.
- **Calendar:** worth reading later, or is the shared calendar more trouble than it's worth?
- **Context pack:** what goes in "notes about me", and what stays out on purpose?
