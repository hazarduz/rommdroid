#!/usr/bin/env bash
# Fails if the release APK lost what the emulator needs at runtime.
# Usage: scripts/check-release-apk.sh path/to/app.apk
set -euo pipefail
apk="$1"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
dexdump="$(ls -d "$sdk"/build-tools/*/ | sort -V | tail -1)dexdump"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
unzip -q -o "$apk" 'classes*.dex' -d "$work"
for d in "$work"/classes*.dex; do "$dexdump" -a "$d" 2>/dev/null; done > "$work/dump.txt"
lifecycle=$(grep -c "Landroidx/lifecycle/OnLifecycleEvent;" "$work/dump.txt" || true)
echo "@OnLifecycleEvent annotations kept: $lifecycle"
if [ "$lifecycle" -lt 3 ]; then
  echo "ERROR: GLRetroView lifecycle annotations were stripped; games would not start." >&2
  exit 1
fi
listing="$(unzip -l "$apk")"
for lib in arm64-v8a armeabi-v7a; do
  grep -q "lib/$lib/liblibretrodroid.so" <<<"$listing" || { echo "ERROR: missing lib/$lib/liblibretrodroid.so" >&2; exit 1; }
done
echo "Release APK OK"
