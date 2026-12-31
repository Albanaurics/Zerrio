package com.zerrio.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.zerrio.app.data.preferences.AppColorTheme
import com.zerrio.app.data.preferences.ThemeMode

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

@Composable
fun ZerrioTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorTheme: AppColorTheme = AppColorTheme.DYNAMIC,
    pureBlackDarkMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (colorTheme == AppColorTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
