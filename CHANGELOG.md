# Changelog

## v0.1.0 — 2026-12-18 (jalon 1)

Premier jalon fonctionnel de DroidDSP, validé à chaud sur AYN Thor (`Thor_V1.0.0.377_20260206_165408_user`, Android 13, Magisk 31.1).

### Ajouts

- **Module Magisk `droiddsp`**
  - Overlay déclaratif de `/vendor/lib64/soundfx/libdroiddsp.so` (moteur JamesDSP v4.01, GPLv2) et de `/vendor/etc/audio/sku_kalama/audio_effects.{xml,conf}`.
  - Injection de la bibliothèque `droiddsp` et de l'effet `droiddsp` (UUID `f27317f4-c984-4de6-9a90-545759495bf2`) ; retrait du hook `music_helper` en post-traitement musique.
  - Installateur `customize.sh` : contrôles arm64 / Android ≥ 13 / plateforme `kalama` / présence de la config `sku_kalama` / conflits avec d'autres modules audio, puis permissions et résumé.
  - Aucun script au démarrage, aucun bind-mount manuel ; `uninstall.sh` nettoie les résidus de test.
  - `update.json` pour le gestionnaire de mises à jour Magisk.
- **Preset « Thor Speakers Fix »** (`presets/thor_speakers_fix.json`)
  - EQ graphique communautaire 70 Hz–16 kHz, limiteur −0,1 dB / 500 ms, post-gain +15 dB, élargisseur stéréo Liveprog 2.0.
  - Script EEL `presets/liveprog/droiddsp_stereowide.eel` original.
- **Application DroidDSP** (`com.droiddsp.app`, Kotlin + Compose Material 3, UI française)
  - Écran unique : état du moteur, interrupteur d'activation, preset Thor, réglages en direct du post-gain, du seuil et du release du limiteur.
  - Protocole AudioEffect complet pour la v0.1 : `1500`, `8888`/`12001`/`10006`/`25000`, `8888`/`12001`/`10010`/`25002`, interrupteurs `1210`/`1213`, lectures d'état `19998`–`20002` et `30000`–`30003`.
  - Accès aux API cachées via `HiddenApiBypass` (pas de `hidden_api_policy` global).
  - Service de premier plan (notification persistante, action Désactiver), ré-application au boot (`BootReceiver`), contrôle de santé toutes les 4 s avec ré-attachement automatique si l'audioserver redémarre, gestion d'erreur « bibliothèque introuvable ».
  - Signée release avec une clé locale (non versionnée).
- **Outillage**
  - `scripts/build-module.sh`, `scripts/build-app.sh`.
  - `scripts/deploy-live.sh` / `scripts/undeploy-live.sh` : validation à chaud sur la Thor via ADB, sans redémarrage (tmpfs sur `/vendor/lib64/soundfx` + bind-mount des configs + redémarrage de l'audioserver).
- **Documentation** : README, CREDITS, CHANGELOG, notes de test.

### Validé sur AYN Thor

- Chargement de la bibliothèque par l'audioserver (`dumpsys media.audio_flinger` → `Library droiddsp`, UUID et type corrects).
- Effet attaché à la sortie globale (session 0, `Enabled: y`, 48 000 Hz, 960 frames, format PCM float) ; persistance après retour au launcher.
- Désactivation : effet détaché, service arrêté, préférence `enabled=false`.
- Réglages en direct : post-gain 15 → 8 dB, release 500 → 700 ms, puis ré-application du preset (retour à 15 dB / 500 ms).
- Retrait à chaud de la bibliothèque : auto-détection en ≤ 6 s, arrêt propre du service, UI « Module absent » ; ré-activation après redéploiement.

### Limites connues

- Cible Android 13 `kalama` arm64 uniquement (pas encore de lib AIDL pour Android 14+).
- Pas encore de déploiement sans root (`PServerBinder`/ADB) ni d'app complète (effets avancés, profils par périphérique, double écran, tuile QS).
- Validation après redémarrage avec le module Magisk installé : à consigner dans `docs/TESTING.md`.
