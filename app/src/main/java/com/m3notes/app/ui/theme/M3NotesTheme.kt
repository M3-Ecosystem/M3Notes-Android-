package com.m3notes.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.m3.designsystem.theme.M3AdaptiveTheme
import com.m3.designsystem.theme.M3ThemeStyle

/**
 * Réglages d'apparence choisis par l'utilisateur, persistés dans DataStore.
 *
 * L'identité visuelle de l'application est celle de ReadYou, imposée par le
 * Design System : ce réglage ne permet pas d'en changer, seulement d'en régler
 * la palette, le contraste AMOLED et la couleur d'accent.
 *
 * @param paletteIndex index de palette du Design System. 0 bleu, 1 rose,
 *   2 violet, 3 jaune, 4 vert M3Notes, 5 fond d'écran (défaut de ReadYou).
 * @param amoled surfaces noires en thème sombre.
 * @param accent couleur d'accent facultative qui remplace les rôles primaires.
 */
@Immutable
data class AppearanceSettings(
    val paletteIndex: Int = DEFAULT_PALETTE_INDEX,
    val amoled: Boolean = false,
    val accent: Color? = null
) {
    companion object {
        /** 5 = couleurs du fond d'écran, comme ReadYou. */
        const val DEFAULT_PALETTE_INDEX = 5

        /** Le vert historique de M3Notes, palette personnalisée du Design System. */
        const val BRAND_PALETTE_INDEX = 4

        val MIN_PALETTE_INDEX = 0
        val MAX_PALETTE_INDEX = 5

        fun normalizePalette(index: Int): Int = index.coerceIn(MIN_PALETTE_INDEX, MAX_PALETTE_INDEX)
    }
}

/** Accès aux réglages d'apparence depuis n'importe quel composable du thème. */
val LocalAppearance = staticCompositionLocalOf { AppearanceSettings() }

/** Le corps des notes garde une police à empattements, choisie pour la lecture longue. */
const val NOTE_READING_SERIF = true

/**
 * Thème de l'application.
 *
 * Délègue au Design System M3 (`third_party/M3DesignSystem`) : palette tonale
 * générée (ZCAM), Google Sans Flex, formes jusqu'à 32 dp et
 * `MotionScheme.expressive()`. Aucune couleur, forme ou typographie n'est
 * redéfinie ici — c'était le cas dans l'ancienne version de ce fichier, qui
 * recopiait les tokens M3 Original du Design System.
 *
 * Une seule correction est appliquée par-dessus le Design System, via
 * [unifiedSurfaceScheme]. Elle est expliquée sur cette fonction.
 *
 * @param dark thème sombre, déjà résolu à partir de `themeMode` et du système.
 * @param appearance palette, AMOLED et accent.
 */
@Composable
fun M3NotesTheme(
    dark: Boolean,
    appearance: AppearanceSettings = AppearanceSettings(),
    content: @Composable () -> Unit
) {
    M3AdaptiveTheme(
        style = M3ThemeStyle.ReadYou,
        darkTheme = dark,
        accentColor = appearance.accent,
        readYouThemeIndex = appearance.paletteIndex,
        readYouAmoled = appearance.amoled,
        content = {
            CompositionLocalProvider(LocalAppearance provides appearance) {
                MaterialTheme(colorScheme = unifiedSurfaceScheme(MaterialTheme.colorScheme, appearance.amoled)) {
                    content()
                }
            }
        }
    )
}

