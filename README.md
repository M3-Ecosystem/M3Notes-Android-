# M3Notes Android

Application Android native de M3Notes : Kotlin, Jetpack Compose, Firebase Auth/Firestore, Google Drive.
Aucune WebView, aucun jeu NoteSkills, aucune fonctionnalité IA.


## Refonte visuelle — Design System M3 (branche `arena/b6bcacf1-m3notes-android`)

L'interface est désormais bâtie sur [M3 Design System](https://github.com/M3-Ecosystem/M3DesignSystem),
intégré comme **sous-module Git** (`third_party/M3DesignSystem`, épinglé au commit `5565ea5`).
L'identité visuelle est celle de **ReadYou** : palette tonale générée, Google Sans Flex,
formes jusqu'à 32 dp et mouvement expressif.

- **Thème** : `ui/theme/M3NotesTheme.kt` délègue à `M3AdaptiveTheme(style = ReadYou)`. Aucune
  couleur, forme ou typographie n'est plus recopiée dans l'application.
- **Palette de notes** : les douze couleurs restent une identité produit, isolées dans
  `ui/theme/NoteColors.kt` (`noteContainer`, `noteEditorContainer`, `noteInk`) et vérifiées
  automatiquement pour le contraste WCAG AA (`NoteColorsContrastTest`).
- **Navigation** : une barre basse remplace les boutons empilés de la barre haute
  (Notes / Favoris / Archives / Coffre / Réglages).
- **Nouvel écran Réglages** : apparence (thème, palette, AMOLED), lecture, coffre, données, compte.
  Le menu `⋮` ne garde plus que quatre entrées.
- **Flou (Haze)** : conservé sur les barres et les dialogues, mais `ui/components/Glass.kt` en est
  le seul point de décision et ne fixe plus rien en dur.

### Prérequis de build

Le sous-module doit être récupéré avant toute compilation :

```bash
git submodule update --init --recursive
./gradlew :app:assembleOptimized
```

Sans cette commande, Gradle échoue sur `:m3-design-system` (dossier vide).

### Conséquence de licence

M3 Design System est distribué sous **GPL-3.0** (il dérive de ReadYou). M3Notes, qui le lie,
est donc sous GPL-3.0 : voir `LICENSE` et `NOTICE.md`. Ce projet est **personnel et n'est
jamais distribué** ; ces fichiers existent pour l'exactitude des attributions.


### Signer les APK de la CI comme sur le poste (Google Sign-In)

`Google Sign-In` vérifie le certificat de signature de l'APK : seul un APK signé
avec une clé dont l'empreinte SHA-1 est enregistrée dans Firebase peut obtenir un
jeton. La CI ne dispose pas de `.signing/debug.keystore` (gitignoré) : elle signe
donc avec la clé de debug Android standard, d'empreinte différente, et Google
Sign-In répond `No credentials available`.

Deux façons de régler ça :

**A. Aligner la CI sur la clé du poste (recommandé)**

1. Encoder la clé en base64, hors du dépôt :

   ```bash
   base64 -w0 .signing/debug.keystore   # macOS : base64 -i .signing/debug.keystore
   ```

2. Créer les secrets de dépôt suivants (Settings → Secrets and variables → Actions) :

   | Secret | Obligatoire | Contenu |
   |---|---|---|
   | `DEBUG_KEYSTORE_B64` | oui | la keystore encodée en base64 |
   | `DEBUG_KEYSTORE_STOREPASSWORD` | si ≠ `android` | mot de passe du keystore |
   | `DEBUG_KEYSTORE_KEYPASSWORD` | si ≠ `android` | mot de passe de la clé (souvent différent) |
   | `DEBUG_KEYSTORE_ALIAS` | si ≠ `androiddebugkey` | alias de la clé |

   Le workflow valide la clé (alias + mot de passe) **avant** de compiler : une
   erreur d'identifiant échoue immédiatement, avec un message explicite, au lieu
   de produire un APK mal signé.

Le workflow restaure la clé dans `.signing/debug.keystore` avant de compiler : les
APK de CI ont alors la même signature que ceux du poste.

**B. Enregistrer l'empreinte d'un APK déjà construit**

