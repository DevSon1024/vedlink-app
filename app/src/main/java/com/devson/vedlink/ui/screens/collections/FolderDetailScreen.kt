package com.devson.vedlink.ui.screens.collections

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.data.preferences.SortOrder
import com.devson.vedlink.ui.components.AddEditLinkSheet
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.components.LinkGridCard
import com.devson.vedlink.ui.components.LinkListCard
import com.devson.vedlink.ui.components.LinkUiItem
import com.devson.vedlink.ui.components.LinkViewSettingsSheet
import com.devson.vedlink.ui.theme.appSurfaces

@Composable
fun FolderDetailScreen(
    folderId: Long?,
    domain: String?,
    onNavigateBack: () -> Unit,
    onLinkClick: (Long) -> Unit,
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
        else kotlinx.coroutines.flow.flowOf(domain ?: "Collection")
    }.collectAsStateWithLifecycle(initialValue = domain ?: "Folder")

    val layoutMode by viewModel.linkLayoutMode.collectAsStateWithLifecycle()
    val gridColumns by viewModel.linkGridColumns.collectAsStateWithLifecycle()
    val sortOrder by viewModel.linkSortOrder.collectAsStateWithLifecycle()
    val displayOptions by viewModel.displayOptions.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showViewSettings by rememberSaveable { mutableStateOf(false) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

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

    ExpressiveScaffold(
        title = folderTitle,
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            IconButton(onClick = { showViewSettings = true }) {
                Icon(Icons.Rounded.Tune, contentDescription = "View Settings")
            }
        },
        floatingActionButton = {
            if (folderId != null && folderId > 0L) {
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
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search in $folderTitle...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = surfaces.nestedContainer,
                    unfocusedContainerColor = surfaces.nestedContainer,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayedLinks, key = { it.id }, contentType = { "link_grid" }) { item ->
                        LinkGridCard(
                            item = item,
                            gridColumns = gridColumns,
                            context = context,
                            displayOptions = displayOptions,
                            isSelected = false,
                            onClick = { onLinkClick(item.id) },
                            onLongClick = {},
                            onFavoriteClick = { viewModel.toggleFavorite(item.id, item.isFavorite) },
                            onOpenClick = { openCollectionUrl(context, item.url) },
                            onCopyClick = { copyCollectionUrl(context, item.url) },
                            onEditClick = { onLinkClick(item.id) },
                            onRefreshMetadataClick = { viewModel.refreshMetadata(item.id) },
                            onShareClick = { shareCollectionUrl(context, item.url) },
                            onDeleteClick = { viewModel.deleteLink(item.id) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayedLinks, key = { it.id }, contentType = { "link_list" }) { item ->
                        LinkListCard(
                            item = item,
                            context = context,
                            displayOptions = displayOptions,
                            isSelected = false,
                            onClick = { onLinkClick(item.id) },
                            onLongClick = {},
                            onFavoriteClick = { viewModel.toggleFavorite(item.id, item.isFavorite) },
                            onOpenClick = { openCollectionUrl(context, item.url) },
                            onCopyClick = { copyCollectionUrl(context, item.url) },
                            onEditClick = { onLinkClick(item.id) },
                            onRefreshMetadataClick = { viewModel.refreshMetadata(item.id) },
                            onShareClick = { shareCollectionUrl(context, item.url) },
                            onDeleteClick = { viewModel.deleteLink(item.id) }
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
