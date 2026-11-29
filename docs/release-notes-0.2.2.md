# M3Notes Android 0.2.2

## Thème
- L'application suit par défaut le thème clair ou sombre du téléphone.
- Le menu permet aussi de forcer le thème clair, le thème sombre ou de revenir au thème du téléphone.
- Les icônes des barres système s'adaptent au thème et, dans l'éditeur, à la couleur de la note.

## Notes hors connexion
- L'éditeur attend que l'écriture apparaisse dans le cache local Firestore plutôt que d'attendre la réponse du serveur.
- Une modification locale non synchronisée est indiquée comme en attente. La synchronisation est reprise par Firestore lorsque la connexion revient.
- Les notes du coffre restent chiffrées avant l'écriture locale.
- Une erreur serveur reçue après l'enregistrement local est signalée lorsque l'application est active. En cas de rejet, Firestore peut annuler l'écriture locale : vérifier la note et la connexion/les droits.
- Les pièces jointes Drive nécessitent une connexion pour leur transfert. Les conflits de modifications entre appareils restent soumis au comportement Firestore ; ne pas modifier simultanément la même note sur plusieurs appareils hors ligne.

## À vérifier sur le téléphone
1. Passer le téléphone en mode clair puis sombre, y compris pendant que l'application est ouverte ; vérifier les deux barres et les notes colorées.
2. Activer le mode avion, modifier une note déjà présente sur l'appareil, l'enregistrer et quitter. Fermer puis rouvrir l'application et vérifier la modification.
3. Rétablir Internet et vérifier que l'indication d'attente disparaît et que la note apparaît sur le Web.
4. Répéter avec une nouvelle note et, si souhaité, une note du coffre déjà accessible sur l'appareil.

Le fonctionnement sur appareil n'a pas été validé ici. Faites une sauvegarde avant les essais et n'effacez pas les données de l'application tant que les changements ne sont pas synchronisés.
