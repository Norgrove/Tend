# Tend handover

Everything Claude Code needs to build Tend, the calm habits-and-projects app for Android.

```
CLAUDE.md                  Rules Claude Code reads every session
docs/                      Foundations, architecture, build plan, phase 1 brief
design-system/             Tokens, README, components, logos and app icon (incl. Android XML)
screens/renders/           Every v1 screen and state as PNG, the visual target
screens/html/              Exact source for each screen
assets/logo/               Final logo files (SVG, PNG, Android vector)
assets/grain/              The paper grain textures (light and dark)
assets/fonts/              Young Serif and Figtree as TTF for res/font, with their OFL licences
```

## Getting started

1. Install Android Studio (for the SDK and emulator) and Claude Code on your computer.
2. Make a project folder, unzip this pack into it, and run `git init`.
3. Connect your Pixel with USB debugging on.
4. Open Claude Code in the folder and start with:

> Read CLAUDE.md and the docs it lists. Then plan phase 1 from docs/04-phase-1-brief.md: the project structure, the modules, and the order you'll build in. Show me the plan before writing code.

## Building

The Android project lives alongside the pack: `app/`, `core/`, `baselineprofile/` and `build-logic/`. With the Android SDK installed and `local.properties` pointing at it, `./gradlew :app:installDebug` installs Tend on the connected Pixel. `docs/build-notes.md` has the commands, the versions used and the decisions to review.

## Notes

- The fonts are the Latin subsets (they include £ and common accents). If you need more languages, download the full families from Google Fonts.
- Library versions were checked on 29 November 2026. Claude Code should move to newer stable versions if they exist.
