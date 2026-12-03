package com.example.ui.screens.clips

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import com.example.domain.motion.SpringTokens
import com.example.ui.motion.SpringTransitions
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.motion.FluidPreset
import com.example.domain.tools.SnippetTemplate
import com.example.domain.tools.SpotlightCommandId
import com.example.domain.tools.SpotlightResult
import com.example.domain.tools.SpotlightSearchEngine
import com.example.domain.tools.SpotlightSearchResults
import com.example.ui.components.clipTypeVisual
import com.example.ui.components.collectionIconForKey
import com.example.ui.design.ContinuousSquircleShape
import com.example.ui.design.FluidSpring
import com.example.ui.design.LocalReducedMotion
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick
import com.example.ui.theme.rememberPredictiveBackModifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val sharedSpotlightSensitiveDetector = SensitiveContentDetector()
private val SpotlightIconSquircle = ContinuousSquircleShape(exponent = 3.6f)
private val emptySpotlightResults = SpotlightSearchResults(
    commands = emptyList(),
    clips = emptyList(),
    collections = emptyList(),
    templates = emptyList(),
)

/**
 * Apple Spotlight / Raycast-inspired Quick Command & Fuzzy Search Palette.
 *
 * Indexes Clips, Collections, Templates, and Instant Studio Commands in one fluid
 * floating frosted card with live matched-character highlighting and 1-tap actions.
 */
