package com.example.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = GoldBurnished,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = MidnightNavy,
    onTertiary = Color.White,
    tertiaryContainer = NavyContainer,
    onTertiaryContainer = OnNavyContainer,
    background = IvoryBackground,
    onBackground = InkText,
    surface = IvorySurface,
    onSurface = InkText,
    surfaceVariant = SandSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    outline = SubtleOutline,
    error = ErrorCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldMint,
    onPrimary = OnEmeraldContainer,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = EmeraldContainer,
    secondary = GoldLuminous,
    onSecondary = OnGoldContainer,
    secondaryContainer = DarkGoldContainer,
    onSecondaryContainer = GoldContainer,
    tertiary = NavyContainer,
    onTertiary = OnNavyContainer,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedText,
    outline = DarkOutline,
    error = ErrorCrimson
)

@Composable
fun RamadanQuizTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RamadanTypography,
        shapes = RamadanShapes,
        content = content
    )
}
