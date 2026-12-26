package com.devson.vedlink.ui.screens.collections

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.data.preferences.SortOrder
import com.devson.vedlink.ui.components.AddEditLinkSheet
import com.devson.vedlink.ui.components.CapsuleSelectionAction
import com.devson.vedlink.ui.components.LinkGridCard
import com.devson.vedlink.ui.components.LinkListCard
import com.devson.vedlink.ui.components.LinkUiItem
import com.devson.vedlink.ui.components.LinkViewSettingsSheet
import com.devson.vedlink.ui.components.SelectionBarState
import com.devson.vedlink.ui.theme.appSurfaces

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: Long?,
    domain: String?,
    onNavigateBack: () -> Unit,
    onLinkClick: (Long) -> Unit,
    onUpdateSelectionBar: (SelectionBarState) -> Unit = {},
    viewModel: CollectionsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val surfaces = MaterialTheme.appSurfaces

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val linksFlow = remember(folderId, domain) {
        when {
            folderId != null && folderId > 0L -> viewModel.linksForFolder(folderId)
            !domain.isNullOrBlank() -> viewModel.linksForDomain(domain)
            else -> viewModel.linksForFolder(-1L)
        }
    }
    val rawLinks by linksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val folderTitle by remember(folderId, domain) {
        if (folderId != null && folderId > 0L) viewModel.folderName(folderId)
        else kotlinx.coroutines.flow.flowOf(domain?.let { formatDomainDisplayName(it) } ?: "Collection")
    }.collectAsStateWithLifecycle(initialValue = domain?.let { formatDomainDisplayName(it) } ?: "Folder")

    val layoutMode by viewModel.linkLayoutMode.collectAsStateWithLifecycle()
    val gridColumns by viewModel.linkGridColumns.collectAsStateWithLifecycle()
    val sortOrder by viewModel.linkSortOrder.collectAsStateWithLifecycle()
    val displayOptions by viewModel.displayOptions.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    var showViewSettings by rememberSaveable { mutableStateOf(false) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    val isSelectionMode = selectedIds.isNotEmpty()
    var folderMoveTargets by remember { mutableStateOf<List<Long>?>(null) }
    var deleteConfirmIds by remember { mutableStateOf<List<Long>?>(null) }

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    BackHandler(enabled = !isSelectionMode && isSearchActive) {
        searchQuery = ""
        isSearchActive = false
    }

    val displayedLinks = remember(rawLinks, searchQuery, sortOrder) {
        val q = searchQuery.trim()
        val filtered = if (q.isBlank()) rawLinks else {
            rawLinks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.url.contains(q, ignoreCase = true) ||
                    it.domain.contains(q, ignoreCase = true)
            }
        }
        when (sortOrder) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt }
            SortOrder.OLDEST -> filtered.sortedBy { it.createdAt }
            SortOrder.TITLE_AZ -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.DOMAIN -> filtered.sortedBy { it.domain.lowercase() }
        }
    }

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
                                selectedIds.forEach { id ->
                                    val cur = displayedLinks.firstOrNull { it.id == id }?.isFavorite ?: false
                                    if (!cur) viewModel.toggleFavorite(id, false)
                                }
                                selectedIds = emptySet()
                            }
                        ),
                        CapsuleSelectionAction(
                            icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                            label = "Folder",
                            onClick = { folderMoveTargets = selectedIds.toList() }
                        ),
                        CapsuleSelectionAction(
                            icon = Icons.Rounded.Refresh,
                            label = "Refresh",
                            onClick = {
                                selectedIds.forEach { viewModel.refreshMetadata(it) }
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
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = surfaces.scrolledTopBar),
                    title = { Text("${selectedIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            val allIds = displayedLinks.map { it.id }.toSet()
                            selectedIds = if (selectedIds.size == allIds.size) emptySet() else allIds
                        }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select All")
                        }
                    }
                )
            } else if (isSearchActive) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = surfaces.pageBackground),
                    title = {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search in $folderTitle...") },
                            singleLine = true,
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(28.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = surfaces.nestedContainer,
                                unfocusedContainerColor = surfaces.nestedContainer,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                        )
                        LaunchedEffect(Unit) {
                            searchFocusRequester.requestFocus()
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            searchQuery = ""
                            isSearchActive = false
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showViewSettings = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "View Settings")
                        }
                    }
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = surfaces.pageBackground),
                    title = { Text(folderTitle) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search")
                        }
                        IconButton(onClick = { showViewSettings = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "View Settings")
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (!isSelectionMode && folderId != null && folderId > 0L) {
                FloatingActionButton(onClick = { showAddSheet = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Link to Folder")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (displayedLinks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No links in this collection",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (layoutMode == LayoutMode.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayedLinks, key = { it.id }, contentType = { "link_grid" }) { item ->
                        val selected = item.id in selectedIds
                        LinkGridCard(
                            item = item,
                            gridColumns = gridColumns,
                            context = context,
                            displayOptions = displayOptions,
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
                            onOpenClick = { openCollectionUrl(context, item.url) },
                            onCopyClick = { copyCollectionUrl(context, item.url) },
                            onEditClick = { onLinkClick(item.id) },
                            onRefreshMetadataClick = { viewModel.refreshMetadata(item.id) },
                            onMoveToFolderClick = { folderMoveTargets = listOf(item.id) },
                            onShareClick = { shareCollectionUrl(context, item.url) },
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
                    items(displayedLinks, key = { it.id }, contentType = { "link_list" }) { item ->
                        val selected = item.id in selectedIds
                        LinkListCard(
                            item = item,
                            context = context,
                            displayOptions = displayOptions,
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
                            onOpenClick = { openCollectionUrl(context, item.url) },
                            onCopyClick = { copyCollectionUrl(context, item.url) },
                            onEditClick = { onLinkClick(item.id) },
                            onRefreshMetadataClick = { viewModel.refreshMetadata(item.id) },
                            onMoveToFolderClick = { folderMoveTargets = listOf(item.id) },
                            onShareClick = { shareCollectionUrl(context, item.url) },
                            onDeleteClick = { deleteConfirmIds = listOf(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showViewSettings) {
        LinkViewSettingsSheet(
            layoutMode = layoutMode,
            gridColumns = gridColumns,
            sortOrder = sortOrder,
            displayOptions = displayOptions,
            onLayoutModeChange = viewModel::setLinkLayoutMode,
            onGridColumnsChange = viewModel::setLinkGridColumns,
            onSortOrderChange = viewModel::setLinkSortOrder,
            onShowFaviconChange = viewModel::setShowFavicon,
            onShowUrlChange = viewModel::setShowUrl,
            onShowDateChange = viewModel::setShowDate,
            onShowTagsChange = viewModel::setShowTags,
            onDismiss = { showViewSettings = false }
        )
    }

    if (showAddSheet && folderId != null && folderId > 0L) {
        val prefilledFolderLink = remember(folderId) {
            LinkUiItem(
                id = 0L,
                url = "",
                originalUrl = "",
                normalizedUrl = "",
                title = "",
                description = null,
                domain = "",
                previewImageUrl = null,
                faviconUrl = null,
                personalNote = null,
                folderId = folderId,
                isFavorite = false,
                isRead = false,
                metadataStatus = "PENDING",
                formattedDate = "",
                createdAt = 0L
            )
        }
        AddEditLinkSheet(
            editingLink = prefilledFolderLink,
            folders = uiState.folders,
            existingTags = uiState.tags,
            onFetchPreview = viewModel::fetchPreview,
            onSanitizeClipboard = viewModel::sanitizeUrl,
            onSave = { url, title, desc, img, fav, selectedFolder, note, tagNames ->
                viewModel.saveLink(
                    rawUrl = url,
                    title = title,
                    description = desc,
                    previewImageUrl = img,
                    faviconUrl = fav,
                    folderId = selectedFolder ?: folderId,
                    personalNote = note,
                    tagNames = tagNames
                )
            },
            onDismiss = { showAddSheet = false }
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

    deleteConfirmIds?.let { targets ->
        AlertDialog(
            onDismissRequest = { deleteConfirmIds = null },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete ${targets.size} ${if (targets.size == 1) "link" else "links"}?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    targets.forEach { viewModel.deleteLink(it) }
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

private fun openCollectionUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "Unable to open URL", Toast.LENGTH_SHORT).show() }
}

private fun copyCollectionUrl(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("URL", text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

private fun shareCollectionUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, "Share link"))
}
