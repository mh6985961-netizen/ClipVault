package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.rememberExpressiveShimmerBrush

/**
 * Primary Material 3 Expressive card container using tonal surface layering and a 1dp outlineVariant border.
 */
@Composable
fun ExpressiveSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = ExpressiveShapes.ClipCard,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val animatedContainer by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else containerColor,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "card_container_color",
    )
    val animatedBorder by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else borderColor,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "card_border_color",
    )
    val animatedBorderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = ExpressiveMotion.crispSpatialSpring(),
        label = "card_border_width",
    )

    val interactiveModifier = if (onClick != null) {
        modifier.expressivePressScale()
    } else {
        modifier
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = interactiveModifier,
            shape = shape,
            color = animatedContainer,
            border = BorderStroke(animatedBorderWidth, animatedBorder),
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = interactiveModifier,
            shape = shape,
            color = animatedContainer,
            border = BorderStroke(animatedBorderWidth, animatedBorder),
        ) {
            Column(content = content)
        }
    }
}

/**
 * Expressive pill status indicator (e.g., Clipboard Capture Active / Paused).
 */
@Composable
fun ExpressiveStatusPill(
    label: String,
    dotColor: Color,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val pillContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.expressivePressScale(pressedScale = 0.95f),
            shape = ExpressiveShapes.Pill,
            color = containerColor,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            content = pillContent,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = ExpressiveShapes.Pill,
            color = containerColor,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            content = pillContent,
        )
    }
}

/**
 * Expressive squircle type badge with icon and compact label.
 */
@Composable
fun ExpressiveTypeBadge(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = ExpressiveShapes.SquircleBadge,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Clean editorial section heading with optional count pill and trailing action.
 */
@Composable
fun ExpressiveSectionHeader(
    title: String,
    count: Int? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start),
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = true),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (count != null) {
                Surface(
                    shape = ExpressiveShapes.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = count.toString(),
                        style = ClipVaultTextStyles.TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

/**
 * Compact tabular metric tile for storage stats, counts, and clipboard analysis.
 */
@Composable
fun ExpressiveMetricTile(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Surface(
        modifier = modifier,
        shape = ExpressiveShapes.ToolTile,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(ExpressiveShapes.SquircleBadge)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = value,
                style = ClipVaultTextStyles.TabularMetricLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Polished Material 3 Expressive empty state supporting an optional illustration drawable or icon,
 * clear headline, guidance copy, and primary/secondary actions.
 */
@Composable
fun ExpressiveEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    illustrationRes: Int? = null,
    illustrationContentDescription: String? = null,
    icon: ImageVector? = null,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (illustrationRes != null) {
            Surface(
                shape = ExpressiveShapes.HeroBanner,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            ) {
                Image(
                    painter = painterResource(id = illustrationRes),
                    contentDescription = illustrationContentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                )
            }
        } else if (icon != null) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(ExpressiveShapes.HeroBanner)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (primaryActionLabel != null && onPrimaryAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val primaryInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onPrimaryAction,
                    interactionSource = primaryInteraction,
                    shape = com.example.ui.theme.rememberExpressivePressShape(primaryInteraction),
                    contentPadding = ButtonDefaults.ContentPadding,
                    modifier = Modifier
                        .expressivePressScale()
                        .testTag("empty_state_primary_action"),
                ) {
                    Text(primaryActionLabel)
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    val secondaryInteraction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = onSecondaryAction,
                        interactionSource = secondaryInteraction,
                        shape = com.example.ui.theme.rememberExpressivePressShape(secondaryInteraction),
                        modifier = Modifier
                            .expressivePressScale()
                            .testTag("empty_state_secondary_action"),
                    ) {
                        Text(secondaryActionLabel)
                    }
                }
            }
        }
    }
}

/**
 * Animated shimmer skeleton card matching ClipVault's card geometry during initial load.
 */
@Composable
fun ExpressiveSkeletonCard(modifier: Modifier = Modifier) {
    val shimmer = rememberExpressiveShimmerBrush()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ExpressiveShapes.ClipCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(86.dp)
                        .height(24.dp)
                        .clip(ExpressiveShapes.SquircleBadge)
                        .background(shimmer),
                )
                Box(
                    modifier = Modifier
                        .width(54.dp)
                        .height(16.dp)
                        .clip(ExpressiveShapes.Pill)
                        .background(shimmer),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(16.dp)
                    .clip(ExpressiveShapes.Pill)
                    .background(shimmer),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(16.dp)
                    .clip(ExpressiveShapes.Pill)
                    .background(shimmer),
            )
        }
    }
}
