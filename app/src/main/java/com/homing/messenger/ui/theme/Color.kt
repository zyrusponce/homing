package com.homing.messenger.ui.theme

import androidx.compose.ui.graphics.Color

// Core brand palette. Do not add colors outside these four tokens and their tints.
val CharcoalInk = Color(0xFF192325)
val EmeraldGreen = Color(0xFF01B15A)
val BrightMint = Color(0xFF3DE691)
val PureWhite = Color(0xFFFFFFFF)

// Derived surfaces (Charcoal Ink or Emerald Green at low opacity).
val IncomingBubbleBg = CharcoalInk.copy(alpha = 0.06f)
val HairlineDivider = CharcoalInk.copy(alpha = 0.08f)
val SecondaryText = CharcoalInk.copy(alpha = 0.65f)
val OfflineQueueBg = EmeraldGreen.copy(alpha = 0.12f)
val MintSoftTint = BrightMint.copy(alpha = 0.15f)
val AvatarBg = CharcoalInk.copy(alpha = 0.08f)
val TrackBg = CharcoalInk.copy(alpha = 0.06f)
val ComposerBorder = CharcoalInk.copy(alpha = 0.15f)
val DisabledFill = CharcoalInk.copy(alpha = 0.08f)
val DisabledContent = CharcoalInk.copy(alpha = 0.38f)
val OnEmeraldMeta = PureWhite.copy(alpha = 0.85f)
val Scrim = CharcoalInk.copy(alpha = 0.32f)
