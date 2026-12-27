package com.devson.vedlink.ui.screens.links

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.ui.components.AddEditLinkSheet
import com.devson.vedlink.ui.components.CapsuleSelectionAction
import com.devson.vedlink.ui.components.LinkGridCard
import com.devson.vedlink.ui.components.LinkListCard
import com.devson.vedlink.ui.components.LinkUiItem
import com.devson.vedlink.ui.components.LinkViewSettingsSheet
import com.devson.vedlink.ui.components.SelectionBarState
import com.devson.vedlink.ui.theme.appSurfaces
import com.devson.vedlink.ui.util.QrLinkScanner
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinksScreen(
    onLinkClick: (Long) -> Unit,
    onUpdateSelectionBar: (SelectionBarState) -> Unit = {},
    viewModel: LinksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val surfaces = MaterialTheme.appSurfaces

    var selectedIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    val isSelectionMode = selectedIds.isNotEmpty()
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    BackHandler(enabled = !isSelectionMode && isSearchActive) {
        viewModel.onSearchQueryChange("")
        isSearchActive = false
    }

    var showViewSettings by rememberSaveable { mutableStateOf(false) }
    var showAddEditSheet by rememberSaveable { mutableStateOf(false) }
    var editingLink by remember { mutableStateOf<LinkUiItem?>(null) }
    var prefilledUrl by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var folderMoveTargets by remember { mutableStateOf<List<Long>?>(null) }
    var showBulkTagDialog by rememberSaveable { mutableStateOf(false) }
    var deleteConfirmIds by remember { mutableStateOf<List<Long>?>(null) }

    DisposableEffect(Unit) {
        onDispose { onUpdateSelectionBar(SelectionBarState()) }
    }

    LaunchedEffect(isSelectionMode, selectedIds) {
        if (isSelectionMode) {
            onUpdateSelectionBar(
                SelectionBarState(
                    isSelectionMode = true,
                    actions = listOf(
                        CapsuleSelectionAction(
                            icon = Icons.Rounded.Star,
                            label = "Favorite",
                            onClick = {
                                viewModel.toggleFavoriteMultiple(selectedIds.toList())
                                selectedIds = emptySet()
                            }
                        ),
                        CapsuleSelectionAction(
                            icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                            label = "Folder",
                            onClick = { folderMoveTargets = selectedIds.toList() }
                        ),
                        CapsuleSelectionAction(
                            icon = Icons.AutoMirrored.Rounded.Label,
                            label = "Tag",
                            onClick = { showBulkTagDialog = true }
                        ),
                        CapsuleSelectionAction(
                            icon = Icons.Rounded.Refresh,
                            label = "Refresh",
                            onClick = {
                                viewModel.refreshMetadataMultiple(selectedIds.toList())
                                selectedIds = emptySet()
                            }
                        ),
                        CapsuleSelectionAction(
                            icon = Icons.Rounded.Delete,
                            label = "Delete",
                            isDestructive = true,
                            onClick = { deleteConfirmIds = selectedIds.toList() }
                        )
                    )
                )
            )
        } else {
            onUpdateSelectionBar(SelectionBarState())
        }
    }

    Scaffold(
        containerColor = surfaces.pageBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                            val allIds = uiState.links.map { it.id }.toSet()
                            selectedIds = if (selectedIds.size == allIds.size) emptySet() else allIds
                        }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select All")
                        }
                    }
                )
            } else if (isSearchActive) {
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
                        leadingIcon = {
                            IconButton(onClick = {
                                viewModel.onSearchQueryChange("")
                                isSearchActive = false
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search")
                            }
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = surfaces.nestedContainer,
                            unfocusedContainerColor = surfaces.nestedContainer,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(searchFocusRequester)
                    )
                    LaunchedEffect(Unit) {
                        searchFocusRequester.requestFocus()
                    }
                    IconButton(onClick = { showViewSettings = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "View Settings")
                    }
                }
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = surfaces.pageBackground),
                    title = { Text("Links") },
                    actions = {
                        IconButton(onClick = {
                            QrLinkScanner.scanQrUrl(
                                context = context,
                                onUrlScanned = { scannedUrl ->
                                    editingLink = null
                                    prefilledUrl = scannedUrl
                                    showAddEditSheet = true
                                },
                                onNonUrlScanned = { rawText ->
                                    copyTextToClipboard(context, rawText)
                                    scope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = "Copied text: ${rawText.take(40)}",
                                            actionLabel = "Save Note",
                                            withDismissAction = true,
                                            duration = SnackbarDuration.Long
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.saveTextAsNote(rawText)
                                            Toast.makeText(context, "Saved as note", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onError = { message ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(message)
                                    }
                                }
                            )
                        }) {
                            Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Scan QR")
                        }
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search")
                        }
                        IconButton(onClick = { showViewSettings = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "View Settings")
                        }
                    }
                )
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
                item(key = "filter_uncategorized") {
                    FilterChip(
                        selected = uiState.activeFilter == LinkFilter.Uncategorized,
                        onClick = { viewModel.onFilterChange(LinkFilter.Uncategorized) },
                        colors = chipColors,
                        border = null,
                        label = { Text("Uncategorized") }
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
                val hasActiveQueryOrFilter = uiState.searchQuery.isNotBlank() || uiState.activeFilter != LinkFilter.All
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (hasActiveQueryOrFilter) "No matching links" else "Your link library is empty",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (hasActiveQueryOrFilter) {
                                "Try clearing your search or switching filters."
                            } else {
                                "Tap the + button below or share any link from another app."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                if (hasActiveQueryOrFilter) {
                                    viewModel.clearFilters()
                                } else {
                                    editingLink = null
                                    showAddEditSheet = true
                                }
                            }
                        ) {
                            Text(if (hasActiveQueryOrFilter) "Clear Filters" else "Add First Link")
                        }
                    }
                }
            } else if (uiState.layoutMode == LayoutMode.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(uiState.gridColumns),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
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
                            gridColumns = uiState.gridColumns,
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
                            onOpenClick = { openUrlInBrowser(context, item.url) },
                            onCopyClick = { copyTextToClipboard(context, item.url) },
                            onEditClick = {
                                editingLink = item
                                showAddEditSheet = true
                            },
                            onRefreshMetadataClick = { viewModel.refreshMetadata(item.id) },
                            onMoveToFolderClick = { folderMoveTargets = listOf(item.id) },
                            onShareClick = { shareUrlIntent(context, item.url) },
                            onDeleteClick = { deleteConfirmIds = listOf(item.id) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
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
                            onOpenClick = { openUrlInBrowser(context, item.url) },
                            onCopyClick = { copyTextToClipboard(context, item.url) },
                            onEditClick = {
                                editingLink = item
                                showAddEditSheet = true
                            },
                            onRefreshMetadataClick = { viewModel.refreshMetadata(item.id) },
                            onMoveToFolderClick = { folderMoveTargets = listOf(item.id) },
                            onShareClick = { shareUrlIntent(context, item.url) },
                            onDeleteClick = { deleteConfirmIds = listOf(item.id) }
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
            onCreateFolderInline = viewModel::createFolderInline,
            initialUrl = prefilledUrl,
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
                prefilledUrl = null
            }
        )
    }

    folderMoveTargets?.let { targets ->
        AlertDialog(
            onDismissRequest = { folderMoveTargets = null },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Move to Folder") },
            text = {
                Column {
                    TextButton(onClick = {
                        viewModel.moveToFolder(targets, null)
                        selectedIds = emptySet()
                        folderMoveTargets = null
                    }) {
                        Text("No Folder")
                    }
                    uiState.folders.forEach { folder ->
                        TextButton(onClick = {
                            viewModel.moveToFolder(targets, folder.id)
                            selectedIds = emptySet()
                            folderMoveTargets = null
                        }) {
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { folderMoveTargets = null }) { Text("Cancel") }
            }
        )
    }

    if (showBulkTagDialog) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBulkTagDialog = false },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Add Tag to ${selectedIds.size} Links") },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("Tag name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = tagInput.isNotBlank(),
                    onClick = {
                        viewModel.addTagToLinks(selectedIds.toList(), tagInput)
                        selectedIds = emptySet()
                        showBulkTagDialog = false
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkTagDialog = false }) { Text("Cancel") }
            }
        )
    }

    deleteConfirmIds?.let { targets ->
        AlertDialog(
            onDismissRequest = { deleteConfirmIds = null },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete ${targets.size} ${if (targets.size == 1) "link" else "links"}?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteLinks(targets)
                    selectedIds = emptySet()
                    deleteConfirmIds = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmIds = null }) { Text("Cancel") }
            }
        )
    }
}

private fun openUrlInBrowser(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, "Unable to open URL", Toast.LENGTH_SHORT).show()
    }
}

private fun copyTextToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("URL", text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

private fun shareUrlIntent(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, "Share link"))
}
