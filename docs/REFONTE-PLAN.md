# Plan de refonte visuelle — M3Notes Android × M3 Design System

**Statut : proposition à valider. Aucun code n'a été écrit ni modifié.**
Branche de travail : `arena/b6bcacf1-m3notes-android` (base `d597e0f`, `main`, version 0.5.3).
Source d'identité visuelle : [M3-Ecosystem/M3DesignSystem](https://github.com/M3-Ecosystem/M3DesignSystem) (`main` = `5565ea5`, 0.4.0 de développement, non publié sur un dépôt Maven).

---

## 1. Objectif

Aligner toute l'interface de M3Notes Android sur le Design System M3, avec :

1. **Une identité unique et cohérente** : plus de valeurs de couleurs, rayons, typographies et espacements recopiés dans l'application ; tout passe par les tokens du DS.
2. **Une navigation qui reflète l'usage réel** : aujourd'hui, favoris / archives / corbeille / coffre / thème / export / déconnexion sont tous entassés dans la barre supérieure et un menu `⋮`. La refonte les répartit entre une barre de navigation basse et un vrai écran Réglages.
3. **Des écrans découpés** : `EditorScreen.kt` fait 731 lignes et 7 fichiers dépassent 150 lignes ; les écrans deviennent des assemblages de composants DS plus des composants métier isolés.
4. **Zéro changement fonctionnel** : Firestore, Drive, coffre chiffré, lecteur, rappels, partage, exports, OCR, vidéo restent identiques au bit près. La refonte est **strictement visuelle et structurelle**.

---

## 2. Périmètre et non-objectifs