@Composable
fun FluidSpotlightPaletteOverlay(
    visible: Boolean,
    clips: List<ClipItem>,
    collections: List<ClipCollection>,
    templates: List<SnippetTemplate>,
    maskSensitivePreviews: Boolean,
    searchEngine: SpotlightSearchEngine = remember { SpotlightSearchEngine() },
    onExecuteCommand: (SpotlightCommandId) -> Unit,
    onOpenClip: (ClipItem) -> Unit,
    onCopyClip: (ClipItem) -> Unit,
    onOpenCollection: (ClipCollection) -> Unit,
    onUseTemplate: (SnippetTemplate) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val predictiveBackMod = rememberPredictiveBackModifier(
        enabled = visible,
        onBack = onDismiss,
    )

    LaunchedEffect(visible) {
        if (visible) {
            query = ""
            runCatching { focusRequester.requestFocus() }
        }
    }

    val defaultResults: SpotlightSearchResults = remember(visible, clips, collections, templates) {
        if (!visible) {
            emptySpotlightResults
        } else {
            searchEngine.search(
                query = "",
                clips = clips,
                collections = collections,
                templates = templates,
            )
        }
    }
    var asyncResults by remember { mutableStateOf<SpotlightSearchResults?>(null) }

    LaunchedEffect(visible, query, clips, collections, templates) {
        if (!visible || query.isBlank()) {
            asyncResults = null
        } else {
            val computed = withContext(Dispatchers.Default) {
                searchEngine.search(
                    query = query,
                    clips = clips,
                    collections = collections,
                    templates = templates,
                )
            }
            asyncResults = computed
        }
    }

    val results: SpotlightSearchResults = if (!visible) {
        emptySpotlightResults
    } else if (query.isBlank()) {
        defaultResults
    } else {
        asyncResults ?: defaultResults
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Soft translucent backdrop scrim (spring-damped alpha)
        AnimatedVisibility(
            visible = visible,
            enter = SpringTransitions.scrimEnter(reducedMotion = reducedMotion),
            exit = SpringTransitions.scrimExit(reducedMotion = reducedMotion),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.44f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        // Floating Spotlight Card anchored smoothly from top-center via DialogPop spring physics
        AnimatedVisibility(
            visible = visible,
            enter = SpringTransitions.modalEnter(
                reducedMotion = reducedMotion,
                initialScale = 0.91f,
                verticalSlideFraction = 0.08f,
                config = SpringTokens.DialogPop,
            ),
            exit = SpringTransitions.modalExit(
                reducedMotion = reducedMotion,
                targetScale = 0.94f,
                verticalSlideFraction = 0.06f,
                config = SpringTokens.Snappy,
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .then(predictiveBackMod),
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .heightIn(max = 560.dp)
                    .testTag("fluid_spotlight_palette"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Top Spotlight Input Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(SpotlightIconSquircle)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (query.isBlank()) Icons.Rounded.Bolt else Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(19.dp),
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search clips, folders, templates, or commands…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                                    .testTag("spotlight_search_input"),
                            )
                        }

                        if (query.isNotEmpty()) {
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "${results.totalCount}",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear Spotlight query",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("spotlight_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Spotlight",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )

                    if (results.isEmpty) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "No matches for \"$query\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Try searching a keyword, collection name, or action like \"JSON\" or \"QR\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            // 1. Quick Commands
                            if (results.commands.isNotEmpty()) {
                                item(key = "header_commands", contentType = "spotlight_section_header") {
                                    SpotlightSectionLabel(
                                        text = if (query.isBlank()) "Quick Actions" else "Commands",
                                    )
                                }
                                items(
                                    items = results.commands,
                                    key = { "cmd_${it.command.name}" },
                                    contentType = { "spotlight_command" },
                                ) { cmdResult ->
                                    SpotlightCommandRow(
                                        result = cmdResult,
                                        onClick = {
                                            haptics.performExpressiveTick()
                                            onDismiss()
                                            onExecuteCommand(cmdResult.command)
                                        },
                                    )
                                }
                            }

                            // 2. Clips
                            if (results.clips.isNotEmpty()) {
                                item(key = "header_clips", contentType = "spotlight_section_header") {
                                    SpotlightSectionLabel(
                                        text = if (query.isBlank()) "Recent Vault Clips" else "Clips",
                                    )
                                }
                                items(
                                    items = results.clips,
                                    key = { "clip_${it.clip.id}" },
                                    contentType = { "spotlight_clip" },
                                ) { clipResult ->
                                    SpotlightClipRow(
                                        result = clipResult,
                                        maskSensitivePreviews = maskSensitivePreviews,
                                        onOpen = {
                                            haptics.performExpressiveTick()
                                            onDismiss()
                                            onOpenClip(clipResult.clip)
                                        },
                                        onCopy = {
                                            haptics.performExpressiveConfirm()
                                            onCopyClip(clipResult.clip)
                                            onDismiss()
                                        },
                                    )
                                }
                            }

                            // 3. Collections
                            if (results.collections.isNotEmpty()) {
                                item(key = "header_collections", contentType = "spotlight_section_header") {
                                    SpotlightSectionLabel(text = "Collections")
                                }
                                items(
                                    items = results.collections,
                                    key = { "col_${it.collection.id}" },
                                    contentType = { "spotlight_collection" },
                                ) { colResult ->
                                    SpotlightCollectionRow(
                                        result = colResult,
                                        onClick = {
                                            haptics.performExpressiveTick()
                                            onDismiss()
                                            onOpenCollection(colResult.collection)
                                        },
                                    )
                                }
                            }

                            // 4. Snippet Templates
                            if (results.templates.isNotEmpty()) {
                                item(key = "header_templates", contentType = "spotlight_section_header") {
                                    SpotlightSectionLabel(text = "Templates")
                                }
                                items(
                                    items = results.templates,
                                    key = { "tpl_${it.template.id}" },
                                    contentType = { "spotlight_template" },
                                ) { tplResult ->
                                    SpotlightTemplateRow(
                                        result = tplResult,
                                        onClick = {
                                            haptics.performExpressiveTick()
                                            onDismiss()
                                            onUseTemplate(tplResult.template)
                                        },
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

@Composable
private fun SpotlightSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun SpotlightCommandRow(
    result: SpotlightResult.CommandResult,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val highlightedTitle = remember(result.command.title, result.titleMatchedIndices, primary) {
        buildHighlightedText(
            text = result.command.title,
            matchedIndices = result.titleMatchedIndices,
            highlightColor = primary,
        )
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(pressedScale = 0.985f)
            .testTag("spotlight_cmd_${result.command.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(SpotlightIconSquircle)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = commandIconFor(result.command),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = result.command.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SpotlightClipRow(
    result: SpotlightResult.ClipResult,
    maskSensitivePreviews: Boolean,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
) {
    val clip = result.clip
    val primary = MaterialTheme.colorScheme.primary
    val typeVisual = clipTypeVisual(clip.type)
    val shouldMask = clip.isSensitive && maskSensitivePreviews
    val preview = remember(clip.id, clip.content, shouldMask) {
        if (shouldMask) sharedSpotlightSensitiveDetector.maskPreview(clip.content, clip.sensitiveReason)
        else clip.content.replace('\n', ' ').trim()
    }
    val displayTitle = clip.title.ifBlank { preview }
    val highlightedTitle = remember(displayTitle, result.titleMatchedIndices, primary) {
        buildHighlightedText(
            text = displayTitle,
            matchedIndices = result.titleMatchedIndices,
            highlightColor = primary,
        )
    }
    val bodyMatchedIndices = if (shouldMask) emptyList() else result.bodyMatchedIndices
    val highlightedPreview = remember(preview, bodyMatchedIndices, primary) {
        buildHighlightedText(
            text = preview,
            matchedIndices = bodyMatchedIndices,
            highlightColor = primary,
        )
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(pressedScale = 0.985f)
            .testTag("spotlight_clip_${clip.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(SpotlightIconSquircle)
                    .background(typeVisual.containerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = typeVisual.icon,
                    contentDescription = null,
                    tint = typeVisual.contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (clip.title.isNotBlank()) {
                    Text(
                        text = highlightedPreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(
                onClick = onCopy,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("spotlight_copy_${clip.id}"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Quick copy clip",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotlightCollectionRow(
    result: SpotlightResult.CollectionResult,
    onClick: () -> Unit,
) {
    val col = result.collection
    val accent = Color(col.colorArgb)
    val primary = MaterialTheme.colorScheme.primary
    val highlightedName = remember(col.name, result.titleMatchedIndices, primary) {
        buildHighlightedText(col.name, result.titleMatchedIndices, primary)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(pressedScale = 0.985f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(SpotlightIconSquircle)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = collectionIconForKey(col.iconKey),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${col.clipCount} ${if (col.clipCount == 1) "clip" else "clips"}",
                    style = ClipVaultTextStyles.TabularMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SpotlightTemplateRow(
    result: SpotlightResult.TemplateResult,
    onClick: () -> Unit,
) {
    val tpl = result.template
    val primary = MaterialTheme.colorScheme.primary
    val highlightedTitle = remember(tpl.title, result.titleMatchedIndices, primary) {
        buildHighlightedText(tpl.title, result.titleMatchedIndices, primary)
    }
    val previewBody = remember(tpl.id, tpl.body) {
        tpl.body.replace('\n', ' ').trim()
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(pressedScale = 0.985f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(SpotlightIconSquircle)
                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.TextSnippet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = previewBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun buildHighlightedText(
    text: String,
    matchedIndices: List<Int>,
    highlightColor: Color,
): AnnotatedString {
    if (matchedIndices.isEmpty()) return AnnotatedString(text)
    val indexSet = matchedIndices.toHashSet()
    return buildAnnotatedString {
        append(text)
        indexSet.forEach { idx ->
            if (idx in text.indices) {
                addStyle(
                    style = SpanStyle(
                        color = highlightColor,
                        fontWeight = FontWeight.Bold,
                        background = highlightColor.copy(alpha = 0.14f),
                    ),
                    start = idx,
                    end = idx + 1,
                )
            }
        }
    }
}

private fun commandIconFor(cmd: SpotlightCommandId): ImageVector = when (cmd) {
    SpotlightCommandId.PASTE_CLIPBOARD -> Icons.Rounded.ContentPaste
    SpotlightCommandId.NEW_MANUAL_CLIP -> Icons.Rounded.Create
    SpotlightCommandId.OPEN_JSON_FORMATTER -> Icons.Rounded.DataObject
    SpotlightCommandId.OPEN_QR_GENERATOR -> Icons.Rounded.QrCode2
    SpotlightCommandId.OPEN_REGEX_TESTER -> Icons.Rounded.Code
    SpotlightCommandId.OPEN_CODEC_STUDIO -> Icons.Rounded.Key
    SpotlightCommandId.OPEN_COLLECTIONS -> Icons.Rounded.Folder
    SpotlightCommandId.OPEN_FAVORITES -> Icons.Rounded.Star
    SpotlightCommandId.OPEN_SETTINGS -> Icons.Rounded.Settings
    SpotlightCommandId.TOGGLE_REDUCED_MOTION -> Icons.Rounded.MotionPhotosOff
}
