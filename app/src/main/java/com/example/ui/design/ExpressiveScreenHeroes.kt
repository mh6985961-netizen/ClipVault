package com.example.ui.design

import com.example.ui.motion.SpringTransitions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.model.VaultStorageStats
import com.example.domain.model.countWords
import com.example.ui.components.clipTypeVisual
import com.example.ui.components.collectionIconForKey
import com.example.ui.components.formatByteSize
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val sharedHeroSensitiveDetector = SensitiveContentDetector()

/**
 * Sculpted archival folder silhouette with an integrated top-left filing tab
 * and smooth continuous shoulder curve. Gives Collection cards unmistakable physical craft.
 */
class ArchivalFolderTabShape(
    private val cornerRadius: Dp = 24.dp,
    private val tabHeight: Dp = 12.dp,
    private val tabWidthFraction: Float = 0.44f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = with(density) {
        val w = size.width
        val h = size.height
        val cr = cornerRadius.toPx().coerceAtMost(min(w, h) / 4f)
        val th = tabHeight.toPx().coerceAtMost(h * 0.16f)
        val tabEnd = (w * tabWidthFraction).coerceIn(cr * 1.5f, w - cr * 2.2f)
        val slopeW = (th * 1.65f).coerceAtMost((w - tabEnd - cr) * 0.65f)

        val path = Path().apply {
            // Start on left edge below top-left corner of the folder tab
            moveTo(0f, cr)
            // Top-left corner of tab
            arcTo(
                rect = Rect(0f, 0f, cr * 2f, cr * 2f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            // Top edge of tab
            lineTo(tabEnd - slopeW * 0.35f, 0f)
            // Smooth cubic S-curve shoulder dropping from tab to main folder body
            cubicTo(
                x1 = tabEnd + slopeW * 0.18f,
                y1 = 0f,
                x2 = tabEnd + slopeW * 0.28f,
                y2 = th,
                x3 = tabEnd + slopeW,
                y3 = th,
            )
            // Main top edge to top-right corner
            lineTo(w - cr, th)
            arcTo(
                rect = Rect(w - cr * 2f, th, w, th + cr * 2f),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            // Right edge
            lineTo(w, h - cr)
            // Bottom-right corner
            arcTo(
                rect = Rect(w - cr * 2f, h - cr * 2f, w, h),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            // Bottom edge
            lineTo(cr, h)
            // Bottom-left corner
            arcTo(
                rect = Rect(0f, h - cr * 2f, cr * 2f, h),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            close()
        }
        Outline.Generic(path)
    }
}

/**
 * Shared editorial screen header used across non-Home screens to maintain exact visual
 * consistency with ClipVault's calm Dashboard identity header.
 */
@Composable
fun ExpressiveScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            trailing()
        }
    }
}

/**
 * Circular 44.dp tonal action button matching the Home header's Insights & Settings buttons.
 */
@Composable
fun ExpressiveHeaderCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    testTag: String? = null,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "header_circle_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "header_circle_fg",
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        border = if (highlighted) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        },
        modifier = modifier
            .size(48.dp)
            .expressivePressScale(pressedScale = 0.93f)
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// =================================================================================================
// 1. COLLECTIONS ATELIER HERO + SCULPTED ARCHIVAL FOLDER CARDS
// =================================================================================================

/**
 * Bespoke Editorial Hero Card for CollectionsScreen.
 * Mirrors the Home Dashboard's ExpressiveHeroVaultCard with a custom Canvas Organization Ratio
 * radial gauge, subtle ambient tonal glow, tabular metrics, pill CTA, and a multi-color
 * proportional distribution bar across collections.
 */
@Composable
fun CollectionsAtelierHeroCard(
    collections: List<ClipCollection>,
    totalVaultClips: Int,
    onCreateCollection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val filedClips = remember(collections) { collections.sumOf { it.clipCount } }
    val unassignedClips = (totalVaultClips - filedClips).coerceAtLeast(0)
    val organizedRatio = if (totalVaultClips > 0) {
        (filedClips.toFloat() / totalVaultClips.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val organizedPercent = (organizedRatio * 100f).roundToInt()

    val animatedSweepState = animateFloatAsState(
        targetValue = if (totalVaultClips > 0) organizedRatio.coerceAtLeast(0.05f) else 0f,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "collections_org_ring",
    )

    val segments = remember(collections) {
        collections
            .filter { it.clipCount > 0 }
            .sortedByDescending { it.clipCount }
            .map { it.clipCount to Color(it.colorArgb) }
    }

    Surface(
        shape = ExpressiveShapes.HeroBanner,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("collections_atelier_hero"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val center = Offset(size.width * 0.92f, size.height * 0.14f)
                    val radius = (size.width * 0.52f).coerceAtLeast(1f)
                    val radialBrush = Brush.radialGradient(
                        colors = listOf(primaryContainer.copy(alpha = 0.42f), Color.Transparent),
                        center = center,
                        radius = radius,
                    )
                    onDrawBehind {
                        drawCircle(
                            brush = radialBrush,
                            radius = radius,
                            center = center,
                        )
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Radial Organization Ratio Ring
                    val ringSweepBrush = remember(primary, tertiary) {
                        Brush.sweepGradient(listOf(primary, tertiary, primary))
                    }
                    Box(
                        modifier = Modifier.size(58.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 5.5.dp.toPx()
                            val inset = strokeW / 2f + 1.dp.toPx()
                            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                            drawArc(
                                color = surfaceHigh,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                            val sweepFraction = animatedSweepState.value
                            if (sweepFraction > 0f) {
                                drawArc(
                                    brush = ringSweepBrush,
                                    startAngle = 135f,
                                    sweepAngle = 270f * sweepFraction,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FluidNumberTicker(
                                value = if (totalVaultClips > 0) organizedPercent else collections.size,
                                suffix = if (totalVaultClips > 0) "%" else "",
                                style = ClipVaultTextStyles.TabularMetricSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "${collections.size} ${if (collections.size == 1) "collection" else "collections"}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (totalVaultClips == 0) {
                                "Group clips by project, topic, or workflow"
                            } else {
                                "$filedClips filed · $unassignedClips unassigned"
                            },
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Button(
                        onClick = onCreateCollection,
                        shape = ExpressiveShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .height(36.dp)
                            .expressivePressScale()
                            .testTag("create_collection_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("New", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Multi-color Collection Share Distribution Bar
                if (segments.isNotEmpty() && filedClips > 0) {
                    val totalFiledF = filedClips.toFloat()
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                    ) {
                        val gap = 4.dp.toPx()
                        val usable = (size.width - gap * (segments.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
                        var x = 0f
                        segments.forEach { (count, segColor) ->
                            val segW = (usable * (count / totalFiledF)).coerceAtLeast(10.dp.toPx())
                            drawRoundRect(
                                color = segColor,
                                topLeft = Offset(x, 0f),
                                size = Size(segW.coerceAtMost((size.width - x).coerceAtLeast(0f)), size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                            )
                            x += segW + gap
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tactile Archival Folder-Tab Collection Card with sculpted folder silhouette,
 * subtle accent wash, scalloped icon medallion, and live share-of-vault micro-bar.
 */
@Composable
fun ExpressiveCollectionFolderCard(
    collection: ClipCollection,
    totalFiledClips: Int,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = Color(collection.colorArgb)
    val shareFraction = if (totalFiledClips > 0) {
        (collection.clipCount.toFloat() / totalFiledClips.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedShareState = animateFloatAsState(
        targetValue = shareFraction,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "folder_share_bar",
    )
    val folderShape = remember { ArchivalFolderTabShape(cornerRadius = 22.dp, tabHeight = 11.dp, tabWidthFraction = 0.46f) }
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Surface(
        onClick = {
            haptics.performExpressiveTick()
            onClick()
        },
        shape = folderShape,
        color = surfaceLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(pressedScale = 0.97f)
            .testTag("collection_card_${collection.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val washBrush = Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.11f),
                            accent.copy(alpha = 0.02f),
                            Color.Transparent,
                        ),
                    )
                    val beadCenter = Offset(size.width * 0.22f, size.height * 0.28f)
                    val beadRadius = (size.width * 0.42f).coerceAtLeast(1f)
                    val beadBrush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                        center = beadCenter,
                        radius = beadRadius,
                    )
                    onDrawBehind {
                        drawRect(brush = washBrush)
                        drawCircle(
                            brush = beadBrush,
                            radius = beadRadius,
                            center = beadCenter,
                        )
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 12.dp, top = 20.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val iconShape = remember(collection.clipCount > 0) {
                        if (collection.clipCount > 0) {
                            ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.075f)
                        } else {
                            ContinuousSquircleShape(exponent = 3.6f)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(iconShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = collectionIconForKey(collection.iconKey),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("collection_menu_${collection.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Collection options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = ExpressiveShapes.SquircleIcon,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename & Customize") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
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

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = collection.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${collection.clipCount} ${if (collection.clipCount == 1) "clip" else "clips"}",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (totalFiledClips > 0 && collection.clipCount > 0) {
                            Text(
                                text = "${(shareFraction * 100f).roundToInt()}%",
                                style = ClipVaultTextStyles.MonoBadge,
                                color = accent,
                            )
                        }
                    }
                }

                // Minimal proportional progress bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                ) {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                    val shareFraction = animatedShareState.value
                    if (shareFraction > 0f) {
                        drawRoundRect(
                            color = accent,
                            size = Size((size.width * shareFraction).coerceAtLeast(8.dp.toPx()), size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Elevated editorial detail banner for inside an opened Collection.
 */
@Composable
fun CollectionDetailAtelierHero(
    collection: ClipCollection,
    clipCount: Int,
    onBack: () -> Unit,
    onEditCollection: () -> Unit,
    onAddClipToCollection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(collection.colorArgb)
    Surface(
        shape = ExpressiveShapes.HeroBanner,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val horizBrush = Brush.horizontalGradient(
                        colors = listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.03f)),
                    )
                    val orb = Offset(size.width * 0.88f, size.height * 0.25f)
                    val orbStroke = Stroke(width = 1.2.dp.toPx())
                    val orbColor = accent.copy(alpha = 0.10f)
                    val orbRadius = size.height * 0.65f
                    onDrawBehind {
                        drawRect(brush = horizBrush)
                        drawCircle(
                            color = orbColor,
                            radius = orbRadius,
                            center = orb,
                            style = orbStroke,
                        )
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveHeaderCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    onClick = onBack,
                    testTag = "collection_back_button",
                )

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.08f))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = collectionIconForKey(collection.iconKey),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = collection.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$clipCount ${if (clipCount == 1) "clip" else "clips"} in folder",
                        style = ClipVaultTextStyles.TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                ExpressiveHeaderCircleButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "Edit collection",
                    onClick = onEditCollection,
                )
                ExpressiveHeaderCircleButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Add clip to collection",
                    onClick = onAddClipToCollection,
                    highlighted = true,
                )
            }
        }
    }
}

// =================================================================================================
// 2. SAVED SHOWCASE HERO + 2-COLUMN VISUAL PINBOARD CARD (FAVORITES SCREEN)
// =================================================================================================

/**
 * Bespoke Editorial Hero Card for FavoritesScreen with Dual Concentric Canvas Arcs
 * (Outer Arc = Pinned ratio, Inner Arc = Favorites ratio) + one-tap Spotlight Copy
 * for the user's most frequently copied saved clip.
 */
@Composable
fun SavedShowcaseHeroCard(
    pinnedCount: Int,
    favoriteCount: Int,
    totalVaultClips: Int,
    spotlightClip: ClipItem?,
    maskSensitivePreviews: Boolean,
    onCopySpotlight: (ClipItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val extended = ClipVaultThemeTokens.extendedColors
    val pinColor = extended.pinAccent
    val favColor = extended.favoriteAccent
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val tertiaryGlow = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.36f)

    val denom = totalVaultClips.coerceAtLeast(1).toFloat()
    val pinnedRatio = if (pinnedCount > 0) (pinnedCount / denom).coerceIn(0.08f, 1f) else 0f
    val favRatio = if (favoriteCount > 0) (favoriteCount / denom).coerceIn(0.08f, 1f) else 0f

    val animatedPinnedState = animateFloatAsState(
        targetValue = pinnedRatio,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "saved_pinned_arc",
    )
    val animatedFavState = animateFloatAsState(
        targetValue = favRatio,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "saved_fav_arc",
    )

    var spotlightCopied by remember(spotlightClip?.id) { mutableStateOf(false) }
    LaunchedEffect(spotlightCopied) {
        if (spotlightCopied) {
            delay(1300L)
            spotlightCopied = false
        }
    }

    val totalSaved = (pinnedCount + favoriteCount)

    Surface(
        shape = ExpressiveShapes.HeroBanner,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("saved_showcase_hero"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val glowCenter = Offset(size.width * 0.9f, size.height * 0.16f)
                    val glowRadius = (size.width * 0.52f).coerceAtLeast(1f)
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(tertiaryGlow, Color.Transparent),
                        center = glowCenter,
                        radius = glowRadius,
                    )
                    onDrawBehind {
                        drawCircle(
                            brush = glowBrush,
                            radius = glowRadius,
                            center = glowCenter,
                        )
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Dual Concentric Arc Gauge
                    Box(
                        modifier = Modifier.size(64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val outerStroke = 5.dp.toPx()
                            val innerStroke = 4.5.dp.toPx()
                            val outerInset = outerStroke / 2f + 1.dp.toPx()
                            val innerInset = outerInset + outerStroke + 4.dp.toPx()

                            val outerSize = Size(size.width - outerInset * 2, size.height - outerInset * 2)
                            val innerSize = Size(size.width - innerInset * 2, size.height - innerInset * 2)

                            // Outer track + Pinned arc
                            drawArc(
                                color = trackColor,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(outerInset, outerInset),
                                size = outerSize,
                                style = Stroke(width = outerStroke, cap = StrokeCap.Round),
                            )
                            val pinnedFraction = animatedPinnedState.value
                            if (pinnedFraction > 0f) {
                                drawArc(
                                    color = pinColor,
                                    startAngle = 135f,
                                    sweepAngle = 270f * pinnedFraction,
                                    useCenter = false,
                                    topLeft = Offset(outerInset, outerInset),
                                    size = outerSize,
                                    style = Stroke(width = outerStroke, cap = StrokeCap.Round),
                                )
                            }

                            // Inner track + Favorite arc
                            drawArc(
                                color = trackColor.copy(alpha = 0.7f),
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(innerInset, innerInset),
                                size = innerSize,
                                style = Stroke(width = innerStroke, cap = StrokeCap.Round),
                            )
                            val favFraction = animatedFavState.value
                            if (favFraction > 0f) {
                                drawArc(
                                    color = favColor,
                                    startAngle = 135f,
                                    sweepAngle = 270f * favFraction,
                                    useCenter = false,
                                    topLeft = Offset(innerInset, innerInset),
                                    size = innerSize,
                                    style = Stroke(width = innerStroke, cap = StrokeCap.Round),
                                )
                            }
                        }
                        FluidNumberTicker(
                            value = totalSaved,
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = "Curated Keepsakes",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(pinColor),
                                )
                                Text(
                                    text = "$pinnedCount pinned",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(favColor),
                                )
                                Text(
                                    text = "$favoriteCount favorites",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Spotlight Quick-Copy Row for most-used saved clip
                if (spotlightClip != null) {
                    val masked = spotlightClip.isSensitive && maskSensitivePreviews
                    val previewLabel = remember(spotlightClip.id, spotlightClip.title, spotlightClip.content, masked) {
                        when {
                            masked -> sharedHeroSensitiveDetector.maskPreview(spotlightClip.content, spotlightClip.sensitiveReason)
                            spotlightClip.title.isNotBlank() -> spotlightClip.title
                            else -> spotlightClip.content.replace('\n', ' ').trim()
                        }
                    }
                    Surface(
                        onClick = {
                            haptics.performExpressiveConfirm()
                            spotlightCopied = true
                            onCopySpotlight(spotlightClip)
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressivePressScale(pressedScale = 0.98f)
                            .testTag("saved_spotlight_copy"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(ScallopedMedallionShape(lobes = 8))
                                    .background(
                                        if (spotlightCopied) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (spotlightCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = "Quick copy spotlight clip",
                                    tint = if (spotlightCopied) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (spotlightCopied) "Copied to clipboard" else "Most Reused · Tap to copy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = previewLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (spotlightClip.copyCount > 1) {
                                Text(
                                    text = "×${spotlightClip.copyCount}",
                                    style = ClipVaultTextStyles.MonoBadge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
 * Compact 2-Column Editorial Pinboard Card for FavoritesScreen's gallery mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VisualPinboardClipCard(
    clip: ClipItem,
    maskSensitivePreviews: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val extended = ClipVaultThemeTokens.extendedColors
    val typeVisual = clipTypeVisual(clip.type)
    var copied by remember(clip.id) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1200L)
            copied = false
        }
    }

    val shouldMask = clip.isSensitive && maskSensitivePreviews
    val displayText = remember(clip.content, shouldMask, clip.sensitiveReason) {
        if (shouldMask) sharedHeroSensitiveDetector.maskPreview(clip.content, clip.sensitiveReason)
        else clip.content.trim()
    }
    val cardShape = remember(clip.isPinned) {
        if (clip.isPinned) ExpressiveShapes.ClipCardPinned else ExpressiveShapes.ClipCard
    }

    Surface(
        shape = cardShape,
        color = if (clip.isPinned) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (clip.isPinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(pressedScale = 0.97f)
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performExpressiveConfirm()
                    onLongClick()
                },
            )
            .testTag("pinboard_card_${clip.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top semantic accent ribbon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        if (clip.isPinned) extended.pinAccent else typeVisual.contentColor.copy(alpha = 0.72f),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (clip.isPinned) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(ScallopedMedallionShape(lobes = 8))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pinned",
                                    tint = extended.pinAccent,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                        if (clip.isFavorite) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Favorite",
                                tint = extended.favoriteAccent,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }

                    Text(
                        text = formatRelativeTimestamp(clip.updatedAt),
                        style = ClipVaultTextStyles.TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                if (clip.title.isNotBlank() && clip.title != clip.content.trim()) {
                    Text(
                        text = clip.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = displayText,
                    style = if (clip.type == ClipType.CODE || clip.type == ClipType.LINK || shouldMask) {
                        ClipVaultTextStyles.MonoClipBody
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = if (clip.type == ClipType.LINK && !shouldMask) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 4,
                    minLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = clip.type.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = typeVisual.contentColor,
                    )
                    Surface(
                        onClick = {
                            haptics.performExpressiveTick()
                            copied = true
                            onCopy()
                        },
                        shape = ExpressiveShapes.Pill,
                        color = if (copied) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.testTag("pinboard_copy_${clip.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = "Copy clip",
                                tint = if (copied) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (copied) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (copied) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 3. TOOLS WORKBENCH TELEMETRY HERO STAGE (CLIPBOARD TOOLS SCREEN)
// =================================================================================================

/**
 * Live Canvas Telemetry Stage for ClipboardToolsScreen.
 * Displays active buffer health (density arc, character/word/UTF-8 metrics) or active
 * template/rule counts, plus a 1-tap Recent Vault Clips loader strip for instant workflow continuity.
 */
@Composable
fun ToolsWorkbenchHeroCard(
    activeToolLabel: String,
    activeToolIcon: ImageVector,
    workingText: String,
    usesTextBuffer: Boolean,
    templatesCount: Int,
    activeRulesCount: Int,
    recentClips: List<ClipItem>,
    onLoadClipIntoBuffer: (ClipItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val charCount = workingText.length
    val wordCount = remember(workingText) {
        countWords(workingText)
    }
    val byteCount = remember(workingText) { workingText.toByteArray(Charsets.UTF_8).size.toLong() }

    val densityTarget = when {
        !usesTextBuffer -> ((templatesCount + activeRulesCount).coerceAtMost(12) / 12f).coerceAtLeast(0.18f)
        charCount == 0 -> 0f
        else -> (charCount.toFloat() / 600f).coerceIn(0.12f, 1f)
    }
    val animatedArcState = animateFloatAsState(
        targetValue = densityTarget,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "tools_buffer_arc",
    )

    val quickClips = remember(recentClips) {
        recentClips.filter { !it.isSensitive && it.content.isNotBlank() }.take(5)
    }

    Surface(
        shape = ExpressiveShapes.HeroBanner,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("tools_workbench_hero"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val glow = Offset(size.width * 0.92f, size.height * 0.18f)
                    val glowRadius = (size.width * 0.48f).coerceAtLeast(1f)
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(primaryContainer.copy(alpha = 0.36f), Color.Transparent),
                        center = glow,
                        radius = glowRadius,
                    )
                    onDrawBehind {
                        drawCircle(
                            brush = glowBrush,
                            radius = glowRadius,
                            center = glow,
                        )
                    }
                },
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
                    // Radial Tool / Buffer Gauge
                    val toolsSweepBrush = remember(primary, tertiary) {
                        Brush.sweepGradient(listOf(primary, tertiary, primary))
                    }
                    Box(
                        modifier = Modifier.size(56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 5.dp.toPx()
                            val inset = strokeW / 2f + 1.dp.toPx()
                            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                            drawArc(
                                color = trackColor,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                            val arcFraction = animatedArcState.value
                            if (arcFraction > 0f) {
                                drawArc(
                                    brush = toolsSweepBrush,
                                    startAngle = 135f,
                                    sweepAngle = 270f * arcFraction,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(ContinuousSquircleShape(exponent = 3.6f))
                                .background(primaryContainer.copy(alpha = 0.8f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = activeToolIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = if (usesTextBuffer) "$activeToolLabel Workbench" else "$activeToolLabel Studio",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                !usesTextBuffer -> "$templatesCount templates · $activeRulesCount active rules"
                                charCount == 0 -> "Buffer ready · Paste or pick a recent clip below"
                                else -> "$charCount chars · $wordCount words · ${formatByteSize(byteCount)}"
                            },
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 1-Tap Recent Vault Clips Quick Loader Strip
                if (usesTextBuffer && quickClips.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recent:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        quickClips.forEach { clip ->
                            val label = remember(clip.id, clip.title, clip.content) {
                                clip.title.ifBlank { clip.content.replace('\n', ' ').trim() }.take(22)
                            }
                            Surface(
                                onClick = {
                                    haptics.performExpressiveTick()
                                    onLoadClipIntoBuffer(clip)
                                },
                                shape = ExpressiveShapes.Pill,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.testTag("tools_quick_clip_${clip.id}"),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 4. SETTINGS VAULT IDENTITY HERO + STORAGE COMPOSITION BAR + EXPRESSIVE OPTION BOTTOM SHEET
// =================================================================================================

/**
 * Bespoke Offline Vault Passport Hero Card for the top of SettingsScreen.
 * Features a live Canvas privacy shield aura, active palette medallion orb, capacity arc gauge,
 * lock & capture status summary, and quick-launch pills for Theme Studio and Local Backup.
 */
@Composable
fun SettingsVaultIdentityHeroCard(
    stats: VaultStorageStats,
    maxHistoryItems: Int,
    appLockEnabled: Boolean,
    autoCaptureEnabled: Boolean,
    activeThemeLabel: String,
    reducedMotion: Boolean,
    onOpenThemeStudio: () -> Unit,
    onExportBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val fillRatio = (stats.totalClips.toFloat() / maxHistoryItems.coerceAtLeast(1).toFloat())
        .coerceIn(if (stats.totalClips > 0) 0.06f else 0f, 1f)
    val animatedFillState = animateFloatAsState(
        targetValue = fillRatio,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "settings_capacity_arc",
    )

    @Suppress("UNUSED_PARAMETER")
    val isReducedMotion = reducedMotion

    Surface(
        shape = ExpressiveShapes.HeroBanner,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_vault_identity_hero"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val auraCenter = Offset(size.width * 0.88f, size.height * 0.20f)
                    val auraRadius = (size.width * 0.45f).coerceAtLeast(1f)
                    val auraBrush = Brush.radialGradient(
                        colors = listOf(primaryContainer.copy(alpha = 0.45f), Color.Transparent),
                        center = auraCenter,
                        radius = auraRadius,
                    )
                    val ringRadius = size.height * 0.52f
                    val ringColor = primary.copy(alpha = 0.12f)
                    val ringStroke = Stroke(width = 1.dp.toPx())
                    onDrawBehind {
                        drawCircle(
                            brush = auraBrush,
                            radius = auraRadius,
                            center = auraCenter,
                        )
                        // Subtle concentric drafting shield arc
                        drawCircle(
                            color = ringColor,
                            radius = ringRadius,
                            center = auraCenter,
                            style = ringStroke,
                        )
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Capacity Gauge with Scalloped Shield Core
                    val capacitySweepBrush = remember(primary, tertiary) {
                        Brush.sweepGradient(listOf(primary, tertiary, primary))
                    }
                    Box(
                        modifier = Modifier.size(62.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 5.dp.toPx()
                            val inset = strokeW / 2f + 1.dp.toPx()
                            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                            drawArc(
                                color = surfaceHigh,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                            val fillFraction = animatedFillState.value
                            if (fillFraction > 0f) {
                                drawArc(
                                    brush = capacitySweepBrush,
                                    startAngle = 135f,
                                    sweepAngle = 270f * fillFraction,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.08f))
                                .background(primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (appLockEnabled) Icons.Rounded.Lock else Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "Offline Local Vault",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${stats.totalClips}/$maxHistoryItems clips · ${formatByteSize(stats.estimatedBytes)}",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$activeThemeLabel · ${if (appLockEnabled) "Locked" else "Unlocked"} · ${if (autoCaptureEnabled) "Capture On" else "Capture Paused"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onOpenThemeStudio,
                        shape = ExpressiveShapes.Pill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .expressivePressScale()
                            .testTag("settings_hero_theme_studio"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Theme Studio", style = MaterialTheme.typography.labelLarge)
                    }
                    FilledTonalButton(
                        onClick = onExportBackup,
                        shape = ExpressiveShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .expressivePressScale()
                            .testTag("settings_hero_backup"),
                    ) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Backup JSON", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/**
 * Visual multi-segment storage composition bar with legend dots for Settings Storage card.
 */
@Composable
fun VaultStorageCompositionBar(
    clips: List<ClipItem>,
    modifier: Modifier = Modifier,
) {
    val extended = ClipVaultThemeTokens.extendedColors
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val breakdown = remember(clips) {
        listOf(
            Triple("Text", clips.count { it.type == ClipType.TEXT }, primary),
            Triple("Links", clips.count { it.type == ClipType.LINK }, extended.onLinkContainer),
            Triple("Code", clips.count { it.type == ClipType.CODE }, extended.onCodeContainer),
            Triple("Images", clips.count { it.type == ClipType.IMAGE }, tertiary),
            Triple(
                "Other",
                clips.count { it.type == ClipType.EMAIL || it.type == ClipType.PHONE || it.type == ClipType.FILE },
                extended.onEmailContainer,
            ),
        ).filter { it.second > 0 }
    }

    if (breakdown.isEmpty()) return

    val total = clips.size.coerceAtLeast(1).toFloat()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp),
        ) {
            val gap = 4.dp.toPx()
            val usable = (size.width - gap * (breakdown.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
            var x = 0f
            breakdown.forEach { (_, count, segColor) ->
                val segW = (usable * (count / total)).coerceAtLeast(10.dp.toPx())
                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(x, 0f),
                    size = Size(segW.coerceAtMost((size.width - x).coerceAtLeast(0f)), size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
                x += segW + gap
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            breakdown.forEach { (label, count, color) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                    Text(
                        text = "$label $count",
                        style = ClipVaultTextStyles.TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Tactile squircle icon medallion used in Settings rows for cohesive visual hierarchy.
 */
@Composable
fun ExpressiveSettingsRowMedallion(
    icon: ImageVector,
    isDestructive: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val bg = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
    } else {
        accentColor.copy(alpha = 0.13f)
    }
    val fg = if (isDestructive) MaterialTheme.colorScheme.error else accentColor
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(ContinuousSquircleShape(exponent = 3.6f))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Material 3 Expressive Modal Bottom Sheet option selector replacing plain AlertDialog radio lists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ExpressiveOptionBottomSheet(
    title: String,
    subtitle: String? = null,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    descriptionOf: (T) -> String?,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = ExpressiveShapes.BottomSheetTop,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            options.forEach { option ->
                val isSelected = option == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.surfaceContainer,
                    animationSpec = ExpressiveMotion.effectsSpring(),
                    label = "option_sheet_bg",
                )
                val border by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    animationSpec = ExpressiveMotion.effectsSpring(),
                    label = "option_sheet_border",
                )

                Surface(
                    onClick = {
                        haptics.performExpressiveTick()
                        onSelect(option)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = bg,
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePressScale(pressedScale = 0.985f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = labelOf(option),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                            )
                            val desc = descriptionOf(option)
                            if (!desc.isNullOrBlank()) {
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = isSelected,
                            transitionSpec = SpringTransitions.chipSwap(reducedMotion = LocalReducedMotion.current),
                            label = "option_check_badge",
                        ) { checked ->
                            if (checked) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(ScallopedMedallionShape(lobes = 8))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
