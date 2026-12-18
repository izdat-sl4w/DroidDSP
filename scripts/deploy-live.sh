#!/usr/bin/env bash
# Active DroidDSP à chaud sur la Thor via ADB, sans redémarrage et sans installer le module.
# Réplique l'overlay Magisk : tmpfs sur /vendor/lib64/soundfx + bind-mount des configs.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ADB="${ADB:-adb}"
[ -n "${ANDROID_SERIAL:-}" ] && ADB="$ADB -s $ANDROID_SERIAL"
W=/data/local/tmp/droiddsp

$ADB shell "rm -rf $W && mkdir -p $W"
$ADB push "$ROOT/module/system/vendor/lib64/soundfx/libdroiddsp.so" "$W/libdroiddsp.so" >/dev/null
$ADB push "$ROOT/module/system/vendor/etc/audio/sku_kalama/audio_effects.xml" "$W/audio_effects.xml" >/dev/null
$ADB push "$ROOT/module/system/vendor/etc/audio/sku_kalama/audio_effects.conf" "$W/audio_effects.conf" >/dev/null
$ADB push "$ROOT/scripts/device/live-enable.sh" "$W/live-enable.sh" >/dev/null
$ADB push "$ROOT/scripts/device/live-disable.sh" "$W/live-disable.sh" >/dev/null

$ADB shell "su -c 'sh $W/live-enable.sh'"
echo "--- Effet chargé ?"
$ADB shell "su -c 'dumpsys media.audio_flinger | grep -E \"Library droiddsp|f27317f4|droiddsp\" | head -10'"
