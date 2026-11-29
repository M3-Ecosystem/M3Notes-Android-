# M3Notes Android 0.4.1 — harmonisation du lecteur de fichiers

## Interface

- L’écran qui ouvre un fichier ou reçoit du texte reprend la structure des notes : flèche de retour, barre supérieure avec état, grand titre dans la page et barre d’actions inférieure de style M3Notes.
- Le bouton principal est assorti au bouton Modifier des notes ; l’icône en bas permet d’ouvrir le fichier dans une autre application.
- Le lecteur suit le thème choisi dans M3Notes (clair, sombre ou système), ainsi que les barres système. Les commandes de navigation PDF restent disponibles.
- Il s’agit d’une harmonisation visuelle : le contenu, les lecteurs, le partage, la coloration, le comportement du bouton Enregistrer et le fonctionnement des pièces jointes ne sont pas modifiés. Aucun rendu HTML n’a été ajouté.

## Vérifications à faire sur ton téléphone

1. Comparer une note et un fichier `.html` ouvert avec M3Notes : vérifier la flèche, le titre, les boutons et le thème.
2. Essayer thème clair, sombre et système, y compris avec un nom de fichier long et une grande taille de police.
3. Vérifier le bouton Créer une note, l’icône Ouvrir avec et le partage de texte. Ouvrir un PDF et essayer les commandes de page et le zoom.
4. En mode saisie, afficher le clavier et vérifier que les boutons Enregistrer et Annuler restent accessibles ; essayer aussi sur petit écran.

APK d’évaluation non optimisée et non débogable, signée avec la clé de test existante. Compilation et tests automatisés ne remplacent pas une vérification sur appareil. Android 11 minimum.

## Limites conservées de la version 0.4.0

Les fichiers texte sont limités à 256 Ko dans le lecteur ; la coloration du code est simplifiée. Le téléchargement des pièces jointes crée un nouveau fichier dans un dossier choisi, sans suppression automatique en cas d’échec ; un nouveau fichier incomplet peut rester après interruption. Les PDF et les autres formats dépendent des capacités du fournisseur Android. Les pièces jointes à ajouter aux notes utilisent Google Drive. Voir les notes de la version 0.4.0 pour plus de détails.
