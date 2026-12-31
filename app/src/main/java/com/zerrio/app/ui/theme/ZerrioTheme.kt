package com.zerrio.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.zerrio.app.R
import com.zerrio.app.data.preferences.AppColorTheme
import com.zerrio.app.data.preferences.AppVisualStyle
import com.zerrio.app.data.preferences.PixelIntensity
import com.zerrio.app.data.preferences.ThemeMode

val LocalVisualStyle = compositionLocalOf { AppVisualStyle.DEFAULT }
val LocalPixelIntensity = compositionLocalOf { PixelIntensity.MEDIUM }
val LocalPixelBorderEnabled = compositionLocalOf { true }
val LocalGhibliWarmth = compositionLocalOf { 0.65f }
val LocalGhibliMotesEnabled = compositionLocalOf { true }

private fun defaultDark() = darkColorScheme(
    primary = Color(0xFF8FA0FF),
    onPrimary = Color(0xFF10194A),
    primaryContainer = Color(0xFF283475),
    onPrimaryContainer = Color(0xFFDEE2FF),
    secondary = Color(0xFFBBC3FF),
    background = Color(0xFF0F111A),
    surface = Color(0xFF141724),
    surfaceVariant = Color(0xFF202437),
    onBackground = Color(0xFFE7E8F2),
    onSurface = Color(0xFFE7E8F2),
    onSurfaceVariant = Color(0xFFB3B8D0)
)

private fun defaultLight() = lightColorScheme(
    primary = Color(0xFF4254B5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDEE2FF),
    onPrimaryContainer = Color(0xFF0D1752),
    secondary = Color(0xFF5A628C),
    background = Color(0xFFF8F9FD),
    surface = Color.White,
    surfaceVariant = Color(0xFFECEFF8),
    onBackground = Color(0xFF191B24),
    onSurface = Color(0xFF191B24),
    onSurfaceVariant = Color(0xFF53586E)
)

private fun midnightDuskDark() = darkColorScheme(
    primary = Color(0xFFF02475),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF6B0B32),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = Color(0xFFF02475),
    background = Color(0xFF16151D),
    surface = Color(0xFF1C1B24),
    surfaceVariant = Color(0xFF2B2838),
    onBackground = Color(0xFFECEAF2),
    onSurface = Color(0xFFECEAF2),
    onSurfaceVariant = Color(0xFFB7B2C7)
)

private fun midnightDuskLight() = lightColorScheme(
    primary = Color(0xFFBB0054),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E2),
    onPrimaryContainer = Color(0xFF3E001A),
    secondary = Color(0xFFBB0054),
    background = Color(0xFFFFF8F9),
    surface = Color(0xFFFFF8F9),
    surfaceVariant = Color(0xFFF3E4E9),
    onBackground = Color(0xFF1F1A1D),
    onSurface = Color(0xFF1F1A1D)
)

private fun strawberryDark() = darkColorScheme(
    primary = Color(0xFFFFB2B9),
    onPrimary = Color(0xFF67001F),
    primaryContainer = Color(0xFF8C1434),
    onPrimaryContainer = Color(0xFFFFDADE),
    secondary = Color(0xFFFFB2B9),
    background = Color(0xFF1E1718),
    surface = Color(0xFF261D1F),
    surfaceVariant = Color(0xFF3A2B2E),
    onBackground = Color(0xFFF4E6E8),
    onSurface = Color(0xFFF4E6E8)
)

private fun strawberryLight() = lightColorScheme(
    primary = Color(0xFFB61E40),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADE),
    onPrimaryContainer = Color(0xFF400011),
    secondary = Color(0xFFB61E40),
    background = Color(0xFFFFF8F8),
    surface = Color(0xFFFFF8F8),
    surfaceVariant = Color(0xFFF5E3E5)
)

private fun takoDark() = darkColorScheme(
    primary = Color(0xFFF3B375),
    onPrimary = Color(0xFF38294E),
    primaryContainer = Color(0xFF664526),
    onPrimaryContainer = Color(0xFFFFE1C4),
    secondary = Color(0xFFF3B375),
    background = Color(0xFF21212E),
    surface = Color(0xFF282838),
    surfaceVariant = Color(0xFF35354A),
    onBackground = Color(0xFFEAE6F2),
    onSurface = Color(0xFFEAE6F2)
)

