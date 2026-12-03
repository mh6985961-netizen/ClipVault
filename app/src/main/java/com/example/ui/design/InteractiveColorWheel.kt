package com.example.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.SeedPaletteEngine
import com.example.ui.theme.VaultSurfaceStyle
import com.example.ui.theme.performExpressiveTick
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive 360-degree chromatic seed color ring rendered in Jetpack Compose Canvas.
 * Supports direct tap and smooth orbital drag gestures with stepped haptic ticks every 15 degrees.
 */
@Composable
fun InteractiveSeedColorWheel(
    currentHue: Float,
    isCustomActive: Boolean,
    onHueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var lastHapticSector by remember { mutableIntStateOf((currentHue / 15f).toInt()) }

    val sweepColors = remember {
        (0..360 step 15).map { deg ->
            SeedPaletteEngine.hslToColor(deg.toFloat(), 0.78f, 0.54f)
        }
    }
    val thumbColor = remember(currentHue) {
        SeedPaletteEngine.hslToColor(currentHue, 0.80f, 0.50f)
    }
    val surfaceBorder = MaterialTheme.colorScheme.surfaceContainerLowest
    val trackShadow = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    val coreScale by animateFloatAsState(
        targetValue = if (isCustomActive) 1.0f else 0.94f,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "wheel_core_scale",
    )

    fun updateFromPoint(offset: Offset, width: Float, height: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val radians = atan2(offset.y - cy, offset.x - cx)
        val degrees = SeedPaletteEngine.normalizeHue(((radians * 180.0 / PI).toFloat() + 360f) % 360f)
        val sector = (degrees / 15f).toInt()
        if (sector != lastHapticSector) {
            lastHapticSector = sector
            haptics.performExpressiveTick()
        }
        onHueChanged(degrees)
    }

    Box(
        modifier = modifier
            .size(196.dp)
            .testTag("theme_studio_color_wheel"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        updateFromPoint(offset, size.width.toFloat(), size.height.toFloat())
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        updateFromPoint(change.position, size.width.toFloat(), size.height.toFloat())
                    }
                },
        ) {
            val ringStroke = 22.dp.toPx()
            val radius = (size.minDimension - ringStroke) / 2f - 8.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer subtle bezel ring
            drawCircle(
                color = trackShadow,
                radius = radius + ringStroke / 2f + 2.dp.toPx(),
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )

            // Continuous 360-degree chromatic spectrum ring
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = sweepColors,
                    center = center,
                ),
                radius = radius,
                center = center,
                style = Stroke(width = ringStroke, cap = StrokeCap.Round),
            )

            // Active draggable indicator thumb on the orbital ring
            val angleRad = currentHue * (PI / 180.0)
            val thumbCenter = Offset(
                x = center.x + (radius * cos(angleRad)).toFloat(),
                y = center.y + (radius * sin(angleRad)).toFloat(),
            )
            drawCircle(
                color = surfaceBorder,
                radius = 15.dp.toPx(),
                center = thumbCenter,
            )
            drawCircle(
                color = thumbColor,
                radius = 10.5.dp.toPx(),
                center = thumbCenter,
            )
        }

        // Expressive Scalloped Center Medallion showing live degree & hex
        Box(
            modifier = Modifier
                .size((98f * coreScale).dp)
                .clip(ScallopedMedallionShape(lobes = 10, amplitudeFraction = 0.08f))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${currentHue.roundToInt()}°",
                    style = ClipVaultTextStyles.TabularMetricLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = if (isCustomActive) SeedPaletteEngine.formatHex(MaterialTheme.colorScheme.primary) else "Curated",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

/**
 * Miniature Canvas thumbnail previewing each VaultSurfaceStyle atmospheric treatment.
 */
@Composable
fun SurfaceStylePreviewCanvas(
    style: VaultSurfaceStyle,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLowest
    val primaryGlow = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    val tertiaryGlow = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
    val dotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
    ) {
        val w = size.width
        val h = size.height
        when (style) {
            VaultSurfaceStyle.EDITORIAL_PAPER -> {
                drawCircle(
                    brush = Brush.radialGradient(listOf(primaryGlow, Color.Transparent), Offset(w * 0.82f, h * 0.2f), w * 0.6f),
                    radius = w * 0.6f,
                    center = Offset(w * 0.82f, h * 0.2f),
                )
                val step = 10.dp.toPx()
                var y = step
                while (y < h) {
                    var x = step
                    while (x < w) {
                        drawCircle(color = dotColor, radius = 1.dp.toPx(), center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }

            VaultSurfaceStyle.AURORA_GLASS -> {
                drawCircle(
                    brush = Brush.radialGradient(listOf(primaryGlow, Color.Transparent), Offset(w * 0.22f, h * 0.3f), w * 0.65f),
                    radius = w * 0.65f,
                    center = Offset(w * 0.22f, h * 0.3f),
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(tertiaryGlow, Color.Transparent), Offset(w * 0.82f, h * 0.72f), w * 0.65f),
                    radius = w * 0.65f,
                    center = Offset(w * 0.82f, h * 0.72f),
                )
            }

            VaultSurfaceStyle.ARCHITECTURAL_GRID -> {
                val step = 12.dp.toPx()
                var x = step
                while (x < w) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
                    x += step
                }
                var y = step
                while (y < h) {
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                    y += step
                }
                drawCircle(
                    color = dotColor,
                    radius = h * 0.55f,
                    center = Offset(w * 0.85f, h * 0.25f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }

            VaultSurfaceStyle.MINIMAL_ZEN -> {
                drawCircle(
                    brush = Brush.radialGradient(listOf(primaryGlow.copy(alpha = 0.35f), Color.Transparent), Offset(w * 0.5f, 0f), w * 0.75f),
                    radius = w * 0.75f,
                    center = Offset(w * 0.5f, 0f),
                )
            }
        }
    }
}

/**
 * Interactive Material 3 Tonal Token Ramp letting users inspect and copy any active
 * color token's hex code directly to the clipboard.
 */
@Composable
fun TonalTokenStrip(
    onCopyHex: (label: String, hex: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = listOf(
        Triple("Primary", scheme.primary, scheme.onPrimary),
        Triple("Container", scheme.primaryContainer, scheme.onPrimaryContainer),
        Triple("Secondary", scheme.secondary, scheme.onSecondary),
        Triple("Tertiary", scheme.tertiary, scheme.onTertiary),
        Triple("Surface", scheme.surfaceContainerHigh, scheme.onSurface),
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tokens.forEach { (label, fill, onFill) ->
            val hex = remember(fill) { SeedPaletteEngine.formatHex(fill) }
            Surface(
                shape = ContinuousSquircleShape(exponent = 4.0f),
                color = fill,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clickable { onCopyHex(label, hex) }
                    .testTag("token_swatch_${label.lowercase()}"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = onFill,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = hex.removePrefix("#"),
                        style = ClipVaultTextStyles.TabularMetricSmall,
                        color = onFill.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
