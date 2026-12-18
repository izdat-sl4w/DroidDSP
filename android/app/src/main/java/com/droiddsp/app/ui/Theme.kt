package com.droiddsp.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Palette DroidDSP : fond nuit bleuté, accent menthe, second accent bleu. */
object DdColors {
    val BgTop = Color(0xFF0B0F14)
    val BgBottom = Color(0xFF0F1720)
    val Surface = Color(0xFF131A22)
    val SurfaceVariant = Color(0xFF1B2530)
    val Stroke = Color(0xFF223040)
    val Primary = Color(0xFF5EEAD4)
    val OnPrimary = Color(0xFF042F2E)
    val Secondary = Color(0xFF93C5FD)
    val Text = Color(0xFFE6EDF3)
    val Muted = Color(0xFF94A3B8)
    val Error = Color(0xFFF87171)
    val ErrorSoft = Color(0xFFFCA5A5)
    val Success = Color(0xFF34D399)
    val Amber = Color(0xFFFBBF24)
}

private val DdColorScheme = darkColorScheme(
    primary = DdColors.Primary,
    onPrimary = DdColors.OnPrimary,
    secondary = DdColors.Secondary,
    onSecondary = Color(0xFF0B1B33),
    background = DdColors.BgTop,
    onBackground = DdColors.Text,
    surface = DdColors.Surface,
    onSurface = DdColors.Text,
    surfaceVariant = DdColors.SurfaceVariant,
    onSurfaceVariant = DdColors.Muted,
    outline = DdColors.Stroke,
    error = DdColors.Error,
    onError = Color(0xFF2A0808),
)

@Composable
fun DroidDspTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DdColorScheme,
        content = content,
    )
}
