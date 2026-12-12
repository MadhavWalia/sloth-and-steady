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

// Colour roles from lld/06-design-system.md. Contrast was measured there; don't change a
// value without re-measuring it and logging the decision.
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
    secondaryContainer = Color(0xFFF3D9D0), onSecondaryContainer = Color(0xFF1E1F22),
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
    secondaryContainer = Color(0xFF5A2E24), onSecondaryContainer = Color(0xFFF2EFEA),
    tertiary = Color(0xFF8FD19E), tertiaryContainer = Color(0xFF24342A), onTertiaryContainer = Color(0xFF8FD19E),
)

/** Roles Material doesn't have. */
@Immutable
data class SlothColors(
    val atRisk: Color,
    val futureBg: Color,
    val futureText: Color,
    val dark: Boolean,
)

private val LightExtra = SlothColors(atRisk = Color(0xFF8A5A12), futureBg = Color(0xFFF1EFEA), futureText = Color(0xFF6E6D68), dark = false)
private val DarkExtra = SlothColors(atRisk = Color(0xFFE3A740), futureBg = Color(0xFF26272A), futureText = Color(0xFFA19C94), dark = true)

private val LocalSloth = staticCompositionLocalOf { LightExtra }

object Sloth {
    val colors: SlothColors @Composable @ReadOnlyComposable get() = LocalSloth.current
}

@Composable
fun SlothTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSloth provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = SlothTypography, content = content)
    }
}
