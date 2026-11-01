package com.devson.vedlink.ui.presentation.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.domain.model.LibraryItem
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.Note
import com.devson.vedlink.domain.util.LinkExtractor
import com.devson.vedlink.ui.presentation.components.*
import com.devson.vedlink.ui.viewmodel.HomeUiEvent
import com.devson.vedlink.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    isActive: Boolean = false,
    onUpdateTopBarConfig: (TopBarConfig) -> Unit = {},
    onNavigateToSavedLinks: () -> Unit = {},
    onNavigateToNotes: () -> Unit = {},
    onNavigateToLibrary: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToSearchTopics: () -> Unit = {},
    onNavigateToDetails: (Int) -> Unit = {},
    onOpenAddLink: ((String?) -> Unit)? = null,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val carouselCardWidth = (screenWidthDp.dp * 0.48f).coerceIn(170.dp, 215.dp)
    val bottomColumns = if (screenWidthDp > 600) 3 else 2
    val chunkedRecentLinks = remember(uiState.recentLinks, bottomColumns) {
        uiState.recentLinks.chunked(bottomColumns)
    }

    var showCreateNoteSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { event ->
            when (event) {
                is HomeUiEvent.ShowError -> snackbarHostState.showSnackbar(event.message)
                is HomeUiEvent.ShowSuccess -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    LaunchedEffect(isActive) {
        if (isActive) {
            onUpdateTopBarConfig(
                TopBarConfig(
                    title = "VedLink",
                    actions = {
                        IconButton(
                            onClick = onNavigateToSearchTopics,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Topic,
                                contentDescription = "Search Topics",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onNavigateToSettings,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Global Search Field
            item {
                VedLinkSearchField(
                    query = uiState.searchQuery,
                    onQueryChange = { viewModel.onSearchQueryChanged(it) },
                    placeholderText = "Search library, notes, topics...",
                    onSearch = { viewModel.onSearchQueryChanged(it) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Search Results Mode
            if (uiState.searchQuery.isNotBlank()) {
                item {
                    Text(
                        text = "Results (${uiState.searchResults.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                if (uiState.searchResults.isEmpty()) {
                    item {
                        VedLinkEmptyState(
                            title = "No matches found",
                            description = "No links or notes match \"${uiState.searchQuery}\"",
                            icon = Icons.Outlined.SearchOff,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(
                        items = uiState.searchResults,
                        key = { it.itemId }
                    ) { item ->
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            when (item) {
                                is LibraryItem.LinkItem -> {
                                    CompactLinkCard(
                                        link = item.link,
                                        onClick = { onNavigateToDetails(item.link.id) },
                                        onLongPress = {},
                                        onFavoriteClick = { viewModel.toggleFavorite(item.link.id, item.link.isFavorite) }
                                    )
                                }
                                is LibraryItem.NoteItem -> {
                                    NoteCard(
                                        note = item.note,
                                        onClick = onNavigateToNotes,
                                        tagNames = item.tags.map { it.name }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // 2. Saved links and notes statistics
                if (uiState.showStats) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HomeStatCard(
                                label = "Links",
                                count = uiState.totalLinks,
                                icon = Icons.Outlined.BookmarkBorder,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                onClick = onNavigateToSavedLinks,
                                modifier = Modifier.weight(1f)
                            )
                            HomeStatCard(
                                label = "Notes",
                                count = uiState.totalNotes,
                                icon = Icons.Outlined.Description,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                contentColor = MaterialTheme.colorScheme.secondary,
                                onClick = onNavigateToNotes,
                                modifier = Modifier.weight(1f)
                            )
                            HomeStatCard(
                                label = "Favorites",
                                count = uiState.totalFavorites,
                                icon = Icons.Outlined.StarBorder,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                contentColor = MaterialTheme.colorScheme.tertiary,
                                onClick = onNavigateToLibrary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Quick Access Shortcuts
                if (uiState.showQuickActions) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChip(
                                label = "Save Link",
                                icon = Icons.Default.AddLink,
                                onClick = { onOpenAddLink?.invoke(null) },
                                modifier = Modifier.weight(1f)
                            )
                            ActionChip(
                                label = "New Note",
                                icon = Icons.Default.NoteAdd,
                                onClick = { showCreateNoteSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                            ActionChip(
                                label = "Paste",
                                icon = Icons.Outlined.ContentPaste,
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val text = clipboard?.primaryClip?.let { clip ->
                                        if (clip.itemCount > 0) clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim() else null
                                    }
                                    val url = text?.let { raw ->
                                        LinkExtractor().extractUrls(raw).firstOrNull() ?: if (raw.startsWith("http://") || raw.startsWith("https://")) raw else null
                                    }
                                    if (!url.isNullOrBlank()) {
                                        viewModel.saveLink(url)
                                    } else {
                                        scope.launch { snackbarHostState.showSnackbar("No valid URL found on clipboard") }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 4. Pinned items
                if (uiState.pinnedItems.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pinned Items",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.pinnedItems.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    item {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            items(
                                items = uiState.pinnedItems,
                                key = { it.itemId }
                            ) { item ->
                                Box(modifier = Modifier.width(carouselCardWidth).height(178.dp)) {
                                    when (item) {
                                        is LibraryItem.LinkItem -> {
                                            CompactLinkCard(
                                                link = item.link,
                                                onClick = { onNavigateToDetails(item.link.id) },
                                                onLongPress = {},
                                                onFavoriteClick = { viewModel.toggleFavorite(item.link.id, item.link.isFavorite) },
                                                isCarousel = true
                                            )
                                        }
                                        is LibraryItem.NoteItem -> {
                                            NoteCard(
                                                note = item.note,
                                                onClick = onNavigateToNotes,
                                                tagNames = item.tags.map { it.name },
                                                isCarousel = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Recent Standalone Notes
                if (uiState.recentNotes.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Notes",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(onClick = onNavigateToNotes) {
                                Text("See All", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    item {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            items(
                                items = uiState.recentNotes,
                                key = { "note-${it.id}" }
                            ) { note ->
                                Box(modifier = Modifier.width(carouselCardWidth).height(178.dp)) {
                                    NoteCard(
                                        note = note,
                                        onClick = onNavigateToNotes,
                                        isCarousel = true
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Recently Captured Links
                if (uiState.showRecentLinks) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Links",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(onClick = onNavigateToSavedLinks) {
                                Text("See All", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (uiState.recentLinks.isEmpty()) {
                        item {
                            VedLinkEmptyState(
                                title = "No links yet",
                                description = "Capture web links to read, research, and organize.",
                                icon = Icons.Outlined.Bookmarks,
                                actionLabel = "Save First Link",
                                onActionClick = { onOpenAddLink?.invoke(null) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    } else {
                        items(
                            items = chunkedRecentLinks,
                            key = { chunk -> "recent-row-" + chunk.joinToString("-") { "${it.id}" } }
                        ) { rowLinks ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowLinks.forEach { link ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        CompactLinkCard(
                                            link = link,
                                            onClick = { onNavigateToDetails(link.id) },
                                            onLongPress = {},
                                            onFavoriteClick = { viewModel.toggleFavorite(link.id, link.isFavorite) },
                                            isCarousel = false
                                        )
                                    }
                                }
                                if (rowLinks.size < bottomColumns) {
                                    repeat(bottomColumns - rowLinks.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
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

        if (showCreateNoteSheet) {
            NoteEditorBottomSheet(
                onDismiss = { showCreateNoteSheet = false },
                onSaveNote = { title, content, isPinned, _, colorHex, checklists, _, _ ->
                    viewModel.createNote(
                        title = title,
                        content = content,
                        isPinned = isPinned,
                        colorHex = colorHex,
                        checklists = checklists
                    )
                }
            )
        }
    }
}

@Composable
private fun HomeStatCard(
    label: String,
    count: Int,
    icon: ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        modifier = modifier.height(84.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = contentColor
                    )
                }

                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
