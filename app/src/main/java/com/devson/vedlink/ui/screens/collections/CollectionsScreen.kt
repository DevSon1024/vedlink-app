package com.devson.vedlink.ui.screens.collections

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<FolderUiItem?>(null) }

    ExpressiveScaffold(
        title = "Collections",
        actions = {
            IconButton(onClick = viewModel::toggleLayoutMode) {
                Icon(
                    imageVector = if (uiState.layoutMode == LayoutMode.GRID) {
                        Icons.AutoMirrored.Rounded.ViewList
                    } else {
                        Icons.Rounded.GridView
                    },
                    contentDescription = "Toggle View"
                )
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
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 112.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.customFolders, key = { it.id }) { folder ->
                                FolderSquareCard(
                                    title = folder.name,
                                    count = folder.linkCount,
                                    faviconUrl = null,
                                    context = context,
                                    onClick = { onOpenFolder(folder.id) },
                                    onRename = { renamingFolder = folder },
                                    onDelete = { viewModel.deleteFolder(folder.id) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.customFolders, key = { it.id }) { folder ->
                                FolderListRow(
                                    title = folder.name,
                                    count = folder.linkCount,
                                    faviconUrl = null,
                                    context = context,
                                    onClick = { onOpenFolder(folder.id) },
                                    onRename = { renamingFolder = folder },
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
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 112.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.domainFolders, key = { it.domain }) { item ->
                                FolderSquareCard(
                                    title = item.domain,
                                    count = item.linkCount,
                                    faviconUrl = item.faviconUrl,
                                    context = context,
                                    onClick = { onOpenDomain(item.domain) },
                                    onRename = null,
                                    onDelete = null
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.domainFolders, key = { it.domain }) { item ->
                                FolderListRow(
                                    title = item.domain,
                                    count = item.linkCount,
                                    faviconUrl = item.faviconUrl,
                                    context = context,
                                    onClick = { onOpenDomain(item.domain) },
                                    onRename = null,
                                    onDelete = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        FolderNameDialog(
            title = "New Folder",
            initialName = "",
            onConfirm = {
                viewModel.createFolder(it)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    renamingFolder?.let { target ->
        FolderNameDialog(
            title = "Rename Folder",
            initialName = target.name,
            onConfirm = {
                viewModel.renameFolder(target.id, it)
                renamingFolder = null
            },
            onDismiss = { renamingFolder = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderSquareCard(
    title: String,
    count: Int,
    faviconUrl: String?,
    context: Context,
    onClick: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var showMenu by remember { mutableStateOf(false) }
    var iconFailed by remember(faviconUrl) { mutableStateOf(false) }
    val request = remember(faviconUrl) {
        faviconUrl?.let {
            ImageRequest.Builder(context).data(it).size(64, 64).crossfade(false).build()
        }
    }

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
                    onLongClick = { if (onRename != null || onDelete != null) showMenu = true }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$count ${if (count == 1) "link" else "links"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            onRename?.let {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    onClick = { showMenu = false; it() }
                )
            }
            onDelete?.let {
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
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
    faviconUrl: String?,
    context: Context,
    onClick: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var showMenu by remember { mutableStateOf(false) }
    var iconFailed by remember(faviconUrl) { mutableStateOf(false) }
    val request = remember(faviconUrl) {
        faviconUrl?.let {
            ImageRequest.Builder(context).data(it).size(64, 64).crossfade(false).build()
        }
    }

    Box {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.appSurfaces.cardContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { if (onRename != null || onDelete != null) showMenu = true }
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
                        tint = MaterialTheme.colorScheme.primary,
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
            onRename?.let {
                DropdownMenuItem(text = { Text("Rename") }, onClick = { showMenu = false; it() })
            }
            onDelete?.let {
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    onClick = { showMenu = false; it() }
                )
            }
        }
    }
}

@Composable
private fun FolderNameDialog(
    title: String,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.appSurfaces.cardContainer,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Folder name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(enabled = text.isNotBlank(), onClick = { onConfirm(text) }) {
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
