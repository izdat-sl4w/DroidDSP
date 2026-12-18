#!/system/bin/sh
# DroidDSP — activation à chaud SANS redémarrage (test uniquement, réplique l'overlay Magisk).
# À exécuter en root : sh /data/local/tmp/droiddsp/live-enable.sh
W=/data/local/tmp/droiddsp
TMP=$W/soundfx64
LIBS_TARGET=/vendor/lib64/soundfx
XML_TARGET=/vendor/etc/audio/sku_kalama/audio_effects.xml
CONF_TARGET=/vendor/etc/audio/sku_kalama/audio_effects.conf

# 1) Nettoyage des montages précédents
for t in "$LIBS_TARGET" "$XML_TARGET" "$CONF_TARGET"; do
  if grep -q " $t " /proc/mounts; then umount -l "$t" 2>/dev/null || true; fi
done
if grep -q " $TMP " /proc/mounts; then umount -l "$TMP" 2>/dev/null || true; fi

# 2) Libs : tmpfs + copie des libs d'origine + libdroiddsp.so
rm -rf "$TMP"
mkdir -p "$TMP"
mount -t tmpfs -o mode=0755 tmpfs "$TMP" || exit 1
cp -a "$LIBS_TARGET"/. "$TMP"/ || exit 1
cp -f "$W/libdroiddsp.so" "$TMP/libdroiddsp.so" || exit 1
chown -R 0:0 "$TMP"
chmod 0644 "$TMP"/*.so
chcon u:object_r:vendor_file:s0 "$TMP"/*.so 2>/dev/null || true
chcon u:object_r:vendor_file:s0 "$TMP" 2>/dev/null || true
mount -o bind "$TMP" "$LIBS_TARGET" || exit 1

# 3) Configs patchées (copie avec le bon contexte SELinux)
cp -f "$W/audio_effects.xml" "$W/sku_audio_effects.xml"
cp -f "$W/audio_effects.conf" "$W/sku_audio_effects.conf"
chown 0:0 "$W/sku_audio_effects.xml" "$W/sku_audio_effects.conf"
chmod 0644 "$W/sku_audio_effects.xml" "$W/sku_audio_effects.conf"
chcon u:object_r:vendor_configs_file:s0 "$W/sku_audio_effects.xml" "$W/sku_audio_effects.conf" 2>/dev/null || true
mount -o bind "$W/sku_audio_effects.xml" "$XML_TARGET" || exit 1
mount -o bind "$W/sku_audio_effects.conf" "$CONF_TARGET" || exit 1

# 4) Redémarrage de l'audioserver (pas de reboot complet)
killall audioserver 2>/dev/null || true
i=0
while [ $i -lt 40 ]; do
  pidof audioserver >/dev/null 2>&1 && break
  sleep 0.25
  i=$((i+1))
done
sleep 2
echo "live-enable: OK"
