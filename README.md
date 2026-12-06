# White Noise

A one-button sleep-noise player. Press the button, and a steady sound plays until you stop it or the sleep timer ends.

- Sounds: White, Pink and Brown. Each one loops without a gap.
- Sleep timer: Off, 30 min, 1 h, 2 h, 4 h, 8 h or 12 h. The sound fades out at the end; the fade scales with the timer, up to 30 seconds.
- Appearance: System, Light or Dark.
- On Android, playback continues with the screen off.

## Download

- Android: get the APK from the [GitHub releases](https://github.com/thomasguillot/white-noise/releases).
- Web: [whitenoise.space.fast](https://whitenoise.space.fast/). The player runs in the browser, with everything bundled.

## Privacy

No accounts, no ads and no tracking. The Android app has no network permission. The web version bundles its audio, fonts and icons, so it makes no third-party requests.

## Build

### Audio loops (`audio/`)

The three loops are shared by the app and the web player. They are committed, so you only need this to regenerate them (Node 22 and `ffmpeg` on PATH).

```
node audio/generate.mjs
node audio/verify.mjs
node --test audio/test/*.test.mjs
```

See [audio/README.md](audio/README.md) for the encoding details.

### Android app (`android/`)

Kotlin, Jetpack Compose and Media3. Requires JDK 21 and the Android SDK with platform 37.2 (android-37.2).

```
cd android
./gradlew testDebugUnitTest
./gradlew lintRelease
./gradlew assembleRelease
```

### Website and web player (`site/`)

Astro and Tailwind CSS v4, with the [Plastc](https://github.com/thomasguillot/plastc-tailwind) component library. Use the Node version in `site/.node-version` (for example with fnm or nvm).

```
cd site
npm ci
npm run dev
npm run build
npm test
npm run check
```

## Project layout

- `android/`: the Android app.
- `site/`: the marketing site and web player.
- `audio/`: the shared noise loops and the scripts that generate and verify them.
- `branding/`: the app icon sources and fonts.
- `fastlane/`: app store metadata.

## License

White Noise is MIT-licensed. See [LICENSE](LICENSE). Third-party components and their licenses are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
