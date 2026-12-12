# Identité — nouvelle icône

Le logo officiel remplace l'ancien « M3 » blanc sur fond bleu.

- Le dessin passe en **vectoriel** (`VectorDrawable`) : plus de PNG à cinq densités
  pour l'icône adaptative, un seul fichier qui suit toutes les tailles. Les PNG
  hérités restent produits, au cas où.
- Couleurs reprises du logo officiel : crème `#EEEBDA`, marine `#223150`, vert
  `#7DE37F`, sauge `#AFC2AE` pour le coin replié. Le fond de démarrage passe du
  bleu `#1A73E8` au crème, sinon un halo bleu apparaissait sous la nouvelle icône.
- **Couche monochrome** (Android 13+) : traits et stylo sont évidés dans la page,
  sinon le système aplatirait tout en un bloc plein.
- Échelle 1 : les proportions sont celles du logo officiel. Le glyphe tient dans
  le disque du masque rond (rayon 123,5, il atteint 97).
- `outils-icone/` garde le générateur : le SVG, les VectorDrawable et les PNG
  sortent du même code, ils ne peuvent pas diverger.

# Lecture — détection automatique du langage

Le menu de l'éditeur proposait treize entrées de lecture (Markdown + douze langages), à choisir
à la main **pour chaque note**, alors que la note contient déjà l'information.

- `LanguageDetector` reconnaît le langage d'après le contenu : XML, HTML, JSON, SQL, JavaScript,
  TypeScript, Kotlin, Java, Python, Shell, CSS. Signatures nettes uniquement, aucun indice tiré du
  titre, seuil de densité de lignes de code, et refus explicite quand deux langages sont à égalité.
- Le menu passe de **treize entrées à trois** : « Lecture automatique », « Forcer Markdown »,
  « Forcer le code ». Le libellé annonce ce qui a été reconnu, et le rendu indique
  « Code · Kotlin · automatique ».
- Les choix déjà enregistrés sont relus tels quels et continuent de l'emporter sur la détection :
  aucune note ne change d'apparence sans que l'utilisateur l'ait demandé.
- Un fichier de code importé via le lecteur conserve l'extension comme choix explicite.
- `LanguageDetectorTest` : 13 cas, dont du texte français qui ne doit **pas** être colorié.

# Correctif — clignotement de l'écran de connexion

En entrant dans le coffre, le formulaire e-mail / mot de passe / Google apparaissait une fraction
de seconde avant l'écran du coffre.

- **Cause** : `FirebaseAuth` émet un premier état à `null` au moment de l'abonnement, avant d'avoir
  restauré la session persistée. Cet état était pris pour une déconnexion, donc l'écran de
  connexion était composé, puis remplacé par l'écran réel dès l'arrivée de la session. Le cas se
  reproduisait après tout retour d'arrière-plan ayant recréé l'activité.
- Un `null` n'est désormais accepté comme déconnexion qu'après 1,5 s sans session, ou
  immédiatement si un utilisateur a déjà été vu. Pendant l'attente, l'écran de chargement reste
  affiché.
- Le coffre affiche « Vérification du coffre… » tant que son état est inconnu, au lieu de proposer
  « Créer le coffre » à tort ; en cas d'échec, un message et un bouton « Réessayer ».
- La connexion et la déconnexion remettent à zéro la clé du coffre et `hasVault`.
- Les deux champs du coffre sont conservés lors d'une rotation d'écran.

# Correctif — couleurs de fond

Quatre incohérences de fond, visibles sur appareil en comparant clair, sombre et AMOLED.

- Un seul fond de page : tous les écrans peignent `surface`. Le Design System laissait
  `background` une marche plus claire que `surface`, ce qui rendait les barres et les cartes
  plus sombres que la page en thème sombre (`M3NotesTheme.unifiedSurfaceScheme`).
- AMOLED réellement noir : `surface` devient `Color.Black` et les surfaces secondaires suivent
  une progression de clarté explicite. Le réglage ne touchait auparavant que `surface`, la page
  restait `#1B1B19` — barre noire sur page grise.
- Une seule recette de barre haute (`GlassLargeTopBar` / `glassBarColors`) : fond transparent
  même au défilement, donc plus de teinte qui change en cours de route ni d'écart entre
  « Notes » et « Favoris ».
- Couleurs de notes calculées au lieu d'être codées en dur : les teintes d'origine sont
  conservées, la clarté suit le fond du moment. Écart carte / fond de 1,17 à 1,35 sur les trois
  modes (contre 1,01 à 2,55 avant, deux cartes invisibles en sombre). `NoteColorsContrastTest`
  vérifie désormais carte / fond, en plus de texte / carte.

# Refonte visuelle — Design System M3

Intégration de M3 Design System en sous-module et bascule de l'interface sur l'identité ReadYou.
Aucune fonctionnalité retirée ; la logique métier (Firestore, Drive, coffre, lecteur, rappels,
OCR, vidéo, exports) n'est pas modifiée.

- `L0` sous-module `third_party/M3DesignSystem` @ `5565ea5`, `LICENSE` GPL-3.0, `NOTICE.md`,
  CI GitHub Actions (configuration, compilation, tests unitaires, APK `optimized`).
