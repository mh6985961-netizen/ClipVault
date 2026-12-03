package com.example.ui.quickbubble

import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.motion.SpringTokens
import com.example.domain.quickbubble.ClipRowFeedbackKind
import com.example.domain.quickbubble.ClipRowGestureResult
import com.example.domain.quickbubble.ClipRowGestureStateMachine
import com.example.ui.components.clipTypeVisual
import com.example.ui.components.collectionIconForKey
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.motion.floatSpec
import com.example.ui.motion.toComposeSpring
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveTick
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Compact clip row inside ClipVault Quick Bubble implementing the mandatory two-gesture model:
 * - Single Tap -> Instant Direct Paste into the currently focused editable field
 * - Press & Hold -> Copy Only to system clipboard (never triggers paste or single-tap on release)
 * - Trailing options button -> Compact clip actions (Pin, Favorite, Edit, Move, View Full, Delete)
 */
@Composable
fun QuickBubbleClipRow(
    clip: ClipItem,
    feedbackKind: ClipRowFeedbackKind?,
    showTimestamp: Boolean,
    maskSensitive: Boolean,
    hapticsEnabled: Boolean,
    longPressDurationMs: Long,
    onDirectPasteClick: () -> Unit,
    onCopyOnlyLongPress: () -> Unit,
    onOpenOptionsMenu: () -> Unit,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val visual = clipTypeVisual(clip.type)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current
    val gestureMachine = remember(viewConfig.touchSlop) {
        ClipRowGestureStateMachine(
            touchSlopPx = viewConfig.touchSlop.coerceAtLeast(16f),
            duplicateActionCooldownMs = 450L,
        )
    }

    val latestDirectPaste by rememberUpdatedState(onDirectPasteClick)
    val latestCopyOnly by rememberUpdatedState(onCopyOnlyLongPress)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)
    val latestHoldMs by rememberUpdatedState(longPressDurationMs.coerceIn(320L, 650L))

    var isPressed by remember { mutableStateOf(false) }

    val previewText = remember(clip.id, clip.title, clip.content, clip.isSensitive, maskSensitive) {
        when {
            clip.isSensitive && maskSensitive -> "•••••••• •••••••• (${clip.sensitiveReason ?: "Sensitive"})"
            clip.title.isNotBlank() && clip.imageUri != null -> clip.title
            clip.content.isNotBlank() -> clip.content.trim().replace("\n", " ")
            else -> clip.title.ifBlank { clip.type.label }
        }
    }

    val hasFeedback = feedbackKind != null
    val pastedGreen = ClipVaultThemeTokens.extendedColors.semanticSuccess

    val containerBg by animateColorAsState(
        targetValue = when (feedbackKind) {
            ClipRowFeedbackKind.PASTED -> pastedGreen.copy(alpha = 0.16f)
            ClipRowFeedbackKind.COPIED,
            ClipRowFeedbackKind.FALLBACK_COPIED,
            -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            null -> if (isPressed) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        },
        animationSpec = if (reducedMotion) {
            SpringTokens.ReducedMotion.toComposeSpring()
        } else {
            ExpressiveMotion.effectsSpring()
        },
        label = "qb_clip_row_bg",
    )

    val borderColor by animateColorAsState(
        targetValue = when (feedbackKind) {
            ClipRowFeedbackKind.PASTED -> pastedGreen.copy(alpha = 0.65f)
            ClipRowFeedbackKind.COPIED,
            ClipRowFeedbackKind.FALLBACK_COPIED,
            -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            null -> if (isPressed) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
            }
        },
        animationSpec = if (reducedMotion) {
            SpringTokens.ReducedMotion.toComposeSpring()
        } else {
            ExpressiveMotion.effectsSpring()
        },
        label = "qb_clip_row_border",
    )

    val formattedTimestamp = remember(clip.updatedAt) {
        formatRelativeTimestamp(clip.updatedAt)
    }
    val accessibilityContentDescription = remember(previewText) {
        "Clip: ${previewText.take(60)}. Single tap to paste directly, press and hold to copy only."
    }
    val accessibilityActions = remember(clip.id) {
        listOf(
            CustomAccessibilityAction("Direct paste") {
                latestDirectPaste()
                true
            },
            CustomAccessibilityAction("Copy only") {
                latestCopyOnly()
                true
            },
        )
    }

    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = if (reducedMotion) {
            SpringTokens.ReducedMotion.floatSpec()
        } else {
            SpringTokens.Snappy.floatSpec()
        },
        label = "qb_clip_row_scale",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerBg,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val scale = pressScaleState.value
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                role = Role.Button
                contentDescription = accessibilityContentDescription
                customActions = accessibilityActions
            }
            .testTag("qb_clip_row_${clip.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Primary two-gesture surface: Single Tap = Direct Paste, Long Press = Copy Only
            // Never consumes scroll moves so LazyColumn scrolling remains fluid and conflict-free.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(clip.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val downTime = SystemClock.uptimeMillis()
                            gestureMachine.onDown(down.position.x, down.position.y, downTime)
                            isPressed = true

                            val holdJob: Job? = scope.launch {
                                val holdMs = latestHoldMs
                                delay(holdMs)
                                val result = gestureMachine.onLongPressTimeout(
                                    nowMs = SystemClock.uptimeMillis(),
                                    longPressDurationMs = holdMs,
                                )
                                if (result == ClipRowGestureResult.CopyOnly) {
                                    isPressed = false
                                    if (latestHaptics) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    latestCopyOnly()
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        holdJob?.cancel()
                                        isPressed = false
                                        val upResult = gestureMachine.onUp(SystemClock.uptimeMillis())
                                        if (upResult == ClipRowGestureResult.DirectPaste) {
                                            change.consume()
                                            if (latestHaptics) haptics.performExpressiveTick()
                                            latestDirectPaste()
                                        }
                                        break
                                    } else {
                                        val movedTooFar = change.isConsumed ||
                                            gestureMachine.onMove(change.position.x, change.position.y)
                                        if (movedTooFar) {
                                            holdJob?.cancel()
                                            isPressed = false
                                            // Do NOT consume move so LazyColumn vertical scrolling works natively
                                            break
                                        }
                                    }
                                }
                            } catch (ce: CancellationException) {
                                gestureMachine.onCancel()
                                throw ce
                            } catch (_: Throwable) {
                                gestureMachine.onCancel()
                            } finally {
                                holdJob?.cancel()
                                isPressed = false
                                if (gestureMachine.pressed) {
                                    gestureMachine.onCancel()
                                }
                            }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Leading thumbnail or content-type squircle badge
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            when (feedbackKind) {
                                ClipRowFeedbackKind.PASTED -> pastedGreen
                                ClipRowFeedbackKind.COPIED,
                                ClipRowFeedbackKind.FALLBACK_COPIED,
                                -> MaterialTheme.colorScheme.primary
                                null -> visual.containerColor
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when (feedbackKind) {
                        ClipRowFeedbackKind.PASTED -> {
                            Icon(
                                imageVector = Icons.Rounded.ContentPasteGo,
                                contentDescription = "Pasted",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        ClipRowFeedbackKind.COPIED,
                        ClipRowFeedbackKind.FALLBACK_COPIED,
                        -> {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Copied",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        null -> {
                            if (!clip.imageUri.isNullOrBlank()) {
                                val context = LocalContext.current
                                val imageRequest = remember(context, clip.imageUri) {
                                    val parsed = Uri.parse(clip.imageUri)
                                    val dataModel = if (parsed.scheme == "file" && parsed.path != null) {
                                        File(parsed.path!!)
                                    } else {
                                        parsed
                                    }
                                    ImageRequest.Builder(context)
                                        .data(dataModel)
                                        .size(120, 120)
                                        .precision(Precision.INEXACT)
                                        .crossfade(false)
                                        .build()
                                }
                                AsyncImage(
                                    model = imageRequest,
                                    contentDescription = clip.title.ifBlank { "Image clip" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = if (clip.isSensitive && maskSensitive) Icons.Rounded.Lock else visual.icon,
                                    contentDescription = clip.type.label,
                                    tint = visual.contentColor,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }

                // Content preview + status/timestamp
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showTimestamp || hasFeedback) {
                        Text(
                            text = when (feedbackKind) {
                                ClipRowFeedbackKind.PASTED -> "Pasted"
                                ClipRowFeedbackKind.COPIED -> "Copied to clipboard"
                                ClipRowFeedbackKind.FALLBACK_COPIED -> "Copied · paste manually"
                                null -> formattedTimestamp
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when (feedbackKind) {
                                ClipRowFeedbackKind.PASTED -> pastedGreen
                                ClipRowFeedbackKind.COPIED,
                                ClipRowFeedbackKind.FALLBACK_COPIED,
                                -> MaterialTheme.colorScheme.primary
                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Restrained Pin / Favorite indicators
                if (clip.isPinned || clip.isFavorite) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (clip.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        if (clip.isFavorite) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Favorite",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
            }

            // Dedicated compact trailing options button (separate from Tap=Paste / Hold=Copy gestures)
            IconButton(
                onClick = {
                    if (hapticsEnabled) haptics.performExpressiveTick()
                    onOpenOptionsMenu()
                },
                modifier = Modifier
                    .size(36.dp)
                    .testTag("qb_clip_more_${clip.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Clip options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun QuickBubbleCollectionRow(
    collection: ClipCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(collection.colorArgb)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("qb_collection_row_${collection.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = collectionIconForKey(collection.iconKey),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = collection.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${collection.clipCount} ${if (collection.clipCount == 1) "clip" else "clips"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open ${collection.name}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Compact in-panel clip context menu triggered by long-pressing a clip row.
 * Uses pure Compose inside the floating panel so overlay WindowManager never loses context or flickers.
 */
@Composable
fun QuickBubbleClipActionMenuOverlay(
    clip: ClipItem,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onMoveToCollection: () -> Unit,
    onViewFull: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxSize()
            .testTag("qb_clip_context_menu"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = clip.title.ifBlank { clip.content.trim().take(28) },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close menu",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(2.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ContextMenuRow(
                    icon = if (clip.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    label = if (clip.isPinned) "Unpin clip" else "Pin clip",
                    onClick = onTogglePin,
                    testTag = "qb_action_pin",
                )
                ContextMenuRow(
                    icon = if (clip.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    label = if (clip.isFavorite) "Remove favorite" else "Add to favorites",
                    onClick = onToggleFavorite,
                    testTag = "qb_action_favorite",
                )
                ContextMenuRow(
                    icon = Icons.Outlined.Edit,
                    label = "Edit content",
                    onClick = onEdit,
                    testTag = "qb_action_edit",
                )
                ContextMenuRow(
                    icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                    label = "Move to collection",
                    onClick = onMoveToCollection,
                    testTag = "qb_action_move",
                )
                ContextMenuRow(
                    icon = Icons.Outlined.Visibility,
                    label = "View full content",
                    onClick = onViewFull,
                    testTag = "qb_action_view_full",
                )
                ContextMenuRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = "Delete clip",
                    isDestructive = true,
                    onClick = onDelete,
                    testTag = "qb_action_delete",
                )
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
        }
    }
}

@Composable
fun QuickBubbleFullViewerOverlay(
    clip: ClipItem,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxSize()
            .testTag("qb_full_viewer"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = clip.title.ifBlank { clip.type.label },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = clip.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onEdit,
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onCopy,
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun QuickBubbleInlineEditorOverlay(
    clip: ClipItem,
    onSave: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var draft by remember(clip.id) { mutableStateOf(clip.content) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxSize()
            .testTag("qb_inline_editor"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Edit clip",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel edit", modifier = Modifier.size(16.dp))
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(10.dp),
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) { Text("Cancel") }
                Spacer(modifier = Modifier.width(4.dp))
                Button(
                    onClick = { if (draft.isNotBlank()) onSave(draft) },
                    enabled = draft.isNotBlank(),
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Save", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun QuickBubbleMoveCollectionOverlay(
    clip: ClipItem,
    collections: List<ClipCollection>,
    onSelectCollection: (Long?) -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxSize()
            .testTag("qb_move_collection_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "Move to collection",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MoveCollectionOptionRow(
                    label = "None (Unassigned)",
                    icon = Icons.Rounded.Folder,
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = clip.collectionId == null,
                    onClick = { onSelectCollection(null) },
                )
                collections.forEach { col ->
                    MoveCollectionOptionRow(
                        label = col.name,
                        icon = collectionIconForKey(col.iconKey),
                        accent = Color(col.colorArgb),
                        selected = clip.collectionId == col.id,
                        onClick = { onSelectCollection(col.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MoveCollectionOptionRow(
    label: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
