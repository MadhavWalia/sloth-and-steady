package app.slothandsteady.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Colour roles: lld/06-design-system.md and DESIGN.md (D51-D53). Every pair was contrast-checked in both themes;
// don't change a value without re-measuring it and logging the decision.
private val Light = lightColorScheme(
    background = Color(0xFFFAFAF8), surface = Color(0xFFFAFAF8), surfaceContainer = Color(0xFFF2F1EC),
    // warm neutrals for dialogs, sheets and input boxes (unset, Material falls back to its purple baseline)
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF6F5F1),
    surfaceContainerHigh = Color(0xFFF1EFEA), surfaceContainerHighest = Color(0xFFE6E3DC), surfaceVariant = Color(0xFFE6E3DC),
    onBackground = Color(0xFF1E1F22), onSurface = Color(0xFF1E1F22),
    onSurfaceVariant = Color(0xFF6B6B66),
    outlineVariant = Color(0xFFE7D6CF), outline = Color(0xFF948379),
    primary = Color(0xFFC2492F), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF3D9D0), onPrimaryContainer = Color(0xFF1E1F22),
    // selection (nav pill, chips) is infield green since D51/D52; clay stays for act now
    secondaryContainer = Color(0xFFD5E6D2), onSecondaryContainer = Color(0xFF1E1F22),
    tertiary = Color(0xFF2F6B3F), tertiaryContainer = Color(0xFFEEF3EE), onTertiaryContainer = Color(0xFF2F6B3F),
)

private val Dark = darkColorScheme(
    background = Color(0xFF1B1C1E), surface = Color(0xFF1B1C1E), surfaceContainer = Color(0xFF141517),
    surfaceContainerLowest = Color(0xFF121315), surfaceContainerLow = Color(0xFF1F2022),
    surfaceContainerHigh = Color(0xFF26272A), surfaceContainerHighest = Color(0xFF323337), surfaceVariant = Color(0xFF323337),
    onBackground = Color(0xFFF2EFEA), onSurface = Color(0xFFF2EFEA),
    onSurfaceVariant = Color(0xFFA9A49C),
    outlineVariant = Color(0xFF333436), outline = Color(0xFF6A6B70),
    primary = Color(0xFFE0684A), onPrimary = Color(0xFF1B1C1E),
    primaryContainer = Color(0xFF5A2E24), onPrimaryContainer = Color(0xFFF2EFEA),
    secondaryContainer = Color(0xFF2C4A33), onSecondaryContainer = Color(0xFFF2EFEA),
    tertiary = Color(0xFF8FD19E), tertiaryContainer = Color(0xFF24342A), onTertiaryContainer = Color(0xFF8FD19E),
)

/** Roles Material doesn't have. */
@Immutable
data class SlothColors(
    val atRisk: Color,
    val dark: Boolean,
    /** Today's surface: the infield the goals run around (D51). */
    val infield: Color,
    val infieldLine: Color,
    /** The track band every stagger rail is drawn on, and its white lane lines (D51). */
    val track: Color,
    val trackLine: Color,
    /** The clay wash behind lane numerals (D51). */
    val gutterWash: Color,
    /** "Going well": done, ahead, on schedule (D51 widened green). */
    val good: Color,
    /** Secondary text on the infield, tinted from its hue, never plain grey (craft floor; 5.05:1 light, 6.14:1 dark). */
    val infieldMuted: Color,
)

private val LightExtra = SlothColors(atRisk = Color(0xFF8A5A12), dark = false,
    infield = Color(0xFFE6F0E3), infieldLine = Color(0xFFC9DCC6), track = Color(0xFFDD9077), trackLine = Color(0xFFFFFFFF),
    gutterWash = Color(0xFFF7EAE4), good = Color(0xFF2F6B3F), infieldMuted = Color(0xFF55695A))
private val DarkExtra = SlothColors(atRisk = Color(0xFFE3A740), dark = true,
    infield = Color(0xFF22382A), infieldLine = Color(0xFF2F4D38), track = Color(0xFF7E3E30), trackLine = Color(0xFFC98B78),
    gutterWash = Color(0xFF241E1D), good = Color(0xFF8FD19E), infieldMuted = Color(0xFFA3BBA8))

private val LocalSloth = staticCompositionLocalOf { LightExtra }

object Sloth {
    val colors: SlothColors @Composable @ReadOnlyComposable get() = LocalSloth.current
}

/** Dark or light for the Appearance setting (D62): "system" follows the phone, "light" and "dark" are fixed. */
@Composable
fun isDark(theme: String): Boolean = when (theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }

@Composable
fun SlothTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSloth provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = SlothTypography, content = content)
    }
}
