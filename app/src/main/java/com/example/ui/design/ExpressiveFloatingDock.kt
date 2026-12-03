package com.example.ui.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.motion.FluidPhysicsEngine
import com.example.domain.motion.FluidPreset
import com.example.ui.motion.SpringTransitions
import com.example.ui.navigation.ClipVaultDestination
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveTick
import kotlin.math.abs

private data class DockSlotBounds(
    val leftPx: Float,
    val widthPx: Float,
)

/**
 * Material 3 Expressive Floating Pill Navigation Dock with Apple-style Fluid Spring motion.
 *
 * Features:
 * - Single continuous spring-driven sliding capsule behind the 5 tabs.
 * - Velocity-preserving mid-flight retargeting as the active tab label expands/contracts.
 * - Volume-preserving elastic horizontal stretch & vertical squash during transit.
 * - Interactive horizontal drag scrubbing across the dock with haptic tab detents.
 * - Explicit navigationBarsPadding() so it never overlaps Android system gesture bars.
 */
@Composable
fun ExpressiveFloatingNavigationDock(
    currentDestination: ClipVaultDestination,
    onSelectDestination: (ClipVaultDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val latestDestination by rememberUpdatedState(currentDestination)
    val latestOnSelectDestination by rememberUpdatedState(onSelectDestination)
    val slotBounds = remember { mutableStateMapOf<ClipVaultDestination, DockSlotBounds>() }

    val liquidVelocityImpulse = remember { Animatable(0f) }
    var scrubbing by remember { mutableStateOf(false) }
    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    var previousDestination by remember { mutableStateOf(currentDestination) }

    val activeSlot = slotBounds[currentDestination]
    val initialized = activeSlot != null

    val animatedIndicatorXState = animateFloatAsState(
        targetValue = activeSlot?.leftPx ?: 0f,
        animationSpec = FluidSpring.float(FluidPreset.INTERACTIVE, reducedMotion = reducedMotion),
        label = "dock_indicator_x",
    )
    val animatedIndicatorWidthState = animateFloatAsState(
        targetValue = activeSlot?.widthPx ?: 0f,
        animationSpec = FluidSpring.float(FluidPreset.INTERACTIVE, reducedMotion = reducedMotion),
        label = "dock_indicator_width",
    )

    // Fire the liquid stretch impulse strictly once per destination change (never per layout frame).
    LaunchedEffect(currentDestination, reducedMotion) {
        if (previousDestination != currentDestination) {
            val fromSlot = slotBounds[previousDestination]
            val toSlot = slotBounds[currentDestination]
            previousDestination = currentDestination
            if (!reducedMotion && fromSlot != null && toSlot != null) {
                val travelPx = abs(toSlot.leftPx - fromSlot.leftPx)
                val normTravel = if (rowWidthPx > 1f) {
                    (travelPx / (rowWidthPx * 0.55f)).coerceIn(0f, 1f)
                } else {
                    0.35f
                }
                if (normTravel > 0.08f) {
                    liquidVelocityImpulse.snapTo(normTravel)
                    liquidVelocityImpulse.animateTo(
                        targetValue = 0f,
                        animationSpec = FluidSpring.float(FluidPreset.BOUNCY, reducedMotion = false),
                    )
                }
            } else {
                liquidVelocityImpulse.snapTo(0f)
            }
        }
    }

    val capsuleColor = MaterialTheme.colorScheme.primaryContainer
    val capsuleBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(34.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            ),
            modifier = Modifier
                .testTag("expressive_floating_dock"),
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 7.dp, vertical = 7.dp)
                    .onSizeChanged { size ->
                        val nextWidth = size.width.toFloat()
                        if (rowWidthPx != nextWidth) rowWidthPx = nextWidth
                    }
                    .drawWithCache {
                        val outlineStroke = Stroke(width = 0.8.dp.toPx())
                        onDrawBehind {
                            if (!initialized) return@onDrawBehind
                            val baseW = animatedIndicatorWidthState.value
                            if (baseW <= 0f) return@onDrawBehind
                            val deformation = FluidPhysicsEngine.liquidStretchFactor(
                                travelFraction = if (scrubbing) 0.55f else liquidVelocityImpulse.value,
                                maxStretch = 1.16f,
                            )
                            val baseH = size.height
                            val stretchedW = (baseW * deformation.scaleX).coerceAtMost(size.width)
                            val squashedH = baseH * deformation.scaleY
                            val centerX = animatedIndicatorXState.value + baseW / 2f
                            val drawLeft = (centerX - stretchedW / 2f)
                                .coerceIn(0f, (size.width - stretchedW).coerceAtLeast(0f))
                            val drawTop = (baseH - squashedH) / 2f
                            val cr = squashedH / 2f
                            val cornerRadius = CornerRadius(cr, cr)
                            val topLeft = Offset(drawLeft, drawTop)
                            val pillSize = Size(stretchedW, squashedH)

                            // Clean solid Material 3 tonal pill fill
                            drawRoundRect(
                                color = capsuleColor,
                                topLeft = topLeft,
                                size = pillSize,
                                cornerRadius = cornerRadius,
                            )
                            // Subtle tonal pill outline
                            drawRoundRect(
                                color = capsuleBorderColor,
                                topLeft = topLeft,
                                size = pillSize,
                                cornerRadius = cornerRadius,
                                style = outlineStroke,
                            )
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { scrubbing = true },
                            onDragEnd = { scrubbing = false },
                            onDragCancel = { scrubbing = false },
                            onHorizontalDrag = { change, _ ->
                                val fingerX = change.position.x
                                val hitDest = slotBounds.entries.firstOrNull { (_, bounds) ->
                                    fingerX >= bounds.leftPx && fingerX <= (bounds.leftPx + bounds.widthPx)
                                }?.key
                                if (hitDest != null && hitDest != latestDestination) {
                                    haptics.performExpressiveTick()
                                    latestOnSelectDestination(hitDest)
                                }
                            },
                        )
                    },
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClipVaultDestination.entries.forEach { dest ->
                        val selected = currentDestination == dest
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = FluidSpring.color(FluidPreset.SNAPPY, reducedMotion = reducedMotion),
                            label = "dock_pill_fg",
                        )
                        val iconScaleState = animateFloatAsState(
                            targetValue = if (selected) 1.13f else 1f,
                            animationSpec = FluidSpring.float(FluidPreset.BOUNCY, reducedMotion = reducedMotion),
                            label = "dock_icon_scale",
                        )
                        val iconLiftYState = animateFloatAsState(
                            targetValue = if (selected) -1f else 0f,
                            animationSpec = FluidSpring.float(FluidPreset.BOUNCY, reducedMotion = reducedMotion),
                            label = "dock_icon_lift",
                        )

                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .onPlaced { coords ->
                                    val leftPx = coords.positionInParent().x
                                    val widthPx = coords.size.width.toFloat()
                                    val existing = slotBounds[dest]
                                    if (existing == null || existing.leftPx != leftPx || existing.widthPx != widthPx) {
                                        slotBounds[dest] = DockSlotBounds(
                                            leftPx = leftPx,
                                            widthPx = widthPx,
                                        )
                                    }
                                }
                                .clip(ExpressiveShapes.Pill)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        if (!selected) {
                                            haptics.performExpressiveTick()
                                            onSelectDestination(dest)
                                        }
                                    },
                                )
                                .padding(horizontal = if (selected) 11.dp else 9.dp)
                                .testTag("nav_${dest.route}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = stringResource(dest.labelRes),
                                tint = contentColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        val s = iconScaleState.value
                                        scaleX = s
                                        scaleY = s
                                        translationY = iconLiftYState.value * density
                                    },
                            )
                            AnimatedVisibility(
                                visible = selected,
                                enter = SpringTransitions.springFadeIn(reducedMotion = reducedMotion) +
                                    expandHorizontally(
                                        animationSpec = FluidSpring.intSize(
                                            preset = FluidPreset.INTERACTIVE,
                                            reducedMotion = reducedMotion,
                                        ),
                                    ),
                                exit = SpringTransitions.springFadeOut(reducedMotion = reducedMotion) +
                                    shrinkHorizontally(
                                        animationSpec = FluidSpring.intSize(
                                            preset = FluidPreset.SNAPPY,
                                            reducedMotion = reducedMotion,
                                        ),
                                    ),
                            ) {
                                Text(
                                    text = stringResource(dest.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Apple Fluid Spring Morphing Speed-Dial FAB Menu.
 * Morphs from a squircle into a scalloped active medallion with elastic icon rotation and
 * staggered bottom-to-top spring fan-out choreography for every quick action pill.
 */
@Composable
fun ExpressiveMorphingSpeedDialFab(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onPasteClipboard: () -> Unit,
    onNewManualClip: () -> Unit,
    onAddImage: () -> Unit,
    onOpenTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    var actionDispatched by remember(expanded) { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) {
                SpringTransitions.springFadeIn(reducedMotion = true)
            } else {
                SpringTransitions.springFadeIn() +
                    slideInVertically(FluidSpring.intOffset(FluidPreset.BOUNCY)) { it / 4 } +
                    scaleIn(
                        animationSpec = FluidSpring.float(FluidPreset.BOUNCY),
                        initialScale = 0.90f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f),
                    )
            },
            exit = if (reducedMotion) {
                SpringTransitions.springFadeOut(reducedMotion = true)
            } else {
                SpringTransitions.springFadeOut() +
                    slideOutVertically(FluidSpring.intOffset(FluidPreset.SNAPPY)) { it / 5 } +
                    scaleOut(
                        animationSpec = FluidSpring.float(FluidPreset.SNAPPY),
                        targetScale = 0.92f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f),
                    )
            },
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpeedDialActionPill(
                    label = "Clipboard Tools",
                    icon = Icons.Rounded.Build,
                    onClick = {
                        if (!actionDispatched) {
                            actionDispatched = true
                            onToggleExpanded()
                            onOpenTools()
                        }
                    },
                    testTag = "speed_dial_tools",
                )
                SpeedDialActionPill(
                    label = "Import Image",
                    icon = Icons.Rounded.Image,
                    onClick = {
                        if (!actionDispatched) {
                            actionDispatched = true
                            onToggleExpanded()
                            onAddImage()
                        }
                    },
                    testTag = "speed_dial_image",
                )
                SpeedDialActionPill(
                    label = "Paste Clipboard",
                    icon = Icons.Rounded.ContentPaste,
                    onClick = {
                        if (!actionDispatched) {
                            actionDispatched = true
                            onToggleExpanded()
                            onPasteClipboard()
                        }
                    },
                    testTag = "speed_dial_paste",
                )
                SpeedDialActionPill(
                    label = "New Clip",
                    icon = Icons.Rounded.Create,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        if (!actionDispatched) {
                            actionDispatched = true
                            onToggleExpanded()
                            onNewManualClip()
                        }
                    },
                    testTag = "speed_dial_new_clip",
                )
            }
        }

        MorphingFabTrigger(
            expanded = expanded,
            reducedMotion = reducedMotion,
            onClick = {
                haptics.performExpressiveTick()
                onToggleExpanded()
            },
        )
    }
}

