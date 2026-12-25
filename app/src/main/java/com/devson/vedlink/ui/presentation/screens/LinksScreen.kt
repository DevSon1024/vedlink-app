package com.devson.vedlink.ui.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import com.devson.vedlink.ui.theme.appSurfaces
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.ui.components.AddEditLinkSheet
import com.devson.vedlink.ui.components.LinkGridCard
import com.devson.vedlink.ui.components.LinkListCard
import com.devson.vedlink.ui.components.LinkUiItem
import com.devson.vedlink.ui.components.LinkViewSettingsSheet
import com.devson.vedlink.ui.viewmodel.LinkFilter
import com.devson.vedlink.ui.viewmodel.LinksViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinksScreen(
    onLinkClick: (Long) -> Unit,
    viewModel: LinksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    val isSelectionMode = selectedIds.isNotEmpty()

    var showViewSettings by rememberSaveable { mutableStateOf(false) }
    var showAddEditSheet by rememberSaveable { mutableStateOf(false) }
    var editingLink by remember { mutableStateOf<LinkUiItem?>(null) }
    var showFolderDialog by rememberSaveable { mutableStateOf(false) }

    val surfaces = MaterialTheme.appSurfaces

    Scaffold(
        containerColor = surfaces.pageBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = surfaces.scrolledTopBar
                    ),
                    title = { Text("${selectedIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            viewModel.toggleFavoriteMultiple(selectedIds.toList())
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Rounded.Star, contentDescription = "Favorite")
                        }
                        IconButton(onClick = { showFolderDialog = true }) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move to Folder")
                        }
                        IconButton(onClick = {
                            viewModel.deleteLinks(selectedIds.toList())
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete")
                        }
                    }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        placeholder = { Text("Search links...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = surfaces.nestedContainer,
                            unfocusedContainerColor = surfaces.nestedContainer,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showViewSettings = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "View Settings")
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingLink = null
                    showAddEditSheet = true
                }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Link")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = surfaces.cardContainer,
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "filter_all") {
                    FilterChip(
                        selected = uiState.activeFilter == LinkFilter.All,
                        onClick = { viewModel.onFilterChange(LinkFilter.All) },
                        colors = chipColors,
                        border = null,
                        label = { Text("All") }
                    )
                }
                item(key = "filter_favorites") {
                    FilterChip(
                        selected = uiState.activeFilter == LinkFilter.Favorites,
                        onClick = { viewModel.onFilterChange(LinkFilter.Favorites) },
                        colors = chipColors,
                        border = null,
                        label = { Text("Favorites") }
                    )
                }
                item(key = "filter_unread") {
                    FilterChip(
                        selected = uiState.activeFilter == LinkFilter.Unread,
                        onClick = { viewModel.onFilterChange(LinkFilter.Unread) },
                        colors = chipColors,
                        border = null,
                        label = { Text("Unread") }
                    )
                }
                items(items = uiState.tags, key = { "tag_${it.id}" }) { tag ->
                    val active = (uiState.activeFilter as? LinkFilter.ByTag)?.tagId == tag.id
                    FilterChip(
                        selected = active,
                        onClick = {
                            viewModel.onFilterChange(
                                if (active) LinkFilter.All else LinkFilter.ByTag(tag.id, tag.name)
                            )
                        },
                        colors = chipColors,
                        border = null,
                        label = { Text("#${tag.name}") }
                    )
                }
            }

            if (uiState.links.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No links saved yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (uiState.layoutMode == LayoutMode.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(uiState.gridColumns),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = uiState.links,
                        key = { it.id },
                        contentType = { "link_grid" }
                    ) { item ->
                        val selected = item.id in selectedIds
                        LinkGridCard(
                            item = item,
                            context = context,
                            displayOptions = uiState.displayOptions,
                            isSelected = selected,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (selected) selectedIds - item.id else selectedIds + item.id
                                } else {
                                    onLinkClick(item.id)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (selected) selectedIds - item.id else selectedIds + item.id
                            },
                            onFavoriteClick = { viewModel.toggleFavorite(item.id, item.isFavorite) },
                            onMoreClick = {
                                editingLink = item
                                showAddEditSheet = true
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = uiState.links,
                        key = { it.id },
                        contentType = { "link_list" }
                    ) { item ->
                        val selected = item.id in selectedIds
                        LinkListCard(
                            item = item,
                            context = context,
                            displayOptions = uiState.displayOptions,
                            isSelected = selected,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (selected) selectedIds - item.id else selectedIds + item.id
                                } else {
                                    onLinkClick(item.id)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (selected) selectedIds - item.id else selectedIds + item.id
                            },
                            onFavoriteClick = { viewModel.toggleFavorite(item.id, item.isFavorite) },
                            onMoreClick = {
                                editingLink = item
                                showAddEditSheet = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (showViewSettings) {
        LinkViewSettingsSheet(
            layoutMode = uiState.layoutMode,
            gridColumns = uiState.gridColumns,
            sortOrder = uiState.sortOrder,
            displayOptions = uiState.displayOptions,
            onLayoutModeChange = viewModel::setLayoutMode,
            onGridColumnsChange = viewModel::setGridColumns,
            onSortOrderChange = viewModel::setSortOrder,
            onShowFaviconChange = viewModel::setShowFavicon,
            onShowUrlChange = viewModel::setShowUrl,
            onShowDateChange = viewModel::setShowDate,
            onShowTagsChange = viewModel::setShowTags,
            onDismiss = { showViewSettings = false }
        )
    }

    if (showAddEditSheet) {
        AddEditLinkSheet(
            editingLink = editingLink,
            folders = uiState.folders,
            existingTags = uiState.tags,
            onFetchPreview = viewModel::fetchPreview,
            onSanitizeClipboard = viewModel::sanitizeUrl,
            onSave = { url, title, desc, img, fav, folderId, note, tagNames ->
                viewModel.saveLink(
                    editingId = editingLink?.id,
                    originalUrl = editingLink?.originalUrl,
                    rawUrl = url,
                    title = title,
                    description = desc,
                    previewImageUrl = img,
                    faviconUrl = fav,
                    folderId = folderId,
                    personalNote = note,
                    tagNames = tagNames
                )
            },
            onDismiss = {
                showAddEditSheet = false
                editingLink = null
            }
        )
    }

    if (showFolderDialog) {
        AlertDialog(
            onDismissRequest = { showFolderDialog = false },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Move to Folder") },
            text = {
                Column {
                    TextButton(onClick = {
                        viewModel.moveToFolder(selectedIds.toList(), null)
                        selectedIds = emptySet()
                        showFolderDialog = false
                    }) {
                        Text("No Folder")
                    }
                    uiState.folders.forEach { folder ->
                        TextButton(onClick = {
                            viewModel.moveToFolder(selectedIds.toList(), folder.id)
                            selectedIds = emptySet()
                            showFolderDialog = false
                        }) {
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}
