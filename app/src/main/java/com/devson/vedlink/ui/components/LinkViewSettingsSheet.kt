package com.devson.vedlink.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.devson.vedlink.ui.theme.appSurfaces
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.data.preferences.SortOrder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LinkViewSettingsSheet(
    layoutMode: LayoutMode,
    gridColumns: Int,
    sortOrder: SortOrder,
    displayOptions: LinkCardDisplayOptions,
    onLayoutModeChange: (LayoutMode) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onShowFaviconChange: (Boolean) -> Unit,
    onShowUrlChange: (Boolean) -> Unit,
    onShowDateChange: (Boolean) -> Unit,
    onShowTagsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.appSurfaces.cardContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(text = "View Settings", style = MaterialTheme.typography.titleMedium)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Layout", style = MaterialTheme.typography.labelMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    LayoutMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = layoutMode == mode,
                            onClick = { onLayoutModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = LayoutMode.entries.size
                            ),
                            label = { Text(if (mode == LayoutMode.GRID) "Grid" else "List") }
                        )
                    }
                }
            }

            AnimatedVisibility(visible = layoutMode == LayoutMode.GRID) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Grid Columns", style = MaterialTheme.typography.labelMedium)
                        Text(text = "$gridColumns", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = gridColumns.toFloat(),
                        onValueChange = { onGridColumnsChange(it.roundToInt().coerceIn(2, 3)) },
                        valueRange = 2f..3f,
                        steps = 0
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Sort By", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val sortLabels = listOf(
                        SortOrder.NEWEST to "Newest",
                        SortOrder.OLDEST to "Oldest",
                        SortOrder.TITLE_AZ to "Title A-Z",
                        SortOrder.DOMAIN to "Domain"
                    )
                    sortLabels.forEach { (order, label) ->
                        FilterChip(
                            selected = sortOrder == order,
                            onClick = { onSortOrderChange(order) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "Visible Fields", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))
                ToggleRow("Favicon", displayOptions.showFavicon, onShowFaviconChange)
                ToggleRow("URL", displayOptions.showUrl, onShowUrlChange)
                ToggleRow("Date", displayOptions.showDate, onShowDateChange)
                ToggleRow("Tags", displayOptions.showTags, onShowTagsChange)
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
