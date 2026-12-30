# Tolliver's official app icon

Chosen by Patrick, December 30, 2026. Both files are untouched originals of the same picture:
- `tolliver_icon_1024.png`: master copy, for the launcher icon and website.
- `tolliver_icon_512.png`: for the Google Play listing.

In the app from Test 18, made by `design/launcher_icon.py`. Bundle 1013 keeps its old icon.

## How the app versions are made
- Adaptive icon (Android 8 and later): a background layer (his slate blue, continued past the edges) and a foreground layer (eyes, brows, smile), each on a 108dp canvas. Draw the picture at the middle 72dp, so it looks the same as the original.
- `drawable/ic_launcher_monochrome.xml` is the one-color version for themed icons (Android 13 and later). The round icon uses the same layers.
- Fit was checked: the face reaches 212 px from the center, and Android's guaranteed area at this size reaches 235 px. Circle, squircle and rounded square all leave the whole face showing.
- Do not redraw or change his face. Make the app versions from the 1024 master.
- The Google Play listing icon is uploaded separately in the Console and can use this file now.
