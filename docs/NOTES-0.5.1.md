# M3Notes Android 0.5.1 — version d’évaluation

Cette version reprend les fonctionnalités de 0.5.0 et ajoute un lecteur pour certains liens vidéo, sans modifier le site Web ni le contenu des notes.

## Utilisation

1. Ouvre une note, puis son menu à trois points, et choisis **Lire une vidéo depuis un lien**.
2. Choisis un des liens HTTPS trouvés dans la note, ou colle un lien HTTPS.
3. Appuie sur **Chercher le lecteur**. Si un lecteur compatible est trouvé, il s’affiche dans l’application ; utilise ensuite son bouton de lecture. **Ouvrir ailleurs** ouvre le lien dans une autre application si nécessaire.
4. Ferme le lecteur pour arrêter la lecture. Dans le coffre, le message explique que la recherche et la lecture contactent le site ; le chargement ne commence qu’après ton action.

YouTube, Vimeo et Dailymotion ont une conversion directe vers leur lecteur officiel. Pour d’autres sites, l’application cherche un lecteur vidéo intégré déclaré par le site (oEmbed JSON ou Open Graph compatible). La détection dépend des sites et n’est pas universelle : une page ne déclarant pas de lecteur, une vidéo privée, une vidéo dont l’intégration est interdite, un site nécessitant une connexion ou des cookies peuvent ne pas fonctionner. Aucune extraction ni contournement de restrictions. Les liens directs MP4 et autres fichiers vidéo ne sont pas pris en charge pour le moment.

Le lecteur est un composant WebView isolé dans l’application native. Aucun code HTML trouvé dans la note ou renvoyé par oEmbed n’est exécuté : seul l’URL HTTPS de l’iframe est utilisé. L’accès au système de fichiers, le pont JavaScript et les fenêtres surgissantes sont désactivés ; les adresses locales sont filtrées autant que possible. Comme pour toute page distante, ce filtrage n’est pas une garantie absolue : n’ouvre que des liens auxquels tu fais confiance. Le site et ses fournisseurs peuvent recevoir l’adresse IP et des données nécessaires à la lecture ; il peut y avoir des cookies et des règles de confidentialité propres au fournisseur. La recherche ne charge pas de vidéo tant que tu n’appuies pas sur le bouton. Les aperçus de liens déjà présents hors coffre restent soumis au comportement existant de l’application.

## Vérifications

Compilation Kotlin, **47 tests unitaires**, assemblage d’évaluation et `lintVitalEvaluation` réussis. Signature historique et alignement vérifiés. Même package Android, versionCode 14, versionName 0.5.1, Android 11 minimum ; APK non débogable, non optimisé R8 et non destiné au Play Store.

**La lecture réelle, le plein écran, la compatibilité des fournisseurs et l’installation par mise à jour n’ont pas été testés sur un appareil par l’assistant.** En particulier, il faut tester YouTube sur le Galaxy A16 : les lecteurs, le réseau ou les politiques des sites peuvent évoluer. Tous les détails et limites des fonctions 0.5.0 restent valables dans les notes 0.5.0.
