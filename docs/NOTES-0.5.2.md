# M3Notes Android 0.5.2 — correctif expérimental du lecteur

Dans la version 0.5.1, l’utilisateur a constaté un lecteur YouTube entièrement noir, y compris avec l’exemple officiel YouTube. La cause exacte n’a pas pu être déterminée sans accès aux journaux du téléphone : cette version propose un correctif à tester, pas une garantie que la lecture fonctionne.

Le lecteur charge désormais directement l’URL officielle du lecteur intégré au lieu de passer par un document et une iframe intermédiaires. Il envoie le Referer d’identification de l’application et active le stockage Web nécessaire à certains lecteurs. L’accès aux fichiers locaux, les fenêtres surgissantes et les cookies tiers restent désactivés. Le lecteur possède un bouton Réessayer et affiche certains messages d’erreur et d’attente ; le bouton Ouvrir ailleurs est conservé.

Le site vidéo peut toujours enregistrer des données dans l’espace privé WebView de l’application pendant la lecture. M3Notes tente de les effacer à la fermeture et au prochain lancement après une interruption, sans garantie d’effacement physique immédiat. Dans le coffre, le site peut recevoir ton IP et le lien choisi après confirmation. La lecture de vidéo ne modifie pas le contenu de la note. Les autres limites de 0.5.1 continuent de s’appliquer.

APK d’évaluation **ARM64 uniquement**, pour le Galaxy A16 et les appareils Android ARM64 à partir d’Android 11. Pour produire un APK universel à partir des sources, ne pas passer la propriété Gradle `galaxyArm64`. Même signature que 0.5.0/0.5.1 et versionCode 15 : installation par-dessus possible, sans désinstallation. Sauvegarde tes notes importantes avant mise à jour.

Compilation Kotlin, 48 tests unitaires, assemblage et lintVital réussis ; signature et alignement vérifiés. Pas de test sur appareil par l’assistant. Il faut réessayer les deux liens YouTube sur le téléphone et communiquer le résultat ou l’éventuel message affiché avant toute mise à jour GitHub.
