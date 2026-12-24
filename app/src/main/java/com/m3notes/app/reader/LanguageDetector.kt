package com.m3notes.app.reader

/**
 * Langage de coloration reconnu automatiquement pour une note.
 *
 * @param id identifiant technique attendu par `colorCode` (`kt`, `py`, `json`…).
 * @param label nom lisible, affiché tel quel dans le menu.
 * @param confidence 0–100 : combien d'indices concordent. Sert à expliquer le
 *   choix dans le menu, pas à changer le rendu.
 */
data class LanguageGuess(val id: String, val label: String, val confidence: Int)

/**
 * Reconnaît le langage d'une note à partir de son contenu.
 *
 * Objectif : supprimer un réglage manuel de douze entrées que l'utilisateur
 * devait refaire pour chaque note, alors que la note contient déjà
 * l'information. Rien n'est deviné au hasard : on ne répond que sur des
 * signatures nettes, et on préfère [NONE] au doute.
 *
 * Principe de prudence retenu :
 * - **Aucun indice tiré du titre.** Un titre est du texte libre : une note
 *   « idées de code » ne doit pas être coloriée comme du code.
 * - **Un seuil de densité.** Une simple occurrence du mot `fun` ou `class`
 *   dans une phrase française ne suffit pas : les mots-clés doivent être
 *   fréquents par rapport à la longueur du texte.
 * - **Séparation stricte code / texte.** Un paragraphe en français contient
 *   des majuscules en début de phrase, des points, des virgules ; du code,
 *   lui, se termine très rarement par une ponctuation de phrase.
 *
 * Le rendu reste toujours corrigeable : l'utilisateur peut forcer Markdown ou
 * un langage précis, et son choix l'emporte (voir `CodeModeStore`).
 */
object LanguageDetector {

    /** Réponse explicite : « ce n'est pas du code, ou on ne sait pas lequel ». */
    val NONE: LanguageGuess? = null

    /** Longueur minimale avant de tenter une détection : en dessous, on ne peut pas conclure. */
    private const val MIN_LENGTH = 24

    /** Au-delà de cette taille, on n'analyse que le début : suffisant et borné. */
    private const val SNIFF_CHARS = 8_192

    /** Part de lignes ressemblant à du code au-delà de laquelle on conclut « code ». */
    private const val CODE_LINE_RATIO = 0.45

    /** Nombre minimal de lignes ressemblant à du code. */
    private const val MIN_CODE_LINES = 2

    private class Rule(
        val id: String,
        val label: String,
        /** Signatures fortes : une seule suffit. */
        val strong: List<Regex>,
        /** Signatures faibles : il en faut plusieurs. */
        val weak: List<Regex> = emptyList()
    )

    private fun r(pattern: String, options: Set<RegexOption> = emptySet()) = Regex(pattern, options)

    /**
     * Début de ligne typique d'un script shell ou d'une requête SQL : un
     * mot-clé en tête et pas de ponctuation finale. Utilisé par
     * [looksLikeCode] pour ne pas rejeter du code qui ne finit jamais par `;`.
     */
    private val COMMAND_START = Regex(
        "^(?:" +
            "sudo|apt|apt-get|brew|npm|npx|pip|pip3|git|docker|cd|ls|mkdir|rm|cp|mv|chmod|chown|" +
            "curl|wget|echo|export|set|cat|grep|sed|awk|tar|make|gradle|java|python3?|node|" +
            "source|ln|pwd|kill|ps|" +
            "FROM|WHERE|JOIN|LEFT|RIGHT|INNER|OUTER|GROUP|ORDER|LIMIT|HAVING|VALUES|SET" +
            ")\\b"
    )