private fun takoLight() = lightColorScheme(
    primary = Color(0xFF66577E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8DEF8),
    onPrimaryContainer = Color(0xFF211433),
    secondary = Color(0xFFF3B375),
    background = Color(0xFFF7F5FF),
    surface = Color(0xFFF7F5FF),
    surfaceVariant = Color(0xFFE7E2F0)
)

private fun tealDark() = darkColorScheme(
    primary = Color(0xFF40E0D0),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005049),
    onPrimaryContainer = Color(0xFF7AF8EA),
    secondary = Color(0xFF40E0D0),
    background = Color(0xFF141E1D),
    surface = Color(0xFF1A2625),
    surfaceVariant = Color(0xFF253534)
)

private fun tealLight() = lightColorScheme(
    primary = Color(0xFF008080),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2F0EC),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF008080),
    background = Color(0xFFF5FCFB),
    surface = Color(0xFFF5FCFB),
    surfaceVariant = Color(0xFFDFEFED)
)

private fun yotsubaDark() = darkColorScheme(
    primary = Color(0xFFFFB59D),
    onPrimary = Color(0xFF5F1600),
    primaryContainer = Color(0xFF862200),
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFF7ED97B),
    background = Color(0xFF1B1A17),
    surface = Color(0xFF23211E),
    surfaceVariant = Color(0xFF33302B)
)

private fun yotsubaLight() = lightColorScheme(
    primary = Color(0xFFAE3200),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBD0),
    onPrimaryContainer = Color(0xFF3B0B00),
    secondary = Color(0xFF2E7D32),
    background = Color(0xFFFFFBF7),
    surface = Color(0xFFFFFBF7),
    surfaceVariant = Color(0xFFF4E7DF)
)

private fun nordDark() = darkColorScheme(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF1A2A32),
    primaryContainer = Color(0xFF3B4E5C),
    onPrimaryContainer = Color(0xFFD8DEE9),
    secondary = Color(0xFF81A1C1),
    background = Color(0xFF2E3440),
    surface = Color(0xFF3B4252),
    surfaceVariant = Color(0xFF434C5E),
    onBackground = Color(0xFFECEFF4),
    onSurface = Color(0xFFECEFF4)
)

private fun nordLight() = lightColorScheme(
    primary = Color(0xFF4C6B8A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E4F0),
    onPrimaryContainer = Color(0xFF162432),
    secondary = Color(0xFF5E81AC),
    background = Color(0xFFECEFF4),
    surface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFFE0E5EE)
)

private fun lavenderDark() = darkColorScheme(
    primary = Color(0xFFCBB2FF),
    onPrimary = Color(0xFF301A5C),
    primaryContainer = Color(0xFF4B327E),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCBB2FF),
    background = Color(0xFF17141F),
    surface = Color(0xFF1F1B29),
    surfaceVariant = Color(0xFF2E283D)
)

private fun lavenderLight() = lightColorScheme(
    primary = Color(0xFF7B46E0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE4FF),
    onPrimaryContainer = Color(0xFF26095E),
    secondary = Color(0xFF7B46E0),
    background = Color(0xFFFBF8FF),
    surface = Color(0xFFFBF8FF),
    surfaceVariant = Color(0xFFEEE8F7)
)

private fun monochromeDark() = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF2C2C2C),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFD0D0D0),
    onSecondary = Color(0xFF141414),
    secondaryContainer = Color(0xFF2E2E2E),
    onSecondaryContainer = Color(0xFFF0F0F0),
    tertiary = Color(0xFFB8B8B8),
    onTertiary = Color(0xFF121212),
    tertiaryContainer = Color(0xFF333333),
    onTertiaryContainer = Color(0xFFEAEAEA),
    background = Color(0xFF0E0E0E),
    onBackground = Color(0xFFEEEEEE),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFEEEEEE),
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFFB0B0B0),
    surfaceDim = Color(0xFF0A0A0A),
    surfaceBright = Color(0xFF2A2A2A),
    surfaceContainerLowest = Color(0xFF050505),
    surfaceContainerLow = Color(0xFF141414),
    surfaceContainer = Color(0xFF1A1A1A),
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = Color(0xFF2B2B2B),
    surfaceTint = Color(0xFFEEEEEE),
    outline = Color(0xFF5C5C5C),
    outlineVariant = Color(0xFF333333),
    inverseSurface = Color(0xFFEEEEEE),
    inverseOnSurface = Color(0xFF141414),
    inversePrimary = Color(0xFF1A1A1A)
)

