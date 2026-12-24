package com.m3notes.app.reader

import android.content.Context
import java.security.MessageDigest

/**
 * Vue choisie pour une note en mode lecture.
 *
 * Par défaut la note est en [Auto] : le langage est reconnu d'après le
 * contenu, l'utilisateur n'a rien à régler. Il peut forcer Markdown ou un
 * langage précis, et son choix l'emporte alors sur la détection.
 */
internal sealed interface NoteViewMode {
    /** Détection automatique : Markdown si aucun langage n'est reconnu. */
    data object Auto : NoteViewMode

    /** Markdown forcé, même si le contenu ressemble à du code. */
    data object Markdown : NoteViewMode

    /** Langage forcé, identifiant attendu par `colorCode` (kt, py, json…). */
    data class Code(val id: String, val label: String) : NoteViewMode
}

/**
 * Mémorise la vue choisie par note, sur cet appareil et ce compte.
 *
 * Le stockage ne contient qu'une préférence d'affichage : le contenu de la note
 * n'est jamais modifié. Trois états possibles, stockés tels quels :
 * - clé absente → [NoteViewMode.Auto] (cas normal, comportement historique
 *   préservé pour les anciennes clés qui contenaient un identifiant de
 *   langage) ;
 * - `auto` / `markdown` → choix explicite ;
 * - tout autre identifiant (`kt`, `py`…) → langage forcé, format des versions
 *   précédentes, donc relu sans migration.
 */
internal class CodeModeStore(context: Context) {
    private val prefs = context.getSharedPreferences("code-display-v2", Context.MODE_PRIVATE)

    private fun key(user: String, note: String, vault: Boolean): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$user\u0000$note\u0000$vault".toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun get(user: String, note: String, vault: Boolean): NoteViewMode {
        val stored = prefs.getString(key(user, note, vault), null)?.lowercase() ?: return NoteViewMode.Auto
        return when (stored) {
            "auto" -> NoteViewMode.Auto
            "markdown" -> NoteViewMode.Markdown
            else -> NoteViewMode.Code(stored.take(16), NoteViewModeLabels.label(stored))
        }
    }

    fun put(user: String, note: String, vault: Boolean, mode: NoteViewMode) {
        val edit = prefs.edit()
        val k = key(user, note, vault)
        when (mode) {
            // Auto est la valeur par défaut : on efface plutôt que d'écrire.
            NoteViewMode.Auto -> edit.remove(k)
            NoteViewMode.Markdown -> edit.putString(k, "markdown")
            is NoteViewMode.Code -> edit.putString(k, mode.id.take(16).lowercase())
        }
        edit.apply()
    }
}

/**
 * Nom lisible d'un identifiant de langage, partagé par le menu et les
 * messages. Les identifiants sont ceux de `colorCode`.
 */
internal object NoteViewModeLabels {
    private val labels = mapOf(
        "code" to "générique",
        "kt" to "Kotlin", "kts" to "Kotlin",
        "java" to "Java",
        "py" to "Python",
        "js" to "JavaScript", "jsx" to "JavaScript",
        "ts" to "TypeScript", "tsx" to "TypeScript",
        "html" to "HTML", "htm" to "HTML",
        "xml" to "XML",
        "json" to "JSON",
        "css" to "CSS",
        "sql" to "SQL",
        "sh" to "Shell", "bash" to "Shell"
    )

    fun label(id: String): String = labels[id.lowercase()] ?: id.uppercase()
}
