package com.example.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.model.VaultStorageStats
import com.example.ui.components.formatByteSize
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.VaultSurfaceStyle
import com.example.ui.theme.expressivePressScale

/**
 * Full-bleed atmospheric Canvas surface giving ClipVault a refined, tactile studio depth
 * across four selectable architectural surface styles derived strictly from the active
 * Material 3 ColorScheme.
 */
@Composable
fun VaultAmbientBackdrop(
    reducedMotion: Boolean,
    surfaceStyle: VaultSurfaceStyle = VaultSurfaceStyle.EDITORIAL_PAPER,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
    val secondaryGlow = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
    val tertiaryGlow = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f)
    val dotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val gridMajorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val gridMinorColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        // Isolate static atmospheric gradients/grid in its own RenderNode layer so scrolling and
        // tab animations in `content()` never re-record or re-issue background draw commands.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .drawWithCache {
                val w = size.width
                val h = size.height

                when (surfaceStyle) {
                    VaultSurfaceStyle.EDITORIAL_PAPER -> {
                        val halo1Center = Offset(w * 0.88f, h * 0.11f)
                        val halo1Radius = w * 0.72f
                        val halo1Brush = Brush.radialGradient(
                            colors = listOf(primaryGlow, Color.Transparent),
                            center = halo1Center,
                            radius = halo1Radius.coerceAtLeast(1f),
                        )

                        val halo2Center = Offset(w * 0.12f, h * 0.42f)
                        val halo2Radius = w * 0.58f
                        val halo2Brush = Brush.radialGradient(
                            colors = listOf(tertiaryGlow, Color.Transparent),
                            center = halo2Center,
                            radius = halo2Radius.coerceAtLeast(1f),
                        )

                        val spacing = 26.dp.toPx()
                        val dotDiameter = 2.dp.toPx()
                        val maxY = (h * 0.36f).coerceAtMost(320.dp.toPx())
                        val colCount = ((w - spacing) / spacing).toInt().coerceAtLeast(0) +
                            if (spacing < w) 1 else 0
                        val rowCount = ((maxY - spacing) / spacing).toInt().coerceAtLeast(0) +
                            if (spacing < maxY) 1 else 0
                        val dotRows = Array(rowCount) { r ->
                            val rowY = spacing * (r + 1)
                            val alphaFade = (1f - (rowY / maxY)).coerceIn(0f, 1f)
                            val rowColor = dotColor.copy(alpha = dotColor.alpha * alphaFade)
                            val points = List(colCount) { c -> Offset(spacing * (c + 1), rowY) }
                            rowColor to points
                        }

                        onDrawBehind {
                            drawCircle(brush = halo1Brush, radius = halo1Radius, center = halo1Center)
                            drawCircle(brush = halo2Brush, radius = halo2Radius, center = halo2Center)
                            for (row in dotRows) {
                                if (row.second.isNotEmpty()) {
                                    drawPoints(
                                        points = row.second,
                                        pointMode = PointMode.Points,
                                        color = row.first,
                                        strokeWidth = dotDiameter,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }
                    }

                    VaultSurfaceStyle.AURORA_GLASS -> {
                        val orb1 = Offset(w * 0.22f, h * 0.14f)
                        val orb1R = w * 0.85f
                        val orb1Brush = Brush.radialGradient(
                            colors = listOf(primaryGlow.copy(alpha = 0.42f), Color.Transparent),
                            center = orb1,
                            radius = orb1R.coerceAtLeast(1f),
                        )
                        val orb2 = Offset(w * 0.85f, h * 0.26f)
                        val orb2R = w * 0.76f
                        val orb2Brush = Brush.radialGradient(
                            colors = listOf(tertiaryGlow.copy(alpha = 0.36f), Color.Transparent),
                            center = orb2,
                            radius = orb2R.coerceAtLeast(1f),
                        )
                        val orb3 = Offset(w * 0.50f, h * 0.78f)
                        val orb3R = w * 0.90f
                        val orb3Brush = Brush.radialGradient(
                            colors = listOf(secondaryGlow.copy(alpha = 0.34f), Color.Transparent),
                            center = orb3,
                            radius = orb3R.coerceAtLeast(1f),
                        )

                        onDrawBehind {
                            drawCircle(brush = orb1Brush, radius = orb1R, center = orb1)
                            drawCircle(brush = orb2Brush, radius = orb2R, center = orb2)
                            drawCircle(brush = orb3Brush, radius = orb3R, center = orb3)
                        }
                    }

                    VaultSurfaceStyle.ARCHITECTURAL_GRID -> {
                        val step = 32.dp.toPx()
                        val strokeThin = 0.8.dp.toPx()
                        val maxGridY = (h * 0.56f).coerceAtMost(480.dp.toPx()).coerceAtLeast(1f)
                        val vCount = if (step < w) ((w - step) / step).toInt() + 1 else 0
                        val vColXs = FloatArray(vCount) { idx -> step * (idx + 1) }
                        val vColBrushes = Array(vCount) { idx ->
                            val lineColor = if ((idx + 1) % 4 == 0) gridMajorColor else gridMinorColor
                            Brush.verticalGradient(
                                colors = listOf(lineColor, Color.Transparent),
                                startY = 0f,
                                endY = maxGridY,
                            )
                        }
                        val hCount = if (step < maxGridY) ((maxGridY - step) / step).toInt() + 1 else 0
                        val hRowYs = FloatArray(hCount) { idx -> step * (idx + 1) }
                        val hRowColors = Array(hCount) { idx ->
                            val y = hRowYs[idx]
                            val fade = (1f - y / maxGridY).coerceIn(0f, 1f)
                            val base = if ((idx + 1) % 4 == 0) gridMajorColor else gridMinorColor
                            base.copy(alpha = base.alpha * fade)
                        }
                        val arcCenter = Offset(w * 0.92f, h * 0.08f)
                        val arcColor = gridMajorColor.copy(alpha = 0.14f)
                        val arcRadius = w * 0.34f
                        val arcStroke = Stroke(width = 1.2.dp.toPx())

                        onDrawBehind {
                            for (i in vColXs.indices) {
                                val x = vColXs[i]
                                drawLine(
                                    brush = vColBrushes[i],
                                    start = Offset(x, 0f),
                                    end = Offset(x, maxGridY),
                                    strokeWidth = strokeThin,
                                )
                            }
                            for (i in hRowYs.indices) {
                                val y = hRowYs[i]
                                drawLine(
                                    color = hRowColors[i],
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = strokeThin,
                                )
                            }
                            drawCircle(
                                color = arcColor,
                                radius = arcRadius,
                                center = arcCenter,
                                style = arcStroke,
                            )
                        }
                    }

                    VaultSurfaceStyle.MINIMAL_ZEN -> {
                        val topCenter = Offset(w * 0.5f, 0f)
                        val zenRadius = w * 0.95f
                        val zenBrush = Brush.radialGradient(
                            colors = listOf(primaryGlow.copy(alpha = 0.14f), Color.Transparent),
                            center = topCenter,
                            radius = zenRadius.coerceAtLeast(1f),
                        )
                        onDrawBehind {
                            drawCircle(brush = zenBrush, radius = zenRadius, center = topCenter)
                        }
                    }
                }
            },
        )
        content()
    }
}

