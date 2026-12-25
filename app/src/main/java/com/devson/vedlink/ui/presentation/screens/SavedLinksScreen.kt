package com.devson.vedlink.ui.presentation.screens

import android.app.Activity
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.ui.presentation.components.*
import com.devson.vedlink.ui.presentation.helper.getFavoriteStatus
import com.devson.vedlink.ui.viewmodel.SavedLinksUiEvent
import com.devson.vedlink.ui.viewmodel.SavedLinksViewModel
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SavedLinksScreen(
    isActive: Boolean = false,
    onUpdateTopBarConfig: (TopBarConfig) -> Unit = {},
    onUpdateSelectionBottomBar: (SelectionBottomBarConfig) -> Unit = {},
    onNavigateToDetails: (linkId: Int, linkIds: List<Int>) -> Unit,
    viewModel: SavedLinksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showViewSettings by rememberSaveable { mutableStateOf(false) }
    var showBulkTagDialog by rememberSaveable { mutableStateOf(false) }
    var showBulkMoveFolderDialog by rememberSaveable { mutableStateOf(false) }

    // Selection mode state
    var isSelectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedLinksList by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }
    val selectedLinks by remember(selectedLinksList) { derivedStateOf { selectedLinksList.toSet() } }

    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { event ->
            when (event) {
                is SavedLinksUiEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                is SavedLinksUiEvent.ShowSuccess -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedLinksList = emptyList()
    }

    fun handleLongPress(linkId: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!isSelectionMode) {
            isSelectionMode = true
            selectedLinksList = listOf(linkId)
        }
    }

    fun handleSelectionClick(linkId: Int) {
        selectedLinksList = if (selectedLinksList.contains(linkId)) {
            val next = selectedLinksList - linkId
            if (next.isEmpty()) isSelectionMode = false
            next
        } else {
            selectedLinksList + linkId
        }
    }

    fun handleSelectAll() {
        if (selectedLinksList.size == uiState.links.size) {
            exitSelectionMode()
        } else {
            selectedLinksList = uiState.links.map { it.id }
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive && isSelectionMode) {
            exitSelectionMode()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onUpdateSelectionBottomBar(SelectionBottomBarConfig())
        }
    }

    LaunchedEffect(isActive, isSelectionMode, selectedLinksList, uiState.links.size, uiState.layoutMode, uiState.sortOrder) {
        if (!isActive) {
            onUpdateSelectionBottomBar(SelectionBottomBarConfig())
            return@LaunchedEffect
        }
        if (isSelectionMode) {
            onUpdateSelectionBottomBar(
                SelectionBottomBarConfig(
                    isSelectionMode = true,
                    actions = listOf(
                        SelectionActionItem(
                            icon = Icons.Outlined.Star,
                            label = "Favorite",
                            onClick = { viewModel.toggleFavoriteMultiple(selectedLinksList) }
                        ),
                        SelectionActionItem(
                            icon = Icons.Outlined.Label,
                            label = "Tag",
                            onClick = { showBulkTagDialog = true }
                        ),
                        SelectionActionItem(
                            icon = Icons.Outlined.Folder,
                            label = "Folder",
                            onClick = { showBulkMoveFolderDialog = true }
                        ),
                        SelectionActionItem(
                            icon = Icons.Outlined.PushPin,
                            label = "Pin",
                            onClick = { viewModel.togglePinMultiple(selectedLinksList) }
                        ),
                        SelectionActionItem(
                            icon = Icons.Outlined.Archive,
                            label = "Archive",
                            onClick = { viewModel.toggleArchiveMultiple(selectedLinksList) }
                        ),
                        SelectionActionItem(
                            icon = Icons.Default.Delete,
                            label = "Delete",
                            isDestructive = true,
                            onClick = { showDeleteDialog = true }
                        )
                    )
                )
            )
            onUpdateTopBarConfig(
                TopBarConfig(
                    title = "${selectedLinksList.size} Selected",
                    navigationIcon = {
                        IconButton(onClick = { exitSelectionMode() }) {
                            Icon(Icons.Default.Close, contentDescription = "Close selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = { handleSelectAll() }) {
                            Icon(
                                imageVector = if (selectedLinksList.size == uiState.links.size) Icons.Default.Deselect else Icons.Default.SelectAll,
                                contentDescription = "Select all"
                            )
                        }
                    }
                )
            )
        } else {
            onUpdateSelectionBottomBar(SelectionBottomBarConfig())
            onUpdateTopBarConfig(
                TopBarConfig(
                    title = "Saved Links",
                    actions = {
                        IconButton(onClick = {
                            val nextSort = if (uiState.sortOrder == "DESC") "ASC" else "DESC"
                            viewModel.setSortOrder(nextSort)
                        }) {
                            Icon(
                                imageVector = if (uiState.sortOrder == "DESC") Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                contentDescription = "Sort order",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            val nextMode = when (uiState.layoutMode) {
                                "grid" -> "list"
                                "list" -> "compact"
                                else -> "grid"
                            }
                            viewModel.setLayoutMode(nextMode)
                        }) {
                            Icon(
                                imageVector = when (uiState.layoutMode) {
                                    "grid" -> Icons.Default.GridView
                                    "compact" -> Icons.Default.ViewHeadline
                                    else -> Icons.Default.ViewAgenda
                                },
                                contentDescription = "Toggle view",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.toggleSearchActive() }) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = if (uiState.isSearchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showViewSettings = true }) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "View settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Search field when active
            AnimatedVisibility(visible = uiState.isSearchActive && !isSelectionMode) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    VedLinkSearchField(
                        query = uiState.searchQuery,
                        onQueryChange = { viewModel.onSearchQueryChange(it) },
                        placeholderText = "Search saved links...",
                        onSearch = { viewModel.onSearchQueryChange(it) }
                    )
                }
            }

            // Filter Chips Bar (Favorites, Pinned, Unread, Archive, Domains, Tags)
            if (!isSelectionMode) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val hasActiveFilter = uiState.filterFavorite || uiState.filterPinned ||
                            uiState.filterArchived || uiState.filterUnread ||
                            uiState.selectedDomain != null || uiState.selectedTag != null

                    if (hasActiveFilter) {
                        item {
                            VedLinkFilterChip(
                                selected = true,
                                onClick = { viewModel.clearAllFilters() },
                                label = "Clear",
                                icon = Icons.Default.Close
                            )
                        }
                    }

                    item {
                        VedLinkFilterChip(
                            selected = uiState.filterFavorite,
                            onClick = { viewModel.toggleFilterFavorite() },
                            label = "Favorites",
                            icon = Icons.Outlined.Star
                        )
                    }

                    item {
                        VedLinkFilterChip(
                            selected = uiState.filterPinned,
                            onClick = { viewModel.toggleFilterPinned() },
                            label = "Pinned",
                            icon = Icons.Outlined.PushPin
                        )
                    }

                    item {
                        VedLinkFilterChip(
                            selected = uiState.filterUnread,
                            onClick = { viewModel.toggleFilterUnread() },
                            label = "Unread",
                            icon = Icons.Outlined.MarkEmailUnread
                        )
                    }

                    item {
                        VedLinkFilterChip(
                            selected = uiState.filterArchived,
                            onClick = { viewModel.toggleFilterArchived() },
                            label = "Archive",
                            icon = Icons.Outlined.Archive
                        )
                    }

                    items(uiState.availableDomains.take(8)) { domain ->
                        VedLinkFilterChip(
                            selected = uiState.selectedDomain == domain,
                            onClick = { viewModel.selectDomain(domain) },
                            label = domain
                        )
                    }

                    items(allTags.take(8)) { tag ->
                        VedLinkFilterChip(
                            selected = uiState.selectedTag == tag,
                            onClick = { viewModel.selectTag(tag) },
                            label = "#$tag"
                        )
                    }
                }
            }

            // Main Content Area
            when {
                !uiState.isPrefsLoaded -> {
                    Box(modifier = Modifier.fillMaxSize())
                }
                uiState.isLoading -> {
                    val shimmerCols = when (uiState.layoutMode) {
                        "grid" -> StaggeredGridCells.Fixed(uiState.gridColumns)
                        else -> StaggeredGridCells.Fixed(1)
                    }
                    LazyVerticalStaggeredGrid(
                        columns = shimmerCols,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 12.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(8) {
                            when (uiState.layoutMode) {
                                "grid" -> CompactShimmerLinkCard()
                                "compact" -> MicroShimmerLinkCard()
                                else -> ShimmerLinkCard()
                            }
                        }
                    }
                }
                uiState.links.isEmpty() -> {
                    VedLinkEmptyState(
                        title = "No links found",
                        description = if (uiState.isSearchActive) "No links match \"${uiState.searchQuery}\"" else "Save links from your browser or apps to organize them here.",
                        icon = Icons.Outlined.SearchOff,
                        actionLabel = if (uiState.isSearchActive) "Clear Search" else null,
                        onActionClick = { viewModel.toggleSearchActive() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    val gridCols = when (uiState.layoutMode) {
                        "grid" -> StaggeredGridCells.Fixed(uiState.gridColumns)
                        else -> StaggeredGridCells.Fixed(1)
                    }

                    LazyVerticalStaggeredGrid(
                        columns = gridCols,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val allLinkIds = uiState.links.map { it.id }

                        items(
                            items = uiState.links,
                            key = { "link-${it.id}" }
                        ) { link ->
                            val isSelected = link.id in selectedLinks

                            when (uiState.layoutMode) {
                                "compact" -> {
                                    MicroLinkCard(
                                        link = link,
                                        onClick = {
                                            if (isSelectionMode) handleSelectionClick(link.id)
                                            else onNavigateToDetails(link.id, allLinkIds)
                                        },
                                        onLongPress = { handleLongPress(link.id) },
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode
                                    )
                                }
                                "list" -> {
                                    LinkCard(
                                        link = link,
                                        onClick = {
                                            if (isSelectionMode) handleSelectionClick(link.id)
                                            else onNavigateToDetails(link.id, allLinkIds)
                                        },
                                        onLongPress = { handleLongPress(link.id) },
                                        onFavoriteClick = { viewModel.toggleFavorite(link.id, link.isFavorite) },
                                        showFavicon = uiState.viewSettings.showFavicon,
                                        showUrl = uiState.viewSettings.showUrl,
                                        showTags = uiState.viewSettings.showTags,
                                        showDate = uiState.viewSettings.showDateSaved,
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode
                                    )
                                }
                                else -> {
                                    CompactLinkCard(
                                        link = link,
                                        onClick = {
                                            if (isSelectionMode) handleSelectionClick(link.id)
                                            else onNavigateToDetails(link.id, allLinkIds)
                                        },
                                        onLongPress = { handleLongPress(link.id) },
                                        onFavoriteClick = { viewModel.toggleFavorite(link.id, link.isFavorite) },
                                        showFavicon = uiState.viewSettings.showFavicon,
                                        showUrl = uiState.viewSettings.showUrl,
                                        showTags = uiState.viewSettings.showTags,
                                        showDate = uiState.viewSettings.showDateSaved,
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
        )

        // Delete confirmation dialog
        if (showDeleteDialog) {
            VedLinkConfirmDialog(
                title = "Delete Links",
                message = "Are you sure you want to delete ${selectedLinksList.size} selected link(s)? This cannot be undone.",
                confirmButtonText = "Delete",
                isDestructive = true,
                onConfirm = {
                    showDeleteDialog = false
                    viewModel.deleteLinks(selectedLinksList)
                    exitSelectionMode()
                },
                onDismiss = { showDeleteDialog = false }
            )
        }

        // View Settings Bottom Sheet
        if (showViewSettings) {
            LinkViewSettingsBottomSheet(
                layoutMode = uiState.layoutMode,
                onLayoutModeChange = { viewModel.setLayoutMode(it) },
                gridColumns = uiState.gridColumns,
                onGridColumnsChange = { viewModel.setGridColumns(it) },
                viewSettings = uiState.viewSettings,
                onViewSettingsChange = { viewModel.setViewSettings(it) },
                sortOrder = uiState.sortOrder,
                onSortOrderChange = { viewModel.setSortOrder(it) },
                onDismiss = { showViewSettings = false }
            )
        }

        // Bulk Tag Dialog
        if (showBulkTagDialog) {
            AlertDialog(
                onDismissRequest = { showBulkTagDialog = false },
                title = { Text("Assign Tag to Selected", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Select a tag to assign to ${selectedLinksList.size} links:")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(allTags) { tag ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.bulkAssignTag(selectedLinksList, tag)
                                        showBulkTagDialog = false
                                        exitSelectionMode()
                                    },
                                    label = { Text("#$tag") }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBulkTagDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Bulk Move Folder Dialog
        if (showBulkMoveFolderDialog) {
            AlertDialog(
                onDismissRequest = { showBulkMoveFolderDialog = false },
                title = { Text("Move to Folder", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                viewModel.bulkMoveToFolder(selectedLinksList, null)
                                showBulkMoveFolderDialog = false
                                exitSelectionMode()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remove from folder (Root)")
                        }

                        folders.forEach { folder ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.bulkMoveToFolder(selectedLinksList, folder.id)
                                    showBulkMoveFolderDialog = false
                                    exitSelectionMode()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(folder.name)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showBulkMoveFolderDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}