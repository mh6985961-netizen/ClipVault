package com.example.ui.screens.tools

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.domain.tools.DevCodecAndCryptoEngine
import com.example.domain.tools.HashDigestBundle
import com.example.domain.tools.MarkdownBlock
import com.example.domain.tools.RegexEvaluationResult
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class CodecMode(val label: String) {
    BASE64("Base64"),
    URL("URL"),
    HEX("Hex"),
    HASH("Hashes"),
}

/**
 * Calm, single-focus offline Codec & Cryptographic Hash Studio
 * supporting Base64 (standard/URL-safe), URL encoding, Hex bytes, and MD5/SHA-1/SHA-256/SHA-512.
 */
@Composable
fun CodecAndHashPanel(
    text: String,
    onTextChange: (String) -> Unit,
    engine: DevCodecAndCryptoEngine,
    onCopyResult: (label: String, value: String) -> Unit,
    onSaveAsClip: (title: String, content: String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var mode by rememberSaveable { mutableStateOf(CodecMode.BASE64) }
    var urlSafeBase64 by rememberSaveable { mutableStateOf(false) }
    var outputText by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            CodecMode.entries.forEachIndexed { index, item ->
                SegmentedButton(
                    selected = mode == item,
                    onClick = {
                        haptics.performExpressiveTick()
                        mode = item
                        errorMessage = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, CodecMode.entries.size),
                    label = { Text(item.label, maxLines = 1) },
                    modifier = Modifier.testTag("codec_mode_${item.name.lowercase()}"),
                )
            }
        }

        OutlinedTextField(
            value = text,
            onValueChange = {
                onTextChange(it)
                errorMessage = null
            },
            label = { Text("Source Text") },
            placeholder = { Text("Enter text, token, URL, or payload…") },
            minLines = 4,
            maxLines = 9,
            textStyle = ClipVaultTextStyles.MonoClipBody,
            isError = errorMessage != null,
            supportingText = errorMessage?.let { msg -> { Text(msg) } },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_codec_input"),
        )

        if (mode == CodecMode.HASH) {
            val bundle by produceState(
                initialValue = remember { engine.computeHashes(text) },
                key1 = text,
                key2 = engine,
            ) {
                value = withContext(Dispatchers.Default) {
                    engine.computeHashes(text)
                }
            }
            ExpressiveSectionHeader(title = "Cryptographic Digests")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HashDigestCard("SHA-256", bundle.sha256) { onCopyResult("SHA-256", bundle.sha256) }
                HashDigestCard("SHA-512", bundle.sha512) { onCopyResult("SHA-512", bundle.sha512) }
                HashDigestCard("SHA-1", bundle.sha1) { onCopyResult("SHA-1", bundle.sha1) }
                HashDigestCard("MD5", bundle.md5) { onCopyResult("MD5", bundle.md5) }
            }
        } else {
            if (mode == CodecMode.BASE64) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = urlSafeBase64,
                        onClick = { urlSafeBase64 = !urlSafeBase64 },
                        shape = ExpressiveShapes.Pill,
                        label = { Text("URL-Safe Base64 (no padding)") },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        haptics.performExpressiveTick()
                        errorMessage = null
                        outputText = when (mode) {
                            CodecMode.BASE64 -> engine.encodeBase64(text, urlSafe = urlSafeBase64)
                            CodecMode.URL -> engine.encodeUrl(text)
                            CodecMode.HEX -> engine.encodeHex(text, spaced = true)
                            CodecMode.HASH -> ""
                        }
                    },
                    enabled = text.isNotEmpty(),
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codec_encode_btn"),
                ) {
                    Text("Encode")
                }
                OutlinedButton(
                    onClick = {
                        haptics.performExpressiveTick()
                        val res = when (mode) {
                            CodecMode.BASE64 -> engine.decodeBase64(text)
                            CodecMode.URL -> engine.decodeUrl(text)
                            CodecMode.HEX -> engine.decodeHex(text)
                            CodecMode.HASH -> Result.success("")
                        }
                        res.onSuccess {
                            outputText = it
                            errorMessage = null
                        }.onFailure {
                            errorMessage = it.localizedMessage ?: "Unable to decode input"
                        }
                    },
                    enabled = text.isNotEmpty(),
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("codec_decode_btn"),
                ) {
                    Text("Decode")
                }
            }

            if (outputText.isNotEmpty()) {
                ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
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
                                text = "Output",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Surface(
                                onClick = {
                                    onTextChange(outputText)
                                    outputText = ""
                                },
                                shape = ExpressiveShapes.Pill,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text("Use as Input", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Text(
                            text = outputText,
                            style = ClipVaultTextStyles.MonoClipBody,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("codec_output_text"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { onCopyResult("${mode.label} Result", outputText) },
                                shape = ExpressiveShapes.Pill,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy")
                            }
                            OutlinedButton(
                                onClick = { onSaveAsClip("${mode.label} Output", outputText) },
                                shape = ExpressiveShapes.Pill,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Clip")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HashDigestCard(
    algorithm: String,
    digest: String,
    onCopy: () -> Unit,
) {
    Surface(
        onClick = onCopy,
        shape = ExpressiveShapes.ToolTile,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hash_card_${algorithm.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = algorithm,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = digest,
                    style = ClipVaultTextStyles.MonoClipBody,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy $algorithm",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Interactive Regular Expression Tester with live inline match highlighting,
 * capture group inspection, and live regex replacement output.
 */
@Composable
fun RegexTesterPanel(
    sampleText: String,
    onSampleChange: (String) -> Unit,
    engine: DevCodecAndCryptoEngine,
    onCopyResult: (label: String, value: String) -> Unit,
) {
    var pattern by rememberSaveable { mutableStateOf("") }
    var replacement by rememberSaveable { mutableStateOf("") }
    var ignoreCase by rememberSaveable { mutableStateOf(true) }
    var multiline by rememberSaveable { mutableStateOf(true) }

    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer

    val regexSnapshot by produceState(
        initialValue = remember {
            RegexEvaluationResult(isValid = true) to AnnotatedString(sampleText)
        },
        key1 = pattern,
        key2 = sampleText,
        key3 = Triple(ignoreCase, multiline, replacement),
    ) {
        if (pattern.isBlank()) {
            value = RegexEvaluationResult(isValid = true) to AnnotatedString(sampleText)
        } else {
            value = withContext(Dispatchers.Default) {
                val eval = engine.evaluateRegex(
                    pattern = pattern,
                    sampleText = sampleText,
                    ignoreCase = ignoreCase,
                    multiline = multiline,
                    replacement = replacement.takeIf { it.isNotEmpty() },
                )
                val highlighted = buildAnnotatedString {
                    if (!eval.isValid || eval.matches.isEmpty()) {
                        append(sampleText)
                    } else {
                        var cursor = 0
                        eval.matches.forEach { m ->
                            if (m.start >= cursor && m.endExclusive <= sampleText.length) {
                                if (m.start > cursor) append(sampleText.substring(cursor, m.start))
                                withStyle(
                                    SpanStyle(
                                        background = highlightBg,
                                        color = highlightFg,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                ) {
                                    append(sampleText.substring(m.start, m.endExclusive))
                                }
                                cursor = m.endExclusive
                            }
                        }
                        if (cursor < sampleText.length) append(sampleText.substring(cursor))
                    }
                }
                eval to highlighted
            }
        }
    }
    val evaluation = regexSnapshot.first
    val highlightedSample = regexSnapshot.second

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(
            value = pattern,
            onValueChange = { pattern = it },
            label = { Text("Regex Pattern") },
            placeholder = { Text("""e.g. \b[A-Z0-9._%+-]+@[A-Z0-9.-]+\b""") },
            singleLine = true,
            textStyle = ClipVaultTextStyles.MonoClipBody,
            isError = !evaluation.isValid,
            supportingText = evaluation.errorMessage?.let { err -> { Text(err) } },
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_regex_pattern"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = ignoreCase,
                onClick = { ignoreCase = !ignoreCase },
                shape = ExpressiveShapes.Pill,
                label = { Text("Ignore Case (i)") },
            )
            FilterChip(
                selected = multiline,
                onClick = { multiline = !multiline },
                shape = ExpressiveShapes.Pill,
                label = { Text("Multiline (m)") },
            )
        }

        OutlinedTextField(
            value = sampleText,
            onValueChange = onSampleChange,
            label = { Text("Test Text") },
            placeholder = { Text("Paste text to match against your regex…") },
            minLines = 4,
            maxLines = 8,
            textStyle = ClipVaultTextStyles.MonoClipBody,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_regex_sample"),
        )

        if (pattern.isNotBlank() && evaluation.isValid) {
            ExpressiveSectionHeader(
                title = "Live Highlighted Matches",
                count = evaluation.matches.size,
            )

            ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (sampleText.isEmpty()) {
                        AnnotatedString("Enter test text above to preview highlights.")
                    } else {
                        highlightedSample
                    },
                    style = ClipVaultTextStyles.MonoClipBody,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(16.dp),
                )
            }

            if (evaluation.matches.isNotEmpty()) {
                OutlinedTextField(
                    value = replacement,
                    onValueChange = { replacement = it },
                    label = { Text("Optional Replacement (supports \$1, \$2)") },
                    singleLine = true,
                    textStyle = ClipVaultTextStyles.MonoClipBody,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                val replaced = evaluation.replacedText
                if (replaced != null) {
                    ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Replaced Result",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = replaced,
                                style = ClipVaultTextStyles.MonoClipBody,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FilledTonalButton(
                                onClick = { onCopyResult("Regex Replacement", replaced) },
                                shape = ExpressiveShapes.Pill,
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Replaced Text")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean Markdown Editor & Styled Previewer supporting headings, bullet lists,
 * blockquotes, horizontal dividers, and fenced code blocks.
 */
@Composable
fun MarkdownPreviewPanel(
    text: String,
    onTextChange: (String) -> Unit,
    engine: DevCodecAndCryptoEngine,
    onCopyResult: (String) -> Unit,
) {
    var previewMode by rememberSaveable { mutableStateOf(false) }
    val blocks by produceState<List<MarkdownBlock>>(
        initialValue = emptyList(),
        key1 = previewMode,
        key2 = text,
        key3 = engine,
    ) {
        value = if (!previewMode || text.isBlank()) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                engine.parseMarkdown(text)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !previewMode,
                onClick = { previewMode = false },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                label = { Text("Write Markdown") },
            )
            SegmentedButton(
                selected = previewMode,
                onClick = { previewMode = true },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                label = { Text("Rendered Preview") },
            )
        }

        AnimatedContent(
            targetState = previewMode,
            transitionSpec = ExpressiveMotion.expressiveTabTransition(),
            label = "markdown_mode_switch",
        ) { isPreview ->
            if (!isPreview) {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    label = { Text("Markdown Source") },
                    placeholder = { Text("# Title\n\n- Bullet item\n> Quote\n\n```kotlin\nval ready = true\n```") },
                    minLines = 8,
                    maxLines = 16,
                    textStyle = ClipVaultTextStyles.MonoClipBody,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tools_markdown_input"),
                )
            } else {
                ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (blocks.isEmpty()) {
                            Text(
                                text = "Switch to Write Markdown or load a clip to preview rich typography.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            blocks.forEach { block ->
                                when (block) {
                                    is MarkdownBlock.Heading -> {
                                        Text(
                                            text = block.text,
                                            style = when (block.level) {
                                                1 -> MaterialTheme.typography.headlineSmall
                                                2 -> MaterialTheme.typography.titleLarge
                                                else -> MaterialTheme.typography.titleMedium
                                            },
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    is MarkdownBlock.Paragraph -> {
                                        Text(
                                            text = block.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    is MarkdownBlock.BulletItem -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "•",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = block.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                    is MarkdownBlock.BlockQuote -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(22.dp)
                                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
                                            )
                                            Text(
                                                text = block.text,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    is MarkdownBlock.CodeFence -> {
                                        Surface(
                                            shape = ExpressiveShapes.CodeBlock,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (block.language.isNotBlank()) {
                                                    Text(
                                                        text = block.language.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                Text(
                                                    text = block.code,
                                                    style = ClipVaultTextStyles.MonoClipBody,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                    MarkdownBlock.Divider -> {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 4.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (text.isNotBlank()) {
            FilledTonalButton(
                onClick = { onCopyResult(text) },
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Markdown Source")
            }
        }
    }
}