### Dans le périmètre
- Module/thème et tokens (couleurs, formes, typographie, mouvement).
- Barres (haut/bas), navigation, menus, feuilles modales, dialogues.
- Les 5 écrans Compose + le lecteur (`ReaderActivity`) + le widget.
- Extraction de composants métier (carte de note, barre d'outils d'édition, tuile de pièce jointe).
- États vides, états de chargement, messages d'erreur, accessibilité.
- CI de vérification (le build local n'est pas possible ici, voir §9).

### Hors périmètre
- Modèle de données, schéma Firestore, format du coffre, synchronisation Drive.
- Authentification (hors habillage de `LoginScreen`).
- Ajout/suppression de fonctionnalités.
- Migration vers un autre design system (Material Expressive complet, ou autre).
- Réécriture du moteur Markdown (`MarkdownText`, `MarkdownBlocks`) — seuls ses *wrappers* visuels changent.

---

## 3. État des lieux du code actuel

### 3.1 Inventaire des surfaces UI

| Fichier | Lignes | Rôle | Problème principal |
|---|---|---|---|
| `ui/screens/EditorScreen.kt` | 731 | Édition + lecture + outils + panneaux | Monolithe : 1 composable, ~20 états locaux, 3 dialogues inline |
| `ui/AppViewModel.kt` | 580 | État global + actions | Porte aussi des décisions d'UI (viewMode, tri, thème) — reste **inchangé** |
| `ui/components/MarkdownText.kt` | 274 | Rendu Markdown | Styles codés en dur, indépendants du thème |
| `ui/screens/NotesScreen.kt` | 155 | Accueil | 4 `IconButton` + menu `⋮` de 8 entrées dans la barre haute ; recherche, chips, tri empilés |
| `ui/screens/VaultScreen.kt` | 150 | Coffre | Formulaires `OutlinedTextField` ad hoc |
| `ui/screens/BackupScreen.kt` | 82 | Export / sauvegarde | Boutons plats, pas de hiérarchie |
| `ui/screens/LoginScreen.kt` | 100 | Connexion | Idem |
| `ui/components/NoteCard.kt` | 82 | Carte de note | Rayons 12 dp, `Serif` en dur, palette Keep |
| `ui/theme/Theme.kt` | 110 | Thème | **Duplique à l'identique** les tokens de `M3OriginalTheme` du DS + 4 fonctions de couleur de notes |
| `ui/components/Glass.kt` / `GlassScaffold.kt` | 81 / 45 | Flou Haze | Rayons/opacités en dur (14 dp, 0.88, 24 dp) |
| `reader/ReaderActivity.kt` | 258 | Lecteur de fichiers | Réutilise `GlassScaffold`, styles locaux |
| `video/VideoDialog.kt`, `VoiceNoteDialog.kt` | 203 / 81 | Média | Dialogues sur mesure |

### 3.2 Constat clé
`ui/theme/Theme.kt` **recopie exactement** `TokenLight`/`TokenDark`/`TokenShapes` du Design System (mêmes valeurs hex, mêmes rayons 4/8/12/16/24). Autrement dit : **le DS est déjà l'ADN visuel de l'app**, mais dupliqué à la main, sans les composants. La refonte consiste donc à supprimer la copie et à brancher la vraie bibliothèque — c'est un gain net, pas un changement d'identité brutal.

Points durs identifiés :
- **Palette de notes (12 couleurs type Keep)** : `noteColor`, `noteEditorColor`, `noteInk`, `noteColorName`. Spécifique au produit, absente du DS → à conserver **mais déplacée** dans un fichier de tokens « métier ».
- **Effet verre (Haze)** : le DS n'a **aucune** notion de flou. Décision à prendre (D4).
- **Typographie** : l'app force `SansSerif` + `Serif` pour le corps des notes ; le DS ReadYou impose **Google Sans Flex** (police embarquée dans le DS).
- **Icônes** : 44 drawables Lucide maison ; le DS tire ses icônes de `material-icons-extended`.
- **Recherche d'icônes pleines** : `M3NavigationBar` et `M3FilterBar` attendent `icon` *et* `selectedIcon` (variante pleine) → quelques drawables à ajouter.

---

## 4. Ce que M3DesignSystem fournit

### 4.1 Thèmes
| API | Contenu |
|---|---|
| `M3AdaptiveTheme(style, darkTheme, dynamicColor, accentColor, readYouFontFamily, readYouThemeIndex, readYouAmoled)` | Point d'entrée unique |
| `M3OriginalTheme(...)` → alias `M3Theme(...)` | Palette historique **identique** à l'actuelle (bleu 4F6F9F / sable EEEAE1), formes 4→24 dp, `MotionScheme.standard()` |
| `ReadYouTheme(darkTheme, accentColor, themeIndex, amoled)` | Palettes tonales ZCAM générées (0 bleu, 1 rose, 2 violet, 3 jaune, 4 vert 3C6A1C, 5 fond d'écran), Google Sans Flex, formes jusqu'à **28 dp**, `MotionScheme.expressive()` |
| `M3PalettePicker` | Sélecteur de palette (= index du thème) + AMOLED |

### 4.2 Tokens
`TokenLight` / `TokenDark` / `TokenShapes` / `ReadYouShapes` / `ReadYouShape` (`card` 24, `largeCard` 32, `field` 20, `pill`, `sheet` 28 en haut) / `Space.s1…s8` / `Alpha` / `M3Dimensions` (bouton 48 dp, champ 56 dp, contenu max 640 dp, padding écran 16 dp).

### 4.3 Composants utilisables directement (38)
`M3Button`, `M3OutlinedButton`, `M3Card`, `M3Surface` (+ `M3SurfaceStyle`), `M3TopBar`, `M3LargeTopBar`, `M3NavigationBar`, `M3FilterBar` (+ 4 styles, `M3FilterItem`), `M3SegmentedButton`, `M3SelectionChip`, `M3TextField`, `M3SearchField`, `M3Switch`, `M3Dialog`, `M3RadioDialog`, `M3ModalBottomSheet`, `M3DropdownMenu`, `M3ExpandableCard`, `M3SelectableCard`, `M3Banner`, `M3Tips`, `M3AnimatedVisibility`, `M3SectionHeader`, `M3SettingItem`, `M3SwitchSettingItem`, `M3ExtendedFab`, `M3DateFilterRow`, `M3FeedItem`, `M3ArticleItem`, `M3ListDetail`, `M3PalettePicker`, + `motion/*` (transitions d'axe partagé), `BlockButton`/`RYSelectionChip`/`Tips`/`RYSwitch`/`Banner` (paquet `readyou`).

### 4.4 Compatibilité technique

| Critère | App | DS | Verdict |
|---|---|---|---|
| `minSdk` / `compileSdk` | 30 / 36 | 30 / 36 | ✅ |
| Kotlin | 2.2.21 | 2.2.21 | ✅ |
| Java | 17 | 17 (`jvmToolchain`) | ✅ |
| AGP | 8.13.0 | 8.13.2 | ⚠️ à unifier (notre racine fait foi) |
| Compose BOM | `2025.10.00` stable | `2025.10.01-alpha01` + `material-icons-extended` | ⚠️ **risque de résolution vers les artefacts alpha** |
| Publication | — | **aucune** (pas de tag, pas de `maven-publish`, pas de release) | ⚠️ pas de `implementation("com.m3:designsystem:x")` possible aujourd'hui |

---

## 5. Décisions structurantes à valider

### D1 — Comment consommer le Design System ?
| Option | Avantages | Inconvénients |
|---|---|---|
| **A. Sous-module Git + `includeBuild`/`include` épinglé à un SHA** *(recommandé)* | Pas de publication à attendre ; on épingle une révision reproductible ; on peut patcher localement ; CI avec `submodules: recursive` | Sous-module à mettre à jour manuellement ; le DS embarque `material-icons-extended` et un BOM alpha |
| B. Recopie des sources dans un module `:designsystem` local | Autonome, un seul clone | Duplication ; perte de synchro amont ; maintenance à notre charge |
| C. Attendre une publication (GitHub Packages / Maven Central) + JitPack | La plus propre pour un vrai produit | Bloque la refonte ; JitPack n'est pas dans nos dépôts autorisés et le DS n'est pas configuré pour publier |

**Recommandation : A**, ciblé sur `third_party/M3DesignSystem` @ `5565ea5`, avec substitution de dépendance `com.m3:designsystem` → `:m3-design-system`.

### D2 — Licence : le point bloquant
Le DS est **GPL-3.0** (`LICENSE` + `NOTICE.md` : thème/palettes/motion/`readyou/**` dérivés de ReadYou, GPL-3.0). M3Notes n'a **pas** de fichier `LICENSE` aujourd'hui.

Conséquences si on lie le DS dans l'APK :
- l'ensemble devient une œuvre GPL-3.0 → **si l'app est distribuée**, obligation de fournir les sources complètes sous GPL-3.0, y compris les écrans, le coffre, l'intégration Firebase ;
- incompatible avec une distribution Play Store sous licence propriétaire.

Trois issues :
1. **Assumer GPL-3.0** : ajouter `LICENSE` (GPL-3.0) + conserver `NOTICE` dérivé → app open source. Simple, honnête, sans blocage technique.
2. **Demander un découpage amont** : module `designsystem-core` sans code ReadYou (tokens M3 Original, boutons, cartes, champs, dialogues) sous licence permissive, et `designsystem-readyou` sous GPL. M3Notes n'utiliserait que le premier (+ éventuellement le thème ReadYou si GPL acceptée).
3. **Ne pas lier le DS** : réimplémenter localement les mêmes tokens (ce que fait déjà `Theme.kt`) — aucun gain de refonte, à écarter.

**Décision requise avant tout code.** Sans réponse, j'applique par défaut l'option 1 (GPL assumée) et je le documente dans le README.

### D3 — Identité : M3 Original ou ReadYou ?
| Choix | Effet |
|---|---|
| `M3OriginalTheme` seul | Rendu quasi identique à l'existant (mêmes couleurs), rayon max 24 dp, mouvement standard. Refonte « structurelle » surtout. |
| `ReadYouTheme` seul | Identité plus actuelle : palette générée (fond d'écran ou accent), rayons 24/28/32, Google Sans Flex, mouvement expressif (ressorts). Changement visuel net. |
| **Les deux, au choix de l'utilisateur** *(recommandé)* | Écran Réglages → section Apparence → `M3SegmentedButton { Original, ReadYou }` + `M3PalettePicker` + AMOLED + accent. Réutilise `themeMode` (system/light/dark) déjà persisté. Coût marginal : ~0,5 j. |

**Recommandation : les deux**, avec `ReadYou` par défaut (le README du DS le présente comme l'identité principale) et repli `Original` pour les utilisateurs attachés au rendu actuel.

### D4 — Devenir de l'effet verre (Haze)
Le DS ne fournit pas de flou et son esthétique est plate. Trois choix :
- **Garder Haze uniquement sur les barres** (haut/bas) et les feuilles modales, en re-tintant depuis `MaterialTheme.colorScheme` et en prenant les rayons de `ReadYouShape` *(recommandé : conserve la signature visuelle actuelle, coût faible, déjà éprouvé sur l'appareil de référence)* ;
- Supprimer le flou partout (100 % DS, look plus « Material ») ;
- Flou sur les barres uniquement en `ReadYou`, aucune sur `Original`.

**Recommandation : option 1**, et `Glass.kt` devient un adaptateur de 30 lignes sur les tokens du DS (plus aucun hex ni dp en dur).

### D5 — Palette de notes et typographie du corps
- Les 12 couleurs de notes **restent** (identité produit), déplacées dans `ui/theme/NoteColors.kt` avec des rôles nommés (`note.container`, `note.ink`) et un contrôle de contraste sur les deux thèmes.
- Le corps des notes garde sa **police à empattements** en lecture (lisibilité longue durée, choix produit existant), tandis que le reste de l'UI passe à la typographie du DS. À valider : ou tout en Google Sans Flex.

### D6 — Navigation cible
Aujourd'hui : tout dans la barre haute + menu `⋮` de 8 entrées + poussée d'écrans par chaînes de caractères (`"editor/$id?vault=$vault"`).

Cible proposée :

```
NotesScreen (accueil)                    EditorScreen
┌──────────────────────────┐             ┌──────────────────────────┐
│  M3LargeTopBar  «Notes»  │             │ ← titre   ⋮   ☑          │
│  M3SearchField           │             │                          │
│  chips de labels (métier)│             │   contenu / édition      │
│  contenu (grille/liste)  │             │                          │
│                          │             │  barre d'outils (surface │
│  ╭─── M3ExtendedFab ──╮  │             │  tonale, rayons DS)      │
├──────────────────────────┤             └──────────────────────────┘
│ M3NavigationBar          │
│ Notes Favoris Archives   │
│ Coffre            ⚙      │
└──────────────────────────┘
```

- `M3NavigationBar` (4+1 destinations) remplace les 4 `IconButton` + les entrées Coffre/Thème/Déconnexion du menu.
- Le menu `⋮` ne garde que : *Ouvrir un fichier*, *Exporter / sauvegarder*, *Se déconnecter*.
- **Nouvel écran `SettingsScreen`** (absent aujourd'hui) : Apparence (thème clair/sombre/système, identité, palette, AMOLED, accent), Lecture (taille du texte, cartes numérotées), Coffre, Compte. Bâti sur `M3SectionHeader` + `M3SettingItem` + `M3SwitchSettingItem` + `M3SegmentedButton` + `M3PalettePicker`.
- Grands écrans (≥ 840 dp) : `M3ListDetail` (liste à gauche, note à droite) au lieu d'une navigation plein écran.
- Barre de sélection multiple : `M3TopBar` contextuelle (compteur + actions) au lieu de 5 `IconButton` qui débordent.
- Routes typées (`sealed interface Route`) à la place des chaînes — sans changer `NavHost`.

---

## 6. Correspondance écran par écran

### 6.1 `NotesScreen` (155 l → ~230 l réparties en 3 fichiers)
| Aujourd'hui | Cible |
|---|---|
| `TopAppBar` + `glass()` | `M3LargeTopBar` (titre repliable) sur `glass()` re-tinté |
| `OutlinedTextField` recherche | `M3SearchField` |
| `FilterChip` labels | `M3SelectionChip` (métier : liste de labels) |
| `TextButton` « Tri » | `M3DropdownMenu` ancré |
| 4 `IconButton` + menu 8 entrées | `M3NavigationBar` + menu réduit à 3 entrées |
| `FloatingActionButton` | `M3ExtendedFab` « Nouvelle note » |
| `NoteCard` (12 dp, Serif) | nouveau `NoteTile` sur `M3SelectableCard` (rayons DS, palette métier, état sélectionné + `M3Card`) |
| `LazyVerticalGrid(adaptive 240.dp)` | liste sur téléphone / grille ≥ 600 dp / `M3ListDetail` ≥ 840 dp |
| État vide `Icon` + texte | `M3Tips` ou bloc vide illustré DS |
| `Text(err)`, snackbar | `M3Banner` (erreur persistante) + Snackbar |
| Message corbeille | `M3Banner` informatif |

### 6.2 `EditorScreen` (731 l → 5 fichiers ≈ 200/150/120/90/90)
| Aujourd'hui | Cible |
|---|---|
| `TopAppBar` | `M3TopBar` + `M3DropdownMenu` |
| `DropdownMenu` d'options (12 entrées) | `M3ModalBottomSheet` + `M3SectionHeader`/`M3SettingItem` |
| Panneau couleur inline | `M3PalettePicker` (palette de notes) ou rangée `M3SelectionChip` |
| Saisie de label | `M3TextField` + `M3SelectionChip` |
| `AlertDialog` de confirmation | `M3Dialog` |
| Dialogue d'historique | `M3ModalBottomSheet` + `M3RadioDialog` |
| `EditorTool` (rangée basse) | `M3Surface(tonal)` + rayons DS, cibles 48 dp |
| Checklist, pièces jointes | `M3Card`/`M3Surface` + `M3SelectionChip` (états cochés) |
| 3 × `GlassDialog` | `M3Dialog` / `M3ModalBottomSheet` |

### 6.3 Autres écrans
| Écran | Cible |
|---|---|
| `VaultScreen` | `M3TopBar` + `M3TextField` (mot de passe) + `M3Button` + `M3Tips` (avertissements de sécurité) + `M3Surface` |
| `BackupScreen` | `M3SettingItem` par format + `M3RadioDialog` de choix + `M3Banner` d'avertissement + `M3Button` |
| `LoginScreen` | `M3Surface` centrale + `M3TextField` + `M3Button`/`M3OutlinedButton` + `M3Banner` d'erreur |
| `SettingsScreen` **(nouveau)** | `M3SectionHeader`, `M3SettingItem`, `M3SwitchSettingItem`, `M3SegmentedButton`, `M3PalettePicker` |
| `ReaderActivity` | même `M3NotesTheme`, `M3TopBar`, typographie de lecture commune |
| `VideoDialog`, `VoiceNoteDialog` | `M3Dialog` / `M3ModalBottomSheet` |
| Widget raccourci (XML) | couleurs/rayons alignés sur `TokenLight`/`TokenDark` |

---

## 7. Architecture cible du module UI

```
app/src/main/java/com/m3notes/app/
├── designsystem/            ← intégration du DS (sous-module), pas de code produit
├── ui/
│   ├── theme/
│   │   ├── NotesTheme.kt        (remplace Theme.kt : délègue à M3AdaptiveTheme)
│   │   ├── NoteColors.kt        (palette métier 12 couleurs + contraste)
│   │   └── Glass.kt             (adaptateur Haze → tokens DS)
│   ├── components/              (composants métier, tous en tokens DS)
│   │   ├── NoteTile.kt, LabelRow.kt, AttachmentTile.kt,
│   │   ├── EditorToolbar.kt, SelectionTopBar.kt, EmptyState.kt,
│   │   └── MarkdownText.kt / MarkdownBlocks.kt  (wrappers visuels revus)
│   ├── screens/
│   │   ├── notes/ (NotesScreen.kt, NotesContent.kt, NotesTopBar.kt)
│   │   ├── editor/ (EditorScreen.kt, EditorRead.kt, EditorEdit.kt, EditorSheets.kt)
│   │   ├── settings/ (SettingsScreen.kt)   ← nouveau
│   │   ├── vault/, backup/, login/
│   └── navigation/Routes.kt     (routes typées)
└── (inchangé : auth, data, core, reader, reminders, video)
```

Règle de revue appliquée à chaque lot : **aucun fichier `ui/**` ne contient de couleur hexadécimale, de rayon `dp` littéral ni de taille de police littérale** hors `ui/theme/*.kt`.

---

## 8. Lots de travail

| Lot | Périmètre | Fichiers principaux | Critère d'acceptation | Effort |
|---|---|---|---|---|
| **L0 — Fondations** | Sous-module DS épinglé, `settings.gradle.kts`, alignement AGP/BOM, CI GitHub Actions, `LICENSE`/`NOTICE` selon D2 | `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `.github/workflows/android.yml`, `LICENSE` | `:app:assembleOptimized` + `:app:testOptimizedUnitTest` verts en CI avec le DS lié | 0,5–1 j |
| **L1 — Thème** | `M3NotesTheme` délègue à `M3AdaptiveTheme` ; `themeMode`+identité+palette+AMOLED + accent persistés ; `ReaderActivity` et widget alignés | `ui/theme/*`, `AppViewModel` (ajout des clés DataStore **uniquement**), `ReaderActivity` | l'app compile et s'affiche dans les 2 identités × clair/sombre, sans écran cassé | 1 j |
| **L2 — Socle de composants** | `Glass.kt` sur tokens, `NoteTile`, `EmptyState`, `SelectionTopBar`, `LabelRow`, icônes pleines manquantes | `ui/components/*` | aucun hex/dp littéral dans `ui/components` | 1 j |
| **L3 — Accueil + navigation** | `NotesScreen` refondu, `M3NavigationBar`, `M3LargeTopBar`, `M3SearchField`, `M3ExtendedFab`, routes typées, `M3ListDetail` ≥ 840 dp | `ui/screens/notes/*`, `MainActivity.kt`, `ui/navigation/Routes.kt` | tous les parcours actuels atteignables en ≤ 2 gestes ; sélection multiple complète | 2 j |
| **L4 — Éditeur** | Découpage en 4 fichiers, feuilles modales DS, palette, labels, historique, barre d'outils | `ui/screens/editor/*` | parité fonctionnelle stricte (lecture, édition, checklist, pièces jointes, historique, verrouillage) | 2–3 j |
| **L5 — Écrans restants** | Coffre, Sauvegarde, Connexion, **Réglages (nouveau)**, dialogues média | `ui/screens/{vault,backup,login,settings}`, `video/`, `ui/components/VoiceNoteDialog.kt` | Réglages couvre toutes les préférences existantes ; plus aucune préférence dans un menu | 2 j |
| **L6 — Finitions** | Accessibilité (cibles 48 dp, `contentDescription`, TalkBack), contrastes des 12 couleurs de notes × 2 identités × AMOLED, `M3SharedAxis` sur les transitions, docs (`README`, `CHANGELOG`) | transverse | audit accessibilité + captures clair/sombre/AMOLED + vérification appareil | 1–2 j |

**Total indicatif : ~9 à 11 jours-homme, 7 PR une par lot** (L0 mergé avant tout le reste).

Ordre imposé : L0 → L1 → L2 → (L3 ‖ L5) → L4 → L6. Chaque lot laisse `main`-compatible et compilable.

---

## 9. Vérification

**Contrainte réelle : cet environnement n'a ni JDK, ni SDK Android, ni accès réseau vers `dl.google.com`.** Aucune compilation locale n'est possible ici ; tout se vérifie par la CI.

À mettre en place dès L0 (`.github/workflows/android.yml`, absent aujourd'hui) :
1. `actions/checkout` avec `submodules: recursive` ;
2. JDK 17 Temurin + Android SDK 36 (build-tools 36.0.0) + Gradle 8.13 ;
3. `./gradlew :app:assembleOptimized --max-workers=1` (config mémoire déjà documentée dans le README) ;
4. `./gradlew :app:testDebugUnitTest` — les 13 classes de tests existantes servent de garde-fou anti-régression logique ;
5. `./gradlew :app:lintDebug` (lint vital) ;
6. artefact APK `optimized` pour tes essais sur le Galaxy A16.

Tests visuels : option `Paparazzi`/`Roborazzi` à évaluer en L6 (captures de référence pour les états clés). À défaut, **checklist manuelle** sur appareil fournie à chaque lot (identité × thème × AMOLED × rotation × grand écran).

---

## 10. Risques et parades

| Risque | Impact | Parade |
|---|---|---|
| **Licence GPL-3.0** du DS | Élevé (juridique) | Décision D2 avant L0 ; `LICENSE` + `NOTICE` ajoutés au lot L0 |
| BOM Compose alpha du DS qui remplace notre BOM stable | Moyen | contraintes de version explicites ; à défaut, aligner les deux BOM et accepter `ExperimentalMaterial3ExpressiveApi` |
| AGP 8.13.0 (app) vs 8.13.2 (DS) | Faible | versions de plugins déclarées à la racine de l'app, qui font foi |
| DS sans publication Maven | Moyen (process) | sous-module épinglé (D1-A) + procédure de mise à jour documentée |
| `EditorScreen` monolithe | Moyen (régression) | découpage à comportement constant, sans toucher `AppViewModel` ; revue ligne à ligne sur les 3 fragments |
| Haze + surfaces DS (superpositions) | Faible | `Glass.kt` devient un adaptateur unique et testé sur appareil dès L2 |
| Palette de fond d'écran indisponible (`getWallpaperColors` → `null` sur certains appareils) | Faible | repli DS + réglage explicite pour choisir une palette (index 0–4) |
| Aucune compilation possible en local | Moyen (lenteur de boucle) | CI dès L0, PR courtes, builds incrementaux |
| Contraste des 12 couleurs de notes en ReadYou sombre/AMOLED | Moyen (a11y) | table de contrôle des contrastes en L6 + ajustement des encres |
| API `material-icons-extended` gonfle l'APK | Faible | R8 activé sur `optimized`/`release` ; vérifier la taille d'APK à chaque lot |

---

## 11. Ce qu'il reste à trancher avant le lot L0

1. **D2 — Licence** : assumer GPL-3.0 pour M3Notes, ou demander d'abord un découpage amont du DS ? *(bloquant)*
2. **D1** : intégration par sous-module Git épinglé (recommandé) ?
3. **D3** : identité unique `ReadYou` par défaut, ou choix utilisateur `Original`/`ReadYou` ?
4. **D4** : conserver le flou Haze sur les barres ?
5. **D5** : conserver le serif pour le corps des notes en lecture ?
6. **L5** : valider la création de l'écran **Réglages** et la suppression des préférences du menu `⋮` ?

Dès que ces points sont fixés, le lot **L0** peut démarrer — sur ta permission explicite, et **aucun code produit** ne sera écrit avant.
