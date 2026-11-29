# SennightStep

One step of the Sunday Sennight: a short question with a few large choices, shown in a sheet with a six-step progress bar.

- Sheet: `surface-container-high` with subtle grain, `corner-extra-large-increased`. The question uses `headline-small` in Young Serif; the kicker "Your Sennight" uses `label-medium` in `on-surface-variant`.
- The progress segments use `tertiary` (done) on `outline-variant`, so the Sennight is the one warm ritual in the app.
- Choices are 56dp tall tiles in `corner-large` with an `outline` border. The selected one becomes `tertiary-container`, with `aria-pressed` set so selection isn't shown by colour alone.
- Every step can be skipped. The six steps, in order: how the week felt, what helped, pack bags for Tuesday and Wednesday, upkeep due, the put-off project's next step, and next week's gym days.
- The optional "Talk it through" action on the final step shares the week's summary to the Claude app through Android's share sheet.
