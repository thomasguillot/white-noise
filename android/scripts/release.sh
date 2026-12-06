#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

export WN_KEYSTORE_FILE="${WN_KEYSTORE_FILE:-$HOME/.android/white-noise-release.jks}"
export WN_KEY_ALIAS="${WN_KEY_ALIAS:-white-noise}"
WN_KEYSTORE_PASSWORD="$(security find-generic-password -a white-noise -s white-noise-release-keystore -w)"
export WN_KEYSTORE_PASSWORD
export WN_KEY_PASSWORD="$WN_KEYSTORE_PASSWORD"

./gradlew clean assembleRelease --no-build-cache

apk="$PWD/app/build/outputs/apk/release/app-release.apk"
apksigner="${ANDROID_HOME:-$HOME/Library/Android/sdk}/build-tools/37.0.0/apksigner"
if ! command -v "$apksigner" >/dev/null 2>&1; then
  apksigner="$(command -v apksigner)"
fi

certs="$("$apksigner" verify --print-certs "$apk")"
echo "$certs"
echo
echo "APK: $apk"
echo "$certs" | grep 'certificate SHA-256 digest' | head -1
