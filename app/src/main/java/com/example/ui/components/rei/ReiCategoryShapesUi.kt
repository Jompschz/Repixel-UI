package com.example.ui.components.rei

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppInfo
import com.example.model.AppShapeCategory
import com.example.model.IconShape
import com.example.model.ProcessedAppIcon
import com.example.model.ReiCategoryRule
import com.example.model.ReiCategoryShapesConfig
import com.example.ui.components.labelResId
import com.example.ui.components.toComposeShape
import com.example.ui.util.RepixelHaptics
import java.util.UUID

@Composable
fun ReiCategoryShapesExpandableSection(
    enabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleCategoryRuleEnabled: (String, Boolean) -> Unit = { _, _ -> },
    config: ReiCategoryShapesConfig,
    allApps: List<AppInfo>,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon? = { null },
    getCachedIcon: (AppInfo) -> ProcessedAppIcon? = { null },
    onSaveCategoryRule: (ReiCategoryRule) -> Unit,
    onDeleteCategoryRule: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<ReiCategoryRule?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "rei_categories_chevron_rotation",
    )
    val containerColor by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(durationMillis = 180),
        label = "rei_categories_card_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "rei_categories_card_border",
    )
    val title = stringResource(R.string.settings_rei_category_shapes_title)
    val expandCd = stringResource(
        if (expanded) R.string.cd_rei_categories_collapse else R.string.cd_rei_categories_expand
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("rei_category_shapes_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        RepixelHaptics.performSubtleTick(view, haptic)
                        expanded = !expanded
                    }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("rei_category_shapes_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Category,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("rei_category_shapes_experimental_badge"),
                        ) {
                            Text(
                                text = stringResource(R.string.experimental_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_rei_category_shapes_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = expandCd,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronRotation),
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = { next ->
                        onToggleEnabled(next)
                        if (next && !expanded) {
                            expanded = true
                        }
                    },
                    modifier = Modifier
                        .semantics { contentDescription = title }
                        .testTag("rei_category_shapes_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp)
                        .testTag("rei_categories_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                    config.rules.forEach { rule ->
                        val matchingCount = remember(rule, allApps) {
                            allApps.count { rule.matches(it) }
                        }
                        ReiCategoryCard(
                            rule = rule,
                            matchingAppsCount = matchingCount,
                            featureEnabled = enabled,
                            onClick = {
                                RepixelHaptics.performSubtleTick(view, haptic)
                                isCreatingNew = false
                                editingRule = rule
                            },
                            onToggleEnabled = { nextEnabled ->
                                onToggleCategoryRuleEnabled(rule.id, nextEnabled)
                            },
                        )
                    }
                    ReiCreateCustomCategoryCard(
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            isCreatingNew = true
                            editingRule = ReiCategoryRule(
                                id = "custom_${UUID.randomUUID()}",
                                name = "",
                                builtInCategory = null,
                                shape = IconShape.ROUNDED_HEXAGON,
                            )
                        },
                    )
                }
            }
        }
    }

    val activeRule = editingRule
    if (activeRule != null) {
        ReiCategoryEditorBottomSheet(
            rule = activeRule,
            isCreatingNew = isCreatingNew,
            allApps = allApps,
            loadIcon = loadIcon,
            getCachedIcon = getCachedIcon,
            onSave = { updated ->
                onSaveCategoryRule(updated)
                editingRule = null
                isCreatingNew = false
            },
            onDelete = if (!activeRule.isBuiltIn && !isCreatingNew) {
                {
                    onDeleteCategoryRule(activeRule.id)
                    editingRule = null
                    isCreatingNew = false
                }
            } else {
                null
            },
            onDismiss = {
                editingRule = null
                isCreatingNew = false
            },
        )
    }
}

