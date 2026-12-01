package com.m3notes.app.video

import android.content.Context

/**
 * Mémoire locale des domaines déjà rencontrés.
 *
 * Deux intérêts, sans aucune requête réseau :
 * - un site qui a déjà fourni un lecteur n'est plus analysé : l'appui suivant
 *   ouvre directement la vidéo ;
 * - un site qui n'a jamais fourni de lecteur n'est plus analysé non plus :
 *   l'appui suivant ouvre directement la page, sans attendre trois secondes.
 *
 * Stockage en `SharedPreferences`, effaçable depuis les Réglages. Aucune donnée
 * n'est envoyée nulle part. Entrées de plus de 30 jours ignorées puis purgées.
 */
internal class VideoHostCache(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("video-hosts", Context.MODE_PRIVATE)

    private enum class Verdict { PLAYER, PLAIN }

    private fun key(host: String) = host.lowercase().removePrefix("www.")

    /** @return true si ce domaine a déjà fourni un lecteur vidéo. */
    fun knownPlayer(host: String): Boolean = read(key(host)) == Verdict.PLAYER

    /** @return true si ce domaine a déjà été analysé et ne contenait pas de vidéo. */
    fun knownPlain(host: String): Boolean = read(key(host)) == Verdict.PLAIN

    private fun read(host: String): Verdict? {
        val raw = prefs.getString(host, null) ?: return null
        val parts = raw.split('|')
        val verdict = parts.getOrNull(0)
        val stamp = parts.getOrNull(1)?.toLongOrNull() ?: 0L
        if (System.currentTimeMillis() - stamp > MAX_AGE_MS) {
            prefs.edit().remove(host).apply()
            return null
        }
        return when (verdict) {
            "player" -> Verdict.PLAYER
            "plain" -> Verdict.PLAIN
            else -> null
        }
    }

    fun rememberPlayer(host: String) = write(key(host), Verdict.PLAYER)

    fun rememberPlain(host: String) = write(key(host), Verdict.PLAIN)

    private fun write(host: String, verdict: Verdict) {
        val value = when (verdict) {
            Verdict.PLAYER -> "player"
            Verdict.PLAIN -> "plain"
        }
        prefs.edit().putString(host, "$value|${System.currentTimeMillis()}").apply()
    }

    /** Oublie tout : les prochains appuis réanalyseront les pages. */
    fun clear() = prefs.edit().clear().apply()

    /** Nombre de domaines mémorisés, affiché dans les Réglages. */
    fun size(): Int = prefs.all.size

    companion object {
        private const val MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000
    }
}

/** Hôte d'un lien https, sans `www.`, ou null si l'URL n'est pas exploitable. */
internal fun hostOf(raw: String): String? = safeVideoUrl(raw)?.host?.removePrefix("www.")

/**
 * Issue d'un appui sur un lien de note.
 *
 * - [Instant] : lecteur connu (YouTube, Vimeo, Dailymotion) — aucune requête réseau.
 * - [CachedVideo] : ce domaine a déjà fourni un lecteur — on l'affiche directement.
 * - [OpenPage] : ouverture du lien, sans requête (domaine déjà classé « sans vidéo »,
 *   lien d'un autre schéma, ou fichier vidéo direct).
 * - [Probe] : il faut interroger la page pour savoir (voir [VideoResolver.resolve]).
 */
internal sealed interface LinkDecision {
    data class Instant(val embed: String) : LinkDecision
    data class CachedVideo(val source: String) : LinkDecision
    data object OpenPage : LinkDecision
    data object Probe : LinkDecision
}

/**
 * Décide quoi faire d'un lien, sans accès réseau.
 *
 * La détection générique n'est **pas** limitée à quelques sites : [LinkDecision.Probe]
 * concerne tout domaine inconnu, et c'est [VideoResolver.resolve] qui cherche ensuite
 * un lecteur sur la page (OpenGraph, Schema.org, lecteurs courants, iframe, oEmbed, HLS).
 *
 * @param cache mémoire des domaines déjà vus, ou null pour une analyse à chaque appui.
 */
internal fun decideLink(raw: String, cache: VideoHostCache? = null): LinkDecision {
    knownVideoEmbed(raw)?.let { return LinkDecision.Instant(it) }
    if (isDirectVideoFile(raw)) return LinkDecision.OpenPage
    val host = hostOf(raw) ?: return LinkDecision.OpenPage
    return when {
        cache == null -> LinkDecision.Probe
        cache.knownPlayer(host) -> LinkDecision.CachedVideo(raw)
        cache.knownPlain(host) -> LinkDecision.OpenPage
        else -> LinkDecision.Probe
    }
}

/** Résultat d'une analyse de page, une fois la décision [LinkDecision.Probe] prise. */
internal sealed interface LinkOutcome {
    /** Un lecteur a été trouvé pour ce lien. */
    data object Player : LinkOutcome

    /** Aucune vidéo : il faut ouvrir la page. */
    data object Plain : LinkOutcome
}

/**
 * Analyse [raw], mémorise le verdict du domaine et renvoie l'issue.
 * Toute erreur est traitée comme [LinkOutcome.Plain] : on n'empêche jamais
 * l'utilisateur d'ouvrir son lien.
 */
internal suspend fun rememberVerdict(raw: String, cache: VideoHostCache): LinkOutcome {
    val embed = runCatching { VideoResolver.resolve(raw) }.getOrNull()
    val host = hostOf(raw)
    if (host != null) {
        if (embed != null) cache.rememberPlayer(host) else cache.rememberPlain(host)
    }
    return if (embed != null) LinkOutcome.Player else LinkOutcome.Plain
}
