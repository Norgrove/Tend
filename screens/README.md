# Screens

`renders/` holds a PNG of every v1 screen and state at 390×844 (2× pixel density). These are the visual target for screenshot tests. `html/` holds the source of each canvas artboard: open one in a text editor for exact colours, sizes and spacing.

| Render | Screen | Phase |
| --- | --- | --- |
| `Main.png` | Today, morning | 1 |
| `TodayDark.png` | Today, evening, dark theme | 1 |
| `Comeback.png` | Today, after a comeback | 1 |
| `AnchorSheet.png` | Long-press options on an anchor | 1 |
| `Setup.png` | New habit | 1 |
| `HomeScreen.png` | Widgets: Next up, capture stack, This week | 2 |
| `Week.png` | Week tab | 3 |
| `Sennight-0.png` to `Sennight-7.png` | Sennight, intro to "Week sorted" | 3 |
| `ProjectsTab.png` | Projects tab | 4 |
| `ProjectSetup-0.png` to `ProjectSetup-4.png` | New project flow | 4 |
| `Project-0.png`, `Project-1.png` | A project's next step, before and after a few steps | 4 |
| `ProjectWaiting.png` | A project waiting on something | 4 |
| `ProjectResting.png` | A resting project's monthly check-in in Sennight | 4 |

Notes:

- Dates, times and some content are illustrative, such as "Plan the sabbatical month" and the April course dates. Real content comes from the data.
- The renders come from a local stand-in for the canvas runtime, so they can be a pixel off from the live canvas. The live canvas is the reference if they ever disagree.
- The flower mark and grain are in `../assets/` and `../design-system/assets/`.
