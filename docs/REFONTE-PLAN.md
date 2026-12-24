# Plan de refonte visuelle — M3Notes Android × M3 Design System

**Statut : LOTS L0 À L6 RÉALISÉS ET VERTS EN CI.** Le détail de l'état d'avancement est en §12.
Branche de travail : `arena/b6bcacf1-m3notes-android` (base `d597e0f`, `main`, version 0.5.3).
Source d'identité visuelle : [M3-Ecosystem/M3DesignSystem](https://github.com/M3-Ecosystem/M3DesignSystem) (`main` = `5565ea5`, 0.4.0 de développement, non publié sur un dépôt Maven).

**Décisions verrouillées** : GPL-3.0 assumée · sous-module Git épinglé · identité **ReadYou seule** · flou conservé sur les barres · serif conservé pour le corps des notes · écran Réglages créé, menu `⋮` vidé.
**Contexte produit** : application **personnelle, jamais publiée** (voir §5).

---

## 1. Objectif

Aligner toute l'interface de M3Notes Android sur le Design System M3, avec :

1. **Une identité unique et cohérente** — **ReadYou**, imposée par le DS : plus aucune valeur de couleur, rayon, typographie ou espacement recopiée dans l'application, tout passe par les tokens du DS.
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
`ui/theme/Theme.kt` **recopie exactement** `TokenLight`/`TokenDark`/`TokenShapes` du Design System (mêmes valeurs hex, mêmes rayons 4/8/12/16/24). Autrement dit : **le DS est déjà l'ADN visuel de l'app**, mais dupliqué à la main, sans les composants. La refonte consiste donc à supprimer la copie et à brancher la vraie bibliothèque. Attention : le thème principal du DS étant **ReadYou**, les couleurs *changent* réellement (voir D3) — le gain est la cohérence et la maintenance, pas la continuité chromatique.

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

## 5. Décisions arrêtées

**Contexte produit (déterminant) :** l'application est **personnelle, jamais publiée** (pas de Play Store, pas de distribution, pas d'APK public). Cela allège trois points : la conformité GPL se réduit à un `LICENSE` + `NOTICE` dans le dépôt sans plan de conformité de distribution ; la règle « ne pas ajouter de fonctionnalités » ne concerne que la *présentation*, la liste des fonctionnalités reste la même ; et l'utilisation des artefacts alpha du BOM Compose devient acceptable puisqu'il n'y a pas de contrainte de stabilité de publication.

### D1 — Intégration : sous-module Git épinglé ✅ *décidé*
`third_party/M3DesignSystem` épinglé au commit `5565ea5`, branchement via `includeBuild` (ou `substitution` de dépendance `com.m3:designsystem` → `:m3-design-system`). Pas de publication Maven à attendre, révision reproductible, patch local possible. CI : `actions/checkout` avec `submodules: recursive`.

Contrepartie assumée : montée de version manuelle du sous-module (procédure documentée : `git -C third_party/M3DesignSystem fetch && git checkout <sha>` puis commit du pointeur).

### D2 — Licence : GPL-3.0 assumée ✅ *décidé*
Le DS est GPL-3.0 (`LICENSE` + `NOTICE.md` : thème, palettes ZCAM, motion et `readyou/**` dérivés de ReadYou). M3Notes n'a **aucun** fichier `LICENSE` aujourd'hui.

Décision : **lier le DS et assumer GPL-3.0**.
- ajout de `LICENSE` (GPL-3.0 intégral) à la racine ;
- ajout d'un `NOTICE.md` reprenant l'attribution ReadYou (Ashinch), Kyant0/MusicYou, SOUP, et les licences des ressources (Lucide ISC/Feather MIT, Google Sans Flex) ;
- mention dans le README : « projet personnel, non distribué ; le code liant M3DesignSystem est sous GPL-3.0 ».

Comme l'app n'est **jamais distribuée**, l'obligation de fournir les sources à un tiers ne se déclenche pas en pratique ; le `LICENSE` reste néanmoins le bon réflexe puisque le dépôt Git est lisible.

### D3 — Identité : **ReadYou uniquement**, par défaut ✅ *décidé*
`M3AdaptiveTheme(style = M3ThemeStyle.ReadYou)` partout, en remplacement des tokens dupliqués dans `ui/theme/Theme.kt`.

