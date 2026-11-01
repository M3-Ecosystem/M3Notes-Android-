# Publier ce source sur GitHub

Ce dossier est le source Android final **0.2.1** de M3Notes.

## IMPORTANT — fichiers sensibles

- La clé privée `.signing/debug.keystore` n'est **pas** incluse dans l'archive et ne doit pas être commitée sur GitHub.
- `local.properties`, les builds, caches et APK sont exclus.
- `app/google-services.json` est inclus car il configure le client Android Firebase de test. Ce n'est pas une clé de compte de service, mais relis-le avant de rendre le dépôt public.
- Ne commit jamais un JSON de compte de service Firebase, une clé release, un mot de passe ou un token.

## Signature

Pour produire des mises à jour compatibles avec l'APK déjà installée, il faut la même clé de debug que celle utilisée pour 0.1.1 / 0.2.0 / 0.2.1.

- Si tu as sauvegardé cette clé, place-la dans `.signing/debug.keystore` avant de compiler.
- Sinon, le projet utilisera la clé debug Android par défaut : l’app compilée aura une nouvelle signature et ne pourra pas être mise à jour par-dessus l'ancienne sans désinstallation. Il faudra aussi ajouter la nouvelle empreinte SHA-1 dans Firebase.

## Commandes Git

```bash
git init
git add .
git commit -m "M3Notes Android 0.2.1 — source final optimisé"
git branch -M main
git remote add origin https://github.com/TON_COMPTE/TON_DEPOT.git
git push -u origin main
```

## Compiler

```bash
./gradlew :app:assembleOptimized
./gradlew :app:testOptimizedUnitTest
```

APK : `app/build/outputs/apk/optimized/app-optimized.apk`

En environnement limité en mémoire, voir le README pour les options JVM conseillées.
