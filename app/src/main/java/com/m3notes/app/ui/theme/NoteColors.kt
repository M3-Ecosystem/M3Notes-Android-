package com.m3notes.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Palette de couleurs des notes — identité produit, indépendante de l'identité
 * visuelle du Design System.
 *
 * Ces douze teintes s'inspirent des notes colorées de Google Keep et sont
 * reprises du dépôt web M3Notes. Une note rouge doit rester rouge quelle que
 * soit la palette d'interface choisie : la **teinte** (angle chromatique) est
 * donc une constante produit.
 *
 * En revanche, la **clarté** ne peut pas être une constante. Le fond de page
 * varie de `L* 99` (thème clair) à `L* 0` (AMOLED) : une valeur figée produit
 * forcément des cartes plus sombres que le fond en thème sombre, ou
 * invisibles en thème clair. C'est exactement ce qui se passait avant cette
 * révision — « Par défaut » et « Gris » descendaient sous le fond en sombre,
 * et l'écart carte / fond allait de 1,01 à 2,55 selon la couleur.
 *
 * Chaque note est donc définie par trois nombres, et sa couleur réelle est
 * calculée (espace CIE LCh) à partir du fond du moment :
 *
 * @see CardLightnessDelta écart de clarté visé avec le fond, par mode d'affichage
 * @see editorChromaFactor combien l'éditeur sature la teinte par rapport à la carte
 *
 * Les garanties sont vérifiées par `NoteColorsContrastTest` : texte lisible
 * (WCAG AA) et écart carte / fond homogène dans les trois modes.
 */

/** Clés valides, dans l'ordre d'affichage du sélecteur. */
val notePalette = listOf(
    "DEFAULT", "RED", "ORANGE", "YELLOW", "GREEN", "TEAL",
    "BLUE", "DARK_BLUE", "PURPLE", "PINK", "BROWN", "GRAY"
)

/**
 * Mode d'affichage effectif. Distinct de `dark` seul, parce que l'AMOLED n'est
 * pas « encore plus sombre » : c'est un fond noir pur qui change la clarté du
 * fond de page, donc l'écart de clarté à respecter.
 */
enum class NoteTone { Light, Dark, Amoled }

/** Résout le mode d'affichage à partir du thème et du réglage AMOLED. */
fun noteTone(dark: Boolean, amoled: Boolean): NoteTone = when {
    !dark -> NoteTone.Light
    amoled -> NoteTone.Amoled
    else -> NoteTone.Dark
}

/**
 * Clarté CIE (L*, 0–100) du fond de page dans un mode donné.
 *
 * Ces trois valeurs sont celles que produit le Design System : `neutral 99`
 * en clair, `neutral 10` en sombre, et le noir pur en AMOLED une fois que les
 * écrans peignent leur fond avec `surface` au lieu de `background`.
 */
private fun pageLightness(tone: NoteTone): Double = when (tone) {
    NoteTone.Light -> 99.0
    NoteTone.Dark -> 9.7
    NoteTone.Amoled -> 0.0
}

/**
 * Écart de clarté entre une carte et le fond de page.
 *
 * Positif en sombre : la carte est **plus claire** que le fond, comme une
 * feuille posée sur une table. Négatif en clair : la carte est **plus
 * sombre**, comme une ombre douce. L'écart est plus marqué en AMOLED pour que
 * la carte se détache du noir pur.
 */
private fun cardLightnessDelta(tone: NoteTone): Double = when (tone) {
    NoteTone.Light -> -11.0
    NoteTone.Dark -> 12.5
    NoteTone.Amoled -> 15.0
}

/** L'éditeur sature davantage que la carte, sans changer la clarté. */
private const val EDITOR_CHROMA_FACTOR = 1.45

/** Teinte (angle chromatique) et saturation de référence, mesurées sur la carte claire. */
private data class Hue(val hue: Double, val chroma: Double)

/**
 * Teinte de référence par clé. Les valeurs viennent de l'ancienne palette
 * claire, conservée à l'identique : c'est elle qui porte l'identité des notes.
 */
private fun hue(key: String): Hue = when (key) {
    "RED" -> Hue(31.8, 16.0)
    "ORANGE" -> Hue(82.2, 29.7)
    "YELLOW" -> Hue(99.5, 30.1)
    "GREEN" -> Hue(124.7, 18.9)
    "TEAL" -> Hue(178.4, 10.6)
    "BLUE" -> Hue(247.9, 9.1)
    "DARK_BLUE" -> Hue(263.9, 10.6)
    "PURPLE" -> Hue(314.3, 14.5)
    "PINK" -> Hue(346.7, 11.4)
    "BROWN" -> Hue(77.2, 13.0)
    "GRAY" -> Hue(95.0, 0.0)
    // Même teinte que la surface du thème : la note neutre s'accorde avec la palette ReadYou.
    else -> Hue(95.0, 4.0)
}

/**
 * Fond d'une carte de note compacte.
 *
 * @param key clé de la palette produit, voir [notePalette].
 * @param dark thème sombre.
 * @param amoled réglage AMOLED (sans effet hors thème sombre).
 */
fun noteContainer(key: String, dark: Boolean, amoled: Boolean = false): Color =
    noteContainer(key, noteTone(dark, amoled))

/**
 * Les notes neutres se détachent moins que les colorées : elles doivent
 * ressembler à une feuille blanche, pas à un pavé. Une fraction de l'écart
 * standard suffit, et la règle vaut dans les trois modes.
 */
private fun deltaFor(key: String, tone: NoteTone): Double = cardLightnessDelta(tone) * when (key) {
    "DEFAULT" -> 0.55
    "GRAY" -> 0.80
    else -> 1.0
}

