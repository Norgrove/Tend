# NextUpWidget

A 2×2 home-screen widget showing only the next anchor and a Done button. Tapping Done completes it and moves on to the next one.

- Background `primary-container` with subtle grain, text `on-primary-container`, Done as a filled button. Shape `corner-extra-large`.
- Content: a label (`label-medium`: "Next up · 7:00"), the anchor (`title-large`) and its minimum or cue (`body-medium`).
- When nothing's left today, it shows tomorrow's first anchor with no button, never an empty state.
- Built with Glance: `GlanceTheme` colours from the same schemes, and an `actionRunCallback` for Done so it works without opening the app.
- TalkBack reads "Next up: Gym at 7:00. 10 minutes counts. Done, button."
