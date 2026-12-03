package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import com.example.ui.design.LocalReducedMotion
import com.example.ui.motion.SpringTransitions
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.rememberExpressivePressShape
import coil.size.Precision
import com.example.R
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.tools.SmartTag
import com.example.ui.design.FluidAnimatedCheckmarkCanvas
import com.example.ui.design.FluidAnimatedPinIcon
import com.example.ui.design.FluidAnimatedStarIcon
import com.example.ui.screens.clips.SmartTagPill
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.CuratedCollectionColors
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.delay

private val sharedSensitiveDetector = SensitiveContentDetector()

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClipCardItem(
    clip: ClipItem,
    isSelected: Boolean,
    isMultiSelectActive: Boolean,
    maskSensitivePreviews: Boolean,
    tags: List<SmartTag> = emptyList(),
    revisionCount: Int = 0,
    onTagClick: ((SmartTag) -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onMoveToCollection: () -> Unit,
    onOpenInTools: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val extendedColors = ClipVaultThemeTokens.extendedColors
    val typeVisual = clipTypeVisual(clip.type)

    var expanded by remember(clip.id) { mutableStateOf(false) }
    var revealSensitive by remember(clip.id) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var recentlyCopied by remember(clip.id) { mutableStateOf(false) }

    LaunchedEffect(recentlyCopied) {
        if (recentlyCopied) {
            delay(1400L)
            recentlyCopied = false
        }
    }

    val shouldMask = clip.isSensitive && maskSensitivePreviews && !revealSensitive
    val displayText = remember(clip.content, shouldMask, clip.sensitiveReason) {
        if (shouldMask) {
            sharedSensitiveDetector.maskPreview(clip.content, clip.sensitiveReason)
        } else {
            clip.content
        }
    }
    val isLongContent = remember(clip.id, shouldMask, clip.content.length) {
        !shouldMask && (clip.content.length > 200 || clip.content.count { it == '\n' } >= 4)
    }

    val cardShape = if (clip.isPinned) ExpressiveShapes.ClipCardPinned else ExpressiveShapes.ClipCard
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        clip.isPinned -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        clip.isPinned -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    }
    val borderWidth = if (isSelected) 2.dp else 1.dp

    val formattedTimestamp = remember(clip.updatedAt) {
        formatRelativeTimestamp(clip.updatedAt)
    }
    val accessibilityActions = remember(
        clip.id,
        clip.isPinned,
        clip.isFavorite,
        onCopy,
        onTogglePin,
        onToggleFavorite,
        onEdit,
        onDelete,
    ) {
        listOf(
            CustomAccessibilityAction("Copy clip") {
                onCopy()
                true
            },
            CustomAccessibilityAction(if (clip.isPinned) "Unpin clip" else "Pin clip") {
                onTogglePin()
                true
            },
            CustomAccessibilityAction(if (clip.isFavorite) "Remove favorite" else "Favorite clip") {
                onToggleFavorite()
                true
            },
            CustomAccessibilityAction("Edit clip") {
                onEdit()
                true
            },
            CustomAccessibilityAction("Delete clip") {
                onDelete()
                true
            },
        )
    }

    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.985f else 1f,
        animationSpec = ExpressiveMotion.crispSpatialSpring(),
        label = "clip_press_scale",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = {
                    if (isMultiSelectActive) {
                        haptics.performExpressiveTick()
                    }
                    onClick()
                },
                onLongClick = {
                    haptics.performExpressiveConfirm()
                    onLongClick()
                },
            )
            .semantics(mergeDescendants = true) {
                customActions = accessibilityActions
            }
            .testTag("clip_card_${clip.id}"),
        shape = cardShape,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        val spineColor = if (clip.isPinned) {
            extendedColors.pinAccent
        } else {
            typeVisual.contentColor.copy(alpha = 0.65f)
        }
        val cardDensity = ClipVaultThemeTokens.cardDensity
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val spineWidthPx = 4.dp.toPx()
                    onDrawBehind {
                        drawRect(
                            color = spineColor,
                            size = Size(spineWidthPx, size.height),
                        )
                    }
                }
                .padding(
                    start = 20.dp,
                    end = 16.dp,
                    top = cardDensity.cardPaddingDp.dp,
                    bottom = cardDensity.cardPaddingDp.dp,
                ),
            verticalArrangement = Arrangement.spacedBy((cardDensity.cardPaddingDp - 5).coerceAtLeast(6).dp),
        ) {
                // Top Meta Row: Multi-select indicator + Pinned Medallion + Type Badge + Collection Pill + Timestamp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AnimatedVisibility(
                            visible = isMultiSelectActive,
                            enter = SpringTransitions.inlineRevealEnter(reducedMotion = reducedMotion),
                            exit = SpringTransitions.inlineRevealExit(reducedMotion = reducedMotion),
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected" else "Not selected",
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        if (clip.isPinned && !isMultiSelectActive) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pinned",
                                    tint = extendedColors.pinAccent,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }

                    ExpressiveTypeBadge(
                        label = clip.type.label,
                        icon = typeVisual.icon,
                        containerColor = typeVisual.containerColor,
                        contentColor = typeVisual.contentColor,
                    )

                    if (clip.isSensitive) {
                        ExpressiveTypeBadge(
                            label = "Protected",
                            icon = Icons.Rounded.Shield,
                            containerColor = extendedColors.sensitiveContainer,
                            contentColor = extendedColors.onSensitiveContainer,
                        )
                    } else if (!clip.collectionName.isNullOrBlank()) {
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(clip.collectionColorArgb ?: CuratedCollectionColors.first())),
                                )
                                Text(
                                    text = clip.collectionName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = formattedTimestamp,
                    style = ClipVaultTextStyles.TabularMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            // Optional Title
            if (clip.title.isNotBlank() && clip.title != clip.content.trim()) {
                Text(
                    text = clip.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Image Preview when IMAGE clip has local image URI
            if (clip.type == ClipType.IMAGE && !clip.imageUri.isNullOrBlank()) {
                val context = LocalContext.current
                val imageRequest = remember(context, clip.imageUri) {
                    ImageRequest.Builder(context)
                        .data(clip.imageUri)
                        .size(720, 360)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = clip.title.ifBlank { "Saved clipboard image" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp),
                    )
                }
            }

            // Content Preview Body
            val isMonospaceContent = clip.type == ClipType.CODE ||
                clip.type == ClipType.LINK ||
                shouldMask

            if (clip.type != ClipType.IMAGE || clip.content != clip.title) {
                Surface(
                    shape = if (clip.type == ClipType.CODE) ExpressiveShapes.CodeBlock else RoundedCornerShape(12.dp),
                    color = if (clip.type == ClipType.CODE) {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                    } else {
                        Color.Transparent
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = displayText,
                        style = if (isMonospaceContent) {
                            ClipVaultTextStyles.MonoClipBody
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                        color = if (clip.type == ClipType.LINK && !shouldMask) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = if (expanded) 24 else cardDensity.previewMaxLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (clip.type == ClipType.CODE) {
                            Modifier.padding(12.dp)
                        } else {
                            Modifier
                        },
                    )
                }
            }

            // Expand / Reveal Controls for long or sensitive items
            if (isLongContent || (clip.isSensitive && maskSensitivePreviews)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isLongContent) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("clip_expand_${clip.id}"),
                        ) {
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (expanded) "Show less" else "Expand (${clip.characterCount} chars)",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    if (clip.isSensitive && maskSensitivePreviews) {
                        TextButton(
                            onClick = { revealSensitive = !revealSensitive },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("clip_reveal_${clip.id}"),
                        ) {
                            Icon(
                                imageVector = if (revealSensitive) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (revealSensitive) "Hide" else "Reveal",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            // Optional Smart Tag Pills (only rendered when tags are assigned to this clip)
            if (tags.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val visibleTagCount = minOf(tags.size, 3)
                    for (index in 0 until visibleTagCount) {
                        val tag = tags[index]
                        SmartTagPill(
                            tag = tag,
                            onClick = if (onTagClick != null) {
                                { onTagClick(tag) }
                            } else {
                                null
                            },
                        )
                    }
                    if (tags.size > 3) {
                        Text(
                            text = "+${tags.size - 3}",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Bottom Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val copyInteractionSource = remember { MutableInteractionSource() }
                    val copyShape = rememberExpressivePressShape(interactionSource = copyInteractionSource)
                    FilledTonalButton(
                        onClick = {
                            haptics.performExpressiveTick()
                            recentlyCopied = true
                            onCopy()
                        },
                        interactionSource = copyInteractionSource,
                        shape = copyShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (recentlyCopied) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (recentlyCopied) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .expressivePressScale(pressedScale = 0.96f)
                            .testTag("clip_copy_${clip.id}"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (recentlyCopied) {
                                FluidAnimatedCheckmarkCanvas(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_clip),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (recentlyCopied) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    if (clip.copyCount > 1) {
                        Text(
                            text = "×${clip.copyCount}",
                            style = ClipVaultTextStyles.MonoBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (revisionCount > 0) {
                        Text(
                            text = "v${revisionCount + 1}",
                            style = ClipVaultTextStyles.MonoBadge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            haptics.performExpressiveTick()
                            onTogglePin()
                        },
                        modifier = Modifier.testTag("clip_pin_${clip.id}"),
                    ) {
                        FluidAnimatedPinIcon(
                            isPinned = clip.isPinned,
                            activeColor = extendedColors.pinAccent,
                            inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = stringResource(R.string.cd_pin_clip),
                        )
                    }

                    IconButton(
                        onClick = {
                            haptics.performExpressiveTick()
                            onToggleFavorite()
                        },
                        modifier = Modifier.testTag("clip_favorite_${clip.id}"),
                    ) {
                        FluidAnimatedStarIcon(
                            isFavorite = clip.isFavorite,
                            activeColor = extendedColors.favoriteAccent,
                            inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = stringResource(R.string.cd_favorite_clip),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("clip_more_${clip.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = ExpressiveShapes.SquircleIcon,
                        ) {
                            DropdownMenuItem(
                                text = { Text("View details") },
                                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onClick()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Edit clip") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Move to collection") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveToCollection()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Open in Tools") },
                                leadingIcon = { Icon(Icons.Rounded.Build, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenInTools()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Share") },
                                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onShare()
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Delete",
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
