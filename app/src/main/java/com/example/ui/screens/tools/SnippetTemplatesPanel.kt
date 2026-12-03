package com.example.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.tools.SnippetTemplate
import com.example.domain.tools.SnippetTemplateEngine
import com.example.ui.components.ExpressiveEmptyState
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.state.ClipVaultEvent
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick

/**
 * Reusable Snippet Templates panel with dynamic {{variable:default}} placeholder support.
 */
@Composable
fun SnippetTemplatesPanel(
    templates: List<SnippetTemplate>,
    engine: SnippetTemplateEngine,
    onEvent: (ClipVaultEvent) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var activeFillTemplate by remember { mutableStateOf<SnippetTemplate?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<SnippetTemplate?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Reusable Snippets",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Tap any template to fill dynamic {{variables}} and copy instantly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            FilledTonalButton(
                onClick = {
                    haptics.performExpressiveTick()
                    editingTemplate = null
                    showEditorSheet = true
                },
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.testTag("templates_add_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New")
            }
        }

        if (templates.isEmpty()) {
            ExpressiveEmptyState(
                title = "No snippet templates yet",
                description = "Create reusable templates with {{placeholders}} and built-in {{date}} or {{uuid}} tokens.",
                icon = Icons.Rounded.Description,
                primaryActionLabel = "Create Template",
                onPrimaryAction = {
                    editingTemplate = null
                    showEditorSheet = true
                },
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                templates.forEach { template ->
                    val placeholders = remember(template.body) { engine.extractPlaceholders(template.body) }
                    Surface(
                        shape = ExpressiveShapes.ClipCard,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressivePressScale(pressedScale = 0.985f)
                            .clip(ExpressiveShapes.ClipCard)
                            .clickable {
                                haptics.performExpressiveTick()
                                activeFillTemplate = template
                            }
                            .testTag("template_card_${template.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = ExpressiveShapes.Pill,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = template.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    Text(
                                        text = "${placeholders.size} fields",
                                        style = ClipVaultTextStyles.TabularMetricSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Row {
                                    IconButton(
                                        onClick = {
                                            editingTemplate = template
                                            showEditorSheet = true
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit template",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEvent(ClipVaultEvent.DeleteTemplate(template.id)) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete template",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            Text(
                                text = template.body,
                                style = ClipVaultTextStyles.MonoClipBody,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    activeFillTemplate?.let { template ->
        TemplateFillModalSheet(
            template = template,
            engine = engine,
            onUse = { rendered, saveToVault ->
                onEvent(
                    ClipVaultEvent.UseTemplate(
                        templateId = template.id,
                        title = template.title,
                        renderedText = rendered,
                        saveToVault = saveToVault,
                    ),
                )
                activeFillTemplate = null
            },
            onDismiss = { activeFillTemplate = null },
        )
    }

    if (showEditorSheet) {
        TemplateEditorModalSheet(
            existing = editingTemplate,
            onSave = { title, category, body ->
                onEvent(
                    ClipVaultEvent.UpsertTemplate(
                        id = editingTemplate?.id,
                        title = title,
                        category = category,
                        body = body,
                    ),
                )
                showEditorSheet = false
            },
            onDismiss = { showEditorSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplateFillModalSheet(
    template: SnippetTemplate,
    engine: SnippetTemplateEngine,
    onUse: (renderedText: String, saveToVault: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val placeholders = remember(template.body) {
        engine.extractPlaceholders(template.body).filterNot { it.isBuiltIn }
    }
    val values = remember(template.id) {
        mutableStateMapOf<String, String>().apply {
            placeholders.forEach { put(it.name, it.defaultValue) }
        }
    }
    val rendered = engine.render(template.body, values)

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
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("template_fill_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = template.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Live Rendered Preview
            ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "LIVE PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = rendered,
                        style = ClipVaultTextStyles.MonoClipBody,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (placeholders.isNotEmpty()) {
                ExpressiveSectionHeader(title = "Variables")
                placeholders.forEach { ph ->
                    OutlinedTextField(
                        value = values[ph.name].orEmpty(),
                        onValueChange = { values[ph.name] = it },
                        label = { Text(ph.name.replace('_', ' ')) },
                        placeholder = if (ph.defaultValue.isNotEmpty()) {
                            { Text(ph.defaultValue) }
                        } else {
                            null
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        haptics.performExpressiveConfirm()
                        onUse(rendered, false)
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("template_copy_rendered"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }
                FilledTonalButton(
                    onClick = {
                        haptics.performExpressiveConfirm()
                        onUse(rendered, true)
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("template_copy_and_save"),
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy & Save")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TemplateEditorModalSheet(
    existing: SnippetTemplate?,
    onSave: (title: String, category: String, body: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "Work") }
    var body by remember(existing) { mutableStateOf(existing?.body.orEmpty()) }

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
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("template_editor_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existing == null) "New Snippet Template" else "Edit Template",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Template Title") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Category") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Template Body") },
                placeholder = { Text("Hi {{name}}, update for {{iso_date}}:\n- {{summary:All clear}}") },
                minLines = 5,
                maxLines = 10,
                textStyle = ClipVaultTextStyles.MonoClipBody,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "Tap to insert dynamic token:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("{{variable}}", "{{date}}", "{{iso_date}}", "{{time}}", "{{uuid}}").forEach { token ->
                    AssistChip(
                        onClick = { body = if (body.isEmpty()) token else "$body $token" },
                        shape = ExpressiveShapes.Pill,
                        label = { Text(token, style = ClipVaultTextStyles.MonoBadge) },
                    )
                }
            }

            Button(
                onClick = { onSave(title, category, body) },
                enabled = title.isNotBlank() && body.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_save_button"),
            ) {
                Text(if (existing == null) "Create Template" else "Save Changes")
            }
        }
    }
}
