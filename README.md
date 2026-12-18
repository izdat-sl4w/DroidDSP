# DroidDSP

**Moteur audio système (base JamesDSP) + preset « Thor Speakers Fix » pour AYN Thor et handhelds Snapdragon 8 Gen 2 (`kalama`).**

[![Statut](https://img.shields.io/badge/statut-v0.1.0%20(jalon%201)-5EEAD4)](CHANGELOG.md)
[![Licence](https://img.shields.io/badge/licence-GPL--2.0-blue)](LICENSE)
[![Cible](https://img.shields.io/badge/cible-AYN%20Thor%20%C2%B7%20kalama%20%C2%B7%20Android%2013-orange)](#compatibilit%C3%A9)

> Projet communautaire indépendant, sans affiliation avec AYN. Le bootloader doit être déverrouillé et Magisk installé.

## Ce que fait DroidDSP

- **Module Magisk `droiddsp`** : overlay propre et déclaratif de `/vendor/lib64/soundfx/libdroiddsp.so` (moteur JamesDSP, GPLv2) et de `/vendor/etc/audio/sku_kalama/audio_effects.{xml,conf}` (ajout de la lib/effet `droiddsp`, retrait du hook `music_helper`). Aucun script au boot, aucun bind-mount manuel, désinstallation propre.
- **Preset « Thor Speakers Fix »** embarqué dans l'app : la courbe communautaire AYN Thor (EQ graphique 70 Hz–16 kHz, limiteur −0,1 dB / 500 ms, post-gain +15 dB, élargissement stéréo 2.0) appliquée en un geste.
- **App DroidDSP** (Kotlin + Jetpack Compose, UI française) : activation/désactivation du moteur, application du preset, réglages en direct du post-gain et du limiteur, notification persistante, ré-application automatique au démarrage, auto-réparation si l'audioserver redémarre.
- **Sans root plus tard** : la feuille de route prévoit le même déploiement via le service AYN `PServerBinder` ou ADB (jalon 3).

## Aperçu

| Écran principal (actif) | Réglages de sortie |
| --- | --- |
| ![Écran principal DroidDSP](docs/img/screen-main.png) | ![Réglages de sortie](docs/img/screen-output.png) |

## Installation

### Prérequis

- AYN Thor ou autre handheld Snapdragon 8 Gen 2 (`kalama`) sous Android 13 (API 33), arm64 — validé sur **AYN Thor, firmware `Thor_V1.0.0.377_20260206_165408_user`, Magisk 31.1**.
- **Aucun autre module audio** patchant `audio_effects` (JamesDSP/Ainur, AML, etc.) : l'installateur refuse de continuer s'il en détecte un.
- `/vendor/etc/audio/sku_kalama/audio_effects.xml` présent (vérifié par l'installateur).

### 1. Module Magisk

Télécharger `DroidDSP-v0.1.0.zip` depuis les releases, puis :

- **Via Magisk** : Modules → Installer depuis le stockage → choisir le zip → redémarrer.
- **Via ADB** :

```bash
adb push DroidDSP-v0.1.0.zip /data/local/tmp/
adb shell 'su -c "magisk --install-module /data/local/tmp/DroidDSP-v0.1.0.zip"'
adb reboot
```

### 2. Application

```bash
adb install -r DroidDSP-v0.1.0.apk
```

Ouvrir **DroidDSP**, autoriser les notifications, puis toucher **« Activer avec le preset Thor »** (ou l'interrupteur du moteur). L'effet s'attache à la sortie globale et reste actif en arrière-plan (service de premier plan).

### Désinstallation

- Retirer le module dans Magisk (ou `adb shell 'su -c "magisk --remove-module droiddsp"'`) puis redémarrer : l'overlay et la bibliothèque disparaissent.
- Désinstaller l'app : `adb uninstall com.droiddsp.app`.

## Preset Thor Speakers Fix

| Paramètre | Valeur |
| --- | --- |
| EQ à réponse arbitraire (`GraphicEQ`) | 19 points de 70 Hz à 16 kHz (courbe communautaire AYN Thor) |
| Limiteur — seuil | −0,10 dB |
| Limiteur — release | 500 ms |
| Post-gain | +15,0 dB (plafond du moteur) |
| Liveprog `stereowide` | Élargisseur mid/side, largeur 2.0 (script DroidDSP) |

**À savoir**
- Ce preset est réglé pour les **haut-parleurs internes** du Thor : il coupe les fréquences problématiques et laisse le limiteur + le post-gain apporter du volume et de la clarté. Pour un casque, baissez le post-gain (les réglages sont modifiables en direct dans l'app).
- Les petits haut-parleurs du Thor ne produisent pas de vrai grave ; la distorsion à volume maximal est une limite matérielle.
- La courbe `GraphicEQ` provient de la communauté AYN Thor (Amphy / Joey's Retro Handhelds) ; voir [CREDITS.md](CREDITS.md).

## Fonctionnement

```text
App DroidDSP (Compose, FR)
   │  AudioEffect(UUID f27317f4-…) + setParameter / getParameter
   ▼
AudioFlinger / audioserver (Android 13)
   │  effet global, session 0, INSERT_FIRST
   ▼
/vendor/lib64/soundfx/libdroiddsp.so  (JamesDSP v4.01, GPLv2)
   │  EQ graphique + Liveprog + limiteur + post-gain
   ▼
Sortie audio (enceintes, casque, Bluetooth)
```

- **Moteur** : `libdroiddsp.so` est une copie non modifiée de la bibliothèque arm64 de JamesDSP (`common/files/huawei/libjamesdsp.so` du module `Zackptg5/JamesDSPManager` v6.1), renommée. Elle expose l'API `audio_effect_library_t` d'Android.
- **Protocole** : l'app envoie les paramètres par `EFFECT_CMD_SET_PARAM` (commande 32 bits + valeur) : `1500` (limiteur/post-gain, 3 floats), `8888`/`12001`/`10006`/`25000` (EQ graphique par blocs de 256 octets), `8888`/`12001`/`10010`/`25002` (Liveprog), `1210`/`1213` (interrupteurs), etc. Détail dans [`DroidDspProtocol.kt`](android/app/src/main/java/com/droiddsp/app/engine/DroidDspProtocol.kt).
- **API cachées** : le constructeur `AudioEffect(UUID, UUID, int, int)` et `setParameter(byte[], byte[])` sont appelés par réflexion ; l'app lève l'exemption avec `HiddenApiBypass` (aucun réglage global `hidden_api_policy` nécessaire).
- **Persistance** : le service de premier plan `DroidDspService` garde l'effet attaché, un contrôle de santé le ré-attache si l'audioserver redémarre, et `BootReceiver` le relance au démarrage si DroidDSP était actif.

## Compatibilité

| Élément | v0.1.0 |
| --- | --- |
| Appareils | AYN Thor (validé) ; autres handhelds `kalama` / `sku_kalama` Android 13 (ex. AYN Odin 2 Portal) à confirmer |
| Android | 13 (API 33) — validé ; API > 33 acceptée par l'installateur mais non testée |
| Architecture | arm64 uniquement (`lib64/soundfx`) |
| Root | Magisk (validé 31.1) ; déploiement sans root via `PServerBinder`/ADB prévu au jalon 3 |
| AIDL | non inclus (la variante AIDL de JamesDSP n'est pas nécessaire sur Android 13 `kalama`) |

## Développement

```text
module/                 module Magisk (overlay vendor, installateur)
presets/                preset JSON + script EEL, partagés app/module
android/                projet Gradle (Kotlin, Compose Material 3)
scripts/                build-module.sh, build-app.sh, deploy-live.sh, undeploy-live.sh, device/
docs/                   notes d'architecture et de test
```

### Construire

```bash
./scripts/build-module.sh     # → dist/DroidDSP-v0.1.0.zip
./scripts/build-app.sh        # → dist/DroidDSP-v0.1.0.apk
```

- **Module** : `zip`, `shasum` (macOS/Linux).
- **App** : JDK 17+ (testé JDK 21), Android SDK avec la plateforme API 36 et les build-tools, Gradle 8.14.3 (wrapper fourni). Si `android/keystore.properties` existe, l'APK release est signé avec cette clé ; sinon il est signé avec la clé debug. Ne committez jamais de clé de signature.
- Exemple de `android/keystore.properties` :

```properties
storeFile=/chemin/absolu/vers/release.keystore
storePassword=…
keyAlias=droiddsp
keyPassword=…
```

### Tester sans redémarrer la Thor

`scripts/deploy-live.sh` pousse la lib et les configs patchées dans `/data/local/tmp/droiddsp`, monte un `tmpfs` sur `/vendor/lib64/soundfx` (libs d'origine + `libdroiddsp.so`), bind-monte les configs patchées puis relance l'audioserver — sans toucher au module Magisk ni redémarrer l'appareil. `scripts/undeploy-live.sh` retire ces montages. Un reboot efface tout montage à chaud.

### Feuille de route

- **Jalon 1 (v0.1.0)** : module Magisk propre + preset Thor + app Compose de contrôle (activer/désactiver, preset, limiteur, post-gain, notification, boot, auto-réparation).
- **Jalon 2** : app complète (tous les effets JamesDSP : EQ graphique éditable, bass boost, compandeur, convolver, DDC, Liveprog, profils par périphérique, import/export JSON, panneau écran inférieur, tuile Quick Settings, FR/EN).
- **Jalon 3** : déploiement sans root via `PServerBinder` (Thor / Odin 2 Portal) ou ADB, ré-appliqué au boot.
- **Jalon 4** : moteur allégé arm64-only, mesure latence/CPU, fonctions DSP supplémentaires.

## Limites connues (v0.1.0)

- L'overlay remplace le fichier `audio_effects.xml` du firmware `.377` ; après une mise à jour firmware, réinstaller / vérifier le module.
- Un seul effet global est géré (session 0) ; pas de mode par session comme dans l'app JamesDSP d'origine.
- L'app est en français uniquement.
- Les réglages de sortie (post-gain, seuil, release) sont sauvegardés, mais le preset n'est pas encore éditable/exportable en JSON depuis l'interface.
- La compatibilité avec un appareil `kalama` autre que la Thor (Odin 2 Portal, etc.) n'a pas encore été testée physiquement.
- Le fichier `audio_effects.conf` (legacy) est patché par cohérence ; Android 13 `kalama` charge en réalité le `.xml`.

## Licence et crédits

Projet distribué sous **[GPL-2.0](LICENSE)**, comme le moteur JamesDSP qu'il embarque. Voir [CREDITS.md](CREDITS.md) pour les attributions détaillées (James Fung, Zackptg5/ahrion, communauté AYN Thor, O2P Tweaks, ThorTune, etc.).

Modifier un appareil rooté comporte des risques (perte de données, audio inutilisable après une mise à jour). Sauvegardez vos données et sachez restaurer votre Thor avant toute manipulation.
