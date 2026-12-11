package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RoyalDarkColorScheme = darkColorScheme(
    primary = SaffronGold,
    onPrimary = RoyalNavyDeep,
    primaryContainer = RoyalNavyElevated,
    onPrimaryContainer = SaffronGoldLight,
    secondary = LudoBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1A2B58),
    onSecondaryContainer = WarmIvory,
    tertiary = LudoGreen,
    onTertiary = Color.White,
    background = RoyalNavyDeep,
    onBackground = WarmIvory,
    surface = RoyalNavy,
    onSurface = WarmIvory,
    surfaceVariant = RoyalNavyCard,
    onSurfaceVariant = SoftSlate,
    outline = Color(0xFF334778),
    error = ErrorCrimson,
    onError = Color.White,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SharmaJiLudoTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RoyalDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
