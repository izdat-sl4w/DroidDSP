# Crédits et attributions — DroidDSP

DroidDSP s'appuie sur le travail de la communauté JamesDSP et AYN Thor. Merci à toutes les personnes listées ci-dessous.

## Moteur audio

- **JamesDSP** — James Fung ([james34602](https://github.com/james34602/JamesDSPManager)), sous licence **GPL-2.0**.
  - `module/system/vendor/lib64/soundfx/libdroiddsp.so` est une copie non modifiée de la bibliothèque arm64 `common/files/huawei/libjamesdsp.so` du module `Zackptg5/JamesDSPManager` v6.1, renommée pour DroidDSP (SHA-256 `8c81bfaccd3120e50c6d900a10028e980036fc5caabc6c42a9b5cb2b3843879b`).
  - Le protocole de paramètres et les identifiants de commandes proviennent du code source de `james34602/JamesDSPManager` (`jamesdsp.c`, `HeadsetService.java`), GPL-2.0.
  - L'implémentation Kotlin de DroidDSP (app, protocole, service) est une réécriture originale ; elle n'embarque aucun code de `timschneeb/RootlessJamesDSP` (GPL-3.0).

## Module et packaging

- **Zackptg5**, **ahrion** — module Magisk `ainur_jamesdsp` et template MMT-Extended, qui ont servi de référence pour comprendre le packaging Magisk et l'emplacement des fichiers. Les scripts du module DroidDSP (`customize.sh`, `uninstall.sh`, `update-binary` basé sur le template standard Magisk) sont propres à DroidDSP.
- **ShadoV90**, **anonymix007** — correctifs communautaires du module JamesDSP (variante v6.4, bibliothèque AIDL), cités comme référence pour les évolutions futures.
- **ThePBone / Tim Schneeberger** — app « rootfull » JamesDSP (fork de RootlessJamesDSP) et scripts communautaires, utilisés comme référence fonctionnelle pour le comportement de l'effet, sans réutilisation de code.

## Preset Thor Speakers Fix

- **Courbe GraphicEQ** : partagée par **Amphy** pour les haut-parleurs de l'AYN Thor et diffusée par **Joey's Retro Handhelds** / la communauté AYN Thor :

  ```text
  GraphicEQ: 70 -32; 110 -4.5; 120 -4; 200 -4; 300 -5; 444 -9; 600 -13.5; 700 -17; 850 -17; 1200 -18.5; 1860 -20; 2800 -19.5; 3800 -21.5; 5000 -13; 7000 -6; 9050 -0.5; 11000 0.5; 12000 -0.5; 16000 -3;
  ```

- **Limiteur / post-gain** : seuil −0,1 dB, release 500 ms, post-gain +15 dB (plafond du moteur JamesDSP), d'après les réglages publics de la communauté Thor / Retroid.
- **Script Liveprog `presets/liveprog/droiddsp_stereowide.eel`** : écrit pour DroidDSP (élargisseur mid/side standard, largeur 2.0).

## Écosystème kalama (références techniques)

- **O2P Tweaks** — [FeralAI/o2ptweaks.app](https://github.com/FeralAI/o2ptweaks.app) (GPL-2.0) et **jdsp4rp5.app** — [kokoko3k/jdsp4rp5.app](https://github.com/kokoko3k/jdsp4rp5.app) (GPL-2.0) : structure des configs `sku_kalama/audio_effects*.xml` patchées et déploiement à chaud.
- **ThorTune** — [androosio/thortune](https://github.com/androosio/thortune) (GPL-2.0) : documentation du service AYN `PServerBinder` pour le futur déploiement sans Magisk.
- **Android Open Source Project** — en-tête `audio_effect.h` / `effect_param_t`, dont une copie documentée se trouve dans `essential.h` du dépôt JamesDSP.

## Outils

- Kotlin, Jetpack Compose, Material 3, Android Gradle Plugin, Gradle.
- [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) (LSPosed), Apache-2.0, pour l'accès aux API cachées d'`AudioEffect`.

## Marques

AYN, Thor et les noms de produits associés appartiennent à leurs propriétaires respectifs. DroidDSP est un projet communautaire indépendant, sans lien avec AYN.
