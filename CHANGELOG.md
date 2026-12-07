# Changelog

All notable changes to White Noise are documented in this file.

## 1.0.1 (2026-12-07)

- Fixed a silence on Android each time the sound reached the end of its loop.
  The app no longer hands playback to the phone's low-power audio hardware,
  which let the sound run out before the next loop started.

## 1.0.0 (2026-12-06)

First release: a one-button white noise player for sleep, on Android and the web.

- One button to start and stop the sound.
- Three sounds, White (the default), Pink and Brown, each looping without a gap.
- Sleep timer with Off, 30 min, 1 h, 2 h, 4 h, 8 h and 12 h. The sound fades out
  at the end, and the fade scales with the timer, up to 30 seconds.
- Appearance: System, Light or Dark.
- Android app for Android 8.0 and later, built for Android 17, with playback
  that continues with the screen off, lock-screen and notification controls, and
  pausing for calls and when headphones are unplugged.
- Web player at whitenoise.space.fast, built with Astro, Tailwind CSS v4 and
  Plastc.
- Free, MIT-licensed, no account, no ads, no tracking. The Android app has no
  internet permission, and the website has no cookies or analytics.
