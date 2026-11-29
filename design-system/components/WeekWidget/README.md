# WeekWidget

A 4×2 widget showing the week as seven day discs that fill in as you go. It never shows a count, a percentage or a zero.

- Done days: `primary` disc with a check. A comeback day: `tertiary` disc with a heart. Today: a 2dp `primary` ring. Other days: plain `secondary-container`, with nothing to mark them as missed.
- Day letters use `label-small` in `on-surface-variant`. Each disc is drawn at 32dp; the whole widget is the tap target and opens Today.
- One optional line of kind context underneath (`body-medium`), such as "Thursday's minimum is fine after rugby."
- The week resets on Monday as a fresh start.
- TalkBack reads a summary, not seven items: "This week: 3 days on track, 1 comeback, today in progress."
