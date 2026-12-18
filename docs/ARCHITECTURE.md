# Notes d'architecture — DroidDSP v0.1

## 1. Chaîne audio

```text
Activité Compose ──Intent──▶ DroidDspService (premier plan, processus com.droiddsp.app)
                                   │
                                   ▼
                        DroidDspEngine (singleton, réflexion)
                                   │  AudioEffect(UUID type, UUID effet, 0, 0)
                                   │  setParameter(byte[4] cmd, byte[] valeur)
                                   ▼
                     AudioFlinger / Effect HAL (audioserver)
                                   │  effet INSERT_FIRST sur la sortie globale
                                   ▼
                 /vendor/lib64/soundfx/libdroiddsp.so (JamesDSP v4.01)
                     ├─ EQ à réponse arbitraire (GraphicEQ)
                     ├─ Liveprog EEL (droiddsp_stereowide.eel)
                     └─ Limiteur + post-gain (commande 1500)
```

## 2. Overlay Magisk

Le module installe dans `system/vendor/` (monté par Magisk au prochain démarrage) :

| Fichier module | Cible sur l'appareil | Rôle |
| --- | --- | --- |
| `system/vendor/lib64/soundfx/libdroiddsp.so` | `/vendor/lib64/soundfx/libdroiddsp.so` | Moteur JamesDSP arm64 (copie non modifiée) |
| `system/vendor/etc/audio/sku_kalama/audio_effects.xml` | `/vendor/etc/audio/sku_kalama/audio_effects.xml` | Config réellement chargée par l'Effect HAL sur Thor |
| `system/vendor/etc/audio/sku_kalama/audio_effects.conf` | `/vendor/etc/audio/sku_kalama/audio_effects.conf` | Config legacy, patchée par cohérence |

Différences avec la config stock du firmware `.377` :

- ajout de `<library name="droiddsp" path="libdroiddsp.so"/>` ;
- ajout de `<effect name="droiddsp" library="droiddsp" uuid="f27317f4-c984-4de6-9a90-545759495bf2"/>` ;
- suppression de `<apply effect="music_helper"/>` dans `<postprocess><stream type="music">`.

Le `.conf` reçoit les blocs `droiddsp` équivalents dans `libraries` et `effects`.

Aucun `service.sh` / `post-fs-data.sh` n'est nécessaire : Magisk monte l'overlay avant le démarrage d'`audioserver`.

## 3. Protocole de paramètres

L'app ouvre l'effet via le constructeur caché `AudioEffect(UUID type, UUID uuid, int priority, int audioSession)` avec `type = f98765f4-c321-5de6-9a45-123459495ab2`, `uuid = f27317f4-c984-4de6-9a90-545759495bf2`, priorité 0, session 0 (sortie globale).

Chaque `EFFECT_CMD_SET_PARAM` porte une commande (int32 little-endian) et une valeur :

| Commande | Type valeur | Usage |
| --- | --- | --- |
| `1500` | 3 floats | seuil limiteur (dB), release (ms), post-gain (dB) — bornés côté moteur : seuil ≤ −0,09 dB, post-gain ∈ [−15, +15] dB |
| `1200`…`1213` | short | interrupteurs des modules (compandeur, bass boost, EQ FIR, reverb, stéréo, convolver, lampe, BS2B, EQ arbitraire `1210`, DDC `1212`, Liveprog `1213`) |
| `8888` | 2 ints | allocation du buffer chaîne : nombre de blocs, taille (256) |
| `12001` | 256 octets | bloc de chaîne ASCII (complété par des zéros) |
| `10006` / `10010` | short 1 | commit EQ arbitraire / Liveprog (déclenche le parsing et la compilation) |
| `25000` / `25002` | int | hash CRC32 stocké dans le moteur pour l'EQ arbitraire / Liveprog |
| `12000`, `9999`, `10004`, `25003`, `10009`, `25001` | — | réservés au convolver / DDC (jalon 2) |

Lecture d'état (`EFFECT_CMD_GET_PARAM`, valeur de 4 octets) : `19998` compteur de commits, `19999` taille de bloc, `20000` taille max, `20001` fréquence d'échantillonnage, `20002` PID du processus hôte du moteur, `30000`–`30003` hashes.

### Séquence d'application du preset

1. `setEnabled(true)` (l'effet est créé et activé).
2. `1500` : seuil, release, post-gain.
3. Tous les interrupteurs à `0`.
4. EQ graphique : `8888` → `12001` × N → `10006` → `25000` (CRC32) → `1210 = 1`.
5. Liveprog : `8888` → `12001` × N → `10010` → `25002` (CRC32) → `1213 = 1`.

Les hash sont comparés côté app (comme dans l'app d'origine) ; le moteur les stocke et les restitue via `GET_PARAM`.

## 4. Cycle de vie de l'app

- `DroidDspService` (premier plan, type `mediaPlayback`) détient l'effet via `DroidDspEngine` ; il reçoit les actions `ENABLE`, `DISABLE`, `APPLY_PRESET`, `UPDATE_OUTPUT`, `START`.
- `DroidDspPrefs` (SharedPreferences `droiddsp`) persiste l'état voulu (`enabled`) et la configuration courante.
- `BootReceiver` démarre le service au `BOOT_COMPLETED` (et `MY_PACKAGE_REPLACED`) si `enabled`.
- Contrôle de santé toutes les 4 s : `refreshInfo()` lit `20001`/`20002` ; si le moteur ne répond plus, l'effet est relâché puis la configuration est ré-appliquée (ou le service s'arrête proprement et prévient l'UI si la bibliothèque a disparu).

## 5. Test à chaud sans redémarrage

`scripts/deploy-live.sh` reproduit l'overlay sans module Magisk :

1. `tmpfs` sur `/data/local/tmp/droiddsp/soundfx64`, copie de `/vendor/lib64/soundfx/*` + `libdroiddsp.so`, `chcon vendor_file`, bind-mount sur `/vendor/lib64/soundfx` ;
2. bind-mount de `audio_effects.xml` et `.conf` patchés (contexte `vendor_configs_file`) sur `/vendor/etc/audio/sku_kalama/` ;
3. `killall audioserver` puis attente du redémarrage.

`scripts/undeploy-live.sh` démonte les trois cibles et le tmpfs, puis relance l'audioserver. Un redémarrage complet efface également tous ces montages.