private fun monochromeLight() = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2E2E2),
    onPrimaryContainer = Color(0xFF111111),
    secondary = Color(0xFF424242),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E4E4),
    onSecondaryContainer = Color(0xFF161616),
    tertiary = Color(0xFF5E5E5E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE8E8E8),
    onTertiaryContainer = Color(0xFF1A1A1A),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFEDEDED),
    onSurfaceVariant = Color(0xFF555555),
    surfaceDim = Color(0xFFE0E0E0),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F5F5),
    surfaceContainer = Color(0xFFEFEFEF),
    surfaceContainerHigh = Color(0xFFE9E9E9),
    surfaceContainerHighest = Color(0xFFE2E2E2),
    surfaceTint = Color(0xFF222222),
    outline = Color(0xFF7A7A7A),
    outlineVariant = Color(0xFFD0D0D0),
    inverseSurface = Color(0xFF1A1A1A),
    inverseOnSurface = Color(0xFFF2F2F2),
    inversePrimary = Color(0xFFE0E0E0)
)

private fun cozyEmberDark() = darkColorScheme(
    primary = Color(0xFFFF8C42),
    onPrimary = Color(0xFF2B0F00),
    primaryContainer = Color(0xFF5C280E),
    onPrimaryContainer = Color(0xFFFFDEC8),
    secondary = Color(0xFFF4B37E),
    onSecondary = Color(0xFF2D1607),
    secondaryContainer = Color(0xFF422215),
    onSecondaryContainer = Color(0xFFFFE2CC),
    tertiary = Color(0xFFE86A4A),
    onTertiary = Color(0xFF2B0B04),
    background = Color(0xFF140D0B),
    onBackground = Color(0xFFF6EBE2),
    surface = Color(0xFF1A110E),
    onSurface = Color(0xFFF6EBE2),
    surfaceVariant = Color(0xFF2D1E19),
    onSurfaceVariant = Color(0xFFCDB4A4),
    surfaceContainerLowest = Color(0xFF0E0807),
    surfaceContainerLow = Color(0xFF1B120F),
    surfaceContainer = Color(0xFF221612),
    surfaceContainerHigh = Color(0xFF2B1D18),
    surfaceContainerHighest = Color(0xFF35241E),
    surfaceTint = Color(0xFFFF8C42),
    outline = Color(0xFF7D6255),
    outlineVariant = Color(0xFF453129)
)

private fun cozyEmberLight() = lightColorScheme(
    primary = Color(0xFFC24A16),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDFCC),
    onPrimaryContainer = Color(0xFF3B1200),
    secondary = Color(0xFF9C5B2E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF8E1D0),
    onSecondaryContainer = Color(0xFF381C08),
    background = Color(0xFFFDF6EE),
    onBackground = Color(0xFF241610),
    surface = Color(0xFFFDF6EE),
    onSurface = Color(0xFF241610),
    surfaceVariant = Color(0xFFF2E4D7),
    onSurfaceVariant = Color(0xFF694F41),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF0E6),
    surfaceContainer = Color(0xFFF5E9DD),
    surfaceContainerHigh = Color(0xFFEFE1D4),
    surfaceContainerHighest = Color(0xFFE8D8C9),
    surfaceTint = Color(0xFFC24A16),
    outline = Color(0xFF9A7E6F),
    outlineVariant = Color(0xFFDCC8B8)
)

fun zerrioColorSchemeFor(
    colorTheme: AppColorTheme,
    darkTheme: Boolean,
    pureBlack: Boolean
): ColorScheme {
    val base = when (colorTheme) {
        AppColorTheme.DEFAULT, AppColorTheme.DYNAMIC -> if (darkTheme) defaultDark() else defaultLight()
        AppColorTheme.COZY_EMBER -> if (darkTheme) cozyEmberDark() else cozyEmberLight()
        AppColorTheme.MONOCHROME -> if (darkTheme) monochromeDark() else monochromeLight()
        AppColorTheme.MIDNIGHT_DUSK -> if (darkTheme) midnightDuskDark() else midnightDuskLight()
        AppColorTheme.STRAWBERRY -> if (darkTheme) strawberryDark() else strawberryLight()
        AppColorTheme.TAKO -> if (darkTheme) takoDark() else takoLight()
        AppColorTheme.TEAL -> if (darkTheme) tealDark() else tealLight()
        AppColorTheme.YOTSUBA -> if (darkTheme) yotsubaDark() else yotsubaLight()
        AppColorTheme.NORD -> if (darkTheme) nordDark() else nordLight()
        AppColorTheme.LAVENDER -> if (darkTheme) lavenderDark() else lavenderLight()
    }
    return if (darkTheme && pureBlack) {
        base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF101010),
            surfaceContainerHigh = Color(0xFF161616),
            surfaceContainerHighest = Color(0xFF1D1D1D),
            surfaceVariant = Color(0xFF141414)
        )
    } else {
        base
    }
}

