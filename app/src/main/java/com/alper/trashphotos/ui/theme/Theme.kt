package com.alper.trashphotos.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.alper.trashphotos.R

/** Tek vurgu rengi; yalnız silme işlemlerinde ve ayar seçicilerinde kullanılır. */
val TrashRed = Color(0xFFD63A2F)

private val Ink = Color(0xFF0C0C0D)
private val Paper = Color(0xFFFFFFFF)

private val Light = lightColorScheme(
    primary = Ink, onPrimary = Paper,
    primaryContainer = Color(0xFFF4F4F5), onPrimaryContainer = Ink,
    secondary = Ink, onSecondary = Paper,
    secondaryContainer = Color(0xFFF4F4F5), onSecondaryContainer = Ink,
    tertiary = Ink, onTertiary = Paper,
    tertiaryContainer = Color(0xFFE4E4E7), onTertiaryContainer = Ink,
    background = Paper, onBackground = Ink,
    surface = Paper, onSurface = Ink,
    surfaceVariant = Color(0xFFF4F4F5), onSurfaceVariant = Color(0xFF6A6A70),
    surfaceTint = Ink,
    surfaceContainerLowest = Paper,
    surfaceContainerLow = Color(0xFFF4F4F5),
    surfaceContainer = Color(0xFFF4F4F5),
    surfaceContainerHigh = Color(0xFFF4F4F5),
    surfaceContainerHighest = Color(0xFFF4F4F5),
    outline = Color(0xFFC9C9CE), outlineVariant = Color(0xFFE4E4E7),
    error = TrashRed, onError = Paper,
    errorContainer = Color(0xFFFBE9E7), onErrorContainer = Ink,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF4F4F5), onPrimary = Ink,
    primaryContainer = Color(0xFF1D1D20), onPrimaryContainer = Color(0xFFF4F4F5),
    secondary = Color(0xFFF4F4F5), onSecondary = Ink,
    secondaryContainer = Color(0xFF1D1D20), onSecondaryContainer = Color(0xFFF4F4F5),
    tertiary = Color(0xFFF4F4F5), onTertiary = Ink,
    tertiaryContainer = Color(0xFF2C2C30), onTertiaryContainer = Color(0xFFF4F4F5),
    background = Ink, onBackground = Color(0xFFF4F4F5),
    surface = Ink, onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF1D1D20), onSurfaceVariant = Color(0xFFA3A3AA),
    surfaceTint = Color(0xFFF4F4F5),
    surfaceContainerLowest = Ink,
    surfaceContainerLow = Color(0xFF1D1D20),
    surfaceContainer = Color(0xFF1D1D20),
    surfaceContainerHigh = Color(0xFF1D1D20),
    surfaceContainerHighest = Color(0xFF1D1D20),
    outline = Color(0xFF4A4A50), outlineVariant = Color(0xFF2C2C30),
    error = Color(0xFFFF8A80), onError = Ink,
    errorContainer = Color(0xFF3A1A17), onErrorContainer = Color(0xFFF4F4F5),
)

@OptIn(ExperimentalTextApi::class)
private fun geist(weight: FontWeight) =
    Font(R.font.geist, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Geist = FontFamily(
    geist(FontWeight.Light), geist(FontWeight.Normal), geist(FontWeight.Medium), geist(FontWeight.SemiBold), geist(FontWeight.Bold),
)

private fun Typography.withFont(font: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = font)
    return Typography(
        displayLarge.f(), displayMedium.f(), displaySmall.f(),
        headlineLarge.f(), headlineMedium.f(), headlineSmall.f(),
        titleLarge.f(), titleMedium.f(), titleSmall.f(),
        bodyLarge.f(), bodyMedium.f(), bodySmall.f(),
        labelLarge.f(), labelMedium.f(), labelSmall.f(),
    )
}

private val GeistTypography = Typography().withFont(Geist)

@Composable
fun TrashTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = GeistTypography,
        content = content,
    )
}
