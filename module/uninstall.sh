#!/system/bin/sh
# DroidDSP — nettoyage à la désinstallation.
# L'overlay (/vendor + libdroiddsp.so) est retiré par Magisk au prochain redémarrage.
rm -rf /data/local/tmp/droiddsp 2>/dev/null
exit 0
