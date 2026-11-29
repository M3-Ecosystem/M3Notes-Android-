# Mettre à jour le dépôt GitHub Android

Ce dossier contient le source Android **0.4.0**. Il est destiné au dépôt Android, pas au dépôt du site web.

## Sécurité

- Ne publie jamais `.signing/debug.keystore`, d’autres clés privées, des comptes de service, tokens ou mots de passe. La clé utilisée pour les mises à jour a été fournie séparément : conserve-la en lieu sûr hors de GitHub.
- Les dossiers de build/caches, APK et `local.properties` sont exclus de l’archive et par `.gitignore`.
- `app/google-services.json` est le fichier de configuration du client Firebase ; il est inclus. Relis-le avant publication, et ne le confonds pas avec un fichier JSON de compte de service.

## Dépôt existant

Ne lance pas `git init` dans le dossier extrait puis un push forcé : tu pourrais perdre ou écraser l’historique existant. Clone d’abord le dépôt Android existant et crée une branche de travail ; sauvegarde les éventuelles modifications locales. Copie ensuite les fichiers du ZIP extrait dans cette copie, examine les changements et les suppressions nécessaires avant de les valider. N’efface pas `.git`, tes fichiers personnels ni des fichiers propres au dépôt sans les avoir vérifiés. Crée un commit, pousse la branche et ouvre une pull request vers la branche principale. Les étapes exactes dépendent de ton appareil et de l’état du dépôt.

## Compiler

Installer JDK 17, Android SDK platform 36 et build-tools 36. Pour conserver la compatibilité avec les APK existantes, placer la clé privée sauvegardée séparément dans `.signing/debug.keystore`, sans la publier. Sans elle, la clé de debug par défaut n’aura pas la même signature et le SHA-1 Firebase différera.

```bash
./gradlew :app:testOptimizedUnitTest
./gradlew :app:assembleEvaluation
```

L’APK d’évaluation se trouve dans `app/build/outputs/apk/evaluation/`. Elle est non débogable mais non optimisée et signée avec une clé de test : elle n’est pas destinée au Play Store. La variante `assembleOptimized` utilise R8 et nécessite davantage de ressources.
