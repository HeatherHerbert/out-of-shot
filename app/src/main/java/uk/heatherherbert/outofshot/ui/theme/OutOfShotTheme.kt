package uk.heatherherbert.outofshot.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uk.heatherherbert.outofshot.R

/** Primary and supporting colour tokens from The Polycule visual style guide. */
object PolyculeColors {
    val TransBlue = Color(0xFF55CDFC)
    val TransPink = Color(0xFFF7A8B8)
    val White = Color(0xFFFFFFFF)
    val WarmDark = Color(0xFF1F1B2E)
    val WarmDarkElevated = Color(0xFF2A243D)
    val WarmDarkSurface = Color(0xFF342D4B)
    val SoftLavender = Color(0xFFF2EEFF)
    val TextDark = Color(0xFF2D2B35)
    val MutedOnDark = Color(0xFFC5BDD9)
    val TrackAudio = Color(0xFF9C7CFA)
    val TrackOverlay = Color(0xFFF7A8B8)
    val TrackEffect = Color(0xFF55CDFC)
    val TrackCaption = Color(0xFF7BE0AD)
    val ErrorWarm = Color(0xFFFF8A9B)
}

/** Primary rounded display font family (Fredoka, SIL OFL). */
val FredokaFontFamily = FontFamily(
    Font(R.font.fredoka_regular, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

/** Companion body/timecode font family (Nunito Sans, SIL OFL). */
val NunitoSansFontFamily = FontFamily(
    Font(R.font.nunito_sans, FontWeight.Normal),
    Font(R.font.nunito_sans, FontWeight.SemiBold),
    Font(R.font.nunito_sans, FontWeight.Bold),
)

/** Optional high-impact comedy overlay font family (Bangers, SIL OFL). */
val BangersFontFamily = FontFamily(
    Font(R.font.bangers_regular, FontWeight.Normal),
)

private val OutOfShotColorScheme = darkColorScheme(
    primary = PolyculeColors.TransBlue,
    onPrimary = PolyculeColors.WarmDark,
    secondary = PolyculeColors.TransPink,
    onSecondary = PolyculeColors.WarmDark,
    tertiary = PolyculeColors.SoftLavender,
    onTertiary = PolyculeColors.TextDark,
    background = PolyculeColors.WarmDark,
    onBackground = PolyculeColors.White,
    surface = PolyculeColors.WarmDarkElevated,
    onSurface = PolyculeColors.White,
    surfaceVariant = PolyculeColors.WarmDarkSurface,
    onSurfaceVariant = PolyculeColors.MutedOnDark,
    error = PolyculeColors.ErrorWarm,
    onError = PolyculeColors.WarmDark,
)

private val OutOfShotTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = NunitoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = NunitoSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = NunitoSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
    ),
)

private val OutOfShotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

/** Root Material 3 theme for Out of Shot using The Polycule visual identity. */
@Composable
fun OutOfShotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OutOfShotColorScheme,
        typography = OutOfShotTypography,
        shapes = OutOfShotShapes,
        content = content,
    )
}
