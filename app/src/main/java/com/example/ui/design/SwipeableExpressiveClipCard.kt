package com.example.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.domain.motion.FluidPreset
import com.example.domain.model.ClipItem
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveConfirm

/**
 * Adds Apple-grade physics-based swipe micro-interactions to any ClipCardItem:
 * - Swipe Right (Start -> End): Instant Copy to clipboard with elastic medallion bloom + haptic confirm + snap-back!
 * - Swipe Left (End -> Start): Quick Pin / Unpin toggle with angled spring tilt + haptic confirm + snap-back!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableExpressiveClipWrapper(
    clip: ClipItem,
    enabled: Boolean,
    onSwipeCopy: () -> Unit,
    onSwipeTogglePin: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(modifier = modifier) { content() }
        return
    }

    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val latestOnSwipeCopy by rememberUpdatedState(onSwipeCopy)
    val latestOnSwipeTogglePin by rememberUpdatedState(onSwipeTogglePin)

    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptics.performExpressiveConfirm()
                    latestOnSwipeCopy()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptics.performExpressiveConfirm()
                    latestOnSwipeTogglePin()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.26f },
    )

    val cardShape = if (clip.isPinned) ExpressiveShapes.ClipCardPinned else ExpressiveShapes.ClipCard

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier,
        backgroundContent = {
            val direction = swipeState.dismissDirection
            if (direction == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val isCopySwipe = direction == SwipeToDismissBoxValue.StartToEnd
            val isPinSwipe = direction == SwipeToDismissBoxValue.EndToStart
            val reachedTarget = swipeState.targetValue != SwipeToDismissBoxValue.Settled

            val bgColorState = animateColorAsState(
                targetValue = when {
                    isCopySwipe && reachedTarget -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    isCopySwipe -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    isPinSwipe && reachedTarget -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                    isPinSwipe -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                    else -> Color.Transparent
                },
                animationSpec = FluidSpring.color(FluidPreset.SNAPPY, reducedMotion = reducedMotion),
                label = "swipe_bg_color",
            )
            val iconScaleState = animateFloatAsState(
                targetValue = when {
                    reachedTarget -> 1.24f
                    isCopySwipe || isPinSwipe -> 1.04f
                    else -> 0.72f
                },
                animationSpec = FluidSpring.float(FluidPreset.BOUNCY, reducedMotion = reducedMotion),
                label = "swipe_icon_scale",
            )
            val pinRotationState = animateFloatAsState(
                targetValue = if (isPinSwipe && reachedTarget) -18f else 0f,
                animationSpec = FluidSpring.float(FluidPreset.BOUNCY, reducedMotion = reducedMotion),
                label = "swipe_pin_rot",
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cardShape)
                    .drawBehind { drawRect(bgColorState.value) }
                    .padding(horizontal = 22.dp),
                contentAlignment = if (isCopySwipe) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (isCopySwipe) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.graphicsLayer {
                            val s = iconScaleState.value
                            scaleX = s
                            scaleY = s
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (reachedTarget) {
                                FluidAnimatedCheckmarkCanvas(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = if (reachedTarget) "Release to Copy" else "Copy",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                } else if (isPinSwipe) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.graphicsLayer {
                            val s = iconScaleState.value
                            scaleX = s
                            scaleY = s
                        },
                    ) {
                        Text(
                            text = if (clip.isPinned) "Unpin" else "Pin",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = pinRotationState.value },
                            )
                        }
                    }
                }
            }
        },
        content = { content() },
    )
}