Chaque build `optimized` affiche l'empreinte de son certificat dans le résumé du
run (« Empreinte de l'APK signé »). Copier le `SHA-1` dans Firebase Console →
Paramètres du projet → application Android `com.m3notes.app` → *Ajouter une
empreinte*, puis retélécharger `google-services.json` si de nouveaux clients OAuth
sont créés.

Un APK signé par une clé non enregistrée ne peut **pas** utiliser Google Sign-In,
quelle que soit la version du code.

### Montée de version du Design System

```bash
git -C third_party/M3DesignSystem fetch
git -C third_party/M3DesignSystem checkout <sha>
git add third_party/M3DesignSystem && git commit -m "build: monte le Design System à <sha>"
```

## État

Version de test **0.4.1** — APK d’évaluation non optimisé et non débogable, signé avec la clé de test existante. Interface du lecteur de fichiers harmonisée avec les notes : à valider sur appareil.

- Package : `com.m3notes.app`
- Minimum : Android 11 (`minSdk 30`)
- Cible : Android 16 (`targetSdk 36`)
- Projet Firebase : `m3notes-9712f`
- Appareil de référence : Samsung Galaxy A16 sous Android 16

## Fonctionnalités présentes dans le code

- Connexion e-mail/mot de passe, inscription, réinitialisation, connexion Google native.
- Notes : création, édition, duplication, couleurs, labels, Markdown, tableaux et blocs de code en lecture, checklists.
- Recherche, épinglage, favoris, archives, corbeille, sélection multiple.
- Historique des notes normales et restauration de version.
- Cache hors ligne Firestore et brouillons locaux récupérables (brouillons du coffre chiffrés).
- Aperçus des liens en lecture (désactivés dans le coffre), texte de lecture réglable.
- Images Markdown HTTPS seules sur leur ligne : chargement automatique dans les notes ordinaires, manuel dans le coffre, avec limites de taille et aucune persistance des images téléchargées par cette fonction.
- Coffre compatible avec le format web v1 : PBKDF2-HMAC-SHA256 250 000 itérations, AES-256-GCM.
- Pièces jointes Google Drive avec le scope limité `drive.file`, ouverture via FileProvider et téléchargement dans un emplacement choisi. Export du coffre en clair avec avertissement et vérification AES-GCM.
- Partage Android entrant/sortant de texte ; lecteur local de Markdown, texte et code (256 Ko), PDF et images, et envoi de fichiers vers une note comme pièce jointe après confirmation. Les formats Office ne sont pas affichés directement.
- Exports JSON, Markdown, texte, PDF natif, en-tête du coffre.
- Sauvegarde complète Firestore + Drive et restauration avec garde-fou sur les métadonnées du coffre.
- Thèmes clair papier et sombre AMOLED : mode téléphone par défaut, avec choix manuel.

## Limites de cette version de test

- La connexion Google et l’autorisation Drive utilisent un `google-services.json` à jour contenant l’empreinte SHA-1 de test.
- L’import de dossiers complets n’est pas encore implémenté ; l’ajout de fichiers multiples est présent.
- Les tâches Drive ne sont pas encore reprises durablement par WorkManager après fermeture de l’application.
- La purge automatique de la corbeille après sept jours n’est pas planifiée en arrière-plan.
- La sauvegarde complète charge les fichiers en mémoire : à tester d’abord avec de petits volumes.
- Les versions 0.1.1, 0.2.0 et 0.2.2 ont été validées par l’utilisateur sur Galaxy A16 ; les nouveautés depuis la 0.3.0 restent à valider sur appareil.
- L’APK 0.4.1 livré est non optimisé, non débogable et signé avec une clé de test ; il n’est pas destiné au Play Store.
- Téléchargement des pièces jointes : choix d’un dossier, création d’un nom aléatoire et vérification des identifiants existants ; l’application ne supprime plus la destination en cas d’échec. Certains fournisseurs ne sont pas compatibles et une interruption peut laisser un nouveau fichier incomplet. Aucun système SAF ne garantit un comportement transactionnel universel.
- Sauvegarde hors ligne : une écriture rejetée ultérieurement par le serveur peut être annulée par Firestore. Les erreurs sont signalées lorsque l’application est active ; ne pas modifier simultanément la même note hors ligne sur plusieurs appareils.

## Empreintes SHA de test

À ajouter dans Firebase Console → Projet `m3notes-9712f` → Paramètres → Général → application Android M3Notes → Add fingerprint.

SHA-1 :

```text
5C:AC:82:88:25:F8:0F:26:B5:92:21:F9:B8:6D:31:0E:A8:05:03:0F
```

SHA-256 :

```text
BF:D0:91:2C:60:28:C1:76:0E:F1:A1:02:90:92:E6:51:0B:BD:9E:00:6D:1E:42:41:81:9C:54:73:E9:97:F6:99
```

Après ajout, retélécharger `google-services.json` et remplacer `app/google-services.json`.
La clé privée de debug, si elle est sauvegardée, se place dans `.signing/debug.keystore` et ne doit pas être commitée ni utilisée pour une release Play Store. Sans elle, le projet retombe sur la clé debug Android par défaut.

## Compiler

Prérequis : JDK 17, SDK Android avec platform 36 et build-tools 36.

```bash
./gradlew :app:assembleOptimized
./gradlew :app:testOptimizedUnitTest
```

Dans un environnement limité en mémoire, lancer les tests séparément :

```bash
./gradlew :app:testDebugUnitTest -Dorg.gradle.jvmargs=-Xmx512m --max-workers=1
```

APK optimisé produit : `app/build/outputs/apk/optimized/app-optimized.apk`.

Build 0.2.1 dans un environnement limité en mémoire :

```bash
JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=1" ./gradlew :app:assembleOptimized --no-daemon --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1000m -XX:MaxMetaspaceSize=192m -XX:ReservedCodeCacheSize=48m -Xss256k -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -Dfile.encoding=UTF-8"
./gradlew :app:testOptimizedUnitTest --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx512m -Dfile.encoding=UTF-8"
``

## Sécurité et données

- Le dépôt web d’origine n’est pas modifié par ce projet.
- Les règles Firestore partagées ne sont pas déployées automatiquement.
- Les notes du coffre sont déchirées uniquement en mémoire ; les fichiers déchiffrés temporairement sont placés dans le cache privé et nettoyés au verrouillage.
- La restauration complète refuse d’écraser un coffre existant avec des métadonnées différentes.
- Tester d’abord avec un compte ou des notes de test, et conserver une sauvegarde web avant tout essai de restauration.

## Nouveautés 0.2.0

- Écran d’édition repensé : lecture par défaut, bouton Modifier, outils en bas, panneau couleur/labels, indicateur d’enregistrement.
- Flou natif des barres et dialogues via Haze (Android 12+), repli translucide sur Android 11.
- Icônes Lucide alignées sur la Web, arrondis et couleurs repris des maquettes Web.
- Icône de la PWA reprise pour le lanceur Android, l’écran de connexion et le splash Android 12+.
- Même signature debug que 0.1.1 : mise à jour par-dessus sans désinstaller.

## Nouveautés 0.2.1

- Variante `optimized` : R8, minification et réduction des ressources activées.
- Suppression des dépendances inutilisées : Compose UI tooling/preview, lifecycle-viewmodel-compose, génération BuildConfig.
- APK réduit d’environ 85 % par rapport à la 0.2.0 debug, à fonctionnalités identiques.
- Même package et même signature debug : mise à jour par-dessus 0.1.x / 0.2.0 sans désinstaller.
- Lint vital et tests unitaires du variant optimisé vérifiés.

## Dépôt GitHub

Voir `GITHUB.md` pour les fichiers sensibles, la signature et les commandes de publication. L’archive source exclut la clé privée, `local.properties`, les builds et les APK.


## Fonctionnalités 0.5.0

Lecture paginée des fichiers texte jusqu’à 2 Mio (création de note limitée à 256 Kio), coloration de code locale, OCR Latin embarqué, pièce jointe audio, rappel local approximatif et widget-raccourci, import SAF de dossiers comme pièces jointes. Voir `docs/NOTES-0.5.0.md` pour les limites, permissions et précautions du coffre. Les préférences de mode code et les rappels sont locales à l’appareil et ne modifient pas le schéma Web. Ne jamais publier la clé privée `.signing`.


## Lecteur vidéo 0.5.1

Lecteurs officiels YouTube, Vimeo, Dailymotion et découverte oEmbed/Open Graph compatible. Restrictions et confidentialité : `docs/NOTES-0.5.1.md`.


## Correctif du lecteur 0.5.2

Chargement direct du lecteur avec Referer et nettoyage au mieux des données Web. Consulter `docs/NOTES-0.5.2.md`. La compilation reste universelle par défaut ; l’option `-PgalaxyArm64=true` limite l’APK d’évaluation aux appareils ARM64.


## Lecteur depuis les liens 0.5.3

En mode lecture, touche un lien vidéo reconnu pour ouvrir son lecteur en grand ; pour d’autres liens HTTPS, choisis entre l’ouverture normale et la recherche d’un lecteur. Confirmation pour le coffre. Voir `docs/NOTES-0.5.3.md`.
