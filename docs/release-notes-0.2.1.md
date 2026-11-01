# M3Notes Android 0.2.1 — optimisation du poids

**APK :** `M3Notes-0.2.1-android11-optimized.apk`
**Version :** 0.2.1 (versionCode 4) · minSdk 30 · target/compile 36
**Signature :** identique à 0.1.1 / 0.2.0 (SHA-1 `5cac828825f80f26b59221f9b86d310ea805030f`) → mise à jour par-dessus sans désinstaller.

## Résultat

- 0.2.0 debug : **43,97 Mio** (≈ 46,1 Mo)
- 0.2.1 optimisée : **6,55 Mio** (≈ 6,9 Mo)
- Gain : **≈ 85 %**

## Ce qui a été optimisé

- Nouvelle variante Gradle `optimized` : build non debuggable, R8 + minification + shrinkResources.
- Suppression des outils Compose de debug/preview et de dépendances inutilisées.
- Désactivation de la génération BuildConfig inutile.
- Conservation des fonctionnalités 0.2.0 : édition repensée, flou, Lucide, icône PWA, coffre, Firebase, Drive, exports.
- Conservation du même package `com.m3notes.app` et de la même clé de test pour la mise à jour.

## Vérifications effectuées ici

- Compilation `assembleOptimized` réussie.
- Lint vital `lintVitalOptimized` réussi.
- Tests unitaires `testOptimizedUnitTest` : **5/5**.
- Signature, versionCode/versionName, minSdk/targetSdk, alignement ZIP et ressources Firebase/icônes vérifiés.
- Aucune WebView, jeu, IA ou outil de preview Compose dans l’APK.
- Dépôt Web non modifié.

## À valider sur le Galaxy A16

- Mise à jour par-dessus 0.2.0 sans perte de données.
- Connexion e-mail/Google et autorisation Drive.
- Coffre : déverrouillage, lecture, enregistrement.
- Édition, clavier, couleurs/labels, checklist, pièces jointes.
- Flou, icône PWA, thèmes clair/sombre.
- Exports/sauvegarde/restauration.

Cette APK est signé avec la clé de test existante, pas avec une clé de publication Play Store.
