# M3Notes Android 0.3.1 — version de test

## Télécharger une pièce jointe

- Un bouton « Télécharger » apparaît à côté de « Ouvrir » dans les notes normales et celles du coffre, en lecture comme en édition.
- Le sélecteur de fichiers Android permet de choisir l'emplacement et le nom. Le fichier d'origine dans Drive et la note ne sont pas modifiés.
- La récupération utilise l'autorisation Drive existante et nécessite Internet. Les droits `drive.file` peuvent ne pas couvrir certains fichiers anciens.
- Un état de progression et un bouton d'annulation sont proposés pendant le transfert. Le transfert n'est pas repris automatiquement si l'application est tuée ou le téléphone redémarré.
- En cas d'erreur ou d'annulation, M3Notes essaie de supprimer le document vide ou incomplet créé par le sélecteur ; certains fournisseurs de documents peuvent refuser sa suppression, auquel cas un message demande de vérifier le dossier. Une interruption brutale du processus peut également laisser une copie à vérifier.

## Coffre

- Une confirmation prévient que le fichier exporté sera déchiffré et ne sera plus protégé par le coffre.
- L'intégrité AES-GCM est vérifiée dans un fichier temporaire privé avant toute écriture de données vers l'emplacement choisi. Les fichiers temporaires sont supprimés après le transfert ou lors du prochain lancement si le processus a été interrompu. Une suppression ne garantit pas un effacement physique des données sur le support de stockage.
- Un verrouillage du coffre pendant le transfert demande son annulation. Le verrouillage du coffre ne protège ni ne supprime une copie déjà exportée.
- Pour éviter d'épuiser la mémoire sur les appareils dont le fournisseur AES-GCM conserve les données en mémoire avant vérification, les gros fichiers du coffre peuvent être refusés avec un message explicite. La limite dépend de la mémoire et du fonctionnement du téléphone. Les fichiers normaux sont copiés progressivement.

## Tests à faire sur le téléphone

Utiliser d'abord des fichiers et une note sans importance :
1. Télécharger une image et un document depuis une note normale, choisir le dossier, puis les ouvrir dans l'application Fichiers.
2. Annuler le choix du dossier ; essayer aussi d'annuler pendant un transfert.
3. Télécharger une pièce jointe du coffre, accepter l'avertissement et vérifier son contenu une fois exportée.
4. Tester sans Internet, puis en rétablissant la connexion ; vérifier les messages et le dossier choisi.
5. Si possible, tester une pièce jointe ajoutée sur le Web et une sur Android, ainsi qu'un fichier relativement volumineux.
6. Vérifier que le bouton « Ouvrir » fonctionne toujours et que les notes et fichiers Drive d'origine sont inchangés.

La compilation et les tests unitaires ne remplacent pas ces essais sur appareil. Les cas de fournisseur de documents, d'autorisation Drive, d'interruption brutale et de gros fichier du coffre doivent être validés sur le téléphone.
