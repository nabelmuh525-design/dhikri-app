package com.dhikri.islamic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.R

val EmeraldPrimary = Color(0xFF14345E)
val EmeraldDark = Color(0xFF0B1F3B)
val EmeraldLight = Color(0xFF2B5A94)
val SoftGold = Color(0xFFF2C653)
val SoftGoldContainer = Color(0xFFF6EBD1)
val IvoryBackground = Color(0xFFF8F4EC)
val IvorySurface = Color(0xFFFFFDF8)
val IvorySurfaceVariant = Color(0xFFF0EADF)
val DeepNightBackground = Color(0xFF020E20)
val DeepNightSurface = Color(0xFF071A32)
val DeepNightCard = Color(0xFF0D2644)

val HafsFontFamily = FontFamily(
    Font(R.font.hafs_20, FontWeight.Normal)
)

data class ReadingThemePalette(
    val key: String,
    val labelArabic: String,
    val background: Color,
    val surface: Color,
    val textColor: Color,
    val accentColor: Color,
    val dividerColor: Color,
    val isDark: Boolean
)

val ReadingThemes: List<ReadingThemePalette> = listOf(
    ReadingThemePalette(
        key = "parchment",
        labelArabic = "ورق المصحف الكريمي",
        background = Color(0xFFFBF6E8),
        surface = Color(0xFFF2E8D0),
        textColor = Color(0xFF211C14),
        accentColor = Color(0xFF9C7826),
        dividerColor = Color(0xFFDCCEA8),
        isDark = false
    ),
    ReadingThemePalette(
        key = "classic",
        labelArabic = "أبيض مريح",
        background = Color(0xFFFAFBFA),
        surface = Color(0xFFEEF3F0),
        textColor = Color(0xFF141A17),
        accentColor = Color(0xFF0B5D46),
        dividerColor = Color(0xFFD4DED9),
        isDark = false
    ),
    ReadingThemePalette(
        key = "sage",
        labelArabic = "أخضر هادئ للعين",
        background = Color(0xFFEAF4EE),
        surface = Color(0xFFD9EBDF),
        textColor = Color(0xFF13261C),
        accentColor = Color(0xFF0B5D46),
        dividerColor = Color(0xFFBED8C8),
        isDark = false
    ),
    ReadingThemePalette(
        key = "sepia_dark",
        labelArabic = "ليلي دافئ (سيبيا)",
        background = Color(0xFF1B1712),
        surface = Color(0xFF272119),
        textColor = Color(0xFFE8DCC6),
        accentColor = Color(0xFFD8B55B),
        dividerColor = Color(0xFF3E3529),
        isDark = true
    ),
    ReadingThemePalette(
        key = "amoled_dark",
        labelArabic = "ليلي كحلي",
        background = Color(0xFF06192F),
        surface = Color(0xFF0C2340),
        textColor = Color(0xFFFFF8E6),
        accentColor = Color(0xFFF7CF78),
        dividerColor = Color(0xFF967944),
        isDark = true
    )
)

fun readingThemeByKey(key: String): ReadingThemePalette =
    ReadingThemes.firstOrNull { it.key == key } ?: ReadingThemes.first()

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7F5),
    onPrimaryContainer = EmeraldDark,
    secondary = SoftGold,
    onSecondary = Color(0xFF2B2108),
    secondaryContainer = SoftGoldContainer,
    onSecondaryContainer = Color(0xFF47350C),
    background = IvoryBackground,
    onBackground = Color(0xFF18201D),
    surface = IvorySurface,
    onSurface = Color(0xFF18201D),
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = Color(0xFF3A4440),
    outline = Color(0xFFD5CCBC)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF6CC68),
    onPrimary = Color(0xFF081C36),
    primaryContainer = EmeraldPrimary,
    onPrimaryContainer = Color(0xFFDCE7F5),
    secondary = Color(0xFFE0C06D),
    onSecondary = Color(0xFF332707),
    secondaryContainer = Color(0xFF4A3A12),
    onSecondaryContainer = SoftGoldContainer,
    background = DeepNightBackground,
    onBackground = Color(0xFFF3F6FA),
    surface = DeepNightSurface,
    onSurface = Color(0xFFF3F6FA),
    surfaceVariant = DeepNightCard,
    onSurfaceVariant = Color(0xFFCBD7E8),
    outline = Color(0xFF263B59)
)

internal val CairoTitle = FontFamily(Font(R.font.cairo_bold, FontWeight.Bold))
private val ArabicUI = FontFamily(Font(R.font.sans_arabic, FontWeight.Medium))
internal val ReadingFont = FontFamily(Font(R.font.naskh_reading, FontWeight.Medium))

private val BaseTypography = Typography(
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp)
)

private val DhikriTypography = BaseTypography.copy(
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = CairoTitle),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = CairoTitle),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = CairoTitle),
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = CairoTitle),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = CairoTitle),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = CairoTitle),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = CairoTitle),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = CairoTitle),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = CairoTitle),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = ArabicUI),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = ArabicUI),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = ArabicUI),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = ArabicUI),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = ArabicUI),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = ArabicUI),
)

@Composable
fun DhikriTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DhikriTypography,
        content = { androidx.compose.runtime.CompositionLocalProvider(LocalTones provides (if (darkTheme) Night else Day), content = content) }
    )
}

internal class AppTones(val dark: Boolean) {
    val scene = if (dark) R.drawable.home_night else R.drawable.home_day
    val ink = if (dark) Color.White else Color(0xFF102945)
    val accent = if (dark) SoftGold else Color(0xFF80540C)
    val paper = if (dark) Color(0xFF021326) else IvoryBackground
    val panel = if (dark) EmeraldDark else Color(0xFFE3ECF5)
    fun surface(night: Color) = if (dark) night else IvorySurface.copy(alpha = night.alpha)
    fun muted(night: Color) = if (dark) night else Color(0xFF415B75)
}
private val Night = AppTones(true)
private val Day = AppTones(false)
internal val LocalTones = androidx.compose.runtime.staticCompositionLocalOf { Night }