/**
 * Aligne le fond de page sur la surface, et rend le mode AMOLED réellement noir.
 *
 * Deux défauts du Design System se corrigent ici, sans le modifier (c'est un
 * sous-module figé) :
 *
 * 1. **`background` ≠ `surface`.** Le Design System pose `background` à
 *    `neutral 99 / 10`, une marche plus claire que `surface` (`neutral 98 / 6`).
 *    Les éléments posés dessus (barres, feuilles, cartes) paraissent donc plus
 *    sombres que la page en thème sombre : la hiérarchie est inversée.
 *    Les écrans peignent leur fond avec `surface`, et `background` est aligné
 *    dessus pour que tout le reste (Compose, composants du Design System)
 *    suive.
 *
 * 2. **Le mode AMOLED laisse `background` gris.** Le Design System ne remplace
 *    que les surfaces (`surface = Color.Black`) ; `background` reste
 *    `neutral 10`, soit `#1B1B19`. Le réglage promet « fonds entièrement
 *    noirs » et l'écran affichait une barre noire sur une page grise.
 *
 * En mode NON-AMOLED, seule `background` est touchée : la couleur de `surface`
 * reste celle du Design System, donc la palette ReadYou et le fond d'écran
 * continuent de décider de la teinte.
 *
 * @param scheme palette produite par le Design System.
 * @param amoled réglage AMOLED, actif seulement en thème sombre.
 */
internal fun unifiedSurfaceScheme(scheme: ColorScheme, amoled: Boolean): ColorScheme {
    val frozen = scheme.copy(background = scheme.surface)
    if (!amoled) return frozen

    // Même noir pur que le Design System, avec la même progression de clarté
    // pour que les surfaces restent distinguables les unes des autres.
    val containers = listOf(
        Color(0xFF000000), // surfaceContainerLowest
        Color(0xFF0B0B0A), // surfaceContainerLow
        Color(0xFF0E0E0D), // surfaceContainer
        Color(0xFF141413), // surfaceContainerHigh
        Color(0xFF1B1B19)  // surfaceContainerHighest
    )
    return darkColorScheme(
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        primaryContainer = scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
        inversePrimary = scheme.inversePrimary,
        secondary = scheme.secondary,
        onSecondary = scheme.onSecondary,
        secondaryContainer = scheme.secondaryContainer,
        onSecondaryContainer = scheme.onSecondaryContainer,
        tertiary = scheme.tertiary,
        onTertiary = scheme.onTertiary,
        tertiaryContainer = scheme.tertiaryContainer,
        onTertiaryContainer = scheme.onTertiaryContainer,
        background = Color.Black,
        onBackground = scheme.onBackground,
        surface = Color.Black,
        onSurface = scheme.onSurface,
        surfaceVariant = scheme.surfaceVariant,
        onSurfaceVariant = scheme.onSurfaceVariant,
        surfaceTint = scheme.surfaceTint,
        inverseSurface = scheme.inverseSurface,
        inverseOnSurface = scheme.inverseOnSurface,
        error = scheme.error,
        onError = scheme.onError,
        errorContainer = scheme.errorContainer,
        onErrorContainer = scheme.onErrorContainer,
        outline = scheme.outline,
        outlineVariant = scheme.outlineVariant,
        scrim = scheme.scrim,
        surfaceBright = Color(0xFF232322),
        surfaceDim = Color.Black,
        surfaceContainerLowest = containers[0],
        surfaceContainerLow = containers[1],
        surfaceContainer = containers[2],
        surfaceContainerHigh = containers[3],
        surfaceContainerHighest = containers[4],
        primaryFixed = scheme.primaryFixed,
        primaryFixedDim = scheme.primaryFixedDim,
        onPrimaryFixed = scheme.onPrimaryFixed,
        onPrimaryFixedVariant = scheme.onPrimaryFixedVariant,
        secondaryFixed = scheme.secondaryFixed,
        secondaryFixedDim = scheme.secondaryFixedDim,
        onSecondaryFixed = scheme.onSecondaryFixed,
        onSecondaryFixedVariant = scheme.onSecondaryFixedVariant,
        tertiaryFixed = scheme.tertiaryFixed,
        tertiaryFixedDim = scheme.tertiaryFixedDim,
        onTertiaryFixed = scheme.onTertiaryFixed,
        onTertiaryFixedVariant = scheme.onTertiaryFixedVariant
    )
}
