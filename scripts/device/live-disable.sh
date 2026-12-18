#!/system/bin/sh
# DroidDSP — retire les montages de test à chaud et relance l'audioserver.
# À exécuter en root : sh /data/local/tmp/droiddsp/live-disable.sh
W=/data/local/tmp/droiddsp
for t in /vendor/lib64/soundfx /vendor/etc/audio/sku_kalama/audio_effects.xml /vendor/etc/audio/sku_kalama/audio_effects.conf; do
  if grep -q " $t " /proc/mounts; then umount -l "$t" 2>/dev/null || true; fi
done
if grep -q " $W/soundfx64 " /proc/mounts; then umount -l "$W/soundfx64" 2>/dev/null || true; fi
rm -rf "$W/soundfx64"
killall audioserver 2>/dev/null || true
sleep 2
echo "live-disable: OK"
