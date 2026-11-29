# AnchorCard

One anchor for today: its name, its cue and a single 48dp Done control, so completing it takes one tap.

- **To do**: `surface-container-low` with subtle grain and an `outline-variant` hairline. The Done circle has a 2dp `outline` ring (3:1 or better on the card).
- **Done**: the whole card turns `primary-container` and the circle fills with `primary` and a check. Done is shown by colour, icon and label together, never colour alone.
- **Cue line**: `body-medium` in `on-surface-variant`. Lead with the time or the trigger ("When I get into bed"), then the minimum ("1 page counts").
- **Long-press**: offers "Minimum version" and "Swap day". Never "Skip".
- **Shape**: `corner-large`, morphing to `corner-large-increased` while pressed.

Accessibility: the card reads as one TalkBack item ("Gym, 7:00, after breakfast. Not done.") with a custom action "Mark done". Text wraps at large font scales; the card grows rather than truncating.

Compose: a `Card` (or `Surface`) with `Modifier.semantics(mergeDescendants = true)` and an `IconToggleButton` for Done.
