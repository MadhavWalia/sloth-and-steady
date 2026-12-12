package app.slothandsteady.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.slothandsteady.R

// Bundled, not downloaded (D33): works offline on first launch and in screenshot tests.
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_semi_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_semi_condensed_extrabold, FontWeight.ExtraBold),
)

/**
 * Race-bib numerals (D51): lane numerals, the figures row, rail markers and Plan's day numbers lean like a bib
 * or a stadium board. Same family as the titles, italic only.
 */
val BarlowBib = FontFamily(
    Font(R.font.barlow_semi_condensed_bold_italic, FontWeight.Bold, androidx.compose.ui.text.font.FontStyle.Italic),
    Font(R.font.barlow_semi_condensed_extrabold_italic, FontWeight.ExtraBold, androidx.compose.ui.text.font.FontStyle.Italic),
)

/** Bib versions of a style: same size and weight, italic numerals. */
fun TextStyle.bib(): TextStyle = copy(fontFamily = BarlowBib, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
    fontWeight = if ((fontWeight ?: FontWeight.Bold) >= FontWeight.ExtraBold) FontWeight.ExtraBold else FontWeight.Bold)

private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** The type scale in lld/06-design-system.md. Everything is in sp so it follows the system font size. */
val SlothTypography = Typography(
    displaySmall = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 38.sp, lineHeightStyle = tight),
    headlineMedium = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, fontFeatureSettings = "tnum"),
    titleMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp, fontFeatureSettings = "tnum"),
    bodyLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.08.em),
    labelSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum"),
)
