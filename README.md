# WSS — WhatsApp Status Saver

**WSS by gl1tched** — a tiny, ad-free WhatsApp status saver with a premium dark UI and deliberately smooth motion.

No ads. No trackers. No internet permission. Just your statuses.

![Android](https://img.shields.io/badge/Android-8.0%2B-19C6A3)
![API](https://img.shields.io/badge/targetSdk-35-19C6A3)
![No dependencies](https://img.shields.io/badge/dependencies-none-19C6A3)
![License](https://img.shields.io/badge/license-MIT-19C6A3)

---

## Features

- **Images + videos** — reads statuses from WhatsApp and WhatsApp Business, including the hidden `Android/media/.../Media/.Statuses` folder.
- **Tap to select** — springy check animations, haptic feedback, clear selected-count on the Save button.
- **Launch intro** — a native, dependency-free splash (~5.1s) based on the HTML intro: status ring draws, arrow snaps, wordmark rises, footer glitches, then cross-fades into the app. Tap to skip.
- **Built-in viewer** — tap any status to open it full-screen. Images fade in, videos play in place with playback controls, and you can swipe left/right through the current tab.
- **Select, then save** — no Save All. Tap the circle on a card (or long-press it) to select, then save just those statuses to `Pictures/WSS` or `Movies/WSS`, with automatic duplicate names so nothing is overwritten.
- **Premium dark UI** — deep emerald gradient, floating glass cards, soft ambient glow, custom type hierarchy.
- **Smooth by design**
  - staggered card entrances on every scan and tab switch
  - spring pill that slides between Images and Videos
  - press-scale feedback on every card and button
  - pop-in selection badges with overshoot easing
  - rotating reload control and animated snackbars
  - full-screen permission card with scale + fade entrance
- **Zero dependencies** — pure Android framework, ~45 KB dex, no AndroidX, no ads SDK, no analytics.

## Install

Download the latest APK from [Releases](../../releases) and sideload it.

> The APK is signed with a private key. If you install a build signed with a different key, uninstall the previous copy first.

## Build

Requirements: JDK 17+, Android SDK 35.

```bash
./gradlew assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk

./gradlew assembleRelease
# output: app/build/outputs/apk/release/app-release.apk
```

### Release signing

Create `keystore.properties` in the project root (never commit it):

```properties
storeFile=/absolute/path/to/release.jks
storePassword=********
keyAlias=wss
keyPassword=********
```

Without this file the release build stays unsigned, which is handy for CI artifacts.

## Project structure

```
app/src/main/
├── AndroidManifest.xml
├── java/com/glitched/statussaver/MainActivity.java   # UI, animation, scanning, saving
└── res/
    ├── drawable/        # vector icons
    ├── mipmap-anydpi*/  # adaptive launcher icon
    └── values/          # colors, strings, theme
```

## Permissions

| Permission | Why |
|---|---|
| `MANAGE_EXTERNAL_STORAGE` | WhatsApp keeps statuses in a hidden `.Statuses` folder that media APIs do not expose. |
| `READ_EXTERNAL_STORAGE` (≤ API 32) | Legacy access on Android 8–12. |
| `WRITE_EXTERNAL_STORAGE` (≤ API 28) | Legacy export on Android 8–9. |
| `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` | Declared for Android 13+ compatibility. |

The app has **no `INTERNET` permission**, so it cannot upload anything even accidentally.

## Publishing notes (important)

This app reads a hidden system folder, so it needs **All files access**. Google Play restricts `MANAGE_EXTERNAL_STORAGE`: you must submit the *All files access permission* declaration in Play Console and explain why core functionality requires it. Status savers are frequently rejected for this permission.

Options before a Play release:

1. **Keep direct file access** and submit the declaration with a clear video demo. Approval is not guaranteed.
2. **Add a Storage Access Framework (SAF) flow** so users grant access to the WhatsApp media folder manually, then drop `MANAGE_EXTERNAL_STORAGE`. This is the safer Play-compliant path.
3. **Distribute outside Play** (GitHub Releases, F-Droid-style APK) where the permission is unrestricted.

Also prepare for Play: app icon 512×512, feature graphic 1024×500, screenshots, a privacy policy URL (see [`PRIVACY.md`](PRIVACY.md)), and the Data safety form (answer: no data collected, no data shared).

## Roadmap

- [ ] SAF-based access mode for Play Store compliance
- [ ] Long-press preview player
- [ ] Select all / invert selection
- [ ] Light theme
- [ ] Animated empty-state illustration

## License

[MIT](LICENSE) © 2026 gl1tched

Not affiliated with WhatsApp or Meta.
