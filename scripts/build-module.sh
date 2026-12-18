#!/usr/bin/env bash
# Construit le zip du module Magisk DroidDSP dans dist/.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

VERSION="$(sed -n 's/^version=//p' module/module.prop | head -n1)"
VERSION="${VERSION#v}"
[ -n "$VERSION" ] || { echo "version introuvable dans module/module.prop" >&2; exit 1; }

OUT="$ROOT/dist"
BUILD="$ROOT/build/module"
ZIP="$OUT/DroidDSP-v${VERSION}.zip"

rm -rf "$BUILD"
mkdir -p "$BUILD" "$OUT"

# Module (sans artefacts locaux)
( cd module && tar -cf - --exclude '.DS_Store' . ) | ( cd "$BUILD" && tar -xf - )

# Presets embarqués dans le module (copie de référence, en plus de l'app)
mkdir -p "$BUILD/presets"
( cd presets && tar -cf - --exclude '.DS_Store' . ) | ( cd "$BUILD/presets" && tar -xf - )

# Permissions
find "$BUILD" -type d -exec chmod 0755 {} +
find "$BUILD" -type f -exec chmod 0644 {} +
chmod 0755 "$BUILD/META-INF/com/google/android/update-binary" "$BUILD/customize.sh" "$BUILD/uninstall.sh"

rm -f "$ZIP"
( cd "$BUILD" && zip -r -X -q "$ZIP" . -x '.DS_Store' )

echo "SHA-256 : $(shasum -a 256 "$ZIP" | awk '{print $1}')"
echo "→ $ZIP"
