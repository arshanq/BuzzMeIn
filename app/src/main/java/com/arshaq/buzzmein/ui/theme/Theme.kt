package com.arshaq.buzzmein.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/**
 * BuzzMeIn design language (approved mockups): dark-first, near-black tonal
 * surfaces, one warm amber accent (doorbell / lobby light). Green and red
 * are reserved for answer / decline. Dynamic color is deliberately not used
 * so the buzzer identity stays recognizable.
 */
val Amber = Color(0xFFF2A93B)
val Ink = Color(0xFF0E1116)
val InkSurface = Color(0xFF14181F)
val InkSurfaceHigh = Color(0xFF1C222C)
val AnswerGreen = Color(0xFF2E7D32)
val DeclineRed = Color(0xFFB3261E)

private val DarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF241A02),
    primaryContainer = Color(0xFF4A3603),
    onPrimaryContainer = Color(0xFFFFDFA3),
    secondary = Color(0xFFB8C4D4),
    onSecondary = Color(0xFF1B2531),
    background = Ink,
    onBackground = Color(0xFFE7EBF1),
    surface = InkSurface,
    onSurface = Color(0xFFE7EBF1),
    surfaceVariant = InkSurfaceHigh,
    onSurfaceVariant = Color(0xFF9AA7B8),
    outline = Color(0xFF39424F),
    error = Color(0xFFFF6B5E),
    onError = Color(0xFF2B0A07),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF8A5A00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDFA3),
    onPrimaryContainer = Color(0xFF3A2A00),
    background = Color(0xFFFAF8F4),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFFAF8F4),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFECE6DA),
    onSurfaceVariant = Color(0xFF5B5546),
)

@Composable
fun BuzzMeInTheme(
    // Dark-only by design: every window background is near-black (styles.xml),
    // so following a light system theme put dark text on a dark window.
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colors) {
        // Screens draw straight on the window (no root Surface), so give bare
        // Text/Icon a readable default instead of Compose's black.
        CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
    }
}
