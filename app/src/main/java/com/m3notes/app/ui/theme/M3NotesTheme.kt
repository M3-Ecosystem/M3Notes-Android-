package com.m3notes.app.ui.theme

import androidx.compose.runtime.Composable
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
 * Délègue entièrement au Design System M3 (`third_party/M3DesignSystem`) :
 * palette tonale générée (ZCAM), Google Sans Flex, formes jusqu'à 32 dp et
 * `MotionScheme.expressive()`. Aucune couleur, forme ou typographie n'est
 * redéfinie ici — c'était le cas dans l'ancienne version de ce fichier, qui
 * recopiait les tokens M3 Original du Design System.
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
        content = content
    )
}
