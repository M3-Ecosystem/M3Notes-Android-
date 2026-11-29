# M3Notes Android 0.4.0 — lecteur de fichiers

Version d’évaluation non débogable et non optimisée, signée avec la clé de test habituelle. Ne pas publier au Play Store. Les fonctionnalités Android décrites ci-dessous n’ont pas été testées sur appareil ; essayer d’abord sur des copies et avec des données non sensibles.

## Ouverture de fichiers et partage

- Android peut proposer M3Notes pour ouvrir ou partager des fichiers courants. La liste dépend du type déclaré par l’application d’origine et de son sélecteur. Solution de secours : menu ⋮ de M3Notes → Ouvrir un fichier.
- Markdown : rendu en mode lecture ; les images distantes demandent un clic dans le lecteur de fichiers. Les images relatives locales ne sont pas intégrées automatiquement.
- Texte et code : affichage monospace, défilement horizontal, coloration simplifiée pour plusieurs extensions courantes ; les premiers 64 Ko seulement sont colorés. Le code n’est pas exécuté.
- Fichiers texte limités à 256 Ko, encodage UTF-8 ou UTF-16 avec BOM. Autres encodages et fichiers binaires non reconnus : message d’erreur, avec possibilité de joindre le fichier ou de l’ouvrir ailleurs.
- PDF : affichage d’une page à la fois avec précédent/suivant et zoom au pincement, si le fournisseur fournit un fichier accessible et compatible ; les PDF protégés ou certains fournisseurs peuvent ne pas fonctionner.
- Images : aperçu et zoom, limité à 12 Mo et 16 000 pixels par côté, rendu réduit ; animations affichées comme image fixe.
- Word, Excel et formats non pris en charge : pas d’aperçu complet ; possibilité de créer une note avec pièce jointe ou d’ouvrir le fichier avec une autre application compatible. Aucun programme du fichier n’est exécuté.
- Lire un fichier ne l’importe pas et ne le modifie pas. « Créer une note » ouvre un aperçu modifiable, « Enregistrer » crée une note normale. Le texte importé conserve ses espaces au moment de la création ; des modifications ultérieures avec l’éditeur normal peuvent appliquer ses règles habituelles d’enregistrement. Les aperçus d’import sont séparés des brouillons existants, mais ne sont pas garantis après arrêt brutal de l’application.
- Un texte partagé peut être modifié avant enregistrement. Si aucun compte n’est connecté, il faut se connecter dans M3Notes puis revenir au lecteur. Les PDF/images/autres fichiers ajoutés comme pièce jointe nécessitent un compte, Internet et l’autorisation Google Drive ; l’envoi peut laisser un fichier orphelin sur Drive en cas d’échec après transfert.

## Téléchargement de pièces jointes

- Le sélecteur demande désormais un **dossier**. Après téléchargement et vérification, M3Notes crée un nouveau fichier dont le nom inclut un identifiant aléatoire, plutôt que de choisir un fichier existant.
- L’application vérifie les identifiants des documents présents avant d’écrire ; elle refuse si le fournisseur retourne un identifiant déjà présent. Elle ne supprime plus le document du fournisseur en cas d’échec.
- Certains fournisseurs peuvent ne pas permettre de lister ou créer des fichiers : le téléchargement sera refusé. Le fonctionnement varie selon les fournisseurs ; Android ne garantit pas une écriture transactionnelle universelle. Un fichier nouvellement créé peut rester vide ou incomplet après une interruption, à vérifier et supprimer soi-même si nécessaire.
- Pour le coffre, la vérification AES-GCM précède l’écriture finale. Une copie en clair sort du coffre et un fichier temporaire privé en clair existe pendant le transfert ; l’effacement physique n’est pas garanti. Les gros fichiers du coffre peuvent être refusés pour protéger la mémoire.

## Tests à réaliser sur le téléphone

1. Sauvegarder les données importantes. Installer par-dessus la version précédente sans la désinstaller.
2. Ouvrir une copie d’un `.md`, `.txt`, `.kt` et `.json` depuis le gestionnaire de fichiers et depuis le menu ⋮ ; vérifier la coloration, les accents et le fichier original.
3. Toucher Créer une note, vérifier titre et contenu, annuler puis recommencer et Enregistrer ; vérifier que la note existe une seule fois et que les brouillons antérieurs restent accessibles.
4. Partager un texte depuis une autre application vers M3Notes, vérifier l’aperçu et l’enregistrement.
5. Ouvrir un petit PDF et une image, changer de page et zoomer ; tester Ajouter à une note avec une petite copie et vérifier la pièce jointe dans Drive.
6. Télécharger une pièce jointe de test dans un dossier de test contenant déjà un fichier important factice : vérifier que l’ancien est inchangé, qu’un nouveau fichier à suffixe unique apparaît et que son contenu est correct. Tester aussi annulation et échec réseau sans fichiers importants.
7. Avec une petite pièce jointe de test dans le coffre, vérifier l’avertissement, le téléchargement en clair et la possibilité d’ouvrir la copie.