private fun ghibliLight() = lightColorScheme(
    primary = Color(0xFF4A7C59),
    onPrimary = Color(0xFFFFFBF2),
    primaryContainer = Color(0xFFD6E8D5),
    onPrimaryContainer = Color(0xFF1A3623),
    secondary = Color(0xFFC49245),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E7C8),
    onSecondaryContainer = Color(0xFF3A280A),
    tertiary = Color(0xFFC87D55),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF7DEC8),
    onTertiaryContainer = Color(0xFF3B1F0F),
    background = Color(0xFFF7F1E1),
    onBackground = Color(0xFF2B382C),
    surface = Color(0xFFFBF6EA),
    onSurface = Color(0xFF2B382C),
    surfaceVariant = Color(0xFFEBE2CC),
    onSurfaceVariant = Color(0xFF5A6353),
    surfaceContainerLowest = Color(0xFFFFFCF5),
    surfaceContainerLow = Color(0xFFF4EDE0),
    surfaceContainer = Color(0xFFEDE4D2),
    surfaceContainerHigh = Color(0xFFE5DBCA),
    surfaceContainerHighest = Color(0xFFDDD2BF),
    outline = Color(0xFF8C9482),
    outlineVariant = Color(0xFFCFC7B4)
)

private fun ghibliDark() = darkColorScheme(
    primary = Color(0xFFE5B567),
    onPrimary = Color(0xFF2B1D04),
    primaryContainer = Color(0xFF4A3D22),
    onPrimaryContainer = Color(0xFFFFEBC2),
    secondary = Color(0xFF88B097),
    onSecondary = Color(0xFF102A1D),
    secondaryContainer = Color(0xFF284235),
    onSecondaryContainer = Color(0xFFD6EDE0),
    tertiary = Color(0xFF8AB0C4),
    onTertiary = Color(0xFF0E2633),
    background = Color(0xFF162024),
    onBackground = Color(0xFFECE6D8),
    surface = Color(0xFF1B272C),
    onSurface = Color(0xFFECE6D8),
    surfaceVariant = Color(0xFF26363C),
    onSurfaceVariant = Color(0xFFB8C4BF),
    surfaceContainerLowest = Color(0xFF10181B),
    surfaceContainerLow = Color(0xFF192429),
    surfaceContainer = Color(0xFF1F2D33),
    surfaceContainerHigh = Color(0xFF26363E),
    surfaceContainerHighest = Color(0xFF2E4049),
    outline = Color(0xFF6B8082),
    outlineVariant = Color(0xFF33474D)
)

private fun typographyWithFont(family: FontFamily): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family)
    )
}

private fun cozyPixelLight() = lightColorScheme(
    primary = Color(0xFF8F1B33),
    onPrimary = Color(0xFFFAF3E6),
    primaryContainer = Color(0xFFEDD0D5),
    onPrimaryContainer = Color(0xFF3E0815),
    secondary = Color(0xFF8C6824),
    onSecondary = Color(0xFFFFFBF2),
    secondaryContainer = Color(0xFFEBE0C5),
    onSecondaryContainer = Color(0xFF352508),
    tertiary = Color(0xFF434D66),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD6DCE8),
    onTertiaryContainer = Color(0xFF1A2030),
    background = Color(0xFFECE4D6),
    onBackground = Color(0xFF1F1620),
    surface = Color(0xFFF4EEE2),
    onSurface = Color(0xFF1F1620),
    surfaceVariant = Color(0xFFE2D7C5),
    onSurfaceVariant = Color(0xFF5A4942),
    surfaceContainerLowest = Color(0xFFFAF6EE),
    surfaceContainerLow = Color(0xFFE9DFCE),
    surfaceContainer = Color(0xFFE2D7C5),
    surfaceContainerHigh = Color(0xFFD7C9B3),
    surfaceContainerHighest = Color(0xFFCCBCA4),
    outline = Color(0xFF6A523B),
    outlineVariant = Color(0xFFB59F87)
)

