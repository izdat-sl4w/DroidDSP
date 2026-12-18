#!/system/bin/sh
# DroidDSP v0.1.x — installateur Magisk (kalama / arm64 / Android 13+)

ui_print "*******************************"
ui_print "  DroidDSP v0.1.0"
ui_print "  Moteur audio système (base JamesDSP)"
ui_print "*******************************"

# --- Architecture ---
if [ "$ARCH" != "arm64" ] || [ "$IS64BIT" != "true" ]; then
  abort "! Architecture non supportée ($ARCH) : DroidDSP v0.1 requiert arm64."
fi
ui_print "- Architecture : arm64"

# --- Version Android ---
if [ "$API" -lt 33 ]; then
  abort "! Android API $API non supporté : DroidDSP v0.1 requiert Android 13 (API 33) ou plus."
fi
if [ "$API" -eq 33 ]; then
  ui_print "- Android API 33"
else
  ui_print "! Android API $API : validé sur API 33 (Android 13), à tester sur cette version."
fi

# --- Plateforme kalama ---
SKU="$(getprop ro.boot.product.vendor.sku)"
[ -z "$SKU" ] && SKU="$(getprop ro.vendor.product.sku)"
[ -z "$SKU" ] && SKU="$(getprop ro.board.platform)"
if [ "$SKU" != "kalama" ]; then
  abort "! Plateforme '$SKU' non supportée : DroidDSP v0.1 vise kalama (Snapdragon 8 Gen 2)."
fi
ui_print "- Plateforme : kalama"

# --- Config audio d'origine ---
if [ -f /vendor/etc/audio/sku_kalama/audio_effects.xml ] || [ -f /system/vendor/etc/audio/sku_kalama/audio_effects.xml ]; then
  ui_print "- Config audio : /vendor/etc/audio/sku_kalama/audio_effects.xml"
else
  abort "! Config /vendor/etc/audio/sku_kalama/audio_effects.xml introuvable : appareil non supporté."
fi

# --- Conflits audio (autres modules Magisk actifs ou en attente) ---
CONFLICT=""
for d in /data/adb/modules/* /data/adb/modules_update/*; do
  [ -d "$d" ] || continue
  id="$(basename "$d")"
  case "$id" in droiddsp|.*) continue ;; esac
  [ -f "$d/disable" ] && continue
  if [ "$id" = "aml" ] || find "$d/system" -type f \( -name '*audio_effects*.xml' -o -name '*audio_effects*.conf' \) 2>/dev/null | grep -q .; then
    CONFLICT="$CONFLICT $id"
  fi
done
if [ -n "$CONFLICT" ]; then
  ui_print "! Modules audio concurrents détectés :$CONFLICT"
  abort "! Désactive ou supprime ces modules (ex. JamesDSP/Ainur/AML) puis relance l'installation."
fi
ui_print "- Aucun module audio concurrent"

# --- Permissions ---
set_perm_recursive "$MODPATH" 0 0 0755 0644

ui_print "- Effet  : /vendor/lib64/soundfx/libdroiddsp.so"
ui_print "- Config : overlay déclaratif (aucun script au boot)"
ui_print "- Preset : Thor Speakers Fix (app DroidDSP)"
ui_print ""
ui_print "- Installation terminée. Redémarre pour activer DroidDSP."
