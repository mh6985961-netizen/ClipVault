package com.example.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.clipboard.ContentClassifier
import com.example.domain.model.ClipCollection
import com.example.domain.tools.AutoRoutingEngine
import com.example.domain.tools.AutoRoutingRule
import com.example.domain.tools.RoutingMatchKind
import com.example.ui.components.ExpressiveEmptyState
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.state.ClipVaultEvent
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveTick

/**
 * Smart Auto-Routing Rules manager + Live Rule Tester.
 * Automatically sorts incoming captured clips into target collections and applies pin/favorite flags.
 */
@Composable
fun AutoRoutingRulesPanel(
    rules: List<AutoRoutingRule>,
    collections: List<ClipCollection>,
    autoRoutingEngine: AutoRoutingEngine,
    onEvent: (ClipVaultEvent) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val classifier = remember { ContentClassifier() }
    var showRuleEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AutoRoutingRule?>(null) }
    var testSample by remember { mutableStateOf("") }

    val testMatch = remember(testSample, rules) {
        if (testSample.isBlank()) null
        else {
            val detected = classifier.classify(testSample)
            autoRoutingEngine.evaluate(testSample, detected, rules)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Smart Auto-Routing",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Automatically file captured clips into collections by domain, type, keyword, or regex.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            FilledTonalButton(
                onClick = {
                    haptics.performExpressiveTick()
                    editingRule = null
                    showRuleEditor = true
                },
                shape = ExpressiveShapes.Pill,
                modifier = Modifier.testTag("routing_add_rule_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Rule")
            }
        }

        if (rules.isEmpty()) {
            ExpressiveEmptyState(
                title = "No routing rules configured",
                description = "Create a rule like \"github.com → Code & Snippets\" to organize captured clips automatically.",
                icon = Icons.AutoMirrored.Rounded.AltRoute,
                primaryActionLabel = "Add First Rule",
                onPrimaryAction = {
                    editingRule = null
                    showRuleEditor = true
                },
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rules.forEach { rule ->
                    val targetName = collections.firstOrNull { it.id == rule.targetCollectionId }?.name ?: "No Collection"
                    Surface(
                        shape = ExpressiveShapes.ClipCard,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routing_rule_card_${rule.id}"),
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${rule.matchKind.label}: ${rule.pattern}",
                                        style = ClipVaultTextStyles.MonoClipBody,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = {
                                        onEvent(ClipVaultEvent.ToggleRoutingRule(rule.id, it))
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = ExpressiveShapes.Pill,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                    ) {
                                        Text(
                                            text = "→ $targetName",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    if (rule.autoPin) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = "Auto-Pin",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    if (rule.autoFavorite) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Auto-Favorite",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                Row {
                                    IconButton(
                                        onClick = {
                                            editingRule = rule
                                            showRuleEditor = true
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit rule",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEvent(ClipVaultEvent.DeleteRoutingRule(rule.id)) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete rule",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Rule Simulator
            ExpressiveSectionHeader(title = "Test Your Rules")
            ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = testSample,
                        onValueChange = { testSample = it },
                        label = { Text("Sample Clipboard Text") },
                        placeholder = { Text("Paste a URL or snippet to see which rule triggers…") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("routing_live_tester_input"),
                    )
                    if (testSample.isNotBlank()) {
                        val status = if (testMatch != null) {
                            val col = collections.firstOrNull { it.id == testMatch.targetCollectionId }?.name ?: "Default"
                            "Matches \"${testMatch.matchedRule.name}\" → $col"
                        } else {
                            "No enabled rule matched this sample."
                        }
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (testMatch != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showRuleEditor) {
        AutoRoutingRuleEditorSheet(
            existing = editingRule,
            collections = collections,
            onSave = { name, matchKindKey, pattern, targetColId, autoPin, autoFav ->
                onEvent(
                    ClipVaultEvent.UpsertRoutingRule(
                        id = editingRule?.id,
                        name = name,
                        matchKindKey = matchKindKey,
                        pattern = pattern,
                        targetCollectionId = targetColId,
                        autoPin = autoPin,
                        autoFavorite = autoFav,
                        enabled = editingRule?.enabled ?: true,
                    ),
                )
                showRuleEditor = false
            },
            onDismiss = { showRuleEditor = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoRoutingRulesModalSheet(
    rules: List<AutoRoutingRule>,
    collections: List<ClipCollection>,
    autoRoutingEngine: AutoRoutingEngine,
    onEvent: (ClipVaultEvent) -> Unit,
    onDismiss: () -> Unit,
) {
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
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            AutoRoutingRulesPanel(
                rules = rules,
                collections = collections,
                autoRoutingEngine = autoRoutingEngine,
                onEvent = onEvent,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AutoRoutingRuleEditorSheet(
    existing: AutoRoutingRule?,
    collections: List<ClipCollection>,
    onSave: (
        name: String,
        matchKindKey: String,
        pattern: String,
        targetCollectionId: Long?,
        autoPin: Boolean,
        autoFavorite: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var matchKind by remember(existing) { mutableStateOf(existing?.matchKind ?: RoutingMatchKind.DOMAIN_CONTAINS) }
    var pattern by remember(existing) { mutableStateOf(existing?.pattern.orEmpty()) }
    var targetCollectionId by remember(existing) { mutableStateOf(existing?.targetCollectionId ?: collections.firstOrNull()?.id) }
    var autoPin by remember(existing) { mutableStateOf(existing?.autoPin ?: false) }
    var autoFavorite by remember(existing) { mutableStateOf(existing?.autoFavorite ?: false) }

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
                .testTag("routing_rule_editor_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (existing == null) "New Auto-Routing Rule" else "Edit Auto-Routing Rule",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Rule Name") },
                placeholder = { Text("e.g. GitHub Links") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            ExpressiveSectionHeader(title = "Match Condition")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                RoutingMatchKind.entries.forEach { kind ->
                    FilterChip(
                        selected = matchKind == kind,
                        onClick = { matchKind = kind },
                        shape = ExpressiveShapes.Pill,
                        label = { Text(kind.label) },
                    )
                }
            }

            OutlinedTextField(
                value = pattern,
                onValueChange = { pattern = it },
                label = { Text("Pattern") },
                placeholder = { Text(matchKind.placeholder) },
                singleLine = true,
                textStyle = ClipVaultTextStyles.MonoClipBody,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            ExpressiveSectionHeader(title = "Destination Collection")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = targetCollectionId == null,
                    onClick = { targetCollectionId = null },
                    shape = ExpressiveShapes.Pill,
                    label = { Text("None") },
                )
                collections.forEach { col ->
                    FilterChip(
                        selected = targetCollectionId == col.id,
                        onClick = { targetCollectionId = col.id },
                        shape = ExpressiveShapes.Pill,
                        label = { Text(col.name) },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { autoPin = !autoPin }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Auto-Pin matching clips", style = MaterialTheme.typography.titleSmall)
                Switch(checked = autoPin, onCheckedChange = { autoPin = it })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { autoFavorite = !autoFavorite }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Auto-Favorite matching clips", style = MaterialTheme.typography.titleSmall)
                Switch(checked = autoFavorite, onCheckedChange = { autoFavorite = it })
            }

            Button(
                onClick = {
                    onSave(name, matchKind.key, pattern, targetCollectionId, autoPin, autoFavorite)
                },
                enabled = name.isNotBlank() && pattern.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routing_rule_save_button"),
            ) {
                Text(if (existing == null) "Save Rule" else "Update Rule")
            }
        }
    }
}
