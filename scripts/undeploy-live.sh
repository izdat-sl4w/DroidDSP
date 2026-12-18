#!/usr/bin/env bash
# Retire l'activation à chaud DroidDSP et relance l'audioserver.
set -euo pipefail
ADB="${ADB:-adb}"
[ -n "${ANDROID_SERIAL:-}" ] && ADB="$ADB -s $ANDROID_SERIAL"
W=/data/local/tmp/droiddsp

if $ADB shell "[ -f $W/live-disable.sh ]"; then
  $ADB shell "su -c 'sh $W/live-disable.sh'"
else
  echo "live-disable.sh absent sur l'appareil (rien à faire ?)"
fi
echo "--- Vérification : la lib ne doit plus apparaître"
$ADB shell "su -c 'dumpsys media.audio_flinger | grep -E \"Library droiddsp|f27317f4\" | head -5'" || true
