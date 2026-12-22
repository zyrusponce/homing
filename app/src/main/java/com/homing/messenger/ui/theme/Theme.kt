package com.homing.messenger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// Homing keeps one light palette on every device, matching the brand tokens.
private val HomingColorScheme = lightColorScheme(
    primary = EmeraldGreen,
    onPrimary = PureWhite,
    primaryContainer = MintSoftTint,
    onPrimaryContainer = CharcoalInk,
    secondary = CharcoalInk,
    onSecondary = PureWhite,
    secondaryContainer = IncomingBubbleBg,
    onSecondaryContainer = CharcoalInk,
    tertiary = BrightMint,
    onTertiary = CharcoalInk,
    background = PureWhite,
    onBackground = CharcoalInk,
    surface = PureWhite,
    onSurface = CharcoalInk,
    surfaceVariant = PureWhite,
    onSurfaceVariant = SecondaryText,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PureWhite,
    surfaceContainer = PureWhite,
    surfaceContainerHigh = PureWhite,
    surfaceContainerHighest = PureWhite,
    outline = ComposerBorder,
    outlineVariant = HairlineDivider,
    error = CharcoalInk,
    onError = PureWhite,
    scrim = Scrim,
)

@Composable
fun HomingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HomingColorScheme,
        typography = HomingTypography,
        content = content,
    )
}
