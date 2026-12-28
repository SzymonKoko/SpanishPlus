package io.github.szymonkoko.spanishplus.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The "Mercado" palette: olive for actions, orange for progress, pale green paper. Screens use these through
 * [androidx.compose.material3.MaterialTheme] only. ContrastTest measures every pair that is used together.
 */
internal val LightColors = lightColorScheme(
    primary = Color(0xFF3C5D17),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E7B4),
    onPrimaryContainer = Color(0xFF25400A),
    inversePrimary = Color(0xFFB9D987),
    secondary = Color(0xFF8A3B0B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDFC7),
    onSecondaryContainer = Color(0xFF4A1D00),
    tertiary = Color(0xFF6D5600),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFBE9A4),
    onTertiaryContainer = Color(0xFF2F2500),
    background = Color(0xFFF0F4E3),
    onBackground = Color(0xFF1E2613),
    surface = Color(0xFFF0F4E3),
    onSurface = Color(0xFF1E2613),
    surfaceVariant = Color(0xFFDDE6C4),
    onSurfaceVariant = Color(0xFF4D5940),
    surfaceTint = Color(0xFF3C5D17),
    surfaceBright = Color(0xFFFCFDF6),
    surfaceDim = Color(0xFFD3DEB6),
    surfaceContainerLowest = Color(0xFFFCFDF6),
    surfaceContainerLow = Color(0xFFF7FAEE),
    surfaceContainer = Color(0xFFE5EDCF),
    surfaceContainerHigh = Color(0xFFDDE6C4),
    surfaceContainerHighest = Color(0xFFD3DEB6),
    inverseSurface = Color(0xFF323B25),
    inverseOnSurface = Color(0xFFF0F4E3),
    outline = Color(0xFF6B7758),
    outlineVariant = Color(0xFFC2CCAC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFB9D987),
    onPrimary = Color(0xFF1F3506),
    primaryContainer = Color(0xFF37501B),
    onPrimaryContainer = Color(0xFFDCEFBA),
    inversePrimary = Color(0xFF3C5D17),
    secondary = Color(0xFFFFB88C),
    onSecondary = Color(0xFF4A1D00),
    secondaryContainer = Color(0xFF6A3410),
    onSecondaryContainer = Color(0xFFFFDFC7),
    tertiary = Color(0xFFF3D35E),
    onTertiary = Color(0xFF3A2E00),
    tertiaryContainer = Color(0xFF544300),
    onTertiaryContainer = Color(0xFFFBE9A4),
    background = Color(0xFF14190D),
    onBackground = Color(0xFFEAF0DB),
    surface = Color(0xFF14190D),
    onSurface = Color(0xFFEAF0DB),
    surfaceVariant = Color(0xFF333D25),
    onSurfaceVariant = Color(0xFFBCC7A6),
    surfaceTint = Color(0xFFB9D987),
    surfaceBright = Color(0xFF3B4530),
    surfaceDim = Color(0xFF14190D),
    // Cards are lighter than the page in both themes, so this one is not the darkest color here.
    surfaceContainerLowest = Color(0xFF212917),
    surfaceContainerLow = Color(0xFF212917),
    surfaceContainer = Color(0xFF1B2212),
    surfaceContainerHigh = Color(0xFF2C3520),
    surfaceContainerHighest = Color(0xFF3A452B),
    inverseSurface = Color(0xFFEAF0DB),
    inverseOnSurface = Color(0xFF323B25),
    outline = Color(0xFF8D9A78),
    outlineVariant = Color(0xFF4A563A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF6A1B16),
    onErrorContainer = Color(0xFFF9DEDC),
)

/** Meanings that Material has no role for. Text on both containers uses `onSurface`. */
@Immutable
data class ExtendedColors(
    /** Oranges and progress bars. Never for text, and never the only sign of anything. */
    val fruit: Color,
    /** The heading and icon of a right answer. */
    val success: Color,
    val successContainer: Color,
    /** The heading and icon of an answer to try again. Not red: a mistake is a normal part of learning. */
    val retry: Color,
    val retryContainer: Color,
)

internal val LightExtendedColors = ExtendedColors(
    fruit = Color(0xFFD2590F),
    success = Color(0xFF1D5E39),
    successContainer = Color(0xFFCFEBD3),
    retry = Color(0xFF8A3B0B),
    retryContainer = Color(0xFFFFE3CF),
)

internal val DarkExtendedColors = ExtendedColors(
    fruit = Color(0xFFFF9C5B),
    success = Color(0xFF96DDA9),
    successContainer = Color(0xFF1D472A),
    retry = Color(0xFFFFB88C),
    retryContainer = Color(0xFF532A10),
)
