# Tests — DroidDSP v0.1.0

## Environnement

- Appareil : **AYN Thor** (`dd1b53ff`), Snapdragon 8 Gen 2 (`kalama`), Android 13 (SDK 33), firmware `Thor_V1.0.0.377_20260206_165408_user`, kernel 5.15.123, pages 4 Ko, SELinux permissif.
- Root : **Magisk 31.1 (31100)**, `su` autorisé à ADB shell. Aucun autre module audio (seul `thor_wifi_v43` présent).
- Config audio d'origine : `/vendor/etc/audio/sku_kalama/audio_effects.xml` (Qualcomm `audio_effects_conf v2.0`) + `audio_effects.conf`.
- `com.thor.audiounlocker` 7.4.0 désinstallé à la demande de l'opérateur avant les tests.

## 1. Validation à chaud (sans reboot, sans module Magisk)

Déploiement : `scripts/deploy-live.sh` (tmpfs + bind-mounts + `killall audioserver`).

| Vérification | Résultat |
| --- | --- |
| Bibliothèque chargée | `dumpsys media.audio_flinger` → `Library droiddsp`, `path: /vendor/lib64/soundfx/libdroiddsp.so`, « JamesDSP v4.01 / James Fung », UUID `f27317f4-…`, TYPE `f98765f4-…` |
| Effet créé | Chaîne d'effet globale : `Enabled: y`, connecté en `insert`, `insert pref: first`, 1 client (pid de l'app), 48 000 Hz, stéréo, `AUDIO_FORMAT_PCM_FLOAT`, 960 frames |
| UI initiale | « Prêt », « Module détecté », preset Thor affiché (capture d'écran) |
| Activation via interrupteur | « Actif », 48 000 Hz, bloc 128, PID moteur, chips « EQ graphique » + « Stéréo » ; notification FGS `foregroundId=4242` |
| Sortie du premier plan (HOME) | Effet toujours attaché (`UUID` présent 2× dans `dumpsys` : lib + effet) |
| Désactivation via interrupteur | Effet détaché (UUID présent 1×), service arrêté, `enabled=false` dans SharedPreferences |
| Réglages en direct | Tap release → 700 ms ; tap post-gain → +8,0 dB ; préférences et UI à jour ; bouton repasse à « Appliquer le preset Thor » |
| Ré-application du preset | Retour à 500 ms / +15,0 dB, badge « Appliqué » |
| Retrait à chaud de la lib | Après `undeploy-live` (arrêt audioserver), auto-détection ≤ 6 s : service arrêté, `enabled=false`, UI « Module absent » + message d'erreur |
| Redéploiement à chaud | Message d'erreur effacé, « Prêt » ; activation → effet de nouveau attaché |

Aucune erreur `DroidDspEngine`/`DroidDspService`/`FATAL` dans `logcat` pendant ces manipulations.

## 2. Validation du module Magisk (après redémarrage)

À compléter après l'installation du zip via `magisk --install-module` et le redémarrage autorisé par l'opérateur :

- [ ] `magisk --install-module` : sortie de `customize.sh` sans erreur, module dans `/data/adb/modules/droiddsp`.
- [ ] Après reboot : `/vendor/lib64/soundfx/libdroiddsp.so` et `audio_effects.xml` patché visibles, `Library droiddsp` chargée.
- [ ] Service relancé au boot par `BootReceiver`, effet attaché, preset ré-appliqué.
- [ ] Suppression du module + reboot : plus de bibliothèque, plus d'effet, app affiche « Module absent ».

## 3. Tests restant à faire côté opérateur

- Écoute du preset Thor sur les haut-parleurs internes (musique/jeu) : activation/désactivation pour confirmer le gain de clarté/volume.
- Test avec casque / Bluetooth (baisser le post-gain via le curseur).
- Installation propre via l'interface Magisk (en plus de `magisk --install-module`).
- Test sur un second appareil `kalama` (ex. Odin 2 Portal) si disponible.