@Composable
private fun MorphingFabTrigger(
    expanded: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
) {
    val cornerRadius by animateDpAsState(
        targetValue = if (expanded) 31.dp else 20.dp,
        animationSpec = FluidSpring.dp(FluidPreset.BOUNCY, reducedMotion = reducedMotion),
        label = "fab_corner_morph",
    )
    val rotationState = animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = FluidSpring.float(FluidPreset.BOUNCY, reducedMotion = reducedMotion),
        label = "fab_icon_rotation",
    )
    val fabContainer by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = FluidSpring.color(FluidPreset.SNAPPY, reducedMotion = reducedMotion),
        label = "fab_bg",
    )
    val fabContent by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = FluidSpring.color(FluidPreset.SNAPPY, reducedMotion = reducedMotion),
        label = "fab_fg",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadius),
        color = fabContainer,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(62.dp)
            .expressivePressScale(pressedScale = 0.92f)
            .testTag("fab_new_clip"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = if (expanded) "Close quick actions" else "Open quick actions",
                tint = fabContent,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = rotationState.value },
            )
        }
    }
}

@Composable
private fun SpeedDialActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        onClick = onClick,
        shape = ExpressiveShapes.Pill,
        color = containerColor,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .expressivePressScale(pressedScale = 0.95f)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
        }
    }
}