/**
 * Calm, streamlined Material 3 Expressive Hero Vault Card shown once clips exist.
 * Combines a sleek radial capacity ring, compact vault stats, a single Paste action,
 * and a thin segmented composition bar. Tap anywhere on the card to open full Insights.
 */
@Composable
fun ExpressiveHeroVaultCard(
    stats: VaultStorageStats,
    maxHistoryItems: Int,
    clips: List<ClipItem>,
    captureEnabled: Boolean,
    appLockEnabled: Boolean,
    reducedMotion: Boolean,
    onPasteNow: () -> Unit,
    onOpenInsights: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ClipVaultThemeTokens.extendedColors
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val tertiary = MaterialTheme.colorScheme.tertiary

    val targetFill = (stats.totalClips.toFloat() / maxHistoryItems.coerceAtLeast(1).toFloat())
        .coerceIn(if (stats.totalClips > 0) 0.06f else 0f, 1f)
    val animatedFillState = animateFloatAsState(
        targetValue = targetFill,
        animationSpec = if (reducedMotion) snap() else ExpressiveMotion.spatialSpring(),
        label = "vault_gauge_sweep",
    )

    val typeCounts = remember(clips) {
        var textCount = 0
        var linkCount = 0
        var codeCount = 0
        var imageCount = 0
        var otherCount = 0
        for (clip in clips) {
            when (clip.type) {
                ClipType.TEXT -> textCount++
                ClipType.LINK -> linkCount++
                ClipType.CODE -> codeCount++
                ClipType.IMAGE -> imageCount++
                ClipType.EMAIL, ClipType.PHONE, ClipType.FILE -> otherCount++
            }
        }
        intArrayOf(textCount, linkCount, codeCount, imageCount, otherCount)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(pressedScale = 0.985f, enableTilt = false)
            .clickable(onClick = onOpenInsights)
            .testTag("hero_vault_card"),
        shape = ExpressiveShapes.HeroBanner,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Compact Radial Capacity Ring
                val arcSweepBrush = remember(primary, tertiary) {
                    Brush.sweepGradient(colors = listOf(primary, tertiary, primary))
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .drawWithCache {
                            val strokeW = 5.5.dp.toPx()
                            val inset = strokeW / 2f + 1.dp.toPx()
                            val arcTopLeft = Offset(inset, inset)
                            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                            val ringStroke = Stroke(width = strokeW, cap = StrokeCap.Round)
                            onDrawBehind {
                                drawArc(
                                    color = surfaceHigh,
                                    startAngle = 135f,
                                    sweepAngle = 270f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = ringStroke,
                                )
                                drawArc(
                                    brush = arcSweepBrush,
                                    startAngle = 135f,
                                    sweepAngle = 270f * animatedFillState.value,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = ringStroke,
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    FluidNumberTicker(
                        value = stats.totalClips,
                        style = ClipVaultTextStyles.TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // Clean Telemetry Summary
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${stats.totalClips} ${if (stats.totalClips == 1) "clip" else "clips"} stored",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (appLockEnabled) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "App Lock Enabled",
                                tint = primary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Text(
                        text = "${stats.pinnedClips} pinned · ${stats.favoriteClips} fav · ${formatByteSize(stats.estimatedBytes)}",
                        style = ClipVaultTextStyles.TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Single Calm Paste Action Pill
                Button(
                    onClick = onPasteNow,
                    shape = ExpressiveShapes.Pill,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("hero_paste_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Paste", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Thin Segmented Type Composition Strip
            if (clips.isNotEmpty()) {
                val total = clips.size.toFloat()
                val segments = remember(typeCounts, primary, tertiary, extended) {
                    listOf(
                        typeCounts[0] to primary,
                        typeCounts[1] to extended.onLinkContainer,
                        typeCounts[2] to extended.onCodeContainer,
                        typeCounts[3] to tertiary,
                        typeCounts[4] to extended.onEmailContainer,
                    ).filter { it.first > 0 }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .drawWithCache {
                            val gap = 4.dp.toPx()
                            val minSegW = 8.dp.toPx()
                            val pillCorner = CornerRadius(size.height / 2f, size.height / 2f)
                            onDrawBehind {
                                val usableWidth =
                                    (size.width - gap * (segments.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
                                var cursorX = 0f
                                for (i in segments.indices) {
                                    val (count, segColor) = segments[i]
                                    val segW = (usableWidth * (count / total)).coerceAtLeast(minSegW)
                                    drawRoundRect(
                                        color = segColor,
                                        topLeft = Offset(cursorX, 0f),
                                        size = Size(segW.coerceAtMost(size.width - cursorX), size.height),
                                        cornerRadius = pillCorner,
                                    )
                                    cursorX += segW + gap
                                }
                            }
                        },
                )
            }
        }
    }
}
