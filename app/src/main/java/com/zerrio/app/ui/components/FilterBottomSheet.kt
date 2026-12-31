package com.zerrio.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DisabledByDefault
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zerrio.app.source.PluginFilterDef
import com.zerrio.app.source.PluginFilterType

data class XCheckboxState(
    val include: List<String> = emptyList(),
    val exclude: List<String> = emptyList()
)

/**
 * LNReader-style FilterBottomSheet:
 * - Compact sticky header with Reset and Filter (Apply) actions
 * - Dropdown menus for Picker filters (handles long genre lists cleanly)
 * - Collapsible accordion lists for CheckboxGroup & tri-state ExcludableCheckboxGroup
 * - Switch toggles and Text inputs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LnReaderFilterBottomSheet(
    sourceName: String,
    filterDefs: List<PluginFilterDef>,
    draftFilters: MutableMap<String, Any>,
    onReset: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            // Sticky LNReader-style header: Reset | Filters | Apply
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onReset) {
                    Text("Reset")
                }
                Text(
                    text = "Filters",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(onClick = onApply) {
                    Text("Filter")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                filterDefs.forEach { def ->
                    when (def.type) {
                        PluginFilterType.PICKER -> {
                            PickerFilterRow(
                                def = def,
                                selectedValue = (draftFilters[def.key] ?: def.defaultValue).toString(),
                                onSelect = { draftFilters[def.key] = it }
                            )
                        }
                        PluginFilterType.TEXT -> {
                            val textVal = (draftFilters[def.key] ?: "").toString()
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                OutlinedTextField(
                                    value = textVal,
                                    onValueChange = { draftFilters[def.key] = it },
                                    label = { Text(def.label) },
                                    singleLine = true,
                                    trailingIcon = {
                                        if (textVal.isNotEmpty()) {
                                            IconButton(onClick = { draftFilters[def.key] = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        PluginFilterType.SWITCH -> {
                            val checked = (draftFilters[def.key] as? Boolean) ?: false
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { draftFilters[def.key] = !checked }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(def.label, style = MaterialTheme.typography.bodyLarge)
                                Switch(
                                    checked = checked,
                                    onCheckedChange = { draftFilters[def.key] = it }
                                )
                            }
                        }
                        PluginFilterType.CHECKBOX -> {
                            @Suppress("UNCHECKED_CAST")
                            val selected = (draftFilters[def.key] as? List<String>) ?: emptyList()
                            val isExpanded = expandedGroups[def.key] ?: false

                            AccordionHeaderRow(
                                label = def.label,
                                summary = if (selected.isEmpty()) "Any" else "${selected.size} selected",
                                expanded = isExpanded,
                                onClick = { expandedGroups[def.key] = !isExpanded }
                            )
                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                                    def.options.forEach { opt ->
                                        val isChecked = selected.contains(opt.value)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    draftFilters[def.key] =
                                                        if (isChecked) selected - opt.value else selected + opt.value
                                                }
                                                .padding(horizontal = 12.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = {
                                                    draftFilters[def.key] =
                                                        if (isChecked) selected - opt.value else selected + opt.value
                                                }
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(opt.label, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                        PluginFilterType.XCHECKBOX -> {
                            val state = (draftFilters[def.key] as? XCheckboxState) ?: XCheckboxState()
                            val isExpanded = expandedGroups[def.key] ?: false
                            val summary = buildString {
                                if (state.include.isEmpty() && state.exclude.isEmpty()) {
                                    append("Any")
                                } else {
                                    if (state.include.isNotEmpty()) append("+${state.include.size}")
                                    if (state.exclude.isNotEmpty()) {
                                        if (isNotEmpty()) append(" ")
                                        append("-${state.exclude.size}")
                                    }
                                }
                            }

                            AccordionHeaderRow(
                                label = def.label,
                                summary = summary,
                                expanded = isExpanded,
                                onClick = { expandedGroups[def.key] = !isExpanded }
                            )
                            AnimatedVisibility(visible = isExpanded) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                                    def.options.forEach { opt ->
                                        val isIncluded = state.include.contains(opt.value)
                                        val isExcluded = state.exclude.contains(opt.value)
                                        val cycle = {
                                            val next = when {
                                                !isIncluded && !isExcluded ->
                                                    state.copy(include = state.include + opt.value)
                                                isIncluded ->
                                                    state.copy(
                                                        include = state.include - opt.value,
                                                        exclude = state.exclude + opt.value
                                                    )
                                                else ->
                                                    state.copy(exclude = state.exclude - opt.value)
                                            }
                                            draftFilters[def.key] = next
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(onClick = cycle)
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isIncluded -> Icons.Default.CheckBox
                                                    isExcluded -> Icons.Default.DisabledByDefault
                                                    else -> Icons.Default.CheckBoxOutlineBlank
                                                },
                                                contentDescription = null,
                                                tint = when {
                                                    isIncluded -> MaterialTheme.colorScheme.primary
                                                    isExcluded -> MaterialTheme.colorScheme.error
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                text = opt.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isExcluded) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerFilterRow(
    def: PluginFilterDef,
    selectedValue: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = def.options.firstOrNull { it.value == selectedValue }?.label
        ?: def.options.firstOrNull()?.label
        ?: selectedValue

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = selectedLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text(def.label) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                def.options.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opt.label,
                                fontWeight = if (opt.value == selectedValue) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelect(opt.value)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AccordionHeaderRow(
    label: String,
    summary: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (expanded) "Collapse" else "Expand"
        )
    }
}
