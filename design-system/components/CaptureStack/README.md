# CaptureStack

A widget for capturing a thought or to-do. The top card is always blank and ready to type in; saved cards drop into the stack underneath and can't be browsed from the widget.

- The top card is `surface-container-highest` with a `body-large` field. The cards behind it are shapes only (`surface-container-high`), offset to show depth, with no counts and no previews of their content.
- Saving clears the field and shows a quiet confirmation: "Saved. It's in the app for your Sennight."
- Saved thoughts are reviewed only in the app, where they don't need to be cards. The Sennight goes through them one at a time, turning each into an upkeep item or a project's next step, or clearing it.
- An empty save does nothing and returns focus to the field.
- Glance can't host a live text field, so on Android tapping the widget's top card opens a small capture activity with the keyboard already up. This preview shows the intended interaction.
