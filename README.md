# Vespa TV

A minimal, distraction-free Android TV launcher built to run on any Android TV or Google TV — **no ADB or Developer options required**.

![Vespa TV Launcher Preview](preview.png)

## Download

Always points to the latest signed release build:

- **Latest APK:** [`vespa-tv-latest.apk`](https://github.com/kushwahayashh/vespera/releases/latest/download/vespa-tv-latest.apk)

## Features

- **Clean 10-foot UI:** Full-screen clock, date, daily quote, and a 5-column app grid with smooth spring focus animations.
- **All installed apps:** Shows both native Android TV (`LEANBACK_LAUNCHER`) apps and sideloaded APKs (`LAUNCHER`), with drag/move reordering on long-press OK.
- **Inputs & HDMI switcher:** Lists connected HDMI / CEC / Live TV inputs directly from `TvInputManager` (with fallback to the TV's system input picker).
- **Home button redirect (no ADB):** Built-in Accessibility service (**Vespa Home Button**) redirects the remote's Home key and TV startup to Vespa TV without disabling the stock launcher over ADB.
- **Live GitHub wallpapers:** Automatically syncs and rotates wallpapers from the [`wallpapers/`](wallpapers) folder in this repository (cached locally for offline boot). Add, replace, or remove images in `wallpapers/` on GitHub and your TV updates automatically.
- **In-app updates:** Open **Settings → Check for updates** on the TV to download and install the newest release APK directly.

## Install on Android TV (No Developer Options)

1. Download [`vespa-tv-latest.apk`](https://github.com/kushwahayashh/vespera/releases/latest/download/vespa-tv-latest.apk) and sideload it onto your TV (via USB drive, Downloader, or Send Files to TV).
2. Open **Vespa TV** from your TV's app list.
3. Press **Settings** (gear icon) → **Home redirect** and switch on **Vespa Home Button** in Android's Accessibility settings.

## Changing Wallpapers

Drop any `.jpg`, `.png`, or `.webp` images into [`wallpapers/`](wallpapers) in this repo. Vespa TV checks the folder on startup/resume (or immediately via **Settings → Sync wallpapers**) and auto-rotates through them.

## Building Locally

```bash
cd android
./gradlew assembleRelease
```

The release workflow in [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) automatically builds and signs `vespa-tv-latest.apk` on every push to `main`.
