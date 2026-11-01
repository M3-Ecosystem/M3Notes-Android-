package com.m3notes.app.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Real native backdrop blur on API 31+, translucent surface fallback on Android 11. */
@Composable
fun rememberGlassState(): HazeState = rememberHazeState(blurEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)

@Composable
fun Modifier.glass(
    state: HazeState,
    color: Color = MaterialTheme.colorScheme.surface,
    radius: Dp = 14.dp,
    opacity: Float = 0.88f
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

fun Modifier.glassSource(state: HazeState): Modifier = this.hazeSource(state)

/** Full-screen dialog with a Web-like 3 dp blurred scrim. The panel itself stays sharp. */
@Composable
fun GlassDialog(
    state: HazeState,
    onDismiss: () -> Unit,
    bottomSheet: Boolean = false,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize()
                .hazeEffect(state, HazeStyle(backgroundColor = Color.Transparent, blurRadius = 3.dp, noiseFactor = 0f,
                    tints = listOf(HazeTint(Color.Black.copy(alpha = 0.22f))), fallbackTint = HazeTint(Color.Black.copy(alpha = 0.32f))))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = if (bottomSheet) Alignment.BottomCenter else Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(if (bottomSheet) 0.dp else 24.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
                shape = if (bottomSheet) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp) else RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp
            ) { content() }
        }
    }
}