    // Ordre de priorité : du plus spécifique au plus général. Un fichier JSON
    // est aussi du « code Java » pour un détecteur naïf, on tranche donc avant.
    private val rules: List<Rule> = listOf(
        Rule(
            "xml", "XML",
            strong = listOf(r("^\\s*<\\?xml", setOf(RegexOption.MULTILINE))),
            weak = listOf(r("^\\s*<[A-Za-z][^>]*>\\s*$", setOf(RegexOption.MULTILINE)), r("</[A-Za-z][\\w:-]*>"))
        ),
        Rule(
            "html", "HTML",
            strong = listOf(r("<!DOCTYPE\\s+html", setOf(RegexOption.IGNORE_CASE)), r("<html[\\s>]", setOf(RegexOption.IGNORE_CASE))),
            weak = listOf(r("<(?:div|span|body|head|p|ul|li|table|script|style|a|h[1-6])\\b", setOf(RegexOption.IGNORE_CASE)))
        ),
        Rule(
            "json", "JSON",
            strong = listOf(r("^\\s*[\\[{]\\s*\\n?\\s*\"[^\"]+\"\\s*:", setOf(RegexOption.MULTILINE))),
            weak = listOf(r("\"[^\"]+\"\\s*:\\s*(?:\"|\\d|true|false|null|\\[|\\{)"), r("^\\s*[}\\]]\\s*$", setOf(RegexOption.MULTILINE)))
        ),
        Rule(
            "sql", "SQL",
            strong = listOf(
                r("\\bSELECT\\b[\\s\\S]{0,400}?\\bFROM\\b[\\s\\S]{0,400}?\\b(?:WHERE|ORDER\\s+BY|GROUP\\s+BY|LIMIT|;)", setOf(RegexOption.IGNORE_CASE)),
                r("\\b(?:CREATE|ALTER|DROP)\\s+(?:TABLE|VIEW|INDEX)\\b", setOf(RegexOption.IGNORE_CASE))
            ),
            weak = listOf(r("\\bINSERT\\s+INTO\\b", setOf(RegexOption.IGNORE_CASE)), r("\\b(?:UPDATE|DELETE)\\b[\\s\\S]{0,80}?\\b(?:SET|FROM)\\b", setOf(RegexOption.IGNORE_CASE)))
        ),
        Rule(
            "js", "JavaScript",
            strong = listOf(
                r("\\b(?:function\\s+[A-Za-z_$]|[A-Za-z_$][\\w$]*\\s*=>\\s*[({])"),
                r("\\b(?:const|let)\\s+[A-Za-z_$][\\w$]*\\s*=")
            ),
            weak = listOf(r("\\bconsole\\.log\\s*\\("), r("\\bdocument\\.\\w+"), r("\\bmodule\\.exports\\b"), r("\\brequire\\s*\\(\\s*['\"]"))
        ),
        Rule(
            "ts", "TypeScript",
            strong = listOf(
                r("\\binterface\\s+[A-Za-z_]\\w*\\s*\\{"),
                r(":\\s*(?:string|number|boolean|void|any)\\b[\\s;),=]"),
                r("\\bexport\\s+(?:type|interface|enum)\\b")
            ),
            weak = listOf(r("\\bimport\\s+type\\b"), r("\\bas\\s+(?:const|unknown|string|number)\\b"))
        ),
        Rule(
            "kt", "Kotlin",
            strong = listOf(
                r("^\\s*(?:@\\w+\\s*)?(?:private|internal|public|protected|override|suspend|data|sealed|open|abstract|inline)?\\s*fun\\s+[A-Za-z_<]", setOf(RegexOption.MULTILINE)),
                r("\\b(?:val|var)\\s+[A-Za-z_]\\w*\\s*(?::\\s*[A-Za-z_]\\w*)?\\s*="),
                r("^\\s*(?:data|sealed|enum)\\s+class\\s+[A-Za-z_]", setOf(RegexOption.MULTILINE)),
                r("^\\s*import\\s+[a-z][\\w.]*\\.[A-Za-z_]", setOf(RegexOption.MULTILINE))
            ),
            weak = listOf(
                r("\\bwhen\\s*\\("),
                r("\\bcompanion\\s+object\\b"),
                r("\\b[A-Za-z_]\\w*\\?\\."),
                r("\\boverride\\s+fun\\b"),
                r("\\blistOf\\s*\\("),
                r("\\bprintln\\s*\\("),
                r("\\b[A-Za-z_]\\w*\\s*->\\s*[\\s\\S]{0,40}")
            )
        ),
        Rule(
            "java", "Java",
            strong = listOf(
                r("\\bpublic\\s+static\\s+void\\s+main\\b"),
                r("^\\s*package\\s+[a-z][\\w.]*;", setOf(RegexOption.MULTILINE)),
                r("\\bimport\\s+java[x]?\\.[\\w.]+;")
            ),
            weak = listOf(
                r("\\bpublic\\s+(?:static\\s+)?(?:final\\s+)?[A-Z]\\w*(?:<[^>]+>)?\\s+[a-zA-Z_]\\w*\\s*\\("),
                r("\\bprivate\\s+[A-Z]\\w*(?:<[^>]+>)?\\s+[a-zA-Z_]\\w*\\s*;"),
                r("\\bSystem\\.out\\.print")
            )
        ),
        Rule(
            "py", "Python",
            strong = listOf(
                r("^\\s*def\\s+[A-Za-z_]\\w*\\s*\\(", setOf(RegexOption.MULTILINE)),
                r("^\\s*(?:from\\s+[\\w.]+\\s+)?import\\s+[\\w.]+\\s*$", setOf(RegexOption.MULTILINE)),
                r("^\\s*class\\s+[A-Za-z_]\\w*\\s*(?:\\([^)]*\\))?\\s*:", setOf(RegexOption.MULTILINE)),
                r("^\\s*(?:if|elif|for|while|with|try)\\b[^\\n{]*:\\s*$", setOf(RegexOption.MULTILINE))
            ),
            weak = listOf(
                r("\\bself\\b"),
                r("^\\s*@[A-Za-z]\\w*", setOf(RegexOption.MULTILINE)),
                r("\\bprint\\s*\\("),
                r("\\bNone\\b|\\bTrue\\b|\\bFalse\\b"),
                r("\\blambda\\b")
            )
        ),
        Rule(
            "sh", "Shell",
            strong = listOf(
                r("^#!\\s*/.*\\b(?:ba)?sh\\b", setOf(RegexOption.MULTILINE)),
                r("^\\s*(?:sudo|apt(?:-get)?\\s+install|brew\\s+install|npm\\s+(?:install|run)|pip\\s+install|git\\s+(?:clone|commit|push|pull)|docker\\s+(?:run|build|compose))\\b", setOf(RegexOption.MULTILINE))
            ),
            weak = listOf(
                r("^\\s*(?:export|echo|cd|mkdir|rm|cp|mv|chmod|chown|curl|wget)\\s", setOf(RegexOption.MULTILINE)),
                r("\\$\\{\\w+\\}|\\$\\d\\b"),
                r("^\\s*(?:if|for|while)\\s+\\[", setOf(RegexOption.MULTILINE))
            )
        ),
        Rule(
            "css", "CSS",
            strong = listOf(
                r("^\\s*[.#:][\\w-]+[^{\\n]*\\{[^{}]*:[^{}]*;", setOf(RegexOption.MULTILINE)),
                r("@media\\b[^{]*\\{")
            ),
            weak = listOf(
                r("^\\s*[\\w-]+\\s*:\\s*[^;{}]+;\\s*$", setOf(RegexOption.MULTILINE)),
                r("\\b(?:margin|padding|display|background|font-size|color|border-radius)\\s*:"),
                r("@(?:import|keyframes|charset)\\b")
            )
        )
    )

