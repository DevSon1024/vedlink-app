package com.devson.vedlink.ui.components

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.devson.vedlink.ui.theme.appSurfaces

@Immutable
data class LinkUiItem(
    val id: Long,
    val url: String,
    val originalUrl: String,
    val normalizedUrl: String,
    val title: String,
    val description: String?,
    val domain: String,
    val previewImageUrl: String?,
    val faviconUrl: String?,
    val personalNote: String?,
    val folderId: Long?,
    val isFavorite: Boolean,
    val isRead: Boolean,
    val metadataStatus: String,
    val formattedDate: String,
    val createdAt: Long,
    val tags: List<String> = emptyList()
)

@Immutable
data class LinkCardDisplayOptions(
    val showFavicon: Boolean = true,
    val showUrl: Boolean = true,
    val showTags: Boolean = true,
    val showDate: Boolean = true
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkGridCard(
    item: LinkUiItem,
    gridColumns: Int,
    context: Context,
    displayOptions: LinkCardDisplayOptions,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onOpenClick: () -> Unit = onClick,
    onCopyClick: () -> Unit = {},
    onEditClick: () -> Unit = {},
    onRefreshMetadataClick: () -> Unit = {},
    onMoveToFolderClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val surfaces = MaterialTheme.appSurfaces
    val border = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }

    var previewFailed by remember(item.previewImageUrl) { mutableStateOf(false) }
    var faviconFailed by remember(item.faviconUrl) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val previewRequest = remember(item.previewImageUrl) {
        item.previewImageUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(360, 202)
                .scale(Scale.FILL)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val faviconRequest = remember(item.faviconUrl) {
        item.faviconUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(48, 48)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val contentPad = when {
        gridColumns >= 4 -> 6.dp
        gridColumns == 3 -> 8.dp
        else -> 10.dp
    }

    val titleStyle = when {
        gridColumns >= 4 -> MaterialTheme.typography.labelMedium
        gridColumns == 3 -> MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
        else -> MaterialTheme.typography.titleSmall
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surfaces.cardContainer,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(surfaces.nestedContainer),
                contentAlignment = Alignment.Center
            ) {
                if (previewRequest != null && !previewFailed) {
                    AsyncImage(
                        model = previewRequest,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        onError = { previewFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (faviconRequest != null && !faviconFailed) {
                            AsyncImage(
                                model = faviconRequest,
                                contentDescription = item.domain,
                                contentScale = ContentScale.Fit,
                                onError = { faviconFailed = true },
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        if (gridColumns <= 3) {
                            Surface(
                                shape = CircleShape,
                                color = surfaces.cardContainer.copy(alpha = 0.85f)
                            ) {
                                Text(
                                    text = item.domain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                if (item.metadataStatus == "PENDING") {
                    PendingShimmerBadge(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                }

                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPad),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = titleStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (displayOptions.showUrl && gridColumns <= 3) {
                    Text(
                        text = item.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (displayOptions.showTags && gridColumns < 4) {
                    val tagText = item.tags.firstOrNull()?.let { "#$it" }.orEmpty()
                    Text(
                        text = tagText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.height(14.dp)
                    )
                }

                if (displayOptions.showDate && gridColumns <= 3) {
                    Text(
                        text = item.formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (displayOptions.showFavicon && faviconRequest != null && !faviconFailed) {
                        AsyncImage(
                            model = faviconRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            onError = { faviconFailed = true },
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = item.domain,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onFavoriteClick,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (showMenu) {
                            LinkQuickActionsMenu(
                                expanded = true,
                                onDismiss = { showMenu = false },
                                onOpen = onOpenClick,
                                onCopy = onCopyClick,
                                onEdit = onEditClick,
                                onRefreshMetadata = onRefreshMetadataClick,
                                onMoveToFolder = onMoveToFolderClick,
                                onShare = onShareClick,
                                onDelete = onDeleteClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkListCard(
    item: LinkUiItem,
    context: Context,
    displayOptions: LinkCardDisplayOptions,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onOpenClick: () -> Unit = onClick,
    onCopyClick: () -> Unit = {},
    onEditClick: () -> Unit = {},
    onRefreshMetadataClick: () -> Unit = {},
    onMoveToFolderClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val surfaces = MaterialTheme.appSurfaces
    val border = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }

    var previewFailed by remember(item.previewImageUrl) { mutableStateOf(false) }
    var faviconFailed by remember(item.faviconUrl) { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val thumbRequest = remember(item.previewImageUrl) {
        item.previewImageUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(152, 152)
                .scale(Scale.FILL)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    val faviconRequest = remember(item.faviconUrl) {
        item.faviconUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(48, 48)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surfaces.cardContainer,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(surfaces.nestedContainer),
                contentAlignment = Alignment.Center
            ) {
                if (thumbRequest != null && !previewFailed) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        onError = { previewFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (faviconRequest != null && !faviconFailed) {
                    AsyncImage(
                        model = faviconRequest,
                        contentDescription = item.domain,
                        contentScale = ContentScale.Fit,
                        onError = { faviconFailed = true },
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }

                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val secondaryLine = item.description?.takeIf { it.isNotBlank() }
                    ?: if (displayOptions.showUrl) item.url else null
                if (!secondaryLine.isNullOrBlank()) {
                    Text(
                        text = secondaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (displayOptions.showFavicon && faviconRequest != null && !faviconFailed) {
                        AsyncImage(
                            model = faviconRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            onError = { faviconFailed = true },
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    val metaText = buildString {
                        append(item.domain)
                        if (displayOptions.showDate) {
                            append(" - ")
                            append(item.formattedDate)
                        }
                        if (displayOptions.showTags && item.tags.isNotEmpty()) {
                            append(" - #")
                            append(item.tags.first())
                        }
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onFavoriteClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Favorite",
                    tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (showMenu) {
                    LinkQuickActionsMenu(
                        expanded = true,
                        onDismiss = { showMenu = false },
                        onOpen = onOpenClick,
                        onCopy = onCopyClick,
                        onEdit = onEditClick,
                        onRefreshMetadata = onRefreshMetadataClick,
                        onMoveToFolder = onMoveToFolderClick,
                        onShare = onShareClick,
                        onDelete = onDeleteClick
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingShimmerBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pendingPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pendingAlpha"
    )
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.alpha(alpha)
    ) {
        Text(
            text = "Fetching...",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun LinkQuickActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRefreshMetadata: () -> Unit,
    onMoveToFolder: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Open") }, onClick = { onDismiss(); onOpen() })
        DropdownMenuItem(text = { Text("Copy URL") }, onClick = { onDismiss(); onCopy() })
        DropdownMenuItem(text = { Text("Edit") }, onClick = { onDismiss(); onEdit() })
        DropdownMenuItem(text = { Text("Refresh Metadata") }, onClick = { onDismiss(); onRefreshMetadata() })
        DropdownMenuItem(text = { Text("Move to Folder") }, onClick = { onDismiss(); onMoveToFolder() })
        DropdownMenuItem(text = { Text("Share") }, onClick = { onDismiss(); onShare() })
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}
