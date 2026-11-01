# M3Notes Android 0.2.0 — notes de version

**APK :** `M3Notes-0.2.0-android11-debug.apk`  
**Version :** 0.2.0 (versionCode 3) · minSdk 30 · target/compile 36  
**Signature :** identique à 0.1.1 (SHA-1 `5cac828825f80f26b59221f9b86d310ea805030f`) → mise à jour par-dessus sans désinstaller.

## Inclus

- Écran d’édition repensé : lecture par défaut pour les notes existantes, édition directe pour les nouvelles notes.
- Bouton **Modifier**, barre d’outils basse (checklist/texte, couleur, labels, pièce jointe), panneau coulissant couleur + labels.
- Indicateur d’état : nouvelle note, modifications non enregistrées, enregistrement, enregistré, sync en attente, erreur.
- Sauvegarde attendue côté Firestore local avant de quitter ou de repasser en lecture ; les erreurs restent visibles dans l’éditeur.
- Flou natif des barres et dialogues (Haze) sur Android 12+, repli translucide sur Android 11.
- Icônes Lucide 1.31.0 au trait, Licences ISC/Feather MIT incluses dans l’APK.
- Arrondis, couleurs de note, cartes, recherche, FAB et écrans alignés sur la Web.
- Icône de la PWA reprise pour le lanceur Android (adaptative + monochrome), l’écran de connexion et le splash Android 12+.
- Étoile favori cliquable sur les cartes de notes.

## Vérifications effectuées ici

- Compilation debug réussie.
- Tests unitaires : 5/5 (chiffrement coffre compatible Web).
- Signature, version, minSdk/targetSdk et absence de WebView/jeux/IA vérifiés dans l’APK.
- Dépôt Web non modifié.

## À valider sur le Galaxy A16

- Mise à jour par-dessus 0.1.1 sans perte de données.
- Nouvelle icône sur le lanceur.
- Lecture/édition, clavier, panneau couleur/labels, checklist, pièces jointes.
- Rendu du flou en thème clair/sombre et sur notes colorées.
- Connexion Google/Drive et coffre après mise à jour.
