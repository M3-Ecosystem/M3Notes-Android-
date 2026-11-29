# M3Notes Android 0.3.0 — version de test

## Nouveautés

- Aperçus des liens web dans le mode lecture des notes normales : titre, domaine et, si disponibles, description et image. Au plus cinq aperçus distincts par note, placés sous la ligne contenant le lien. Les liens dans les blocs et portions de code ne produisent pas d'aperçu. Appuyer sur la carte ouvre le lien dans le navigateur.
- Les aperçus ne sont pas chargés dans les notes du coffre. Dans les autres notes, les sites et les hébergeurs d'images sont contactés directement par le téléphone et peuvent donc voir son adresse IP et la ressource demandée. Aucune requête d'aperçu n'est envoyée à Firebase. Les pages et images ont une taille limitée, les connexions vers les adresses locales sont bloquées, aucun cookie n'est ajouté et certaines pages ne fournissent pas d'aperçu.
- Les aperçus déjà chargés peuvent rester en mémoire pendant la session, mais ne sont pas conservés durablement hors ligne. Un lien reste accessible sans aperçu ; le navigateur lui-même a besoin d'une connexion pour ouvrir un site non mis en cache.
- Les modifications non enregistrées sont conservées dans un brouillon sur l'appareil. À la réouverture de la même note, ou de l'éditeur de nouvelle note, l'application propose de le récupérer ou de l'écarter. Les brouillons du coffre sont chiffrés avec sa clé et nécessitent son déverrouillage.
- Les brouillons sont locaux : ils ne sont pas synchronisés, inclus dans une sauvegarde M3Notes, ni conservés si les données de l'application sont effacées. Leur écriture est asynchrone : une fermeture brutale juste après la frappe peut perdre les tout derniers caractères.
- En lecture, menu ⋮ → « Texte : petit / normal / grand ». Le choix est conservé sur le téléphone et ne modifie pas les notes.
- Correction de la taille des fichiers dans les métadonnées de nouvelles pièces jointes. Les valeurs déjà enregistrées ne sont pas réparées rétroactivement.

## Tests conseillés sur téléphone

Effectuer d'abord ces essais avec des notes sans importance :
1. Créer une note avec https://example.com sur une ligne ; enregistrer et passer en lecture. Vérifier la carte, le clic, plusieurs liens, et le comportement sans Internet. Certains sites ne fournissent pas d'aperçu.
2. Modifier une note existante, attendre quelques secondes sans enregistrer, puis forcer l'arrêt de M3Notes depuis les réglages Android. Rouvrir l'application et la même note : choisir « Récupérer ». Tester aussi une nouvelle note via le bouton +.
3. Répéter avec une note du coffre : déverrouiller le coffre avant de rouvrir la note. Vérifier que les liens du coffre ne déclenchent pas d'aperçu automatique.
4. En lecture, choisir une taille de texte dans le menu ⋮, fermer puis rouvrir l'application et vérifier que le choix est conservé.
5. Tester en mode avion les brouillons et la sauvegarde locale, puis rétablir Internet et vérifier la synchronisation.

Compilation et tests unitaires ne remplacent pas une vérification sur appareil. Ne pas effacer les données de l'application tant que des modifications ne sont pas synchronisées. Si une note a été modifiée ailleurs pendant qu'un brouillon existait, comparer avant d'enregistrer le brouillon récupéré.
