# Button

Pill-shaped M3 buttons, 40dp tall inside a 48dp hit area, labelled with a verb in sentence case.

- **Filled** (`primary` / `on-primary`): the one main action on a screen, such as "Start Sennight" or "Done". At most one per screen.
- **Tonal** (`secondary-container`): a helpful alternative, such as "Minimum version".
- **Outlined** (`outline` border, `primary` label): secondary actions that need a boundary, such as "Swap day".
- **Text** (`primary` label): low-emphasis actions, such as "Not today" or "Undo".
- **Disabled**: avoid. If you must, use `on-surface` at `disabled-container` (12%) and `disabled-content` (38%). Prefer keeping the button enabled and explaining what's needed.

States use the shared state layers (`state-hover`, `state-focus`, `state-pressed`) and the `focus-indicator` ring. Shape is `corner-full`; in Compose, pressed buttons can morph toward `corner-medium` with the Expressive `ButtonDefaults.shapes()`. Buttons have no grain: controls stay flat and crisp.

Compose: `Button`, `FilledTonalButton`, `OutlinedButton`, `TextButton`.
