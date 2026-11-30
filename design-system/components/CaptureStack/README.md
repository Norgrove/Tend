# CaptureStack

A widget for capturing a thought or to-do. The top card is always blank and ready to type in; saved cards drop into the stack underneath and can't be browsed from the widget.

- The top card is the lightest card, with a cursor before "New thought" (`body-large`). Two cards always peek out behind it, stepping back in tone, as shapes only: no counts and no previews of their content. In dark, each card has a fine edge so the stack shows on a dark wallpaper.
- Saving shows a quiet confirmation, "Saved. It's in the app for your Sennight.", then the card sinks into the stack and a fresh blank card drops on top.
- Saved thoughts are reviewed only in the app, where they don't need to be cards. The Sennight goes through them one at a time, turning each into an upkeep item or a project's next step, or clearing it.
- An empty save does nothing and returns focus to the field.
- Glance can't host a live text field, so on Android tapping the widget's top card opens a small capture activity with the keyboard already up. This preview shows the intended interaction.
