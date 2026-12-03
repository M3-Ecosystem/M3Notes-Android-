# Fichiers d'exemple pour tester la détection automatique

Six fichiers de code, un par langage pris en charge. Ils servent à vérifier que
l'éditeur colorie tout seul, **sans choisir de langage dans le menu**.

| Fichier | Langage attendu |
|---|---|
| `code-kotlin.txt` | Kotlin |
| `code-python.txt` | Python |
| `code-json.txt` | JSON |
| `code-sql.txt` | SQL |
| `code-html.txt` | HTML |
| `code-shell.txt` | Shell |

## Comment tester sur le téléphone

1. Télécharge un fichier (bouton de téléchargement de GitHub).
2. Dans l'application : menu `⋮` de l'accueil → **Ouvrir un fichier** → choisis
   le fichier téléchargé.
3. L'application l'ouvre dans le lecteur, puis tu peux l'**enregistrer en note**.
4. Ouvre la note créée en mode lecture.

## Ce que tu dois voir

Un bandeau discret au-dessus du texte :

```
Code · Kotlin · automatique
```

Et le texte colorié, en police monospace, **sans avoir touché au menu**.

Dans le menu, la première entrée doit afficher :

```
Lecture automatique · Kotlin
```

Si tu vois `Markdown` à la place, la détection n'a pas reconnu le langage :
c'est le signal à me remonter, avec le nom du fichier.

## Pourquoi l'extension compte

Ces fichiers sont en `.txt`, donc l'application ne peut pas s'appuyer sur
l'extension : elle devine **uniquement d'après le contenu**. C'est le test le
plus dur, et celui qui compte.

Si tu renommes un fichier en `.kt`, `.py`, etc. avant de l'importer, l'extension
est retenue comme choix explicite et l'emporte sur la détection.

## Comment forcer un autre affichage

Menu `⋮` d'une note → trois entrées :

- **Lecture automatique** : la détection décide (cas normal).
- **Forcer Markdown** : utile si une note parle de code sans en être.
- **Forcer le code** : colorie même si la détection n'a rien reconnu.

Le choix est mémorisé pour cette note, et l'emporte ensuite sur la détection.
