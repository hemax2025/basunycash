package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val PaymentTrackerDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ObsidianBg,
    primaryContainer = EmeraldMutedContainer,
    onPrimaryContainer = EmeraldBright,
    secondary = EmeraldBright,
    onSecondary = ObsidianBg,
    secondaryContainer = ForestSurfaceHigh,
    onSecondaryContainer = TextPrimary,
    tertiary = ReviewAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ForestSurface,
    onSurface = TextPrimary,
    surfaceVariant = ForestSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = ForestOutline,
    error = OutgoingRed,
    onError = TextPrimary,
    errorContainer = OutgoingRedBg,
    onErrorContainer = OutgoingRed,
)

@Composable
fun PaymentTrackerTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = PaymentTrackerDarkColorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
