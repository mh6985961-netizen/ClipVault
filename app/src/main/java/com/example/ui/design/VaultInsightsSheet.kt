package com.example.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.model.VaultStorageStats
import com.example.ui.components.ExpressiveMetricTile
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.components.clipTypeVisual
import com.example.ui.components.formatByteSize
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val InsightsHeaderCloverShape = SoftCloverShape()

private data class DayActivityBucket(
    val dayLabel: String,
    val count: Int,
)

/**
 * Interactive Material 3 Expressive Vault Insights Sheet with custom Canvas data visualizations:
 * - Animated Donut Ring Chart breaking down clips by content type
 * - 7-Day Capture Activity Bar Chart
 * - Most-Reused Clips Leaderboard with one-tap copy
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultInsightsModalSheet(
    clips: List<ClipItem>,
    stats: VaultStorageStats,
    onCopyClip: (ClipItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reducedMotion = LocalReducedMotion.current
    var animateIn by remember { mutableStateOf(reducedMotion) }
    var highlightedType by remember { mutableStateOf<ClipType?>(null) }

    LaunchedEffect(reducedMotion) { animateIn = true }

    val animProgressState = animateFloatAsState(
        targetValue = if (animateIn || reducedMotion) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else ExpressiveMotion.spatialSpring(),
        label = "insights_chart_reveal",
    )

    val typeDistribution = remember(clips) {
        ClipType.entries
            .map { type -> type to clips.count { it.type == type } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
    }

    val sevenDayBuckets = remember(clips) { buildLast7DaysActivity(clips) }
    val topReused = remember(clips) {
        clips.filter { !it.isSensitive }.sortedByDescending { it.copyCount }.take(4)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = ExpressiveShapes.BottomSheetTop,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("vault_insights_sheet"),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(InsightsHeaderCloverShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column {
                    Text(
                        text = "Vault Telemetry",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Activity & Insights",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Key Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveMetricTile(
                    value = stats.totalClips.toString(),
                    label = "Saved Clips",
                    icon = Icons.Rounded.Inventory2,
                    modifier = Modifier.weight(1f),
                )
                ExpressiveMetricTile(
                    value = formatByteSize(stats.estimatedBytes),
                    label = "Local Footprint",
                    icon = Icons.Rounded.Storage,
                    modifier = Modifier.weight(1f),
                )
            }

            // Donut Chart Breakdown
            ExpressiveSectionHeader(title = "Content Composition")
            ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                if (typeDistribution.isEmpty()) {
                    Text(
                        text = "Capture a few clips to visualize your clipboard composition.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                } else {
                    val visuals = typeDistribution.map { (type, count) ->
                        Triple(type, count, clipTypeVisual(type).contentColor)
                    }
                    val total = clips.size.coerceAtLeast(1).toFloat()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(126.dp)
                                .drawWithCache {
                                    val stroke = 16.dp.toPx()
                                    val inset = stroke / 2f + 4.dp.toPx()
                                    val arcTopLeft = Offset(inset, inset)
                                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                                    val normalStroke = Stroke(width = stroke, cap = StrokeCap.Round)
                                    val highlightedStroke = Stroke(width = stroke + 4.dp.toPx(), cap = StrokeCap.Round)
                                    onDrawBehind {
                                        val progress = animProgressState.value
                                        var startAngle = -90f
                                        val gapDegrees = if (visuals.size > 1) 4f else 0f
                                        for (i in visuals.indices) {
                                            val (type, count, color) = visuals[i]
                                            val sweep = ((count / total) * 360f * progress - gapDegrees)
                                                .coerceAtLeast(2f)
                                            val isDimmed = highlightedType != null && highlightedType != type
                                            drawArc(
                                                color = if (isDimmed) color.copy(alpha = 0.25f) else color,
                                                startAngle = startAngle,
                                                sweepAngle = sweep,
                                                useCenter = false,
                                                topLeft = arcTopLeft,
                                                size = arcSize,
                                                style = if (highlightedType == type) highlightedStroke else normalStroke,
                                            )
                                            startAngle += sweep + gapDegrees
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val focusedCount = highlightedType?.let { t ->
                                    typeDistribution.firstOrNull { it.first == t }?.second ?: 0
                                } ?: clips.size
                                Text(
                                    text = focusedCount.toString(),
                                    style = ClipVaultTextStyles.TabularMetricLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = highlightedType?.label ?: "Total",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            visuals.forEach { (type, count, color) ->
                                val pct = ((count / total) * 100).toInt()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ExpressiveShapes.Pill)
                                        .clickable {
                                            highlightedType = if (highlightedType == type) null else type
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(color),
                                        )
                                        Text(
                                            text = type.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = "$count ($pct%)",
                                        style = ClipVaultTextStyles.TabularMetricSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 7-Day Capture Activity Chart
            ExpressiveSectionHeader(title = "7-Day Capture Rhythm")
            ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                val maxBucket = remember(sevenDayBuckets) {
                    (sevenDayBuckets.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                }
                val barColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .drawWithCache {
                                val count = sevenDayBuckets.size.coerceAtLeast(1)
                                val slotWidth = size.width / count
                                val barWidth = (slotWidth * 0.48f).coerceAtMost(28.dp.toPx())
                                val maxBarHeight = size.height - 6.dp.toPx()
                                val minBarHeightPx = 10.dp.toPx()
                                val barCorner = CornerRadius(barWidth / 2f, barWidth / 2f)
                                val trackSize = Size(barWidth, maxBarHeight)
                                onDrawBehind {
                                    val progress = animProgressState.value
                                    for (index in sevenDayBuckets.indices) {
                                        val bucket = sevenDayBuckets[index]
                                        val x = slotWidth * index + (slotWidth - barWidth) / 2f
                                        drawRoundRect(
                                            color = trackColor,
                                            topLeft = Offset(x, 0f),
                                            size = trackSize,
                                            cornerRadius = barCorner,
                                        )
                                        val barH = if (bucket.count == 0) {
                                            0f
                                        } else {
                                            (maxBarHeight * (bucket.count.toFloat() / maxBucket.toFloat()) * progress)
                                                .coerceAtLeast(minBarHeightPx)
                                        }
                                        if (barH > 0f) {
                                            drawRoundRect(
                                                color = barColor,
                                                topLeft = Offset(x, maxBarHeight - barH),
                                                size = Size(barWidth, barH),
                                                cornerRadius = barCorner,
                                            )
                                        }
                                    }
                                }
                            },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        sevenDayBuckets.forEach { bucket ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = bucket.dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = bucket.count.toString(),
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Most Reused Clips
            if (topReused.isNotEmpty()) {
                ExpressiveSectionHeader(title = "Most Reused Snippets")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topReused.forEach { clip ->
                        Surface(
                            onClick = { onCopyClip(clip) },
                            shape = ExpressiveShapes.ToolTile,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = clip.title.ifBlank { clip.content.replace('\n', ' ') },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${clip.type.label} · Copied ${clip.copyCount}×",
                                        style = ClipVaultTextStyles.TabularMetricSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val dayLabelFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("EEE", Locale.getDefault())
}

private fun buildLast7DaysActivity(clips: List<ClipItem>): List<DayActivityBucket> {
    val formatter = dayLabelFormatter.get()!!
    val dayMillis = 24L * 60L * 60L * 1000L
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayStart = cal.timeInMillis
    return (6 downTo 0).map { daysAgo ->
        val start = todayStart - daysAgo * dayMillis
        val end = start + dayMillis
        val c = Calendar.getInstance().apply { timeInMillis = start }
        val count = clips.count { it.createdAt in start until end }
        DayActivityBucket(
            dayLabel = formatter.format(c.time).take(3),
            count = count,
        )
    }
}
