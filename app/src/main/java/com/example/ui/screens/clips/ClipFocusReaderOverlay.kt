package com.example.ui.screens.clips

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import com.example.domain.motion.SpringTokens
import com.example.ui.motion.SpringTransitions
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.motion.FluidPreset
import com.example.domain.tools.SpotlightSearchEngine
import com.example.ui.design.ExpressiveHeaderCircleButton
import com.example.ui.design.FluidAnimatedCheckmarkCanvas
import com.example.ui.design.FluidSpring
import com.example.ui.design.LocalReducedMotion
import com.example.ui.design.ScallopedMedallionShape
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick
import com.example.ui.theme.rememberPredictiveBackModifier
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt

private enum class FocusStageMode(val label: String) {
    READER("Focus Reader"),
    LARGE_TYPE("Large Type"),
}

/**
 * Full-Screen Apple Books / Large Type Focus Reader & Presentation Stage.
 *
 * - Focus Reader Mode: Distraction-free reading & code inspection with spring-interpolated
 *   font size slider, Editorial/Monospace typeface switcher, Code line-number gutter,
 *   and live Find-in-Clip match highlighter with prev/next match navigation.
 * - Large Type Presentation Mode: Huge, ultra-legible centered display typography for
 *   showing Wi-Fi passwords, phone numbers, addresses, or verification codes across a table.
 */