- `L1` thème ReadYou via `M3AdaptiveTheme` ; `AppearanceSettings` (palette 0–5, AMOLED, accent)
  persisté dans DataStore ; palette de notes extraite dans `NoteColors.kt` avec contraste testé.
- `L2` `Glass.kt` sans valeur en dur, `NoteTile` remplace `NoteCard`, `EmptyState` partagé.
- `L3` barre de navigation basse, `M3LargeTopBar`, `M3SearchField`, `M3ExtendedFab`,
  menu `⋮` réduit à quatre entrées.
- `L4` éditeur sur les composants du DS (menu, confirmation, labels, saisie, barre d'outils).
- `L5` nouvel écran Réglages (apparence, lecture, coffre, données, compte).
- `L6` widget sur `colors.xml` et `strings.xml`, docs à jour.

# 0.5.3 — lecteur depuis les liens

Ouverture des vidéos compatibles directement depuis la note dans un lecteur en grand, suppression de l’ancienne entrée de menu. Voir `docs/NOTES-0.5.3.md`.

# 0.5.2 — correctif vidéo expérimental

Chargement direct du lecteur intégré, stockage Web et indicateurs d’erreur ; à tester sur appareil. Voir `docs/NOTES-0.5.2.md`.

# 0.5.1 — évaluation

Lecteur intégré de liens vidéo YouTube et autres sites compatibles, activé au clic ; voir `docs/NOTES-0.5.1.md`.

# 0.5.0 — évaluation

Lecteur texte paginé, mode code local, OCR Latin embarqué, audio, rappels locaux, widget-raccourci et import de dossier comme pièces jointes. Voir `docs/NOTES-0.5.0.md`.

# Changelog Android

## 0.4.1 — versionCode 12
- Harmonisation visuelle du lecteur de fichiers avec les notes : titre, barre de retour, actions et thème choisi.
- Aucun rendu HTML ajouté ; comportement de lecture et création de notes inchangé. À vérifier sur appareil.

## 0.4.0 — versionCode 11
- Lecteur local Markdown, texte/code coloré, PDF et images ; intégration Ouvrir avec et Partager.
- Création explicite de note depuis aperçu ; pièces jointes via Google Drive.
- Téléchargement dans un dossier avec nom unique et sans suppression du document du fournisseur.
- Tests sur appareil requis ; voir docs/release-notes-0.4.0.md.

## 0.3.4 — versionCode 10
- Images Markdown HTTPS seules sur leur ligne : affichage en lecture, chargement manuel dans le coffre, nouvel essai si indisponible.
- APK d’évaluation non optimisé et non débogable ; mise en page à valider sur appareil.

## 0.3.3 — versionCode 9
- Tableaux Markdown défilables, blocs de code avec copie, mise en cadre optionnelle des suites numériques reconnaissables.
- Gestion en lecture des caractères Markdown échappés.
- Texte de la note inchangé ; à vérifier sur appareil.

## 0.3.2 — versionCode 8
- Le formulaire du coffre tient compte du clavier et défile si nécessaire.
- Action de validation du clavier pour le coffre ; écran de connexion adapté au clavier et aux barres système.
- À valider sur appareil.

## 0.3.1 — versionCode 7
- Téléchargement des pièces jointes des notes normales et du coffre dans un emplacement choisi via Android.
- Avertissement avant export déchiffré du coffre et vérification AES-GCM avant écriture finale.
- Annulation et nettoyage des fichiers incomplets dans la mesure permise par le fournisseur ; garde-fou mémoire pour le déchiffrement.
- À valider sur appareil.

## 0.3.0 — versionCode 6
- Aperçus de liens en mode lecture, désactivés dans le coffre ; collecte limitée sans accès réseau local.
- Brouillons locaux récupérables, chiffrés pour le coffre.
- Trois tailles de texte en lecture, mémorisées sur l’appareil.
- Correction du champ taille des nouvelles pièces jointes.
- Version à valider sur appareil ; détails et limites dans les notes de version.

## 0.2.2 — versionCode 5
- Suit par défaut le thème du téléphone, avec choix manuel système/clair/sombre.
- Contraste des barres système adapté au thème et à la couleur de la note.
- L’éditeur attend la visibilité de sa modification dans le cache Firestore plutôt que la réponse du serveur ; affichage de la synchronisation en attente.
- À vérifier sur appareil, notamment hors connexion et après reconnexion.

## 0.2.1 — versionCode 4
- APK optimisé R8 + shrinkResources : environ 6,6 Mio contre 44 Mio pour la 0.2.0 debug.
- Suppression des dépendances/outils inutilisés.
- Même package et même signature de test que les versions précédentes lorsque la clé debug du projet est présente.
- Lint vital et tests unitaires du variant optimisé vérifiés.

## 0.2.0 — versionCode 3
- Écran d’édition repensé : lecture par défaut, bouton Modifier, outils en bas, panneau couleur/labels, indicateur d’enregistrement.
- Flou natif Haze sur Android 12+, repli translucide Android 11.
- Icônes Lucide, arrondis/couleurs alignés sur la Web.
- Icône PWA reprise pour le lanceur, la connexion et le splash Android 12+.

## 0.1.1 — versionCode 2
- Configuration Firebase Android avec SHA-1 debug enregistrée.
- Version validée sur Galaxy A16 par l’utilisateur.

## 0.1.0 — versionCode 1
- Première APK native Android de test.
