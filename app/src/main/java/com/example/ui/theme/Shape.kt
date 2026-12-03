package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive Shape System.
 * Generous 20dp–28dp containers paired with pill buttons and tactile squircle badges.
 */
val ClipVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object ExpressiveShapes {
    val Pill = CircleShape
    val SquircleIcon = RoundedCornerShape(16.dp)
    val SquircleBadge = RoundedCornerShape(12.dp)
    val ClipCard = RoundedCornerShape(24.dp)
    val ClipCardPinned = RoundedCornerShape(
        topStart = 28.dp,
        topEnd = 16.dp,
        bottomEnd = 28.dp,
        bottomStart = 20.dp,
    )
    val HeroBanner = RoundedCornerShape(28.dp)
    val BottomSheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val SearchBar = RoundedCornerShape(28.dp)
    val ToolTile = RoundedCornerShape(22.dp)
    val CodeBlock = RoundedCornerShape(16.dp)
}

/**
 * Unified 8dp-grid spacing scale & adaptive layout dimension tokens across ClipVault.
 */
object ExpressiveSpacing {
    val XXS = 4.dp
    val XS = 8.dp
    val SM = 12.dp
    val MD = 16.dp
    val LG = 20.dp
    val XL = 24.dp
    val XXL = 32.dp
    val ScreenHorizontalGutter = 20.dp
    val CardInternalPadding = 16.dp
    val MinTouchTarget = 48.dp
    val MaxReadableContentWidth = 760.dp
}

/**
 * Tonal surface border & elevation tokens.
 */
object ExpressiveBorders {
    val HairlineWidth = 0.75.dp
    val SubtleWidth = 1.dp
    val ActiveWidth = 1.5.dp
}

/**
 * Canonical spacing, adaptive container bounds, and accessibility touch-target tokens.
 */
object ClipVaultLayoutTokens {
    val ScreenHorizontalMargin = 20.dp
    val SectionSpacing = 16.dp
    val CardInnerPadding = 16.dp
    val CardGridGap = 12.dp
    val MinimumTouchTarget = 48.dp
    val AdaptiveContentMaxWidth = 760.dp
    val AdaptiveSupportingPaneBreakpoint = 600.dp
}

