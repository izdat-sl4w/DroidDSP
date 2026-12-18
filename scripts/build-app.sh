#!/usr/bin/env bash
# Construit l'APK DroidDSP (release signée si android/keystore.properties existe, sinon debug).
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT/android"

VERSION="$(sed -n 's/^version=//p' "$ROOT/module/module.prop" | head -n1)"
VERSION="${VERSION#v}"

if [ -x "./gradlew" ]; then
  GRADLE="./gradlew"
else
  GRADLE="${GRADLE_BIN:-gradle}"
fi

"$GRADLE" --no-daemon :app:assembleRelease

SRC="app/build/outputs/apk/release/app-release.apk"
[ -f "$SRC" ] || { echo "APK introuvable : $SRC" >&2; exit 1; }

mkdir -p "$ROOT/dist"
DST="$ROOT/dist/DroidDSP-v${VERSION}.apk"
cp -f "$SRC" "$DST"
echo "SHA-256 : $(shasum -a 256 "$DST" | awk '{print $1}')"
echo "→ $DST"
