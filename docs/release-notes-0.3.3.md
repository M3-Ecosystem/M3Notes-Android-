# M3Notes Android 0.3.3 — lecteur de notes

L’APK fournie est une version **debug non optimisée et débogable**, destinée aux essais ; l’optimisation R8 a échoué dans cet environnement. Elle n’est pas destinée à la publication Play Store.

## Nouveautés du mode lecture

- Les tableaux Markdown avec ligne de séparation sont présentés en colonnes ; ils défilent horizontalement s'ils sont plus larges que l'écran. Les liens restent cliquables.
- Les blocs de code délimités par trois accents graves ou tildes sont affichés dans un cadre, avec leur langage éventuel et un bouton « Copier le code ». Le code n'est jamais exécuté.
- Les suites clairement reconnaissables de sections numérotées, par exemple `### 01`, `### 02`, comportant chacune un titre et une description distincts, sont présentées en cadre. C'est une interprétation visuelle prudente, pas la récupération certaine d'une mise en page perdue au copier-coller.
- Menu ⋮ → « Sections numérotées : affichage classique » pour désactiver cet affichage et revenir aux lignes Markdown habituelles ; le réglage peut être réactivé depuis ce même menu. Les tableaux et blocs de code restent mis en forme.
- Les caractères d'échappement Markdown, par exemple `3\.`, s'affichent comme `3.` hors code.
- Les changements concernent l'affichage : le texte de la note et le mode modification restent inchangés. Fonctionne pour les notes normales et du coffre ; les aperçus de liens restent désactivés dans le coffre.
- Le code copié depuis le coffre passe par le presse-papiers du téléphone. Sur Android 13 et plus il est marqué sensible pour limiter les aperçus ; il peut toutefois être accessible aux applications et claviers qui ont accès au presse-papiers.

## À vérifier sur le téléphone

1. Ouvrir la note utilisée dans les captures : vérifier le tableau et les sections 01, 02, etc. ; faire défiler horizontalement le tableau si nécessaire.
2. Désactiver et réactiver les cadres de sections dans le menu ⋮ et vérifier le retour à l'affichage classique.
3. Créer un petit bloc de code Markdown, toucher Copier puis le coller ailleurs ; tester aussi avec une note du coffre sans donnée sensible.
4. Vérifier les notes classiques, les liens, les couleurs, les tailles de texte et le mode sombre. Vérifier que le mode modification contient toujours le texte original.

Les tests unitaires ont vérifié le parseur, mais la mise en page et le presse-papiers n'ont pas été testés sur appareil. La règle des sections numérotées étant heuristique, certaines notes peuvent demander l'affichage classique.