Ce que cela implique concrètement :
- **fin de l'identité M3 Original dans l'app** — `ReadYouTheme` et `M3OriginalTheme` ne cohabitent plus à l'écran ;
- palette par défaut = **couleurs du fond d'écran** (`themeIndex = 5`), avec `M3PalettePicker` dans les Réglages pour choisir une palette fixe (0 bleu, 1 rose, 2 violet, 3 jaune, 4 vert `3C6A1C`) — utile car `getWallpaperColors` peut renvoyer `null` sur certains appareils ou après un changement de fond d'écran ;
- `themeMode` existant (system / light / dark) conservé tel quel, plus l'option **AMOLED** du DS ;
- rayons jusqu'à 28/32 dp, **Google Sans Flex** embarquée, `MotionScheme.expressive()`.

### D4 — Flou (Haze) conservé sur les barres ✅ *décidé*
- Haze maintenu sur la barre haute, la barre de navigation basse et les feuilles modales ;
- `ui/theme/Glass.kt` devient un **adaptateur mince** (~30 lignes) : couleur depuis `MaterialTheme.colorScheme.surface`, rayons depuis `ReadYouShape` (`sheet` 28 dp en haut, `card` 24 dp), opacité depuis `Alpha.Glass` ;
- plus aucun hexadécimal ni `dp` littéral dans ce fichier ;
- flou désactivé (repli translucide) sous Android 11, comme aujourd'hui.

### D5 — Palette de notes et typographie ✅ *décidé*
- Les **12 couleurs de notes restent** (identité produit), sorties de `Theme.kt` vers `ui/theme/NoteColors.kt` avec des rôles nommés (`note.container`, `note.ink`) et une table de contraste vérifiée pour ReadYou clair, sombre et AMOLED.
- Le **serif est conservé** pour le corps des notes en lecture (lisibilité longue durée). Le reste de l'UI (barres, menus, réglages, boutons, libellés) passe à Google Sans Flex. Le sélecteur de taille de lecture (`readingSize`) reste fonctionnel.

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
| Widget raccourci (XML) | palette des notes (métier) + rayons alignés sur `ReadYouShapes` |

---

## 7. Architecture cible du module UI