/** Surcharge utilitaire pour un mode d'affichage déjà résolu. */
fun noteContainer(key: String, tone: NoteTone): Color {
    val h = hue(key)
    return lchColor(pageLightness(tone) + deltaFor(key, tone), h.chroma, h.hue)
}

/**
 * Fond de la page d'édition, aligné sur `NotePage.css` du dépôt web plutôt que
 * sur la palette compacte : les teintes sont plus saturées, mais de **même
 * clarté** que la carte.
 *
 * Garder la clarté est ce qui garantit que le texte de la note reste lisible :
 * la couleur du texte est choisie pour la carte, et un éditeur plus sombre
 * faisait tomber le rouge à 4,25:1, sous le seuil WCAG AA.
 */
fun noteEditorContainer(key: String, dark: Boolean, amoled: Boolean = false): Color =
    noteEditorContainer(key, noteTone(dark, amoled))

/** Surcharge utilitaire pour un mode d'affichage déjà résolu. */
fun noteEditorContainer(key: String, tone: NoteTone): Color {
    val h = hue(key)
    return lchColor(
        pageLightness(tone) + deltaFor(key, tone),
        h.chroma * EDITOR_CHROMA_FACTOR,
        h.hue
    )
}

/** Couleur du texte, garantie lisible sur [noteContainer] et [noteEditorContainer]. */
fun noteInk(key: String, dark: Boolean): Color {
    if (!dark) return if (key == "DEFAULT") Color(0xFF2E2A24) else Color(0xFF202124)
    return when (key) {
        "RED" -> Color(0xFFF28B82); "ORANGE" -> Color(0xFFFBBC04); "YELLOW" -> Color(0xFFFFF475)
        "GREEN" -> Color(0xFFCCFF90); "TEAL" -> Color(0xFFA7FFEB); "BLUE" -> Color(0xFFCBF0F8)
        "DARK_BLUE" -> Color(0xFFAECBFA); "PURPLE" -> Color(0xFFD7AEFB); "PINK" -> Color(0xFFFDCFE8)
        else -> Color(0xFFE8EAED)
    }
}

/** Libellé français d'une clé, affiché par le sélecteur de couleur. */
fun noteColorName(key: String): String = when (key) {
    "RED" -> "Rouge"; "ORANGE" -> "Orange"; "YELLOW" -> "Jaune"; "GREEN" -> "Vert"
    "TEAL" -> "Turquoise"; "BLUE" -> "Bleu"; "DARK_BLUE" -> "Bleu foncé"; "PURPLE" -> "Violet"
    "PINK" -> "Rose"; "BROWN" -> "Marron"; "GRAY" -> "Gris"; else -> "Par défaut"
}

// --- Conversion CIE LCh(ab) → sRGB -------------------------------------------------
//
// Volontairement minimal et sans dépendance : Android ne fournit pas de
// conversion Lab, et les palettes tonales du Design System ne travaillent pas
// dans cet espace. La saturation est réduite automatiquement quand la couleur
// sort du gamut sRGB, plutôt que d'être écrêtée canal par canal (ce qui
// décalerait la teinte).

private const val WHITE_X = 0.95047
private const val WHITE_Z = 1.08883

private fun srgbToLinear(channel: Float): Double {
    val c = channel.toDouble()
    return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
}

private fun linearToSrgb(value: Double): Double =
    if (value <= 0.0031308) value * 12.92 else 1.055 * Math.pow(value, 1.0 / 2.4) - 0.055

private fun labToLinearRgb(l: Double, a: Double, b: Double): DoubleArray {
    val fy = (l + 16.0) / 116.0
    val fx = fy + a / 500.0
    val fz = fy - b / 200.0
    fun inverse(t: Double): Double {
        val cube = t * t * t
        return if (cube > 0.008856) cube else (t - 16.0 / 116.0) / 7.787
    }
    val x = inverse(fx) * WHITE_X
    val y = inverse(fy)
    val z = inverse(fz) * WHITE_Z
    return doubleArrayOf(
        x * 3.2406 + y * -1.5372 + z * -0.4986,
        x * -0.9689 + y * 1.8758 + z * 0.0415,
        x * 0.0557 + y * -0.2040 + z * 1.0570
    )
}

private fun inGamut(l: Double, chroma: Double, hueDegrees: Double): Boolean {
    val a = chroma * Math.cos(Math.toRadians(hueDegrees))
    val b = chroma * Math.sin(Math.toRadians(hueDegrees))
    return labToLinearRgb(l, a, b).all { it >= -0.0005 && it <= 1.0005 }
}

/**
 * Construit une couleur sRGB opaque depuis une clarté, une saturation et une
 * teinte CIE LCh. La saturation est rabotée par dichotomie jusqu'à rentrer
 * dans le gamut, en conservant la clarté et la teinte demandées.
 */
internal fun lchColor(lightness: Double, chroma: Double, hueDegrees: Double): Color {
    val l = lightness.coerceIn(0.0, 100.0)
    var c = chroma.coerceAtLeast(0.0)
    if (!inGamut(l, c, hueDegrees)) {
        var low = 0.0
        var high = c
        repeat(40) {
            val mid = (low + high) / 2.0
            if (inGamut(l, mid, hueDegrees)) low = mid else high = mid
        }
        c = low
    }
    val a = c * Math.cos(Math.toRadians(hueDegrees))
    val b = c * Math.sin(Math.toRadians(hueDegrees))
    val linear = labToLinearRgb(l, a, b)
    fun channel(value: Double): Float =
        linearToSrgb(value).coerceIn(0.0, 1.0).toFloat()
    return Color(channel(linear[0]), channel(linear[1]), channel(linear[2]), 1f)
}
