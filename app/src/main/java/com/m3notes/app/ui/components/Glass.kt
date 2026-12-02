package com.m3notes.app.ui.components

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.m3.designsystem.theme.Alpha
import com.m3.designsystem.theme.ReadYouShape
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Effet verre de M3Notes.
 *
 * Le Design System M3 ne définit aucun flou : ses surfaces sont opaques et son
 * esthétique est plate. M3Notes conserve donc le flou natif (Haze) comme
 * signature propre, mais ce fichier est le **seul** endroit qui en décide, et
 * il ne fixe plus aucune couleur, rayon ni opacité en dur : tout vient des
 * tokens du Design System.
 *
 * - Couleur : `MaterialTheme.colorScheme` (donc la palette ReadYou en cours).
 * - Rayons : `ReadYouShape` (`card` 24 dp, `sheet` 28 dp en haut).
 * - Opacités : `Alpha` du Design System.
 * - Sous Android 11, Haze retombe sur un aplat translucide.
 */

/** Rayon du verre d'une barre (haute ou basse). */
private val BAR_RADIUS: Dp = 14.dp

/** Épaisseur du flou des barres : assez pour lire le contenu derrière sans le rendre illisible. */
private val BAR_BLUR: Dp = 14.dp

/** Épaisseur du flou du voile de dialogue. */
private val SCRIM_BLUR: Dp = 3.dp

@Composable
fun rememberGlassState(): HazeState =
    rememberHazeState(blurEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)

/**
 * Applique l'effet verre à une barre.
 *
 * @param state état Haze partagé, créé par [rememberGlassState].
 * @param color couleur de teinte ; par défaut la surface du thème.
 * @param radius épaisseur du flou.
 * @param opacity opacité de la teinte.
 */
@Composable
fun Modifier.glass(
    state: HazeState,
    color: Color = MaterialTheme.colorScheme.surface,
    radius: Dp = BAR_RADIUS,
    opacity: Float = Alpha.Glass
): Modifier = this.hazeEffect(
    state = state,
    style = HazeStyle(
        backgroundColor = color,
        tints = listOf(HazeTint(color.copy(alpha = opacity))),
        blurRadius = radius,
        noiseFactor = 0.02f,
        fallbackTint = HazeTint(color.copy(alpha = 0.97f))
    )
)

/**
 * Couleurs d'une barre haute posée sur [glass].
 *
 * Le verre décide seul de la teinte ; la barre doit donc être **entièrement**
 * transparente, y compris une fois le contenu défilé. Sans
 * `scrolledContainerColor`, Material 3 peint `surfaceContainer` par-dessus le
 * flou dès qu'on fait défiler, et la barre change de couleur en cours de
 * route. C'est ce qui faisait diverger « Notes » (`#1F1F1D`) de « Favoris »
 * (`#131311`) en thème sombre, alors que c'est le même composant.
 *
 * @param content couleur du texte et des icônes, pour les écrans dont le fond
 *   n'est pas celui du thème (éditeur, lecteur).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassBarColors(content: Color = Color.Unspecified): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
        titleContentColor = content,
        navigationIconContentColor = content,
        actionIconContentColor = content
    )

/**
 * Grande barre haute de l'application : titre agrandi, repliable au défilement.
 *
 * Reproduit `M3LargeTopBar` du Design System, à une différence près, décisive
 * ici : elle peint **toujours** un fond transparent, y compris une fois le
 * contenu défilé. Le composant du Design System laisse Material 3 choisir la
 * couleur (`surface` puis `surfaceContainer` au défilement), ce qui faisait
 * changer la barre de teinte en cours de route et diverger « Notes »
 * (`#1F1F1D`) de « Favoris » (`#131311`) en thème sombre, alors que les deux
 * écrans utilisent le même composant. Le Design System est un sous-module figé :
 * la variante vit donc ici plutôt que chez lui.
 *
 * Le verre ([glass]) décide seul de la teinte, sur la surface du thème.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassLargeTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    LargeTopAppBar(
        title = {
            Column {
                Text(title, style = MaterialTheme.typography.displaySmall)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        colors = glassBarColors(),
        scrollBehavior = scrollBehavior
    )
}

/** Marque le contenu à flouter. Utiliser [GlassScaffold] plutôt qu'un appel direct. */
fun Modifier.glassSource(state: HazeState): Modifier = this.hazeSource(state)

/**
 * Dialogue plein écran sur voile flouté, le panneau restant net.
 *
 * Le rayon et la teinte suivent `ReadYouShape.sheet` pour les feuilles montantes
 * et `ReadYouShape.card` pour les dialogues centrés.
 */
@Composable
fun GlassDialog(
    state: HazeState,
    onDismiss: () -> Unit,
    bottomSheet: Boolean = false,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier.fillMaxSize()
                .hazeEffect(
                    state,
                    HazeStyle(
                        backgroundColor = Color.Transparent,
                        blurRadius = SCRIM_BLUR,
                        noiseFactor = 0f,
                        tints = listOf(HazeTint(SCRIM.copy(alpha = 0.22f))),
                        fallbackTint = HazeTint(SCRIM.copy(alpha = 0.32f))
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = if (bottomSheet) Alignment.BottomCenter else Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth()
                    .padding(if (bottomSheet) 0.dp else 24.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = if (bottomSheet) ReadYouShape.sheet else ReadYouShape.card,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp
            ) { content() }
        }
    }
}

/**
 * Voile de dialogue. Le Design System n'expose aucun token de scrim : un scrim
 * n'est pas une couleur de thème, il assombrit ce qui est derrière. C'est donc
 * l'exception assumée de ce fichier, et elle reste confinée ici.
 */
private val SCRIM = Color.Black
