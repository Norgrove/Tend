# Tend

Tend is a personal Android app for Jake: calm daily habits ("anchors"), a weekly review ("Sennight") and bigger goals ("projects"), one small step at a time. It's for one person, on a Pixel phone with a Pixel Watch 4. Jake is a product designer and will review everything by eye. Taste matters as much as function.

## Read first, in this order

1. `docs/04-phase-1-brief.md` — what to build now
2. `docs/03-build-plan.md` — stack, styling, motion, micro-interactions, haptics, phases, quality bar
3. `docs/02-architecture.md` — data model, rules engine, seasons, where things live, AI
4. `design-system/README.md` and `design-system/tokens.json` — the visual rules (source of truth)
5. `screens/renders/` — what every screen should look like. `screens/html/` has the exact values.
6. `docs/01-foundations.md` — the why: research, principles, language guide

## Non-negotiables

- **Kind language, always.** No streaks, no zeros, no shame, no red, no "missed", "failed", "skip", "lazy", "crush", "grind", "beast" or "discipline". Use "done", "still counts", "back at it", "rest day", "swap", "smallest version". Jake goes to the gym for health and happiness: no gym-bro or manosphere tone.
- **Few words, all of them warm.** A line of text earns its place if it's kind ("Ten minutes still counts") or explains a decision Tend made (why the wake time moved). No instructions or explanations of the interface.
- **Silent.** No sounds anywhere. No alarms on the phone: Jake's husband is a light sleeper in an open-plan flat. Waking up is the watch's own Smart Wake, on vibration only.
- **Hands off the shared calendar.** Never read or write it.
- **Private.** No analytics, no accounts, no network except the optional AI in phase 5. Health Connect: read sleep only.
- **AI suggests, Jake decides.** Nothing AI-made is saved without approval. Rules and timing are plain code, never AI.
- **Don't invent people, names or facts.** Use the seed data in the phase brief. Ask when something's missing.

## Design rules (summary; the design system has the detail)

- Material 3 Expressive structure, Tend's own palette, Young Serif headings, Figtree text, subtle static grain.
- Seven type sizes only: 36, 32, 28, 24, 16, 14, 12. Section headings 14/600 in the main text colour; form labels 16/600.
- Spacing: 8 within a group, 16 between cards, 32 between sections, 24 top, 16 screen margin, 88 under the capture button. Page titles start at 16; text inside cards starts at 32.
- Radii, each with one job: chips 8, rows 16, grouped lists 20, cards and sheets 28, buttons full.
- To-do rows: white, outlined, empty ring. Done rows: soft grey (`surface-container-highest`), no outline, dark text, filled tick.
- Orange (tertiary) only for Sennight and the comeback.
- Nothing floats: timelines and lists sit in cards. Empty sections are hidden, not shown empty.
- Motion: `MotionScheme.standard()` everywhere; expressive springs only for Done, the comeback and finishing Sennight. Springs, never fixed durations. Nothing moves on its own.
- Haptics: Compose `HapticFeedbackType`, at most one per tap (see the build plan's table).

## How to work

- Build phase by phase. Don't start a phase until Jake says the last gate is passed.
- Before each chunk, write a short plan and check it with Jake if it changes anything in the docs.
- `:core:rules` is pure Kotlin with unit tests. Write the tests first for the wake ramp, next up and comeback.
- After every screen: run its Roborazzi screenshot test (light, dark, 200% text), put it next to the matching file in `screens/renders/`, and fix differences before moving on. Then show Jake.
- When the design is missing something (first-run setup, Settings, empty states), build it calmly within the design rules, then flag it to Jake for review instead of guessing quietly.
- Keep commits small and named after what changed for the user.
- If a library version in the docs is out of date, use the current stable one and note it.

## Useful commands (once the project exists)

- `./gradlew :core:rules:test` — rules engine tests
- `./gradlew verifyRoborazziDebug` / `recordRoborazziDebug` — screenshot tests
- `./gradlew :app:installDebug` — install on the connected Pixel
- `./gradlew generateTendTokens` — regenerate Kotlin tokens from `design-system/tokens.json`