@Composable
fun ClipFocusReaderOverlay(
    clip: ClipItem?,
    maskSensitivePreviews: Boolean,
    searchEngine: SpotlightSearchEngine = remember { SpotlightSearchEngine() },
    onCopyClip: (ClipItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current

    val predictiveBackMod = rememberPredictiveBackModifier(
        enabled = clip != null,
        onBack = onDismiss,
    )

    var stageMode by remember(clip?.id) { mutableStateOf(FocusStageMode.READER) }
    var fontSizeSp by remember(clip?.id) { mutableFloatStateOf(17f) }
    var useMonospace by remember(clip?.id) {
        mutableStateOf(clip?.type == ClipType.CODE || clip?.type == ClipType.LINK)
    }
    var showLineNumbers by remember(clip?.id) { mutableStateOf(clip?.type == ClipType.CODE) }
    var showFindBar by remember(clip?.id) { mutableStateOf(false) }
    var findQuery by remember(clip?.id) { mutableStateOf("") }
    var activeMatchIndex by remember(clip?.id) { mutableIntStateOf(0) }
    var revealSensitive by remember(clip?.id) { mutableStateOf(!maskSensitivePreviews) }
    var copiedFeedback by remember(clip?.id) { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1400L)
            copiedFeedback = false
        }
    }

    AnimatedVisibility(
        visible = clip != null,
        enter = SpringTransitions.modalEnter(
            reducedMotion = reducedMotion,
            initialScale = 0.94f,
            verticalSlideFraction = 0.03f,
            config = SpringTokens.SheetGlide,
        ),
        exit = SpringTransitions.modalExit(
            reducedMotion = reducedMotion,
            targetScale = 0.96f,
            verticalSlideFraction = 0.02f,
            config = SpringTokens.Snappy,
        ),
        modifier = modifier
            .fillMaxSize()
            .then(predictiveBackMod),
    ) {
        val activeClip = clip ?: return@AnimatedVisibility
        val isMasked = activeClip.isSensitive && !revealSensitive
        val effectiveContent = remember(activeClip.id, activeClip.content, isMasked) {
            if (isMasked) SensitiveContentDetector().maskPreview(activeClip.content, activeClip.sensitiveReason)
            else activeClip.content
        }
        val matchRanges = remember(effectiveContent, findQuery, isMasked) {
            if (isMasked || findQuery.isBlank()) emptyList()
            else searchEngine.findAllMatchRanges(effectiveContent, findQuery)
        }
        LaunchedEffect(matchRanges.size) {
            activeMatchIndex = 0
        }

        val animatedFontSp by animateFloatAsState(
            targetValue = fontSizeSp,
            animationSpec = FluidSpring.float(FluidPreset.SNAPPY),
            label = "focus_font_sp",
        )
        val readingTimeSec = remember(activeClip.wordCount) {
            ceil(activeClip.wordCount / 3.5).toInt().coerceAtLeast(1)
        }
        val lineCount = remember(effectiveContent) {
            effectiveContent.count { it == '\n' } + 1
        }

        val isLargeType = stageMode == FocusStageMode.LARGE_TYPE
        val stageBg by animateColorAsState(
            targetValue = if (isLargeType) MaterialTheme.colorScheme.inverseSurface
            else MaterialTheme.colorScheme.background,
            animationSpec = FluidSpring.color(FluidPreset.SMOOTH),
            label = "focus_stage_bg",
        )
        val stageFg by animateColorAsState(
            targetValue = if (isLargeType) MaterialTheme.colorScheme.inverseOnSurface
            else MaterialTheme.colorScheme.onBackground,
            animationSpec = FluidSpring.color(FluidPreset.SMOOTH),
            label = "focus_stage_fg",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(stageBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("clip_focus_reader_overlay"),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Top Focus Stage Control Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ExpressiveHeaderCircleButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close Focus Reader",
                        onClick = onDismiss,
                        testTag = "focus_reader_close",
                    )

                    // Calm Mode Switcher Pill (Focus Reader | Large Type)
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FocusStageMode.entries.forEach { mode ->
                                val selected = stageMode == mode
                                val pillBg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent,
                                    animationSpec = FluidSpring.color(FluidPreset.SNAPPY),
                                    label = "focus_mode_pill_bg",
                                )
                                val pillFg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = FluidSpring.color(FluidPreset.SNAPPY),
                                    label = "focus_mode_pill_fg",
                                )
                                Surface(
                                    shape = ExpressiveShapes.Pill,
                                    color = pillBg,
                                    modifier = Modifier
                                        .clip(ExpressiveShapes.Pill)
                                        .clickable {
                                            haptics.performExpressiveTick()
                                            stageMode = mode
                                        }
                                        .testTag("focus_mode_${mode.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = pillFg,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!isLargeType) {
                            ExpressiveHeaderCircleButton(
                                icon = Icons.Rounded.Search,
                                contentDescription = "Find in clip",
                                highlighted = showFindBar,
                                onClick = {
                                    haptics.performExpressiveTick()
                                    showFindBar = !showFindBar
                                    if (!showFindBar) findQuery = ""
                                },
                                testTag = "focus_reader_find_toggle",
                            )
                        }
                        ExpressiveHeaderCircleButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy clip",
                            highlighted = copiedFeedback,
                            onClick = {
                                haptics.performExpressiveConfirm()
                                copiedFeedback = true
                                onCopyClip(activeClip)
                            },
                            testTag = "focus_reader_copy",
                        )
                    }
                }

                // 2. Optional Live Find-in-Clip Bar
                AnimatedVisibility(
                    visible = showFindBar && !isLargeType,
                    enter = SpringTransitions.collapsibleEnter(reducedMotion = reducedMotion),
                    exit = SpringTransitions.collapsibleExit(reducedMotion = reducedMotion),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (findQuery.isEmpty()) {
                                    Text(
                                        text = "Find inside this clip…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                BasicTextField(
                                    value = findQuery,
                                    onValueChange = { findQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("focus_find_input"),
                                )
                            }
                            if (findQuery.isNotEmpty()) {
                                Text(
                                    text = if (matchRanges.isEmpty()) "0" else "${activeMatchIndex + 1}/${matchRanges.size}",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(
                                    onClick = {
                                        if (matchRanges.isNotEmpty()) {
                                            activeMatchIndex = (activeMatchIndex - 1 + matchRanges.size) % matchRanges.size
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        if (matchRanges.isNotEmpty()) {
                                            activeMatchIndex = (activeMatchIndex + 1) % matchRanges.size
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // 3. Main Reader / Large Type Content Stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (isMasked) {
                        // Tactile Privacy Shutter for Sensitive Clips
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = ExpressiveShapes.HeroBanner,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(ScallopedMedallionShape(lobes = 8))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                    Text(
                                        text = "Protected Clip Redacted",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${activeClip.sensitiveReason ?: "Sensitive text"} is hidden until you reveal it.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Button(
                                        onClick = {
                                            haptics.performExpressiveConfirm()
                                            revealSensitive = true
                                        },
                                        shape = ExpressiveShapes.Pill,
                                        modifier = Modifier
                                            .expressivePressScale()
                                            .testTag("focus_reveal_sensitive"),
                                    ) {
                                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Reveal in Focus Stage")
                                    }
                                }
                            }
                        }
                    } else {
                        AnimatedContent(
                            targetState = stageMode,
                            transitionSpec = SpringTransitions.contentSwap(reducedMotion = reducedMotion),
                            label = "focus_stage_mode_anim",
                        ) { mode ->
                            if (mode == FocusStageMode.LARGE_TYPE) {
                                // Apple "Show in Large Type" Presentation Stage
                                val len = effectiveContent.length
                                val autoDisplaySp = when {
                                    len <= 14 -> 54.sp
                                    len <= 28 -> 40.sp
                                    len <= 64 -> 30.sp
                                    else -> 24.sp
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                        modifier = Modifier.padding(vertical = 24.dp),
                                    ) {
                                        if (activeClip.title.isNotBlank() && activeClip.title != effectiveContent.trim()) {
                                            Text(
                                                text = activeClip.title.uppercase(),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = stageFg.copy(alpha = 0.65f),
                                                letterSpacing = 1.4.sp,
                                            )
                                        }
                                        SelectionContainer {
                                            Text(
                                                text = effectiveContent.trim(),
                                                fontFamily = if (useMonospace) JetBrainsMonoFamily else SpaceGroteskFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = autoDisplaySp,
                                                lineHeight = autoDisplaySp * 1.25f,
                                                color = stageFg,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Distraction-Free Editorial & Code Focus Reader
                                val primary = MaterialTheme.colorScheme.primary
                                val tertiary = MaterialTheme.colorScheme.tertiary
                                val highlightedBody = remember(effectiveContent, matchRanges, activeMatchIndex, primary, tertiary) {
                                    buildClipFindAnnotated(
                                        content = effectiveContent,
                                        matches = matchRanges,
                                        activeMatchIndex = activeMatchIndex,
                                        activeColor = primary,
                                        otherColor = tertiary,
                                    )
                                }

                                Surface(
                                    shape = ExpressiveShapes.HeroBanner,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxSize(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        if (activeClip.title.isNotBlank()) {
                                            Text(
                                                text = activeClip.title,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }

                                        Text(
                                            text = "${activeClip.wordCount} words · ${activeClip.characterCount} chars · $lineCount lines · ~${readingTimeSec}s read",
                                            style = ClipVaultTextStyles.TabularMetricSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )

                                        Spacer(modifier = Modifier.height(2.dp))

                                        if (showLineNumbers) {
                                            val lines = remember(effectiveContent) { effectiveContent.lines() }
                                            SelectionContainer {
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    lines.forEachIndexed { idx, lineText ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        ) {
                                                            Text(
                                                                text = "${idx + 1}".padStart(3, ' '),
                                                                style = ClipVaultTextStyles.MonoBadge,
                                                                fontSize = (animatedFontSp * 0.78f).sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                                            )
                                                            Text(
                                                                text = lineText,
                                                                fontFamily = if (useMonospace) JetBrainsMonoFamily else PlusJakartaSansFamily,
                                                                fontSize = animatedFontSp.sp,
                                                                lineHeight = (animatedFontSp * 1.48f).sp,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            SelectionContainer {
                                                Text(
                                                    text = highlightedBody,
                                                    fontFamily = if (useMonospace) JetBrainsMonoFamily else PlusJakartaSansFamily,
                                                    fontSize = animatedFontSp.sp,
                                                    lineHeight = (animatedFontSp * 1.54f).sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Bottom Floating Typography & Reader Controls Dock
                if (!isLargeType && !isMasked) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FormatSize,
                                    contentDescription = "Font size",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Slider(
                                    value = fontSizeSp,
                                    onValueChange = { fontSizeSp = it },
                                    valueRange = 13f..28f,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${fontSizeSp.roundToInt()}sp",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FocusControlPill(
                                    label = if (useMonospace) "Monospace" else "Editorial",
                                    icon = if (useMonospace) Icons.Rounded.Code else Icons.Rounded.TextFields,
                                    active = useMonospace,
                                    onClick = {
                                        haptics.performExpressiveTick()
                                        useMonospace = !useMonospace
                                    },
                                )
                                FocusControlPill(
                                    label = "Line #",
                                    icon = Icons.Rounded.FormatListNumbered,
                                    active = showLineNumbers,
                                    onClick = {
                                        haptics.performExpressiveTick()
                                        showLineNumbers = !showLineNumbers
                                    },
                                )
                                if (activeClip.isSensitive) {
                                    FocusControlPill(
                                        label = "Mask",
                                        icon = Icons.Outlined.VisibilityOff,
                                        active = false,
                                        onClick = {
                                            haptics.performExpressiveTick()
                                            revealSensitive = false
                                        },
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                if (copiedFeedback) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        FluidAnimatedCheckmarkCanvas(
                                            color = MaterialTheme.colorScheme.primary,
                                            strokeWidth = 2.2.dp,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = "Copied",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusControlPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = FluidSpring.color(FluidPreset.SNAPPY),
        label = "focus_ctrl_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = FluidSpring.color(FluidPreset.SNAPPY),
        label = "focus_ctrl_fg",
    )
    Surface(
        onClick = onClick,
        shape = ExpressiveShapes.Pill,
        color = bg,
        modifier = Modifier.expressivePressScale(pressedScale = 0.95f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}

private fun buildClipFindAnnotated(
    content: String,
    matches: List<IntRange>,
    activeMatchIndex: Int,
    activeColor: Color,
    otherColor: Color,
): AnnotatedString {
    if (matches.isEmpty()) return AnnotatedString(content)
    return buildAnnotatedString {
        append(content)
        matches.forEachIndexed { idx, range ->
            val isActive = idx == activeMatchIndex
            val highlight = if (isActive) activeColor else otherColor
            addStyle(
                style = SpanStyle(
                    background = highlight.copy(alpha = if (isActive) 0.34f else 0.16f),
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) activeColor else Color.Unspecified,
                ),
                start = range.first.coerceIn(0, content.length),
                end = (range.last + 1).coerceIn(0, content.length),
            )
        }
    }
}
