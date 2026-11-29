# App icon

Android adaptive icon, 108 x 108 dp canvas. Launchers show the central 72 dp and may mask it to a circle, squircle or rounded square.

- `ic_launcher_background.svg`: solid `green-800` (#43614d).
- `ic_launcher_foreground.svg`: the flower in mist (#f3f6ee) with a `warm-300` centre (#e5c09b), 52 dp across, comfortably inside the 66 dp safe zone.
- `ic_launcher_monochrome.svg`: the same flower in one colour for Android 13+ themed icons. The system tints it; the cut-out ring keeps it readable.
- `android/`: the same three layers as VectorDrawable XML plus `ic_launcher.xml` (the adaptive-icon definition). Drop the drawables into `res/drawable` and `ic_launcher.xml` into `res/mipmap-anydpi-v26`.
- `play-store-icon.svg` / `play-store-icon-512.png`: full-bleed 512 x 512 for the Play Store listing; Play applies its own corner mask.

Tested at 48, 32, 24 and 16 px, on circle and squircle masks, and in one colour.