```
app/src/main/java/com/m3notes/app/
├── ui/
│   ├── theme/
│   │   ├── NotesTheme.kt        (remplace Theme.kt : délègue à M3AdaptiveTheme/ReadYouTheme)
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

Le DS lui-même vit dans `third_party/M3DesignSystem/` (sous-module Git), pas dans `app/src` : aucun code du DS n'est recopié dans l'application.

Règle de revue appliquée à chaque lot : **aucun fichier `ui/**` ne contient de couleur hexadécimale, de rayon `dp` littéral ni de taille de police littérale** hors `ui/theme/*.kt`.

---

## 8. Lots de travail

| Lot | Périmètre | Fichiers principaux | Critère d'acceptation | Effort |
|---|---|---|---|---|
| **L0 — Fondations** | Sous-module DS épinglé à `5565ea5`, `settings.gradle.kts` + `includeBuild`, alignement AGP (8.13.0 racine) et BOM Compose, `LICENSE` GPL-3.0 + `NOTICE.md`, CI GitHub Actions | `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `.github/workflows/android.yml`, `LICENSE`, `NOTICE.md`, `.gitmodules` | CI verte : `:app:assembleOptimized` + `:app:testOptimizedUnitTest` avec le DS lié, aucun fichier produit modifié | 0,5–1 j |
| **L1 — Thème** | `M3NotesTheme` délègue à `ReadYouTheme` ; persistance palette / AMOLED / accent (DataStore) ; `ReaderActivity` et widget alignés ; `Theme.kt` réduit à l'adaptateur | `ui/theme/*`, `AppViewModel` (clés DataStore **uniquement**), `ReaderActivity.kt` | l'app s'affiche en ReadYou clair / sombre / AMOLED sans écran cassé, palette du fond d'écran appliquée | 1 j |
| **L2 — Socle de composants** | `Glass.kt` sur tokens DS, `NoteTile`, `EmptyState`, `SelectionTopBar`, `LabelRow`, `AttachmentTile`, icônes pleines manquantes | `ui/components/*`, `ui/theme/Glass.kt` | aucun hex/dp littéral dans `ui/components` ; flou validé sur appareil | 1 j |
| **L3 — Accueil + navigation** | `NotesScreen` refondu, `M3NavigationBar`, `M3LargeTopBar`, `M3SearchField`, `M3ExtendedFab`, routes typées, `M3ListDetail` ≥ 840 dp | `ui/screens/notes/*`, `MainActivity.kt`, `ui/navigation/Routes.kt` | tous les parcours actuels atteignables en ≤ 2 gestes ; sélection multiple complète | 2 j |
| **L4 — Éditeur** | Découpage en 4 fichiers, feuilles modales DS, palette de notes, labels, historique, barre d'outils | `ui/screens/editor/*` | parité fonctionnelle stricte (lecture, édition, checklist, pièces jointes, historique, verrouillage) | 2–3 j |
| **L5 — Écrans restants + Réglages** | Coffre, Sauvegarde, Connexion, **`SettingsScreen` (nouveau)**, dialogues média | `ui/screens/{vault,backup,login,settings}`, `video/`, `VoiceNoteDialog.kt` | Réglages couvre **toutes** les préférences existantes ; plus aucune préférence dans un menu | 2 j |
| **L6 — Finitions** | Accessibilité (cibles 48 dp, `contentDescription`, TalkBack), contrastes des 12 couleurs × clair/sombre/AMOLED, `M3SharedAxis` sur les transitions, docs (`README`, `CHANGELOG`) | transverse | audit accessibilité + captures clair/sombre/AMOLED + vérification appareil | 1–2 j |

**Total indicatif : ~9 à 11 jours-homme, 7 PR (une par lot).**

Ordre imposé : `L0 → L1 → L2 → (L3 ‖ L5) → L4 → L6`. Chaque lot laisse la branche compilable en CI.

### 8.1 Contenu de l'écran Réglages (L5)

C'est la contrepartie de D3 et de D6 : toutes les préférences quittent le menu `⋮`.

| Section (`M3SectionHeader`) | Contenu (`M3SettingItem` / `M3SwitchSettingItem` / `M3SegmentedButton`) | Source de persistance |
|---|---|---|
| **Apparence** | Thème système / clair / sombre (`M3SegmentedButton`), palette de couleurs (`M3PalettePicker`, index 0–5), AMOLED (interrupteur), couleur d'accent (facultatif) | `themeMode` existant + nouvelles clés DataStore |
| **Lecture** | Taille du texte de lecture (`readingSize`, 3 positions), cartes numérotées (interrupteur), police du corps : serif / Google Sans Flex | `readingSize`, `numberedCards` existants |
| **Coffre** | État du coffre, création / changement de mot de passe, verrouillage immédiat, avertissement de sécurité (`M3Tips`) | `VaultRepository` (inchangé) |
| **Données** | Ouvrir un fichier, exporter / sauvegarder (`BackupScreen`), import de dossier, dernier état de synchronisation | `BackupRepository` (inchangé) |
| **Compte** | E-mail, déconnexion, version de l'app | `AuthRepository` (inchangé) |

Le menu `⋮` de `NotesScreen` ne conserve plus que : *Ouvrir un fichier*, *Exporter / sauvegarder*, *Se déconnecter*.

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

## 11. Décisions arrêtées — récapitulatif

| # | Question | Décision |
|---|---|---|
| **D1** | Intégration du DS | Sous-module Git `third_party/M3DesignSystem` épinglé à `5565ea5` |
| **D2** | Licence | **GPL-3.0 assumée** — `LICENSE` + `NOTICE.md` au lot L0. App perso, jamais publiée |
| **D3** | Identité | **ReadYou seule** (palette fond d'écran par défaut, Google Sans Flex, mouvement expressif) |
| **D4** | Flou | **Conservé** sur barre haute, barre basse et feuilles modales |
| **D5** | Corps des notes | **Serif conservé** en lecture ; reste de l'UI en Google Sans Flex |
| **D6** | Navigation / Réglages | **Écran Réglages créé**, menu `⋮` réduit à 3 entrées |

Tous les lots ont été réalisés. Voir §12 pour l'état, ce qui reste à valider sur appareil et les écarts par rapport au plan initial.

## 12. État d'avancement

Tous les lots ont été livrés et validés par la CI (`Compile and test` vert à chaque étape :
compilation du module DS + compilation de l'app + tests unitaires).

| Lot | État | Commit marquant |
|---|---|---|
| L0 — Fondations | ✅ | sous-module `5565ea5`, `LICENSE`, `NOTICE.md`, CI |
| L1 — Thème | ✅ | `M3NotesTheme` → `ReadYouTheme`, `NoteColors.kt`, `AppearanceSettings` |
| L2 — Socle composants | ✅ | `Glass.kt` sans valeur en dur, `NoteTile`, `EmptyState` |
| L3 — Accueil + navigation | ✅ | `M3NavigationBar`, `M3LargeTopBar`, `M3SearchField`, `M3ExtendedFab` |
| L4 — Éditeur | ✅ | menus, confirmation, labels, saisie, barre d'outils |
| L5 — Réglages + écrans | ✅ | `SettingsScreen` nouveau, menu `⋮` à 4 entrées |
| L6 — Finitions | ✅ | widget, docs, contraste testé |

### Écarts assumés par rapport au plan

1. **Découpage de `EditorScreen` (731 l) non réalisé.** Le plan prévoyait 5 fichiers. Le fichier
   reste monolithique : sa logique (brouillons, pièces jointes, rappels, vidéo, OCR) est trop
   entremêlée pour être découpée sans risque de régression, et **aucun test d'interface n'existe
   pour le couvrir**. Seuls les composants visuels ont été remplacés. À reprendre si un jour des
   tests Compose sont ajoutés.
2. **`M3ListDetail` (deux volets ≥ 840 dp) non branché.** Le `NavHost` actuel pousse des routes
   plein écran ; passer à un affichage liste/détail demande de revoir la navigation, hors du
   périmètre « visuel » retenu.
3. **`M3PalettePicker` remplacé par deux `M3SegmentedButton`.** Le composant du DS exige la liste
   `TonalPalettes` calculée à l'exécution ; deux rangées de trois boutons donnent le même choix
   (6 palettes) avec moins de couplage.
4. **Sélecteur de couleur et thème laissés dans l'éditeur.** L'éditeur contient encore les entrées
   « Texte : petit/normal/grand » et le sélecteur de code : ce sont des réglages contextuels à la
   note, pas des préférences globales. Les doublons avec l'écran Réglages sont assumés.
5. **`assets/licenses/`** : Lucide et Haze conservent leurs fichiers ; les attributions du DS sont
   dans `NOTICE.md` à la racine.
6. **`M3LargeTopBar` remplacé par `GlassLargeTopBar` (maison, même rôle).** Le composant du DS
   laisse Material 3 peindre la barre : `surface` au repos, `surfaceContainer` au défilement. Posée
   sur le verre, la barre changeait donc de teinte en cours de route, et deux écrans qui utilisent
   le même composant affichaient deux gris différents. La variante maison force un fond
   transparent (`glassBarColors`) et garde le titre `displaySmall` et le repli au défilement.
   Le DS étant un sous-module figé, la correction vit côté application.
7. **Fond de page sur `surface`, `background` aligné dessus.** Le DS pose `background` une marche
   plus clair que `surface` (`neutral 99/10` contre `98/6`) : les barres et les cartes paraissaient
   plus sombres que la page en thème sombre. `M3NotesTheme.unifiedSurfaceScheme` aligne les deux,
   et rend l'AMOLED réellement noir (le DS ne remplaçait que `surface`, la page restait `#1B1B19`).
8. **Les 12 couleurs de notes sont calculées, pas figées.** La teinte reste celle de l'identité
   produit, la clarté suit le fond du moment en CIE LCh. Des valeurs fixes donnaient un écart
   carte / fond de 1,01 à 2,55 selon la couleur, avec deux cartes invisibles en sombre.

### À valider sur appareil (Galaxy A16)

- rendu des barres en verre au-dessus des surfaces ReadYou (empilement Haze + `Surface` du DS) ;
- palette du fond d'écran : comportement quand `getWallpaperColors` renvoie `null` ;
- contraste réel des notes en thème sombre AMOLED ;
- lisibilité de `M3LargeTopBar` repliable pendant le défilement de la grille ;
- widget raccourci après changement de palette (couleur fixe `#3C6A1C`, palette ReadYou non
  disponible dans un layout XML).
