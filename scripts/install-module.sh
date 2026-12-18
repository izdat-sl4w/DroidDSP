#!/usr/bin/env bash
# Installe le module Magisk sur la Thor via ADB (prend effet au prochain redémarrage).
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ADB="${ADB:-adb}"
[ -n "${ANDROID_SERIAL:-}" ] && ADB="$ADB -s $ANDROID_SERIAL"
VERSION="$(sed -n 's/^version=//p' "$ROOT/module/module.prop" | head -n1)"
VERSION="${VERSION#v}"
ZIP="$ROOT/dist/DroidDSP-v${VERSION}.zip"

[ -f "$ZIP" ] || "$ROOT/scripts/build-module.sh"
$ADB push "$ZIP" /data/local/tmp/DroidDSP.zip >/dev/null
$ADB shell 'su -c "magisk --install-module /data/local/tmp/DroidDSP.zip"'
echo "Module installé (en attente de redémarrage) : magisk --install-module a terminé."
