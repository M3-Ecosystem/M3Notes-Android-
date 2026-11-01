# M3Notes Android

Application Android native de M3Notes : Kotlin, Jetpack Compose, Firebase Auth/Firestore, Google Drive.
Aucune WebView, aucun jeu NoteSkills, aucune fonctionnalité IA.

## État

Version de test **0.2.1** — APK optimisé R8 / ressources réduites, signé avec la clé de test existante.

- Package : `com.m3notes.app`
- Minimum : Android 11 (`minSdk 30`)
- Cible : Android 16 (`targetSdk 36`)
- Projet Firebase : `m3notes-9712f`
- Appareil de référence : Samsung Galaxy A16 sous Android 16

## Fonctionnalités présentes dans le code

- Connexion e-mail/mot de passe, inscription, réinitialisation, connexion Google native.
- Notes : création, édition, duplication, couleurs, labels, Markdown, checklists.
- Recherche, épinglage, favoris, archives, corbeille, sélection multiple.
- Historique des notes normales et restauration de version.
- Cache hors ligne Firestore.
- Coffre compatible avec le format web v1 : PBKDF2-HMAC-SHA256 250 000 itérations, AES-256-GCM.
- Pièces jointes Google Drive avec le scope limité `drive.file`, ouverture via FileProvider.
- Partage Android entrant/sortant de texte.
- Exports JSON, Markdown, texte, PDF natif, en-tête du coffre.
- Sauvegarde complète Firestore + Drive et restauration avec garde-fou sur les métadonnées du coffre.
- Thèmes clair papier et sombre AMOLED.

## Limites de cette version de test

- La connexion Google et l’autorisation Drive utilisent un `google-services.json` à jour contenant l’empreinte SHA-1 de test.
- L’import de dossiers complets n’est pas encore implémenté ; l’ajout de fichiers multiples est présent.
- Les tâches Drive ne sont pas encore reprises durablement par WorkManager après fermeture de l’application.
- La purge automatique de la corbeille après sept jours n’est pas planifiée en arrière-plan.
- La sauvegarde complète charge les fichiers en mémoire : à tester d’abord avec de petits volumes.
- Les versions 0.1.1 et 0.2.0 ont été validées sur le Galaxy A16 par l’utilisateur ; la 0.2.1 optimisée reste à valider sur appareil.
- L’APK 0.2.1 est optimisé et signé avec la clé de test ; il n’est pas destiné au Play Store.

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
