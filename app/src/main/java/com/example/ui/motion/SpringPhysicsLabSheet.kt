package com.example.ui.motion

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.domain.motion.FluidPhysicsEngine
import com.example.domain.motion.SpringConfig
import com.example.domain.motion.SpringPhysicsSolver
import com.example.domain.motion.SpringRegime
import com.example.domain.motion.SpringTokens
import com.example.ui.design.fluidTactilePress
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive Spring Physics Lab modal sheet accessible from Settings.
 *
 * Showcases ClipVault's custom closed-form damped harmonic oscillator library in real time:
 * - Select any semantic SpringToken preset or tune Response (seconds) & Damping Ratio (zeta).
 * - Live Canvas harmonic displacement & velocity waveform computed by [SpringPhysicsSolver].
 * - Real-time telemetry readout: Regime, Stiffness (k), Overshoot (%), Settling Time (ms).
 * - Interactive 2D Magnetic Spring Playground puck powered by [rememberPhysicsSpring2D] with
 *   real drag velocity handoff and mid-flight retarget pulse button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpringPhysicsLabModalSheet(
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current

    var selectedPresetName by remember { mutableStateOf("Bouncy") }
    var responseSeconds by remember { mutableFloatStateOf(SpringTokens.Bouncy.responseSeconds) }
    var dampingRatio by remember { mutableFloatStateOf(SpringTokens.Bouncy.dampingRatio) }

    val activeConfig = remember(responseSeconds, dampingRatio) {
        SpringConfig.fromResponse(
            responseSeconds = responseSeconds,
            dampingRatio = dampingRatio,
        )
    }

    val trajectory = remember(activeConfig) {
        SpringPhysicsSolver.sampleTrajectory(
            config = activeConfig,
            initialPosition = 0f,
            targetPosition = 1f,
            initialVelocity = 0f,
            durationSeconds = 1.25f,
            steps = 110,
        )
    }

    val puckSpring = rememberPhysicsSpring2D(
        initialOffset = Offset.Zero,
        config = activeConfig,
    )
    val retargetBarSpring = rememberPhysicsSpring(
        initialValue = 0f,
        config = activeConfig,
    )
    var pulseDirection by remember { mutableIntStateOf(1) }
    var rawDrag by remember { mutableStateOf(Offset.Zero) }
    var lastFlingSpeed by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(activeConfig) {
        puckSpring.updateConfig(activeConfig)
        retargetBarSpring.updateConfig(activeConfig)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("spring_physics_lab_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spring Physics Lab",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Analytical damped harmonic oscillator · Zero linear tweens",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Preset selector pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpringTokens.labPresets.forEach { (name, presetConfig) ->
                    val selected = selectedPresetName == name
                    val bg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = SpringTokens.Snappy.colorSpec(),
                        label = "lab_preset_bg_$name",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = SpringTokens.Snappy.colorSpec(),
                        label = "lab_preset_fg_$name",
                    )
                    Surface(
                        onClick = {
                            haptics.performExpressiveTick()
                            selectedPresetName = name
                            responseSeconds = presetConfig.responseSeconds
                            dampingRatio = presetConfig.dampingRatio
                            // Kick the puck gently so the user immediately feels the preset
                            puckSpring.impulse(Offset(x = 680f * pulseDirection, y = -280f))
                            pulseDirection = -pulseDirection
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = bg,
                        contentColor = fg,
                        modifier = Modifier
                            .fluidTactilePress()
                            .testTag("spring_preset_${name.lowercase().replace(" ", "_")}"),
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }

            // Live Harmonic Response Curve Canvas
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "HARMONIC STEP RESPONSE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val regimeColor = when (activeConfig.regime) {
                            SpringRegime.UNDERDAMPED -> MaterialTheme.colorScheme.primary
                            SpringRegime.CRITICALLY_DAMPED -> MaterialTheme.colorScheme.tertiary
                            SpringRegime.OVERDAMPED -> MaterialTheme.colorScheme.secondary
                        }
                        Surface(
                            shape = CircleShape,
                            color = regimeColor.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = activeConfig.regime.displayName,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = regimeColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    val curvePrimary = MaterialTheme.colorScheme.primary
                    val curveSecondary = MaterialTheme.colorScheme.tertiary
                    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .testTag("spring_waveform_canvas"),
                    ) {
                        val padLeft = 8.dp.toPx()
                        val padRight = 8.dp.toPx()
                        val padTop = 18.dp.toPx()
                        val padBottom = 16.dp.toPx()
                        val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                        val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                        // Map value in [-0.15 .. 1.45] to Y coordinates so overshoot above 1.0 is clearly visible
                        val minVal = -0.15f
                        val maxVal = 1.45f
                        fun mapY(v: Float): Float {
                            val norm = ((v - minVal) / (maxVal - minVal)).coerceIn(0f, 1f)
                            return padTop + chartH * (1f - norm)
                        }

                        // Target equilibrium dashed line (y = 1.0)
                        val targetY = mapY(1f)
                        drawLine(
                            color = gridColor,
                            start = Offset(padLeft, targetY),
                            end = Offset(padLeft + chartW, targetY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        )

                        // Baseline (y = 0.0)
                        val baseY = mapY(0f)
                        drawLine(
                            color = gridColor.copy(alpha = 0.55f),
                            start = Offset(padLeft, baseY),
                            end = Offset(padLeft + chartW, baseY),
                            strokeWidth = 1.dp.toPx(),
                        )

                        // Velocity envelope (subtle background stroke)
                        val maxVel = trajectory.maxOfOrNull { abs(it.velocity) }?.coerceAtLeast(1f) ?: 1f
                        val velPath = Path()
                        trajectory.forEachIndexed { idx, pt ->
                            val x = padLeft + (idx.toFloat() / (trajectory.size - 1).coerceAtLeast(1)) * chartW
                            val scaledVel = (pt.velocity / maxVel) * 0.55f
                            val y = mapY(scaledVel)
                            if (idx == 0) velPath.moveTo(x, y) else velPath.lineTo(x, y)
                        }
                        drawPath(
                            path = velPath,
                            color = curveSecondary.copy(alpha = 0.28f),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )

                        // Displacement curve + subtle area fill under curve
                        val dispPath = Path()
                        val areaPath = Path()
                        trajectory.forEachIndexed { idx, pt ->
                            val x = padLeft + (idx.toFloat() / (trajectory.size - 1).coerceAtLeast(1)) * chartW
                            val y = mapY(pt.position)
                            if (idx == 0) {
                                dispPath.moveTo(x, y)
                                areaPath.moveTo(x, baseY)
                                areaPath.lineTo(x, y)
                            } else {
                                dispPath.lineTo(x, y)
                                areaPath.lineTo(x, y)
                            }
                        }
                        areaPath.lineTo(padLeft + chartW, baseY)
                        areaPath.close()

                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    curvePrimary.copy(alpha = 0.22f),
                                    Color.Transparent,
                                ),
                                startY = padTop,
                                endY = baseY,
                            ),
                        )
                        drawPath(
                            path = dispPath,
                            color = curvePrimary,
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    // 4 Live Physics Telemetry Badges
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PhysicsMetricPill(
                            label = "Stiffness k",
                            value = "${activeConfig.stiffness.roundToInt()}",
                            modifier = Modifier.weight(1f),
                        )
                        PhysicsMetricPill(
                            label = "Damping ζ",
                            value = String.format("%.2f", activeConfig.dampingRatio),
                            modifier = Modifier.weight(1f),
                        )
                        PhysicsMetricPill(
                            label = "Overshoot",
                            value = "${activeConfig.overshootPercent.roundToInt()}%",
                            modifier = Modifier.weight(1f),
                        )
                        PhysicsMetricPill(
                            label = "Settle",
                            value = "${activeConfig.estimatedSettlingTimeMs}ms",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Interactive 2D Magnetic Spring Playground
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Interactive 2D Spring Stage",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Drag & fling the magnetic puck to feel velocity handoff",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (lastFlingSpeed > 20f) {
                            Text(
                                text = "${lastFlingSpeed.roundToInt()} px/s",
                                style = ClipVaultTextStyles.MonoBadge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    val tetherColor = MaterialTheme.colorScheme.primary
                    val stageBg = MaterialTheme.colorScheme.surface
                    val stageBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(stageBg)
                            .testTag("spring_2d_playground"),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Subtle concentric target crosshair & live elastic tether line
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            drawRoundRect(
                                color = stageBorder,
                                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                            drawCircle(
                                color = stageBorder,
                                radius = 26.dp.toPx(),
                                center = center,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                            drawCircle(
                                color = stageBorder.copy(alpha = 0.55f),
                                radius = 56.dp.toPx(),
                                center = center,
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                                ),
                            )
                            val puckPos = Offset(
                                x = center.x + puckSpring.offset.x,
                                y = center.y + puckSpring.offset.y,
                            )
                            if (puckSpring.offset.getDistance() > 2f) {
                                drawLine(
                                    color = tetherColor.copy(alpha = 0.42f),
                                    start = center,
                                    end = puckPos,
                                    strokeWidth = 2.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // Draggable Magnetic Puck driven by our custom Spring2DSolver
                        val speedStretch = FluidPhysicsEngine.liquidStretchFactor(
                            travelFraction = puckSpring.kineticIntensity,
                            maxStretch = 1.14f,
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .size(62.dp)
                                .offset {
                                    IntOffset(
                                        x = puckSpring.offset.x.roundToInt(),
                                        y = puckSpring.offset.y.roundToInt(),
                                    )
                                }
                                .graphicsLayer {
                                    scaleX = speedStretch.scaleX
                                    scaleY = speedStretch.scaleY
                                }
                                .pointerInput(activeConfig) {
                                    val tracker = VelocityTracker()
                                    detectDragGestures(
                                        onDragStart = {
                                            haptics.performExpressiveTick()
                                            tracker.resetTracking()
                                            rawDrag = puckSpring.offset
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            rawDrag = Offset(rawDrag.x + dragAmount.x, rawDrag.y + dragAmount.y)
                                            val rx = FluidPhysicsEngine.rubberBandOffset(rawDrag.x, 128f)
                                            val ry = FluidPhysicsEngine.rubberBandOffset(rawDrag.y, 70f)
                                            puckSpring.snapTo(Offset(rx, ry))
                                        },
                                        onDragEnd = {
                                            val v = tracker.calculateVelocity()
                                            val handoff = Offset(
                                                x = v.x.coerceIn(-2800f, 2800f),
                                                y = v.y.coerceIn(-2800f, 2800f),
                                            )
                                            lastFlingSpeed = handoff.getDistance()
                                            haptics.performExpressiveConfirm()
                                            puckSpring.animateTo(
                                                target = Offset.Zero,
                                                initialVelocity = handoff,
                                                config = activeConfig,
                                            )
                                        },
                                        onDragCancel = {
                                            puckSpring.animateTo(
                                                target = Offset.Zero,
                                                config = activeConfig,
                                            )
                                        },
                                    )
                                }
                                .testTag("spring_magnetic_puck"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenWith,
                                    contentDescription = "Drag magnetic spring puck",
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }

                    // Mid-flight Retargeting Demo Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(
                            onClick = {
                                haptics.performExpressiveTick()
                                val nextTarget = if (retargetBarSpring.target > 0.5f) 0f else 1f
                                retargetBarSpring.animateTo(targetValue = nextTarget, config = activeConfig)
                                puckSpring.impulse(Offset(x = 920f * pulseDirection, y = -360f))
                                pulseDirection = -pulseDirection
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fluidTactilePress()
                                .testTag("spring_retarget_pulse_button"),
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Retarget Pulse")
                        }

                        // Live horizontal indicator dot showing mid-flight velocity continuity
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val trackPadding = 16.dp.toPx()
                                val usableW = (size.width - trackPadding * 2f).coerceAtLeast(1f)
                                val dotX = trackPadding + (retargetBarSpring.value.coerceIn(-0.18f, 1.18f) * usableW)
                                drawLine(
                                    color = stageBorder,
                                    start = Offset(trackPadding, size.height / 2f),
                                    end = Offset(size.width - trackPadding, size.height / 2f),
                                    strokeWidth = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                                drawCircle(
                                    color = tetherColor,
                                    radius = 9.dp.toPx(),
                                    center = Offset(dotX.coerceIn(9.dp.toPx(), size.width - 9.dp.toPx()), size.height / 2f),
                                )
                            }
                        }
                    }
                }
            }

            // Physical Parameter Sliders (Response & Damping Ratio)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Fine-Tune Oscillator",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Surface(
                            onClick = {
                                haptics.performExpressiveTick()
                                selectedPresetName = "Bouncy"
                                responseSeconds = SpringTokens.Bouncy.responseSeconds
                                dampingRatio = SpringTokens.Bouncy.dampingRatio
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fluidTactilePress(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // Response period slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Response Period", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = String.format("%.2fs", responseSeconds),
                            style = ClipVaultTextStyles.MonoBadge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = responseSeconds,
                        onValueChange = {
                            selectedPresetName = "Custom"
                            responseSeconds = it
                        },
                        valueRange = 0.14f..0.85f,
                        modifier = Modifier.testTag("spring_response_slider"),
                    )

                    // Damping ratio slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Damping Ratio (ζ)", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = String.format("%.2f", dampingRatio),
                            style = ClipVaultTextStyles.MonoBadge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = dampingRatio,
                        onValueChange = {
                            selectedPresetName = "Custom"
                            dampingRatio = it
                        },
                        valueRange = 0.35f..1.35f,
                        modifier = Modifier.testTag("spring_damping_slider"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PhysicsMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = ClipVaultTextStyles.MonoBadge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