@Composable
private fun ReiCategoryCard(
    rule: ReiCategoryRule,
    matchingAppsCount: Int,
    featureEnabled: Boolean,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val categoryTitle = reiCategoryDisplayName(rule)
    val toggleCd = stringResource(R.string.cd_rei_category_toggle, categoryTitle)
    val shapeLabel = stringResource(rule.shape.labelResId())
    val appsCountLabel = pluralStringResource(
        R.plurals.rei_category_apps_count,
        matchingAppsCount,
        matchingAppsCount,
    )
    val summary = stringResource(R.string.rei_category_summary_format, shapeLabel, appsCountLabel)
    val categoryIcon = reiCategoryIcon(rule)
    val shapeCompose = remember(rule.shape) { rule.shape.toComposeShape() }
    val isEffectivelyActive = featureEnabled && rule.enabled

    val badgeContainerColor by animateColorAsState(
        targetValue = if (isEffectivelyActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = tween(180),
        label = "rei_cat_badge_bg",
    )
    val badgeIconColor by animateColorAsState(
        targetValue = if (isEffectivelyActive) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "rei_cat_badge_tint",
    )
    val badgeBorderColor by animateColorAsState(
        targetValue = if (isEffectivelyActive) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
        animationSpec = tween(180),
        label = "rei_cat_badge_border",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(
                alpha = if (isEffectivelyActive) 0.55f else 0.35f,
            ),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .alpha(
                when {
                    isEffectivelyActive -> 1f
                    !rule.enabled -> 0.72f
                    else -> 0.80f
                }
            )
            .testTag("rei_category_card_${rule.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(shapeCompose)
                    .background(badgeContainerColor)
                    .border(
                        width = 1.25.dp,
                        color = badgeBorderColor,
                        shape = shapeCompose,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = categoryIcon,
                    contentDescription = null,
                    tint = badgeIconColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = categoryTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!rule.isBuiltIn) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.rei_category_custom_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(26.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            )
            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier
                    .semantics { contentDescription = toggleCd }
                    .testTag("rei_category_switch_${rule.id}"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
    }
}

@Composable
private fun ReiCreateCustomCategoryCard(
    onClick: () -> Unit,
) {
    val dashColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 62.dp)
            .drawBehind {
                val strokePx = 1.5.dp.toPx()
                val radiusPx = 18.dp.toPx()
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = strokePx, pathEffect = dashEffect),
                )
            }
            .testTag("rei_category_create_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.rei_category_create_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.rei_category_create_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReiCategoryEditorBottomSheet(
    rule: ReiCategoryRule,
    isCreatingNew: Boolean,
    allApps: List<AppInfo>,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onSave: (ReiCategoryRule) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current

    var nameText by remember(rule.id) { mutableStateOf(rule.name) }
    var selectedShape by remember(rule.id) { mutableStateOf(rule.shape) }
    var ruleEnabled by remember(rule.id) { mutableStateOf(rule.enabled) }
    var searchQuery by remember(rule.id) { mutableStateOf("") }
    var selectedKeys by remember(rule.id, allApps) {
        val initial = LinkedHashSet<String>()
        allApps.forEach { app ->
            if (rule.matches(app)) {
                initial += app.componentKey
            }
        }
        // Preserve any previously saved keys not currently in allApps
        initial += rule.includedComponentKeys
        mutableStateOf<Set<String>>(initial)
    }

    val filteredApps = remember(allApps, searchQuery, selectedKeys) {
        val query = searchQuery.trim()
        val matching = if (query.isEmpty()) {
            allApps
        } else {
            allApps.filter { app ->
                app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true)
            }
        }
        matching.sortedWith(
            compareByDescending<AppInfo> { it.componentKey in selectedKeys }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
        )
    }

    val sheetTitle = when {
        rule.isBuiltIn -> reiCategoryDisplayName(rule)
        isCreatingNew -> stringResource(R.string.rei_category_editor_new_title)
        else -> stringResource(R.string.rei_category_editor_edit_title)
    }
    val canSave = rule.isBuiltIn || nameText.trim().isNotEmpty()
    val selectedInstalledCount = remember(allApps, selectedKeys) {
        allApps.count { it.componentKey in selectedKeys }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        modifier = Modifier.testTag("rei_category_editor_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onDelete()
                        },
                        modifier = Modifier.testTag("rei_category_editor_delete"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.rei_category_delete_action),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("rei_category_apps_picker_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "category_enabled_toggle") {
                    val enableTitle = stringResource(R.string.rei_category_enabled_title)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable {
                                    RepixelHaptics.performModeSwitch(view, haptic)
                                    ruleEnabled = !ruleEnabled
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = enableTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.rei_category_enabled_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = ruleEnabled,
                                onCheckedChange = { next ->
                                    RepixelHaptics.performModeSwitch(view, haptic)
                                    ruleEnabled = next
                                },
                                modifier = Modifier
                                    .semantics { contentDescription = enableTitle }
                                    .testTag("rei_category_editor_enabled_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                ),
                            )
                        }
                    }
                }

                if (!rule.isBuiltIn) {
                    item(key = "category_name_field") {
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it },
                            label = { Text(stringResource(R.string.rei_category_name_label)) },
                            placeholder = { Text(stringResource(R.string.rei_category_name_placeholder)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rei_category_name_input"),
                        )
                    }
                }

                item(key = "category_shape_selector") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.rei_category_shape_section),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val shapeRows = remember { IconShape.entries.chunked(3) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            shapeRows.forEach { rowShapes ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowShapes.forEach { shape ->
                                        val isSelected = shape == selectedShape
                                        CategoryShapeChip(
                                            shape = shape,
                                            selected = isSelected,
                                            onClick = {
                                                RepixelHaptics.performSubtleTick(view, haptic)
                                                selectedShape = shape
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(3 - rowShapes.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "category_apps_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(
                                R.string.rei_category_apps_section,
                                selectedInstalledCount,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("rei_category_apps_count_header"),
                        )
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(stringResource(R.string.rei_category_apps_search_placeholder))
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rei_category_app_search_input"),
                        )
                    }
                }

                if (filteredApps.isEmpty()) {
                    item(key = "category_apps_empty") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.rei_category_apps_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredApps,
                        key = { it.componentKey },
                    ) { app ->
                        val isChecked = app.componentKey in selectedKeys
                        val isAutoDetected = rule.builtInCategory != null &&
                            app.shapeCategory == rule.builtInCategory
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CategoryAppSelectableRow(
                                app = app,
                                checked = isChecked,
                                isAutoDetected = isAutoDetected,
                                previewShape = selectedShape,
                                loadIcon = loadIcon,
                                getCachedIcon = getCachedIcon,
                                onToggle = { nextChecked ->
                                    RepixelHaptics.performSubtleTick(view, haptic)
                                    selectedKeys = if (nextChecked) {
                                        selectedKeys + app.componentKey
                                    } else {
                                        selectedKeys - app.componentKey
                                    }
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("rei_category_editor_cancel"),
                ) {
                    Text(stringResource(R.string.rei_category_cancel_action))
                }
                Button(
                    onClick = {
                        RepixelHaptics.performModeSwitch(view, haptic)
                        val updatedRule = if (rule.isBuiltIn) {
                            val builtIn = rule.builtInCategory
                            val included = LinkedHashSet<String>()
                            val excluded = LinkedHashSet<String>()
                            val knownAppKeys = allApps.mapTo(HashSet()) { it.componentKey }
                            allApps.forEach { app ->
                                val isSelected = app.componentKey in selectedKeys
                                val isAuto = app.shapeCategory == builtIn
                                if (isSelected && !isAuto) {
                                    included += app.componentKey
                                } else if (!isSelected && isAuto) {
                                    excluded += app.componentKey
                                }
                            }
                            rule.includedComponentKeys.forEach { key ->
                                if (key !in knownAppKeys && key in selectedKeys) {
                                    included += key
                                }
                            }
                            rule.excludedComponentKeys.forEach { key ->
                                if (key !in knownAppKeys && key !in selectedKeys) {
                                    excluded += key
                                }
                            }
                            rule.copy(
                                shape = selectedShape,
                                enabled = ruleEnabled,
                                includedComponentKeys = included,
                                excludedComponentKeys = excluded,
                            )
                        } else {
                            rule.copy(
                                name = nameText.trim(),
                                shape = selectedShape,
                                enabled = ruleEnabled,
                                includedComponentKeys = selectedKeys,
                                excludedComponentKeys = emptySet(),
                            )
                        }
                        onSave(updatedRule)
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("rei_category_editor_save"),
                ) {
                    Text(stringResource(R.string.rei_category_save_action))
                }
            }
        }
    }
}

@Composable
private fun CategoryShapeChip(
    shape: IconShape,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(shape.labelResId())
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(160),
        label = "cat_shape_chip_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
        animationSpec = tween(160),
        label = "cat_shape_chip_border",
    )
    val composeShape = remember(shape) { shape.toComposeShape() }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .semantics { this.selected = selected }
            .testTag("rei_category_shape_option_${shape.name.lowercase()}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(composeShape)
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        }
                    ),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CategoryAppSelectableRow(
    app: AppInfo,
    checked: Boolean,
    isAutoDetected: Boolean,
    previewShape: IconShape,
    loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
    getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    onToggle: (Boolean) -> Unit,
) {
    var icon by remember(app.componentKey) { mutableStateOf(getCachedIcon(app)) }
    if (icon == null) {
        LaunchedEffect(app.componentKey) {
            icon = getCachedIcon(app) ?: loadIcon(app)
        }
    }
    val clipShape = remember(checked, previewShape) {
        if (checked) previewShape.toComposeShape() else CircleShape
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = onToggle,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("rei_category_app_row_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(clipShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            val loadedBitmap = icon?.bitmap
            if (loadedBitmap != null) {
                Image(
                    bitmap = loadedBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = app.label.take(1).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isAutoDetected) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.rei_category_auto_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
        Checkbox(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun reiCategoryDisplayName(rule: ReiCategoryRule): String = when (rule.builtInCategory) {
    AppShapeCategory.GAME -> stringResource(R.string.rei_category_games_title)
    AppShapeCategory.SYSTEM -> stringResource(R.string.rei_category_system_title)
    AppShapeCategory.MESSAGING -> stringResource(R.string.rei_category_messaging_title)
    AppShapeCategory.DEFAULT, null -> rule.name
}

private fun reiCategoryIcon(rule: ReiCategoryRule): ImageVector = when (rule.builtInCategory) {
    AppShapeCategory.GAME -> Icons.Rounded.SportsEsports
    AppShapeCategory.SYSTEM -> Icons.Rounded.SettingsApplications
    AppShapeCategory.MESSAGING -> Icons.Rounded.ChatBubble
    AppShapeCategory.DEFAULT, null -> Icons.Rounded.AutoAwesome
}
