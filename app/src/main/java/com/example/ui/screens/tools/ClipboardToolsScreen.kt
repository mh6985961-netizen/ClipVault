package com.example.ui.screens.tools

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Key
import androidx.compose.ui.draw.clip
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.tools.AutoRoutingEngine
import com.example.domain.tools.AutoRoutingRule
import com.example.domain.tools.DevCodecAndCryptoEngine
import com.example.domain.tools.DiffResult
import com.example.domain.tools.DiffStatus
import com.example.domain.tools.QrCodeGenerator
import com.example.domain.tools.SnippetTemplate
import com.example.domain.tools.SnippetTemplateEngine
import com.example.domain.tools.TextMetrics
import com.example.domain.tools.TextTransformEngine
import com.example.ui.components.ExpressiveMetricTile
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.components.formatByteSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.design.ExpressiveHeaderCircleButton
import com.example.ui.design.ExpressiveScreenHeader
import com.example.ui.design.ToolsWorkbenchHeroCard
import com.example.ui.state.ClipVaultEvent
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveTick

private enum class ToolCategory(val label: String, val icon: ImageVector) {
    TRANSFORM("Transform", Icons.Rounded.AutoFixHigh),
    TEMPLATES("Templates", Icons.AutoMirrored.Rounded.TextSnippet),
    CODEC("Codec & Hash", Icons.Rounded.Key),
    REGEX("Regex", Icons.Rounded.Code),
    MARKDOWN("Markdown", Icons.Rounded.Description),
    JSON("JSON", Icons.Rounded.DataObject),
    ANALYZE("Inspect", Icons.Rounded.QueryStats),
    DIFF("Compare", Icons.AutoMirrored.Rounded.CompareArrows),
    QR("QR Code", Icons.Rounded.QrCode2),
    RULES("Auto-Rules", Icons.AutoMirrored.Rounded.AltRoute),
}

