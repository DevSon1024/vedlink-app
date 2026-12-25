package com.devson.vedlink.ui.screens.collections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.data.preferences.LayoutMode
import com.devson.vedlink.ui.components.LinkGridCard
import com.devson.vedlink.ui.components.LinkListCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: Long?,
    domain: String?,
    onNavigateBack: () -> Unit,
    onLinkClick: (Long) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val linksFlow = remember(folderId, domain) {
        when {
            folderId != null && folderId > 0L -> viewModel.linksForFolder(folderId)
            !domain.isNullOrBlank() -> viewModel.linksForDomain(domain)
            else -> viewModel.linksForFolder(-1L)
        }
    }
    val links by linksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val folderTitle by remember(folderId, domain) {
        if (folderId != null && folderId > 0L) viewModel.folderName(folderId)
        else kotlinx.coroutines.flow.flowOf(domain ?: "Collection")
    }.collectAsStateWithLifecycle(initialValue = domain ?: "Folder")

    val layoutMode by viewModel.linkLayoutMode.collectAsStateWithLifecycle()
    val gridColumns by viewModel.linkGridColumns.collectAsStateWithLifecycle()
    val displayOptions by viewModel.displayOptions.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(folderTitle) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (links.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                items(links, key = { it.id }, contentType = { "link_grid" }) { item ->
                    LinkGridCard(
                        item = item,
                        context = context,
                        displayOptions = displayOptions,
                        isSelected = false,
                        onClick = { onLinkClick(item.id) },
                        onLongClick = {},
                        onFavoriteClick = { viewModel.toggleFavorite(item.id, item.isFavorite) },
                        onMoreClick = { onLinkClick(item.id) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                items(links, key = { it.id }, contentType = { "link_list" }) { item ->
                    LinkListCard(
                        item = item,
                        context = context,
                        displayOptions = displayOptions,
                        isSelected = false,
                        onClick = { onLinkClick(item.id) },
                        onLongClick = {},
                        onFavoriteClick = { viewModel.toggleFavorite(item.id, item.isFavorite) },
                        onMoreClick = { onLinkClick(item.id) }
                    )
                }
            }
        }
    }
}
