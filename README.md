<p align="center">
  <img src="./icone/apercu-432.png" width="160" height="160" alt="M3Notes">
</p>

<h1 align="center">M3Notes</h1>

<p align="center">
  Français · <a href="#english">English</a>
</p>

---

## Français

M3Notes est l'application Android de prise de notes de la famille M3, compagnon de l'application web M3Notes. Elle est écrite en Kotlin avec Jetpack Compose, utilise Firebase (connexion et Firestore) et Google Drive, et suit le [M3 Design System](https://github.com/M3-Ecosystem/M3DesignSystem) avec l'identité visuelle de ReadYou. Elle n'a ni WebView, ni fonction d'intelligence artificielle.

### Fonctions

**Notes**

- Création, édition, duplication, couleurs, labels, checklists et Markdown (tableaux et blocs de code en lecture, coloration locale du code).
- Recherche, épinglage, favoris, archives, corbeille et sélection multiple.
- Historique des notes et restauration d'une version.
- Cache hors ligne et brouillons récupérables.
- Rappel local et widget-raccourci.

**Coffre chiffré**

- Compatible avec le format du coffre de l'application web : PBKDF2-HMAC-SHA256 (250 000 itérations) et AES-256-GCM.
- Notes déchiffrées en mémoire seulement, brouillons chiffrés, aperçus de liens désactivés.
- Export du coffre en clair, avec avertissement.

**Fichiers et lecture**

- Pièces jointes Google Drive (accès limité à `drive.file`), import de dossiers, pièce jointe audio.
- Lecteur local de Markdown, texte et code (lecture paginée jusqu'à 2 Mio), PDF et images, avec reconnaissance de texte (OCR) embarquée.
- Lecteurs vidéo YouTube, Vimeo et Dailymotion : un lien vidéo ouvre son lecteur en grand.
- Partage Android entrant et sortant.

**Données**

- Exports JSON, Markdown, texte et PDF.
- Sauvegarde complète Firestore et Drive, avec restauration protégée contre l'écrasement du coffre.

**Apparence**

- Thèmes clair et sombre (AMOLED), palette adaptative, barre de navigation basse (Notes, Favoris, Archives, Coffre, Réglages).
- Connexion par e-mail ou par Google.

### Installation

1. Ouvrir la page des [Releases](../../releases) et télécharger le dernier `M3Notes-v<version>.apk`.
2. Installer l'APK, en autorisant l'installation depuis cette source si Android le demande.
3. Ouvrir M3Notes et se connecter avec ton compte.

**Android 11 ou plus est nécessaire.** L'interface est en français.

Les releases marquées « pre-release » viennent d'une branche de travail ; les autres viennent de `main`.

### Mises à jour

Chaque version porte un numéro de la forme `0.5.3-b<build>`, et son numéro interne augmente à chaque build. Une nouvelle version s'installe par-dessus la précédente, sans désinstaller. Tous les APK sont signés avec la même clé.

La connexion Google et l'accès à Drive ne fonctionnent qu'avec un APK signé par une clé dont l'empreinte est enregistrée dans Firebase (projet `m3notes-9712f`). L'empreinte SHA-1 attendue est `5C:AC:82:88:25:F8:0F:26:B5:92:21:F9:B8:6D:31:0E:A8:05:03:0F`.

### Compiler soi-même

Prérequis : JDK 17 et le SDK Android (plateforme 36, build-tools 36). Le design system est un sous-module Git.

```bash
git clone --recurse-submodules https://github.com/M3-Ecosystem/M3Notes-Android-.git
cd M3Notes-Android-
./gradlew :app:assembleOptimized      # APK réduit par R8
./gradlew :app:testDebugUnitTest      # tests unitaires
```

L'APK est produit dans `app/build/outputs/apk/optimized/`. L'option `-PgalaxyArm64=true` le limite aux appareils 64 bits.

L'intégration continue (`.github/workflows/android.yml`) compile, teste, puis publie un APK dans une release numérotée à chaque push sur `main` et sur les branches `arena/**`. Pour signer avec la clé de ton projet Firebase, elle lit les secrets `DEBUG_KEYSTORE_B64`, `DEBUG_KEYSTORE_STOREPASSWORD`, `DEBUG_KEYSTORE_KEYPASSWORD` et `DEBUG_KEYSTORE_ALIAS`. Sans eux, elle signe avec la clé de debug standard d'Android, et la connexion Google ne fonctionne pas.

### Limites connues

- Interface en français uniquement.
- L'import de dossiers complets n'est pas implémenté ; l'ajout de plusieurs fichiers l'est.
- Les tâches Drive ne sont pas reprises par WorkManager après la fermeture de l'application.
- La purge de la corbeille après sept jours n'est pas planifiée en arrière-plan.
- La sauvegarde complète charge les fichiers en mémoire : commencer par de petits volumes.
- Hors ligne, une écriture rejetée plus tard par le serveur peut être annulée. Ne pas modifier la même note hors ligne sur plusieurs appareils.
- Les formats Office ne sont pas affichés directement.
- Les APK sont des versions de test, signées avec une clé de test : ils ne sont pas destinés au Play Store.

### Documentation

Le journal des versions est dans [CHANGELOG.md](CHANGELOG.md) et les notes de chaque version dans [`docs/`](docs). L'ancien descriptif détaillé du projet est dans [`docs/README-historique.md`](docs/README-historique.md).

### Crédits et licence

M3Notes utilise le [M3 Design System](https://github.com/M3-Ecosystem/M3DesignSystem), dérivé de [ReadYou](https://github.com/Ashinch/ReadYou), ainsi que Firebase, l'API Google Drive, Haze et les icônes Lucide.

Le design system étant sous GPL-3.0, M3Notes est distribué sous licence [GNU GPLv3](LICENSE). Voir aussi [NOTICE.md](NOTICE.md).

---

<a id="english"></a>

## English

M3Notes is the Android note-taking app of the M3 family, the companion of the M3Notes web app. It is written in Kotlin with Jetpack Compose, uses Firebase (sign-in and Firestore) and Google Drive, and follows the [M3 Design System](https://github.com/M3-Ecosystem/M3DesignSystem) with ReadYou's visual identity. It has no WebView and no artificial intelligence feature.

### Features

**Notes**

- Create, edit, duplicate, colors, labels, checklists and Markdown (tables and code blocks in reading mode, local code highlighting).
- Search, pinning, favorites, archive, trash and multiple selection.
- Note history and version restore.
- Offline cache and recoverable drafts.
- Local reminder and a shortcut widget.

**Encrypted vault**

- Compatible with the web app's vault format: PBKDF2-HMAC-SHA256 (250,000 iterations) and AES-256-GCM.
- Notes are decrypted in memory only, drafts are encrypted, link previews are disabled.
- Plain-text vault export, with a warning.

**Files and reading**

- Google Drive attachments (access limited to `drive.file`), folder import, audio attachment.
- Local reader for Markdown, text and code (paginated reading up to 2 MiB), PDF and images, with built-in text recognition (OCR).
- YouTube, Vimeo and Dailymotion video players: a video link opens its player full screen.
- Android share in and out.

**Data**

- JSON, Markdown, text and PDF exports.
- Full Firestore and Drive backup, with a restore that refuses to overwrite the vault.

**Appearance**

- Light and dark (AMOLED) themes, adaptive palette, bottom navigation bar (Notes, Favorites, Archive, Vault, Settings).
- Sign-in by e-mail or with Google.

### Installation

1. Open the [Releases](../../releases) page and download the latest `M3Notes-v<version>.apk`.
2. Install the APK, allowing installs from this source if Android asks.
3. Open M3Notes and sign in with your account.

**Android 11 or newer is required.** The interface is in French.

Releases marked "pre-release" come from a work branch; the others come from `main`.

### Updates

Each version is numbered `0.5.3-b<build>` and its internal number increases with every build. A new version installs over the previous one without uninstalling. All APKs are signed with the same key.

Google sign-in and Drive access only work with an APK signed by a key whose fingerprint is registered in Firebase (project `m3notes-9712f`). The expected SHA-1 fingerprint is `5C:AC:82:88:25:F8:0F:26:B5:92:21:F9:B8:6D:31:0E:A8:05:03:0F`.

### Building it yourself

Requirements: JDK 17 and the Android SDK (platform 36, build-tools 36). The design system is a Git submodule.

```bash
git clone --recurse-submodules https://github.com/M3-Ecosystem/M3Notes-Android-.git
cd M3Notes-Android-
./gradlew :app:assembleOptimized      # R8-shrunk APK
./gradlew :app:testDebugUnitTest      # unit tests
```

The APK is produced in `app/build/outputs/apk/optimized/`. The `-PgalaxyArm64=true` option limits it to 64-bit devices.

Continuous integration (`.github/workflows/android.yml`) builds, tests, then publishes an APK in a numbered release on every push to `main` and to `arena/**` branches. To sign with your Firebase project's key, it reads the secrets `DEBUG_KEYSTORE_B64`, `DEBUG_KEYSTORE_STOREPASSWORD`, `DEBUG_KEYSTORE_KEYPASSWORD` and `DEBUG_KEYSTORE_ALIAS`. Without them it signs with Android's standard debug key, and Google sign-in does not work.

### Known limitations

- Interface in French only.
- Importing whole folders is not implemented; adding several files is.
- Drive tasks are not resumed by WorkManager after the app is closed.
- Emptying the trash after seven days is not scheduled in the background.
- The full backup loads files into memory: start with small volumes.
- Offline, a write rejected later by the server may be undone. Do not edit the same note offline on several devices.
- Office formats are not displayed directly.
- The APKs are test builds signed with a test key: they are not meant for the Play Store.

### Documentation

The version log is in [CHANGELOG.md](CHANGELOG.md) and the notes for each version are in [`docs/`](docs). The former detailed project description is in [`docs/README-historique.md`](docs/README-historique.md).

### Credits and license

M3Notes uses the [M3 Design System](https://github.com/M3-Ecosystem/M3DesignSystem), derived from [ReadYou](https://github.com/Ashinch/ReadYou), as well as Firebase, the Google Drive API, Haze and the Lucide icons.

Because the design system is under GPL-3.0, M3Notes is released under the [GNU GPLv3](LICENSE) license. See also [NOTICE.md](NOTICE.md).
