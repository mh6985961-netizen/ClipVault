package com.example.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.domain.motion.FluidPhysicsEngine
import com.example.domain.motion.FluidPreset
import com.example.ui.theme.performExpressiveConfirm
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Elastic Apple Pull-to-Capture wrapper for ClipVault's Home feed.
 *
 * Uses Apple's logarithmic rubber-banding formula ([FluidPhysicsEngine.rubberBandOffset])
 * when the user overscrolls downward at the top of the list:
 * - Organic radial capture progress ring blooms from the top edge.
 * - Fires a crisp haptic detent upon reaching 100% pull threshold.
 * - Releases with interruptible BOUNCY spring physics and captures the system clipboard!
 */
@Composable
fun FluidPullToCaptureContainer(
    enabled: Boolean = true,
    onCaptureTriggered: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()

    val triggerThresholdPx = with(density) { 84.dp.toPx() }
    val maxStretchDimensionPx = with(density) { 148.dp.toPx() }

    val visualPullState = remember { mutableFloatStateOf(0f) }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var thresholdReached by remember { mutableStateOf(false) }
    var releaseAnimJob by remember { mutableStateOf<Job?>(null) }

    val nestedScrollConnection = remember(enabled, triggerThresholdPx, maxStretchDimensionPx, reducedMotion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || source != NestedScrollSource.UserInput) return Offset.Zero
                // If user is pushing back upward while pulled down, consume smoothly first
                if (available.y < 0f && rawPullPx > 0f) {
                    releaseAnimJob?.cancel()
                    val nextRaw = (rawPullPx + available.y).coerceAtLeast(0f)
                    val consumedY = nextRaw - rawPullPx
                    rawPullPx = nextRaw
                    val damped = FluidPhysicsEngine.rubberBandOffset(rawPullPx, maxStretchDimensionPx)
                    thresholdReached = damped >= triggerThresholdPx
                    visualPullState.floatValue = damped
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!enabled || source != NestedScrollSource.UserInput) return Offset.Zero
                // Top-of-list overscroll downward
                if (available.y > 0f) {
                    releaseAnimJob?.cancel()
                    rawPullPx += available.y
                    val damped = FluidPhysicsEngine.rubberBandOffset(rawPullPx, maxStretchDimensionPx)
                    val crossed = damped >= triggerThresholdPx
                    if (crossed && !thresholdReached) {
                        haptics.performExpressiveConfirm()
                    }
                    thresholdReached = crossed
                    visualPullState.floatValue = damped
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPullPx > 0f) {
                    val shouldTrigger = thresholdReached
                    rawPullPx = 0f
                    thresholdReached = false
                    if (shouldTrigger) {
                        onCaptureTriggered()
                    }
                    if (reducedMotion) {
                        visualPullState.floatValue = 0f
                    } else {
                        releaseAnimJob?.cancel()
                        val startPull = visualPullState.floatValue
                        releaseAnimJob = scope.launch {
                            val anim = Animatable(startPull)
                            anim.animateTo(0f, FluidSpring.float(FluidPreset.BOUNCY)) {
                                visualPullState.floatValue = value
                            }
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    val showIndicator by remember {
        derivedStateOf { visualPullState.floatValue > 4f }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
    ) {
        // Elastic content container translates purely in graphicsLayer without recomposing or re-measuring content()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = visualPullState.floatValue * 0.62f
                },
        ) {
            content()
        }

        if (showIndicator) {
            PullToCaptureIndicator(
                pullPxProvider = { visualPullState.floatValue },
                triggerThresholdPx = triggerThresholdPx,
                thresholdReached = thresholdReached,
            )
        }
    }
}

@Composable
private fun PullToCaptureIndicator(
    pullPxProvider: () -> Float,
    triggerThresholdPx: Float,
    thresholdReached: Boolean,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val sweepBrush = remember(primary, tertiary) {
        Brush.sweepGradient(listOf(primary, tertiary, primary))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp)
            .graphicsLayer {
                val activePull = pullPxProvider()
                val p = (activePull / triggerThresholdPx).coerceIn(0f, 1f)
                alpha = (p * 1.4f).coerceIn(0f, 1f)
                val scale = 0.72f + 0.28f * p
                scaleX = scale
                scaleY = scale
                translationY = activePull * 0.22f
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = if (thresholdReached) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shadowElevation = 10.dp,
            modifier = Modifier.testTag("pull_to_capture_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = 2.6.dp.toPx()
                        val inset = sw / 2f
                        val arcSize = Size(size.width - sw, size.height - sw)
                        val progress = (pullPxProvider() / triggerThresholdPx).coerceIn(0f, 1f)
                        drawArc(
                            color = track,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = sw, cap = StrokeCap.Round),
                        )
                        drawArc(
                            brush = sweepBrush,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = sw, cap = StrokeCap.Round),
                        )
                    }
                    if (thresholdReached) {
                        FluidAnimatedCheckmarkCanvas(
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(13.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

                Text(
                    text = if (thresholdReached) "Release to paste clip" else "Pull to capture clipboard",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (thresholdReached) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}
