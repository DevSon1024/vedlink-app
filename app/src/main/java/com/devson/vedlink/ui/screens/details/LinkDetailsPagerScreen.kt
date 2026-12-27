package com.devson.vedlink.ui.screens.details

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.devson.vedlink.ui.theme.appSurfaces
import com.devson.vedlink.ui.util.openUrlWithPreference
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.ui.components.AddEditLinkSheet
import com.devson.vedlink.ui.components.LinkUiItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkDetailsPagerScreen(
    onNavigateBack: () -> Unit,
    viewModel: LinkDetailsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showMoreMenu by remember { mutableStateOf(false) }
    var showEditSheet by rememberSaveable { mutableStateOf(false) }
    var showQrDialog by rememberSaveable { mutableStateOf(false) }
    var showReaderSheet by rememberSaveable { mutableStateOf(false) }
    var showMoveFolderDialog by rememberSaveable { mutableStateOf(false) }

    val links = uiState.links
    val activeLink = uiState.activeLink

    if (links.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = uiState.initialIndex,
        pageCount = { links.size }
    )

    LaunchedEffect(pagerState.currentPage, links) {
        viewModel.setActivePage(pagerState.currentPage)
    }

    val surfaces = MaterialTheme.appSurfaces

    Scaffold(
        containerColor = surfaces.pageBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = surfaces.pageBackground
                ),
                title = {
                    Text(
                        text = activeLink?.domain ?: "Link Details",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (activeLink != null) {
                        IconButton(onClick = { openUrlWithPreference(context, activeLink.url, uiState.useCustomTabs) }) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open Link")
                        }
                        IconButton(onClick = { viewModel.toggleFavorite(activeLink) }) {
                            Icon(
                                imageVector = if (activeLink.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "Favorite",
                                tint = if (activeLink.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { showEditSheet = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Link")
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (activeLink.isRead) "Mark as Unread" else "Mark as Read") },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.toggleRead(activeLink)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh Metadata") },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.refreshMetadata(activeLink)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Move to Folder") },
                                    onClick = {
                                        showMoreMenu = false
                                        showMoveFolderDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Link", color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.deleteLink(activeLink.id, onNavigateBack)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (activeLink != null) {
                BottomAppBar(containerColor = surfaces.navChromeContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${links.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            IconButton(onClick = { copyToClipboard(context, activeLink.url) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy URL")
                            }
                            IconButton(onClick = { shareUrl(context, activeLink.url) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share URL")
                            }
                            IconButton(onClick = { showQrDialog = true }) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = "QR Code")
                            }
                            IconButton(onClick = {
                                showReaderSheet = true
                                viewModel.loadReaderArticle(activeLink.url)
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = "Reader Mode")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { page -> links[page].id },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            val link = links[page]
            val isCurrent = page == pagerState.currentPage
            LinkDetailsContent(
                link = link,
                linkTags = if (isCurrent) uiState.activeLinkTags else emptyList(),
                folders = uiState.folders,
                allTags = uiState.allTags,
                isRefreshingMetadata = isCurrent && uiState.isRefreshingMetadata,
                onOpenUrl = { openUrlWithPreference(context, link.url, uiState.useCustomTabs) },
                onCopyUrl = { copyToClipboard(context, link.url) },
                onUpdateUrl = { newUrl -> viewModel.updateUrl(link, newUrl) },
                onRestoreOriginalUrl = { viewModel.restoreOriginalUrl(link) },
                onAssignFolder = { folderId -> viewModel.assignFolder(link, folderId) },
                onToggleTag = { tagName, attached -> viewModel.toggleTag(link.id, tagName, attached) },
                onSavePersonalNote = { note -> viewModel.updatePersonalNote(link, note) },
                onRefreshMetadata = { viewModel.refreshMetadata(link) }
            )
        }
    }

    if (showEditSheet && activeLink != null) {
        val editItem = remember(activeLink, uiState.activeLinkTags) {
            activeLink.toUiItem(uiState.activeLinkTags.map { it.name })
        }
        AddEditLinkSheet(
            editingLink = editItem,
            folders = uiState.folders,
            existingTags = uiState.allTags,
            onFetchPreview = viewModel::fetchPreview,
            onSanitizeClipboard = viewModel::sanitizeUrl,
            onSave = { url, title, desc, img, fav, folderId, note, tagNames ->
                viewModel.saveEditedLink(
                    link = activeLink,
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
            onDismiss = { showEditSheet = false }
        )
    }

    if (showQrDialog && activeLink != null) {
        LinkQrDialog(
            url = activeLink.url,
            onCopy = { copyToClipboard(context, activeLink.url) },
            onShare = { shareUrl(context, activeLink.url) },
            onDismiss = { showQrDialog = false }
        )
    }

    if (showReaderSheet && activeLink != null) {
        ReaderSheet(
            readerState = uiState.readerState,
            smartFeaturesEnabled = uiState.smartFeaturesEnabled,
            aiFeatureState = uiState.aiFeatureState,
            summaryState = uiState.summaryState,
            onSummarize = { articleBody ->
                viewModel.summarizeArticle(activeLink.id, articleBody)
            },
            onCopySummary = { summary ->
                copyToClipboard(context, summary)
            },
            onSaveSummaryToNote = { summary ->
                viewModel.appendSummaryToNote(activeLink, summary)
                Toast.makeText(context, "Saved to Link Note", Toast.LENGTH_SHORT).show()
            },
            onOpenInBrowser = { openUrlWithPreference(context, activeLink.url, uiState.useCustomTabs) },
            onDismiss = {
                showReaderSheet = false
                viewModel.resetReader()
            }
        )
    }

    if (showMoveFolderDialog && activeLink != null) {
        AlertDialog(
            onDismissRequest = { showMoveFolderDialog = false },
            containerColor = surfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Move to Folder") },
            text = {
                Column {
                    TextButton(onClick = {
                        viewModel.assignFolder(activeLink, null)
                        showMoveFolderDialog = false
                    }) {
                        Text("No Folder")
                    }
                    uiState.folders.forEach { folder ->
                        TextButton(onClick = {
                            viewModel.assignFolder(activeLink, folder.id)
                            showMoveFolderDialog = false
                        }) {
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun LinkEntity.toUiItem(tagNames: List<String>): LinkUiItem {
    val formatter = SimpleDateFormat("MMM d", Locale.getDefault())
    return LinkUiItem(
        id = id,
        url = url,
        originalUrl = originalUrl,
        normalizedUrl = normalizedUrl,
        title = title.orEmpty(),
        description = description,
        domain = domain.orEmpty(),
        previewImageUrl = previewImageUrl,
        faviconUrl = faviconUrl,
        personalNote = personalNote,
        folderId = folderId,
        isFavorite = isFavorite,
        isRead = isRead,
        metadataStatus = metadataStatus,
        formattedDate = formatter.format(Date(createdAt)),
        createdAt = createdAt,
        tags = tagNames
    )
}

internal fun openInBrowser(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, "Unable to open URL", Toast.LENGTH_SHORT).show()
    }
}

internal fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("URL", text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

internal fun shareUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, "Share link"))
}
