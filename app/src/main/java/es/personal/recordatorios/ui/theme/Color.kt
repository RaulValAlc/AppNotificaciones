package es.personal.recordatorios.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Paleta propia: verde pino como color principal y ámbar como acento (avisos y celebraciones),
// sobre neutros ligeramente verdosos.
internal val LightColors = lightColorScheme(
    primary = Color(0xFF0B6B57),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBFEFDF),
    onPrimaryContainer = Color(0xFF00271F),
    inversePrimary = Color(0xFF7EDCC0),
    secondary = Color(0xFF4A635A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3E8DE),
    onSecondaryContainer = Color(0xFF06201A),
    tertiary = Color(0xFFAD6500),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDA6),
    onTertiaryContainer = Color(0xFF2B1900),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD5),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF2F6F3),
    onBackground = Color(0xFF15201C),
    surface = Color(0xFFF2F6F3),
    onSurface = Color(0xFF15201C),
    surfaceVariant = Color(0xFFDCE5DF),
    onSurfaceVariant = Color(0xFF4B5A53),
    outline = Color(0xFF75857D),
    outlineVariant = Color(0xFFC6D1CA),
    inverseSurface = Color(0xFF22302A),
    inverseOnSurface = Color(0xFFEBF2ED),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FBF9),
    surfaceContainer = Color(0xFFE9EFEB),
    surfaceContainerHigh = Color(0xFFE2EAE5),
    surfaceContainerHighest = Color(0xFFDAE4DE),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF7EDCC0),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF0A5142),
    onPrimaryContainer = Color(0xFFA5F5DB),
    inversePrimary = Color(0xFF0B6B57),
    secondary = Color(0xFFB0CCC0),
    onSecondary = Color(0xFF1C352D),
    secondaryContainer = Color(0xFF2B443B),
    onSecondaryContainer = Color(0xFFCCE8DC),
    tertiary = Color(0xFFFFBE4D),
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF624000),
    onTertiaryContainer = Color(0xFFFFDDA6),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF7D1A15),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF0D1412),
    onBackground = Color(0xFFE3EAE5),
    surface = Color(0xFF0D1412),
    onSurface = Color(0xFFE3EAE5),
    surfaceVariant = Color(0xFF3B4843),
    onSurfaceVariant = Color(0xFFAEBDB5),
    outline = Color(0xFF82928A),
    outlineVariant = Color(0xFF34413B),
    inverseSurface = Color(0xFFE3EAE5),
    inverseOnSurface = Color(0xFF22302A),
    surfaceContainerLowest = Color(0xFF080E0C),
    surfaceContainerLow = Color(0xFF16201C),
    surfaceContainer = Color(0xFF1A2521),
    surfaceContainerHigh = Color(0xFF232F2A),
    surfaceContainerHighest = Color(0xFF2D3A35),
)

/** Ámbar vivo para detalles decorativos (no para texto: en modo claro no contrasta lo suficiente). */
val Amber = Color(0xFFF7A928)

/** Color de las tarjetas: más claro que el fondo en ambos modos. */
val ColorScheme.card: Color
    get() = if (surface.luminance() > 0.5f) surfaceContainerLowest else surfaceContainerLow
