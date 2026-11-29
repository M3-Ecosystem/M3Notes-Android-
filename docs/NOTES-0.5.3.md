# M3Notes Android 0.5.3 — lecteur depuis les liens

## Utilisation

Passe en mode lecture de la note et touche un lien vidéo YouTube, Vimeo ou Dailymotion reconnu. Le lecteur intégré s’ouvre en grand dans l’application ; appuie sur le bouton de lecture du fournisseur. Le bouton de plein écran du lecteur peut aussi être utilisé s’il est proposé par le site. Le contenu de la note ne change pas.

Pour les autres liens HTTPS, M3Notes demande si tu souhaites ouvrir le lien normalement ou chercher un lecteur vidéo. La détection dépend des informations et des règles du site : tous les sites ou toutes les vidéos ne sont pas pris en charge. Dans le coffre, une confirmation est demandée avant de contacter le fournisseur vidéo ; il peut recevoir ton adresse IP et le lien choisi. Les liens directs MP4 restent hors de cette fonctionnalité.

L’entrée « Lire une vidéo depuis un lien » a été retirée du menu de la note. Les commandes du lecteur ont été réorganisées pour éviter que « Fermer » soit coupé sur un écran étroit. Comme en 0.5.2, le lecteur utilise un composant WebView, avec nettoyage au mieux des données du site ; les limites de confidentialité et de compatibilité sont détaillées dans les notes de 0.5.2.

## Vérifications

49 tests unitaires, compilation, assemblage d’évaluation et lintVital réussis ; signature historique et alignement vérifiés. APK ARM64 destiné notamment au Galaxy A16, Android 11 minimum ; versionCode 16, versionName 0.5.3. Le projet source construit un APK universel par défaut ; l’option `-PgalaxyArm64=true` réduit la variante d’évaluation à ARM64.

L’utilisateur a confirmé que le lecteur 0.5.2 affichait YouTube. L’assistant n’a pas d’appareil et n’a pas pu tester l’ouverture directe des liens ni la nouvelle disposition 0.5.3 sur téléphone. Il faut les tester avant la mise à jour GitHub. Aucun site ni service Firebase n’a été modifié.