@Composable
fun ClipboardToolsScreen(
    recentClips: List<ClipItem>,
    collections: List<ClipCollection>,
    templates: List<SnippetTemplate>,
    routingRules: List<AutoRoutingRule>,
    initialText: String?,
    initialToolKey: String? = null,
    onInitialTextConsumed: () -> Unit,
    readClipboardText: () -> String?,
    transformEngine: TextTransformEngine,
    devCodecEngine: DevCodecAndCryptoEngine,
    snippetTemplateEngine: SnippetTemplateEngine,
    autoRoutingEngine: AutoRoutingEngine,
    qrCodeGenerator: QrCodeGenerator,
    onEvent: (ClipVaultEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val currentRoutingRules by rememberUpdatedState(routingRules)
    val listState = rememberLazyListState()
    val boundedTextSaver = remember { com.example.ui.state.boundedStringSaver() }
    var selectedTool by rememberSaveable { mutableStateOf(ToolCategory.TRANSFORM) }
    var workingText by rememberSaveable(stateSaver = boundedTextSaver) { mutableStateOf("") }
    var diffRightText by rememberSaveable(stateSaver = boundedTextSaver) { mutableStateOf("") }

    val usesTextBuffer by remember {
        derivedStateOf { selectedTool != ToolCategory.TEMPLATES && selectedTool != ToolCategory.RULES }
    }
    val activeRulesCount by remember {
        derivedStateOf { currentRoutingRules.count { it.enabled } }
    }

    LaunchedEffect(initialText, initialToolKey) {
        val hasText = !initialText.isNullOrBlank()
        val hasToolKey = !initialToolKey.isNullOrBlank()
        if (!initialText.isNullOrBlank()) {
            workingText = initialText
        }
        if (!initialToolKey.isNullOrBlank()) {
            when (initialToolKey.uppercase()) {
                "JSON" -> selectedTool = ToolCategory.JSON
                "MARKDOWN" -> selectedTool = ToolCategory.MARKDOWN
                "CODEC" -> selectedTool = ToolCategory.CODEC
                "REGEX" -> selectedTool = ToolCategory.REGEX
                "QR" -> selectedTool = ToolCategory.QR
            }
        }
        if (hasText || hasToolKey) {
            onInitialTextConsumed()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .statusBarsPadding()
                .testTag("tools_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "tools_header", contentType = "tools_header") {
                ExpressiveScreenHeader(
                    title = "Tools Studio",
                    subtitle = "Offline utilities, templates & automation",
                    trailing = {
                        if (usesTextBuffer && workingText.isNotEmpty()) {
                            ExpressiveHeaderCircleButton(
                                icon = Icons.Rounded.ClearAll,
                                contentDescription = "Clear buffer",
                                onClick = {
                                    haptics.performExpressiveTick()
                                    workingText = ""
                                },
                                testTag = "tools_clear_buffer",
                            )
                        }
                        if (usesTextBuffer) {
                            val clipboardScope = rememberCoroutineScope()
                            ExpressiveHeaderCircleButton(
                                icon = Icons.Rounded.ContentPaste,
                                contentDescription = "Paste clipboard into buffer",
                                highlighted = true,
                                onClick = {
                                    haptics.performExpressiveTick()
                                    clipboardScope.launch {
                                        val pasted = withContext(Dispatchers.IO) { readClipboardText() }
                                        if (!pasted.isNullOrBlank()) {
                                            workingText = pasted
                                        }
                                    }
                                },
                                testTag = "tools_load_clipboard",
                            )
                        }
                    },
                )
            }

            // Live Canvas Workbench Telemetry Hero + 1-Tap Recent Clip Loader
            item(key = "tools_hero", contentType = "tools_hero") {
                ToolsWorkbenchHeroCard(
                    activeToolLabel = selectedTool.label,
                    activeToolIcon = selectedTool.icon,
                    workingText = workingText,
                    usesTextBuffer = usesTextBuffer,
                    templatesCount = templates.size,
                    activeRulesCount = activeRulesCount,
                    recentClips = recentClips,
                    onLoadClipIntoBuffer = { clip ->
                        workingText = clip.content
                    },
                )
            }

            // Single Calm Borderless Tonal Category Strip
            item(key = "tool_selector", contentType = "tool_selector") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToolCategory.entries.forEach { category ->
                        val selected = selectedTool == category
                        val bg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            animationSpec = ExpressiveMotion.effectsSpring(),
                            label = "tool_pill_bg",
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = ExpressiveMotion.effectsSpring(),
                            label = "tool_pill_fg",
                        )
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = bg,
                            modifier = Modifier
                                .clip(ExpressiveShapes.Pill)
                                .clickable {
                                    haptics.performExpressiveTick()
                                    selectedTool = category
                                }
                                .testTag("tool_tab_${category.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "tool_workspace", contentType = "tool_workspace") {
                AnimatedContent(
                    targetState = selectedTool,
                    contentKey = { it },
                    transitionSpec = ExpressiveMotion.expressiveTabTransition(),
                    label = "tool_workspace_content",
                ) { tool ->
                    when (tool) {
                        ToolCategory.TRANSFORM -> TransformToolPanel(
                            text = workingText,
                            onTextChange = { workingText = it },
                            engine = transformEngine,
                            onCopyResult = { onEvent(ClipVaultEvent.CopyRawText("Transformed Text", it)) },
                            onSaveAsClip = {
                                onEvent(
                                    ClipVaultEvent.CreateManualClip(
                                        title = "Cleaned Text",
                                        content = it,
                                        type = ClipType.TEXT,
                                        collectionId = null,
                                        isPinned = false,
                                        isFavorite = false,
                                    ),
                                )
                            },
                        )

                        ToolCategory.TEMPLATES -> SnippetTemplatesPanel(
                            templates = templates,
                            engine = snippetTemplateEngine,
                            onEvent = onEvent,
                        )

                        ToolCategory.CODEC -> CodecAndHashPanel(
                            text = workingText,
                            onTextChange = { workingText = it },
                            engine = devCodecEngine,
                            onCopyResult = { label, value -> onEvent(ClipVaultEvent.CopyRawText(label, value)) },
                            onSaveAsClip = { title, content ->
                                onEvent(
                                    ClipVaultEvent.CreateManualClip(
                                        title = title,
                                        content = content,
                                        type = ClipType.CODE,
                                        collectionId = null,
                                        isPinned = false,
                                        isFavorite = false,
                                    ),
                                )
                            },
                        )

                        ToolCategory.REGEX -> RegexTesterPanel(
                            sampleText = workingText,
                            onSampleChange = { workingText = it },
                            engine = devCodecEngine,
                            onCopyResult = { label, value -> onEvent(ClipVaultEvent.CopyRawText(label, value)) },
                        )

                        ToolCategory.MARKDOWN -> MarkdownPreviewPanel(
                            text = workingText,
                            onTextChange = { workingText = it },
                            engine = devCodecEngine,
                            onCopyResult = { onEvent(ClipVaultEvent.CopyRawText("Markdown", it)) },
                        )

                        ToolCategory.ANALYZE -> InspectAndExtractPanel(
                            text = workingText,
                            onTextChange = { workingText = it },
                            engine = transformEngine,
                            onCopyItem = { label, value ->
                                onEvent(ClipVaultEvent.CopyRawText(label, value))
                            },
                        )

                        ToolCategory.JSON -> JsonFormatterPanel(
                            text = workingText,
                            onTextChange = { workingText = it },
                            engine = transformEngine,
                            onCopyResult = { onEvent(ClipVaultEvent.CopyRawText("Formatted JSON", it)) },
                            onSaveAsClip = {
                                onEvent(
                                    ClipVaultEvent.CreateManualClip(
                                        title = "Formatted JSON",
                                        content = it,
                                        type = ClipType.CODE,
                                        collectionId = null,
                                        isPinned = false,
                                        isFavorite = false,
                                    ),
                                )
                            },
                        )

                        ToolCategory.DIFF -> TextComparePanel(
                            leftText = workingText,
                            rightText = diffRightText,
                            onLeftChange = { workingText = it },
                            onRightChange = { diffRightText = it },
                            engine = transformEngine,
                        )

                        ToolCategory.QR -> QrGeneratorPanel(
                            text = workingText,
                            onTextChange = { workingText = it },
                            generator = qrCodeGenerator,
                        )

                        ToolCategory.RULES -> AutoRoutingRulesPanel(
                            rules = routingRules,
                            collections = collections,
                            autoRoutingEngine = autoRoutingEngine,
                            onEvent = onEvent,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransformToolPanel(
    text: String,
    onTextChange: (String) -> Unit,
    engine: TextTransformEngine,
    onCopyResult: (String) -> Unit,
    onSaveAsClip: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text("Input / Working Text") },
            placeholder = { Text("Paste or type text to clean, format, or transform…") },
            minLines = 5,
            maxLines = 12,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_transform_input"),
        )

        ExpressiveSectionHeader(title = "One-Tap Transforms")

        val haptics = LocalHapticFeedback.current
        val transformActions = listOf(
            Triple("Clean Text", "tool_action_clean") { engine.cleanText(text) },
            Triple("Remove Extra Spaces", "tool_action_spaces") { engine.removeExtraSpaces(text) },
            Triple("Remove Duplicate Lines", "tool_action_dedup") { engine.removeDuplicateLines(text) },
            Triple("UPPERCASE", "tool_action_upper") { engine.toUppercase(text) },
            Triple("lowercase", "tool_action_lower") { engine.toLowercase(text) },
            Triple("Capitalize Sentences", "tool_action_sentences") { engine.capitalizeSentences(text) },
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            transformActions.forEach { (label, tag, action) ->
                Surface(
                    onClick = {
                        haptics.performExpressiveTick()
                        onTextChange(action())
                    },
                    shape = ExpressiveShapes.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .expressivePressScale(pressedScale = 0.96f)
                        .testTag(tag),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { if (text.isNotBlank()) onCopyResult(text) },
                enabled = text.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Result")
            }
            FilledTonalButton(
                onClick = { if (text.isNotBlank()) onSaveAsClip(text) },
                enabled = text.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Clip")
            }
        }
    }
}

private data class TextInspectionSnapshot(
    val metrics: TextMetrics = TextMetrics(0, 0, 0, 0, 0, 0, 0, 0),
    val urls: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
)

@Composable
private fun InspectAndExtractPanel(
    text: String,
    onTextChange: (String) -> Unit,
    engine: TextTransformEngine,
    onCopyItem: (String, String) -> Unit,
) {
    val inspection by produceState(
        initialValue = remember {
            if (text.isEmpty()) TextInspectionSnapshot()
            else TextInspectionSnapshot(
                metrics = engine.analyzeText(text),
                urls = engine.extractUrls(text),
                emails = engine.extractEmails(text),
            )
        },
        key1 = text,
        key2 = engine,
    ) {
        value = if (text.isEmpty()) {
            TextInspectionSnapshot()
        } else {
            withContext(Dispatchers.Default) {
                TextInspectionSnapshot(
                    metrics = engine.analyzeText(text),
                    urls = engine.extractUrls(text),
                    emails = engine.extractEmails(text),
                )
            }
        }
    }
    val metrics = inspection.metrics
    val urls = inspection.urls
    val emails = inspection.emails

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text("Text to Analyze") },
            placeholder = { Text("Paste text containing paragraphs, URLs, or emails…") },
            minLines = 4,
            maxLines = 9,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_analyze_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ExpressiveMetricTile(
                value = metrics.words.toString(),
                label = "Words",
                icon = Icons.Rounded.QueryStats,
                modifier = Modifier.weight(1f),
            )
            ExpressiveMetricTile(
                value = metrics.characters.toString(),
                label = "Characters",
                icon = Icons.Rounded.AutoFixHigh,
                modifier = Modifier.weight(1f),
            )
        }

        ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MetricRow("Without spaces", "${metrics.charactersNoSpaces} chars")
                MetricRow("Lines", "${metrics.lines}")
                MetricRow("Sentences", "${metrics.sentences}")
                MetricRow("Paragraphs", "${metrics.paragraphs}")
                MetricRow("UTF-8 Size", formatByteSize(metrics.utf8Bytes.toLong()))
                MetricRow("Est. reading time", "${metrics.readingTimeSeconds}s")
            }
        }

        // Extracted URLs
        ExpressiveSectionHeader(title = "Extracted URLs", count = urls.size)
        if (urls.isEmpty()) {
            Text(
                text = "No URLs found in the current text.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                urls.forEach { url ->
                    ExtractedValueRow(
                        value = url,
                        icon = Icons.Rounded.Link,
                        onCopy = { onCopyItem("Extracted URL", url) },
                    )
                }
            }
        }

        // Extracted Emails
        ExpressiveSectionHeader(title = "Extracted Emails", count = emails.size)
        if (emails.isEmpty()) {
            Text(
                text = "No email addresses found in the current text.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                emails.forEach { email ->
                    ExtractedValueRow(
                        value = email,
                        icon = Icons.Rounded.Email,
                        onCopy = { onCopyItem("Extracted Email", email) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = ClipVaultTextStyles.TabularMetricSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ExtractedValueRow(
    value: String,
    icon: ImageVector,
    onCopy: () -> Unit,
) {
    Surface(
        onClick = onCopy,
        shape = ExpressiveShapes.ToolTile,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = ClipVaultTextStyles.MonoClipBody,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun JsonFormatterPanel(
    text: String,
    onTextChange: (String) -> Unit,
    engine: TextTransformEngine,
    onCopyResult: (String) -> Unit,
    onSaveAsClip: (String) -> Unit,
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                onTextChange(it)
                errorMessage = null
            },
            label = { Text("JSON Input") },
            placeholder = { Text("{\"name\":\"ClipVault\",\"offline\":true}") },
            minLines = 6,
            maxLines = 14,
            textStyle = ClipVaultTextStyles.MonoClipBody,
            isError = errorMessage != null,
            supportingText = errorMessage?.let { msg -> { Text(msg) } },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_json_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    engine.formatJson(text, indentSpaces = 2)
                        .onSuccess {
                            onTextChange(it)
                            errorMessage = null
                        }
                        .onFailure { errorMessage = it.localizedMessage ?: "Invalid JSON" }
                },
                shape = ExpressiveShapes.Pill,
                modifier = Modifier
                    .weight(1f)
                    .testTag("tools_json_pretty"),
            ) {
                Text("Pretty Format")
            }
            OutlinedButton(
                onClick = {
                    engine.minifyJson(text)
                        .onSuccess {
                            onTextChange(it)
                            errorMessage = null
                        }
                        .onFailure { errorMessage = it.localizedMessage ?: "Invalid JSON" }
                },
                shape = ExpressiveShapes.Pill,
                modifier = Modifier
                    .weight(1f)
                    .testTag("tools_json_minify"),
            ) {
                Text("Minify")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = { if (text.isNotBlank()) onCopyResult(text) },
                enabled = text.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.weight(1f),
            ) {
                Text("Copy JSON")
            }
            FilledTonalButton(
                onClick = { if (text.isNotBlank()) onSaveAsClip(text) },
                enabled = text.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.weight(1f),
            ) {
                Text("Save to Vault")
            }
        }
    }
}

private const val INITIAL_VISIBLE_DIFF_LINES = 120

@Composable
private fun TextComparePanel(
    leftText: String,
    rightText: String,
    onLeftChange: (String) -> Unit,
    onRightChange: (String) -> Unit,
    engine: TextTransformEngine,
) {
    val diff by produceState(
        initialValue = remember {
            if (leftText.isEmpty() && rightText.isEmpty()) {
                DiffResult(emptyList(), 0, 0, 0)
            } else {
                engine.diffTexts(leftText, rightText)
            }
        },
        key1 = leftText,
        key2 = rightText,
        key3 = engine,
    ) {
        value = if (leftText.isEmpty() && rightText.isEmpty()) {
            DiffResult(emptyList(), 0, 0, 0)
        } else {
            withContext(Dispatchers.Default) {
                engine.diffTexts(leftText, rightText)
            }
        }
    }
    var showAllDiffLines by remember(leftText, rightText) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = leftText,
            onValueChange = onLeftChange,
            label = { Text("Original Text (A)") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_diff_left"),
        )
        OutlinedTextField(
            value = rightText,
            onValueChange = onRightChange,
            label = { Text("Modified Text (B)") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_diff_right"),
        )

        ExpressiveSectionHeader(
            title = "Line Comparison",
            trailing = {
                Text(
                    text = "+${diff.addedCount}  -${diff.removedCount}  =${diff.unchangedCount}",
                    style = ClipVaultTextStyles.MonoBadge,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
        )

        ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (diff.lines.isEmpty()) {
                    Text(
                        text = "Enter two texts above to compare line differences.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(4.dp),
                    )
                } else {
                    val extendedColors = ClipVaultThemeTokens.extendedColors
                    val visibleLines = if (showAllDiffLines || diff.lines.size <= INITIAL_VISIBLE_DIFF_LINES) {
                        diff.lines
                    } else {
                        diff.lines.take(INITIAL_VISIBLE_DIFF_LINES)
                    }
                    visibleLines.forEach { line ->
                        val bg = when (line.status) {
                            DiffStatus.ADDED -> extendedColors.diffAddedContainer
                            DiffStatus.REMOVED -> extendedColors.diffRemovedContainer
                            DiffStatus.UNCHANGED -> Color.Transparent
                        }
                        val prefix = when (line.status) {
                            DiffStatus.ADDED -> "+ "
                            DiffStatus.REMOVED -> "- "
                            DiffStatus.UNCHANGED -> "  "
                        }
                        Text(
                            text = "$prefix${line.text}",
                            style = ClipVaultTextStyles.MonoClipBody,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bg, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (!showAllDiffLines && diff.lines.size > INITIAL_VISIBLE_DIFF_LINES) {
                        TextButton(
                            onClick = { showAllDiffLines = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text("Show all ${diff.lines.size} lines (${diff.lines.size - INITIAL_VISIBLE_DIFF_LINES} more)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QrGeneratorPanel(
    text: String,
    onTextChange: (String) -> Unit,
    generator: QrCodeGenerator,
) {
    val fgColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLowest.toArgb()

    val qrResultState = produceState<Result<Bitmap>?>(
        initialValue = null,
        key1 = text,
        key2 = fgColor,
        key3 = bgColor,
    ) {
        value = if (text.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                generator.generate(
                    content = text,
                    sizePx = 560,
                    foregroundColor = fgColor,
                    backgroundColor = bgColor,
                )
            }
        }
    }
    val qrResult = qrResultState.value

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text("Text or URL for QR Code") },
            placeholder = { Text("https://example.com or any short note…") },
            minLines = 3,
            maxLines = 6,
            supportingText = {
                Text(
                    text = "${text.length} / ${QrCodeGenerator.MAX_QR_CHARACTERS} characters",
                    style = ClipVaultTextStyles.TabularMetricSmall,
                )
            },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_qr_input"),
        )

        ExpressiveSurfaceCard(
            shape = ExpressiveShapes.HeroBanner,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    qrResult == null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(56.dp),
                            )
                            Text(
                                text = "Enter text or load a clip to generate an offline QR code.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    qrResult.isSuccess -> {
                        val bitmap = qrResult.getOrThrow()
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Generated QR Code",
                            modifier = Modifier
                                .size(240.dp)
                                .testTag("generated_qr_image"),
                        )
                    }
                    else -> {
                        Text(
                            text = qrResult.exceptionOrNull()?.localizedMessage ?: "Unable to generate QR code.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
