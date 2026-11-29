# M3Notes Android 0.3.4 — images en lecture

APK d’évaluation non débogable, non optimisé, signé avec la clé de test existante : ne pas publier sur le Play Store.

## Nouveautés

- Les images Markdown HTTPS seules sur une ligne s’affichent dans les notes ordinaires. La taille s’adapte à l’écran. Les images dans les blocs de code restent du texte.
- Dans le coffre, le chargement d’une image est manuel : toucher « Charger l’image ». Le site distant peut alors connaître l’adresse IP et l’URL demandée. Les images téléchargées par cette fonction ne sont pas conservées sur disque par M3Notes.
- Si le chargement échoue, la description et « Réessayer » sont affichés. Les URL HTTP, privées, protégées par authentification ou les images trop volumineuses ne sont pas prises en charge ; un lien ChatGPT peut expirer.
- La note enregistrée et le mode modification ne sont pas modifiés. Les images sont chargées depuis leurs liens, elles ne deviennent pas des pièces jointes Drive. Leur présence hors ligne n’est pas garantie.
- La disposition exacte des images et paragraphes de ChatGPT ne peut pas être reconstituée à partir du Markdown seul.

## À vérifier sur téléphone

1. Dans une note ordinaire, coller une image HTTPS de test seule sur sa ligne, vérifier son chargement et le retour à l’édition.
2. Dans une note du coffre, vérifier qu’aucune image n’est affichée avant « Charger l’image », puis l’afficher.
3. Tester un lien expiré, la fonction « Réessayer », le mode sombre, et une note avec plusieurs images.

Les tests unitaires vérifient la reconnaissance du Markdown ; le rendu et le réseau Android n’ont pas été testés sur appareil.

## Avertissement existant — pièces jointes

Ne pas choisir ou remplacer un fichier existant lors d’un téléchargement de pièce jointe. Selon le fournisseur de fichiers Android, la gestion d’erreur actuelle peut supprimer le document retourné, y compris un éventuel fichier préexistant. Ce problème préexistant n’est pas corrigé dans cette version.