private fun cozyPixelDark() = darkColorScheme(
    primary = Color(0xFFC82848),
    onPrimary = Color(0xFFFAF0E6),
    primaryContainer = Color(0xFF541426),
    onPrimaryContainer = Color(0xFFFFD6DF),
    secondary = Color(0xFFE0B152),
    onSecondary = Color(0xFF281B04),
    secondaryContainer = Color(0xFF3B2E1E),
    onSecondaryContainer = Color(0xFFFFE7B3),
    tertiary = Color(0xFF8CA4CC),
    onTertiary = Color(0xFF101B2E),
    tertiaryContainer = Color(0xFF253048),
    onTertiaryContainer = Color(0xFFD7E4FA),
    background = Color(0xFF0E0A14),
    onBackground = Color(0xFFEDE4D4),
    surface = Color(0xFF16101F),
    onSurface = Color(0xFFEDE4D4),
    surfaceVariant = Color(0xFF241B30),
    onSurfaceVariant = Color(0xFFBBAFA6),
    surfaceContainerLowest = Color(0xFF08060C),
    surfaceContainerLow = Color(0xFF140E1C),
    surfaceContainer = Color(0xFF1E1629),
    surfaceContainerHigh = Color(0xFF261C34),
    surfaceContainerHighest = Color(0xFF2F2340),
    outline = Color(0xFF8C6E48),
    outlineVariant = Color(0xFF473634)
)

private fun jasonLight() = lightColorScheme(
    primary = Color(0xFF9C2420),
    onPrimary = Color(0xFFF7F4F0),
    primaryContainer = Color(0xFFEBD0CE),
    onPrimaryContainer = Color(0xFF3C0A08),
    secondary = Color(0xFF1F4E6E),
    onSecondary = Color(0xFFF4F8FB),
    secondaryContainer = Color(0xFFCDE0EE),
    onSecondaryContainer = Color(0xFF0A2233),
    tertiary = Color(0xFF5A5248),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3DDD5),
    onTertiaryContainer = Color(0xFF221E19),
    background = Color(0xFFE7E3DA),
    onBackground = Color(0xFF14181F),
    surface = Color(0xFFF0ECE4),
    onSurface = Color(0xFF14181F),
    surfaceVariant = Color(0xFFDAD5CA),
    onSurfaceVariant = Color(0xFF4F555E),
    surfaceContainerLowest = Color(0xFFF7F4EE),
    surfaceContainerLow = Color(0xFFE3DFD6),
    surfaceContainer = Color(0xFFDAD5CA),
    surfaceContainerHigh = Color(0xFFCFCAC0),
    surfaceContainerHighest = Color(0xFFC5BFB5),
    outline = Color(0xFF6B6E73),
    outlineVariant = Color(0xFFBCB7AE)
)

private fun jasonDark() = darkColorScheme(
    primary = Color(0xFFA82824),
    onPrimary = Color(0xFFF6F2EE),
    primaryContainer = Color(0xFF471210),
    onPrimaryContainer = Color(0xFFFFD6D4),
    secondary = Color(0xFFD6CFC2),
    onSecondary = Color(0xFF141416),
    secondaryContainer = Color(0xFF222226),
    onSecondaryContainer = Color(0xFFEDE8DF),
    tertiary = Color(0xFF64B8E6),
    onTertiary = Color(0xFF061E2E),
    tertiaryContainer = Color(0xFF1C2026),
    onTertiaryContainer = Color(0xFFD8E4EE),
    background = Color(0xFF09090A),
    onBackground = Color(0xFFECE8E0),
    surface = Color(0xFF101012),
    onSurface = Color(0xFFECE8E0),
    surfaceVariant = Color(0xFF1C1C20),
    onSurfaceVariant = Color(0xFFA6A3A0),
    surfaceContainerLowest = Color(0xFF050506),
    surfaceContainerLow = Color(0xFF0D0D0F),
    surfaceContainer = Color(0xFF151518),
    surfaceContainerHigh = Color(0xFF1C1C20),
    surfaceContainerHighest = Color(0xFF242429),
    outline = Color(0xFF4C4A4E),
    outlineVariant = Color(0xFF28262A)
)

