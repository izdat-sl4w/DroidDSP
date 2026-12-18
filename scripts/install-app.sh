#!/usr/bin/env bash
# Installe / met à jour l'APK DroidDSP sur l'appareil via ADB.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ADB="${ADB:-adb}"
[ -n "${ANDROID_SERIAL:-}" ] && ADB="$ADB -s $ANDROID_SERIAL"
VERSION="$(sed -n 's/^version=//p' "$ROOT/module/module.prop" | head -n1)"
VERSION="${VERSION#v}"
APK="$ROOT/dist/DroidDSP-v${VERSION}.apk"

[ -f "$APK" ] || "$ROOT/scripts/build-app.sh"
$ADB install -r "$APK"
$ADB shell 'pm grant com.droiddsp.app android.permission.POST_NOTIFICATIONS 2>/dev/null || true'
echo "DroidDSP installé : $APK"
