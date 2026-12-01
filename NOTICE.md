# Avis de licence — M3Notes Android

M3Notes Android est un projet **personnel, non distribué** : aucune version n'est
publiée sur le Play Store, sur F-Droid ou ailleurs, et aucun APK n'est diffusé.
Ce fichier existe pour l'exactitude des attributions, pas pour satisfaire une
obligation de distribution.

## Licence du projet

Le code de M3Notes Android est sous **GNU General Public License v3.0** (voir
`LICENSE`), parce qu'il est lié à M3 Design System, lui-même sous GPL-3.0.

## M3 Design System

Intégré comme sous-module Git dans `third_party/M3DesignSystem`,
épinglé au commit `5565ea5` — https://github.com/M3-Ecosystem/M3DesignSystem

Ce dépôt est distribué sous **GPL-3.0**. Il intègre du code de **ReadYou**
(https://github.com/Ashinch/ReadYou, également GPL-3.0), dont :

- `theme/palette/**` — génération des palettes tonales ZCAM et schémas de couleurs
  clair / sombre / AMOLED. En-têtes d'origine conservés (Kyant0 / MusicYou 2021,
  Ashinch).
- `motion/**` — transitions d'axe partagé (en-tête Apache-2.0, SOUP 2021, conservé).
- `readyou/**` — Banner, RYSelectionChip, RYExtensibleVisibility, RYDialog,
  RYSwitch, Tips, BlockButton, BlockRadioButton.
- `theme/ReadYouFonts.kt` et `res/font/google_sans_flex.ttf` — **Google Sans Flex**.
  Ce fichier de police relève de la licence Google Sans / Android Font License ;
  il n'est pas couvert par la GPL du dépôt.

## Ressources tierces de M3Notes

- **Lucide** (icônes, `app/src/main/res/drawable/ic_*.xml`) — ISC License.
  Voir `app/src/main/assets/licenses/LUCIDE.txt`.
- **Haze** (flou d'arrière-plan, `dev.chrisbanes.haze`) — Apache-2.0.
  Voir `app/src/main/assets/licenses/HAZE.txt`.

## Services tiers (non couverts par la GPL)

M3Notes utilise Firebase Authentication, Cloud Firestore et Google Drive à
l'exécution, sous les conditions d'utilisation de Google. Aucun de ces services
n'est redistribué avec ce dépôt.
