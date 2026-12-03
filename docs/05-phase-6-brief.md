# Phase 6 brief: visual thoughts

Thoughts can be photos and links as well as words, and Sennight can keep them. Kept thoughts live in a calm grid under Projects. The inbox stays exactly as it is; this adds one ending and one quiet place.

The idea comes from mymind's ethos ("Remember everything. Organize nothing.": private, no folders, no social, nothing to maintain). Tend borrows the ethos and the feel, never the look: the palette, type, grain, shapes and motion are Tend's own.

Proposal with the reasoning: https://claude.ai/artifact/LG15y5nniuvrABrKfeYVhV
Mock (four screens, light theme): https://claude.ai/artifact/2JAScrfw8not2BmmZGtxnA

## In scope

- **Photos and links in a thought.** Share to Tend from any app (Photos, a screenshot, a browser) opens the capture sheet with the photo or link in it, plus room for a line of words. The capture sheet gets one quiet "Add photo" button, using Android's photo picker (no storage permission). The widget stays words only.
- **Keep, in Sennight.** Sorting a thought gains Keep. A kept thought leaves the inbox like every other choice. The existing "Keep for next week" becomes "Next week", so the two don't read alike.
- **Thoughts, under Projects.** A Thoughts section at the bottom of the Projects tab shows the three newest kept thoughts; tapping it opens the Thoughts grid. Hidden when nothing is kept. Not a fourth tab.
- **The Thoughts grid.** Two columns, masonry, 8 between cards. Search at the top (words, plus colour swatches taken from the photos). No dates, counts or labels on the grid.
- **A thought, opened.** The photo or words large, the line written with it, when it was kept ("Kept 3 December"), the project it belongs to as a chip, the link's Open button for a link, and two actions: Add to project and Let go (a state, with Undo, like Clear).
- **Per-project moodboard.** A project screen shows its kept thoughts, hidden when it has none.
- **One thing comes back.** At most once a month, Sennight may show one thought kept a while ago, with Keep it and Let it go. It only shows when there's something to show: kept at least 60 days ago, not back in the last 180 days, and nothing came back in the last 28. Ones that never came back go first, oldest first.

## Out of scope

- Fetching links (previews, saved articles, reader view). It would break "no network". A link shows only what the sharing app hands over: its title and address.
- Tags, folders, spaces. Belonging to a project is the only grouping.
- AI tagging or summaries. If phase 5's Claude is on, it may suggest a project for a thought in Sennight, and only that.
- A notes editor, highlights or links between notes.
- Browsing from the widget or the watch.
- Counts, "saved this week", or anything that nudges Jake to visit Thoughts.
- Video, audio and PDFs.
- A thought going straight to Thoughts from the share sheet, skipping Sennight.

## Cards

All cards are `surface-container-lowest` with the grain, an `outline-variant` edge and the 28 card radius. Orange stays reserved for Sennight and the comeback.

| Card | What fills it | Type |
| --- | --- | --- |
| Photo | The photo, edge to edge, no caption on the grid | None |
| Words | The thought | `title-medium` (Figtree 16, 500). Young Serif was too loud on the grid. |
| Link | A link icon, the page title, the site | Title `title-medium` at 600; site `label-medium` in `on-surface-variant` |

## Motion and haptics

| Moment | Motion | Haptic |
| --- | --- | --- |
| Tap a card | Container transform from the card into the opened thought, standard scheme | None |
| Keep in Sennight | The card shrinks towards the Projects tab, like the dot after saving a thought | Confirm |
| Let go | The card fades and the grid closes up on a spring, with Undo | Light tick |
| Search by colour | The grid reflows to the matching cards on a spring | None |

## Data

- `Thought` gains optional fields: `imagePath`, `url`, `linkTitle`, `colour`, `projectId`, `keptOn`, `cameBackOn`. `turnedInto` gains "kept". Letting a kept thought go sets `turnedInto` to "cleared", like Clear. One Room migration, tested, no new table.
- Photos are copied into Tend's private storage and downscaled to about 1600px on the long edge. Each photo's main colour is worked out in plain code on the phone (no Palette library) and stored, so search by colour needs no decoding.
- The masonry grid is Compose's `LazyVerticalStaggeredGrid`. No new library.

## Backups

- Android's automatic backup stays the database only. It stops at 25 MB per app, so photos can't reliably go there.
- Phone-to-phone transfer includes the photos (`device-transfer` in the data extraction rules).
- Settings → Export quietly becomes one zip of the JSON plus the photos, saved through the system picker, so it can go straight to Google Drive. No new button or wording. Older JSON exports still import.

## Design gaps to flag to Jake

- Dark theme and 200% text for the four screens.
- The share-to-Tend capture sheet with a photo or link in it.
- The one-thing-comes-back step in Sennight.
- The per-project moodboard on the project screen.