    /**
     * Analyse un texte et renvoie le langage le plus probable.
     *
     * @param text contenu de la note.
     * @return le langage reconnu, ou `null` s'il n'y a pas assez d'indices.
     */
    fun detect(text: String): LanguageGuess? {
        val sample = text.take(SNIFF_CHARS)
        if (sample.count { !it.isWhitespace() } < MIN_LENGTH) return null

        // Un texte en français ne doit pas être pris pour du code : la
        // ponctuation de phrase et la densité de mots-clés le distinguent.
        val scored = rules.mapNotNull { rule ->
            val strong = rule.strong.count { it.containsMatchIn(sample) }
            val weak = rule.weak.count { it.containsMatchIn(sample) }
            if (strong == 0 && weak < 2) return@mapNotNull null
            val score = strong * 4 + weak * 2
            Triple(rule, score, strong)
        }.sortedByDescending { it.second }

        val best = scored.firstOrNull() ?: return null
        if (!looksLikeCode(sample)) return null
        // Deux langages à égalité parfaite : on ne tranche pas au hasard.
        val runnerUp = scored.getOrNull(1)
        if (runnerUp != null && runnerUp.second == best.second) return null

        val (rule, score, strong) = best
        val confidence = (score * 8 + if (strong > 0) 30 else 0).coerceIn(40, 97)
        return LanguageGuess(rule.id, rule.label, confidence)
    }

    /**
     * Le texte ressemble-t-il à du code plutôt qu'à de la prose ?
     *
     * Deux signaux complémentaires :
     * - **ponctuation de phrase** : un texte français enchaîne `.`/`,`/`;` en
     *   fin de ligne et les majuscules après point ; du code non ;
     * - **densité de lignes de code** : indentation, crochets, `=` , `;`,
     *   `(` … doivent représenter une part significative des lignes.
     */
    internal fun looksLikeCode(text: String): Boolean {
        val lines = text.lineSequence().map { it.trimEnd() }.filter { it.isNotBlank() }.take(400).toList()
        if (lines.size < MIN_CODE_LINES) {
            // Une seule ligne : on accepte si elle contient une structure nette.
            val single = lines.firstOrNull() ?: return false
            return single.count { it in "{}();=<>" } >= 3
        }
        val codeLines = lines.count { line ->
            val t = line.trim()
            when {
                t.isEmpty() -> false
                // `#!` est un shebang : du code, pas un commentaire.
                t.startsWith("#!") -> true
                // Commentaire : neutre, il ne prouve ni code ni prose.
                t.startsWith("//") || t.startsWith("/*") || t.startsWith("*") || t.startsWith("#") -> false
                t.startsWith("<") && t.endsWith(">") -> true
                t.endsWith("{") || t.endsWith("}") || t.endsWith(";") || t.endsWith(",") -> true
                t.endsWith(":") -> true                 // Python
                t.startsWith("}") || t.startsWith("} else") || t.startsWith(")") -> true
                t.contains("=") -> true
                t.startsWith("import ") || t.startsWith("package ") -> true
                t.startsWith("@") -> true                // annotation
                // Ligne de commande ou de requête : mot-clé en tête, sans
                // ponctuation finale. Sans ça, un script shell n'était jamais
                // reconnu (aucune ligne ne finit par `;` ou `{`).
                COMMAND_START.containsMatchIn(t) -> true
                // Indentation significative : reste d'une structure de code.
                line.startsWith("    ") || line.startsWith("\t") -> true
                else -> false
            }
        }
        val ratio = codeLines.toDouble() / lines.size
        if (ratio < CODE_LINE_RATIO) return false

        // Contrôle négatif : une prose dense en ponctuation reste de la prose.
        val proseEndings = lines.count { Regex("[.!?…]\\s*$").containsMatchIn(it) }
        return proseEndings.toDouble() / lines.size < 0.34
    }
}