private val JasonShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

private val GhibliShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun jasonTypography(): Typography {
    val horror = FontFamily(Font(R.font.font_horror))
    val body = FontFamily(Font(R.font.font_inter))
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = horror),
        displayMedium = base.displayMedium.copy(fontFamily = horror),
        displaySmall = base.displaySmall.copy(fontFamily = horror),
        headlineLarge = base.headlineLarge.copy(fontFamily = horror),
        headlineMedium = base.headlineMedium.copy(fontFamily = horror),
        headlineSmall = base.headlineSmall.copy(fontFamily = horror),
        titleLarge = base.titleLarge.copy(fontFamily = horror),
        titleMedium = base.titleMedium.copy(fontFamily = body),
        titleSmall = base.titleSmall.copy(fontFamily = body),
        bodyLarge = base.bodyLarge.copy(fontFamily = body),
        bodyMedium = base.bodyMedium.copy(fontFamily = body),
        bodySmall = base.bodySmall.copy(fontFamily = body),
        labelLarge = base.labelLarge.copy(fontFamily = body),
        labelMedium = base.labelMedium.copy(fontFamily = body),
        labelSmall = base.labelSmall.copy(fontFamily = body)
    )
}

@Composable
fun ZerrioTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorTheme: AppColorTheme = AppColorTheme.DYNAMIC,
    pureBlackDarkMode: Boolean = false,
    visualStyle: AppVisualStyle = AppVisualStyle.DEFAULT,
    pixelIntensity: PixelIntensity = PixelIntensity.MEDIUM,
    pixelBorderEnabled: Boolean = true,
    ghibliWarmth: Float = 0.65f,
    ghibliMotesEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when (visualStyle) {
        AppVisualStyle.PIXEL_ART -> {
            val base = if (darkTheme) cozyPixelDark() else cozyPixelLight()
            if (darkTheme && pureBlackDarkMode) {
                base.copy(background = Color(0xFF120C13), surface = Color(0xFF18111A))
            } else {
                base
            }
        }
        AppVisualStyle.GHIBLI -> {
            val base = if (darkTheme) ghibliDark() else ghibliLight()
            if (darkTheme && pureBlackDarkMode) {
                base.copy(background = Color.Black, surface = Color(0xFF0A0F11))
            } else {
                base
            }
        }
        AppVisualStyle.JASON -> {
            val base = if (darkTheme) jasonDark() else jasonLight()
            if (darkTheme && pureBlackDarkMode) {
                base.copy(background = Color(0xFF040706), surface = Color(0xFF080D0B))
            } else {
                base
            }
        }
        AppVisualStyle.DEFAULT -> if (colorTheme == AppColorTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val context = LocalContext.current
            val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (darkTheme && pureBlackDarkMode) {
                dynamic.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceVariant = Color(0xFF121212)
                )
            } else {
                dynamic
            }
        } else {
            zerrioColorSchemeFor(colorTheme, darkTheme, pureBlackDarkMode)
        }
    }

    val shapes = when (visualStyle) {
        AppVisualStyle.PIXEL_ART -> PixelShapes
        AppVisualStyle.JASON -> JasonShapes
        AppVisualStyle.GHIBLI -> GhibliShapes
        AppVisualStyle.DEFAULT -> MaterialTheme.shapes
    }

    val typography = when (visualStyle) {
        AppVisualStyle.PIXEL_ART -> typographyWithFont(FontFamily(Font(R.font.font_crimson_pro)))
        AppVisualStyle.GHIBLI -> typographyWithFont(FontFamily(Font(R.font.font_literata)))
        AppVisualStyle.JASON -> jasonTypography()
        AppVisualStyle.DEFAULT -> MaterialTheme.typography
    }

    CompositionLocalProvider(
        LocalVisualStyle provides visualStyle,
        LocalPixelIntensity provides pixelIntensity,
        LocalPixelBorderEnabled provides pixelBorderEnabled,
        LocalGhibliWarmth provides ghibliWarmth,
        LocalGhibliMotesEnabled provides ghibliMotesEnabled
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            typography = typography,
            content = content
        )
    }
}
