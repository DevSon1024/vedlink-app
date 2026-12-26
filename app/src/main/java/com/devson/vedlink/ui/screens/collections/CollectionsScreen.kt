package com.devson.vedlink.ui.screens.collections

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.theme.appSurfaces
import kotlin.math.roundToInt

private val folderColorOptions = listOf(
    null,
    0xFF2563EB.toInt(),
    0xFF059669.toInt(),
    0xFFD97706.toInt(),
    0xFFE11D48.toInt(),
    0xFF7C3AED.toInt()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionsScreen(
    onOpenFolder: (Long) -> Unit,
    onOpenDomain: (String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var activeTab by rememberSaveable { mutableStateOf(CollectionTab.CUSTOM_FOLDERS) }
    var showViewSettings by rememberSaveable { mutableStateOf(false) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<FolderUiItem?>(null) }

    ExpressiveScaffold(
        title = "Collections",
        actions = {
            IconButton(onClick = { showViewSettings = true }) {
                Icon(Icons.Rounded.Tune, contentDescription = "View Settings")
            }
        },
        floatingActionButton = {
            if (activeTab == CollectionTab.CUSTOM_FOLDERS) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.padding(bottom = 88.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New Folder")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                val tabs = listOf(
                    CollectionTab.CUSTOM_FOLDERS to "Custom Folders",
                    CollectionTab.BY_DOMAIN to "By Domain"
                )
                tabs.forEachIndexed { index, (tab, label) ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        label = { Text(label) }
                    )
                }
            }

            when (activeTab) {
                CollectionTab.CUSTOM_FOLDERS -> {
                    if (uiState.customFolders.isEmpty()) {
                        EmptyCollectionsState("No custom folders yet")
                    } else if (uiState.layoutMode == LayoutMode.GRID) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(uiState.gridColumns),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.customFolders, key = { it.id }) { folder ->
                                FolderSquareCard(
                                    title = folder.name,
                                    count = folder.linkCount,
                                    gridColumns = uiState.gridColumns,
                                    colorHex = folder.colorHex,
                                    faviconUrl = null,
                                    context = context,
                                    onClick = { onOpenFolder(folder.id) },
                                    onEdit = { editingFolder = folder },
                                    onDelete = { viewModel.deleteFolder(folder.id) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.customFolders, key = { it.id }) { folder ->
                                FolderListRow(
                                    title = folder.name,
                                    count = folder.linkCount,
                                    colorHex = folder.colorHex,
                                    faviconUrl = null,
                                    context = context,
                                    onClick = { onOpenFolder(folder.id) },
                                    onEdit = { editingFolder = folder },
                                    onDelete = { viewModel.deleteFolder(folder.id) }
                                )
                            }
                        }
                    }
                }

                CollectionTab.BY_DOMAIN -> {
                    if (uiState.domainFolders.isEmpty()) {
                        EmptyCollectionsState("No domains found yet")
                    } else if (uiState.layoutMode == LayoutMode.GRID) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(uiState.gridColumns),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.domainFolders, key = { it.domain }) { item ->
                                FolderSquareCard(
                                    title = item.displayName,
                                    count = item.linkCount,
                                    gridColumns = uiState.gridColumns,
                                    colorHex = null,
                                    faviconUrl = item.faviconUrl,
                                    context = context,
                                    onClick = { onOpenDomain(item.domain) },
                                    onEdit = null,
                                    onDelete = null
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.domainFolders, key = { it.domain }) { item ->
                                FolderListRow(
                                    title = item.displayName,
                                    count = item.linkCount,
                                    colorHex = null,
                                    faviconUrl = item.faviconUrl,
                                    context = context,
                                    onClick = { onOpenDomain(item.domain) },
                                    onEdit = null,
                                    onDelete = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showViewSettings) {
        CollectionsViewSettingsSheet(
            layoutMode = uiState.layoutMode,
            gridColumns = uiState.gridColumns,
            onLayoutModeChange = viewModel::setFolderLayoutMode,
            onGridColumnsChange = viewModel::setFolderGridColumns,
            onDismiss = { showViewSettings = false }
        )
    }

    if (showCreateDialog) {
        FolderEditorDialog(
            title = "New Folder",
            initialName = "",
            initialColorHex = null,
            onConfirm = { name, color ->
                viewModel.createFolder(name, color)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingFolder?.let { target ->
        FolderEditorDialog(
            title = "Edit Folder",
            initialName = target.name,
            initialColorHex = target.colorHex,
            onConfirm = { name, color ->
                viewModel.updateFolder(target.id, name, color)
                editingFolder = null
            },
            onDismiss = { editingFolder = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionsViewSettingsSheet(
    layoutMode: LayoutMode,
    gridColumns: Int,
    onLayoutModeChange: (LayoutMode) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Collections View", style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    Triple(LayoutMode.LIST, "List", Icons.Filled.ViewAgenda),
                    Triple(LayoutMode.GRID, "Grid", Icons.Filled.GridView)
                )
                options.forEachIndexed { index, (mode, label, icon) ->
                    SegmentedButton(
                        selected = layoutMode == mode,
                        onClick = { onLayoutModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text(label) }
                    )
                }
            }
            AnimatedVisibility(visible = layoutMode == LayoutMode.GRID) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Grid Columns", style = MaterialTheme.typography.labelMedium)
                        Text("$gridColumns", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = gridColumns.toFloat(),
                        onValueChange = { onGridColumnsChange(it.roundToInt().coerceIn(2, 4)) },
                        valueRange = 2f..4f,
                        steps = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderSquareCard(
    title: String,
    count: Int,
    gridColumns: Int,
    colorHex: Int?,
    faviconUrl: String?,
    context: Context,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var showMenu by remember { mutableStateOf(false) }
    var iconFailed by remember(faviconUrl) { mutableStateOf(false) }
    val request = remember(faviconUrl) {
        faviconUrl?.let {
            ImageRequest.Builder(context).data(it).size(64, 64).crossfade(false).build()
        }
    }

    val pad = when {
        gridColumns >= 4 -> 8.dp
        gridColumns == 3 -> 12.dp
        else -> 16.dp
    }
    val iconSize = when {
        gridColumns >= 4 -> 28.dp
        gridColumns == 3 -> 34.dp
        else -> 40.dp
    }
    val tint = colorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

    Box {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.appSurfaces.cardContainer,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { if (onEdit != null || onDelete != null) showMenu = true }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (request != null && !iconFailed) {
                    AsyncImage(
                        model = request,
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        onError = { iconFailed = true },
                        modifier = Modifier
                            .size(iconSize)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(iconSize)
                    )
                }
                Spacer(modifier = Modifier.height(if (gridColumns >= 4) 6.dp else 10.dp))
                Text(
                    text = title,
                    style = if (gridColumns >= 4) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    maxLines = if (gridColumns >= 4) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$count ${if (count == 1) "link" else "links"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            onEdit?.let {
                DropdownMenuItem(text = { Text("Edit / Rename") }, onClick = { showMenu = false; it() })
            }
            onDelete?.let {
                DropdownMenuItem(
                    text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                    onClick = { showMenu = false; it() }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderListRow(
    title: String,
    count: Int,
    colorHex: Int?,
    faviconUrl: String?,
    context: Context,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var showMenu by remember { mutableStateOf(false) }
    var iconFailed by remember(faviconUrl) { mutableStateOf(false) }
    val request = remember(faviconUrl) {
        faviconUrl?.let {
            ImageRequest.Builder(context).data(it).size(64, 64).crossfade(false).build()
        }
    }
    val tint = colorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary

    Box {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.appSurfaces.cardContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { if (onEdit != null || onDelete != null) showMenu = true }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (request != null && !iconFailed) {
                    AsyncImage(
                        model = request,
                        contentDescription = title,
                        onError = { iconFailed = true },
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            onEdit?.let {
                DropdownMenuItem(text = { Text("Edit / Rename") }, onClick = { showMenu = false; it() })
            }
            onDelete?.let {
                DropdownMenuItem(
                    text = { Text("Delete Folder", color = MaterialTheme.colorScheme.error) },
                    onClick = { showMenu = false; it() }
                )
            }
        }
    }
}

@Composable
private fun FolderEditorDialog(
    title: String,
    initialName: String,
    initialColorHex: Int?,
    onConfirm: (String, Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColorHex) { mutableStateOf(initialColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.appSurfaces.cardContainer,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Color Accent", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    folderColorOptions.forEach { hex ->
                        val active = selectedColor == hex
                        val swatchColor = hex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
                        Surface(
                            shape = CircleShape,
                            color = swatchColor,
                            border = if (active) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable { selectedColor = hex }
                        ) {
                            if (active) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = text.isNotBlank(), onClick = { onConfirm(text, selectedColor) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EmptyCollectionsState(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
