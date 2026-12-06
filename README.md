<img src="branding/icon.svg" alt="" width="96" height="96">

# White Noise

*One button. Steady sound. Sleep.*

A one-button white noise player for sleep, for Android and the web.

**→ [Web player](https://whitenoise.space.fast/)**: runs in the browser, nothing to install.

**Android 8.0 (Oreo) or later, built for Android 17. Free, no ads, no tracking, no accounts.**

---

## For users

### What it does

- **One button**: press it and a steady sound plays until you stop it or the sleep timer ends.
- **Three sounds**: White (the default), Pink and Brown. Each one loops without a gap.
- **Sleep timer**: Off, 30 min, 1 h, 2 h, 4 h, 8 h or 12 h. The sound fades out at the end, and the fade scales with the timer, up to 30 seconds.
- **Appearance**: System, Light or Dark.
- **Plays with the screen off** (Android): lock-screen and notification controls let you pause or stop without unlocking the phone.
- **Polite about interruptions** (Android): it pauses for calls and when headphones are unplugged.

### Install

The Android app is distributed as an APK on GitHub.

1. Open the [GitHub releases](https://github.com/thomasguillot/white-noise/releases) page and download the latest APK.
2. Open the file. If Android asks, allow installs from your browser or file manager for this one install.
3. Open **White Noise** and press the button.

It isn't listed in an app store yet.

### Privacy

No accounts, no ads and no tracking. The Android app has no internet permission. The website has no cookies, no analytics and no ads, and the web player bundles its audio, fonts and icons, so it makes no third-party requests.

### Using it

1. Press the button to start the sound. Press it again to stop.
2. Pick **White**, **Pink** or **Brown**.
3. Set a **sleep timer** if you want the sound to end on its own. It fades out first.
4. Choose **System**, **Light** or **Dark** for the appearance.

---

## For developers

### Requirements

- JDK 21 and the Android SDK with platform 37.2 (android-37.2), for the Android app.
- Node, using the version in `site/.node-version` (for example with fnm or nvm), for the website and web player.
- Node 22 and `ffmpeg` on PATH, only to regenerate the audio loops.

### Build

Audio loops (`audio/`). The three loops are shared by the app and the web player. They are committed, so you only need this to regenerate them.

```sh
node audio/generate.mjs
node audio/verify.mjs
node --test audio/test/*.test.mjs
```

See [audio/README.md](audio/README.md) for the encoding details.

Android app (`android/`):

```sh
cd android
./gradlew testDebugUnitTest
./gradlew lintRelease
./gradlew assembleRelease
```

`assembleRelease` produces an unsigned APK, which is what F-Droid builds. To sign a release with a local keystore, run `android/scripts/release.sh`. It reads the keystore password from the macOS Keychain and expects the keystore at `~/.android/white-noise-release.jks`, or at `WN_KEYSTORE_FILE`.

Website and web player (`site/`):

```sh
cd site
npm ci
npm run dev
npm run build
npm test
npm run check
```

### Project layout

```
white-noise/
├── android/    # Android app: Kotlin, Jetpack Compose, Media3
├── site/       # Website and web player: Astro, Tailwind CSS v4
├── audio/      # Shared noise loops and the scripts that generate and verify them
├── branding/   # App icon sources and fonts
└── fastlane/   # App store metadata
```

## Website

The site and web player live in `site/` and are built with Astro and Tailwind CSS v4, using the [Plastc](https://plastc.space.fast/) component library ([source](https://github.com/thomasguillot/plastc-tailwind)).

## License

MIT. See [LICENSE](LICENSE). Third-party components and their licenses are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
