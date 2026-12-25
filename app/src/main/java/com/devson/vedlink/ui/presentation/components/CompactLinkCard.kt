package com.devson.vedlink.ui.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.ui.presentation.helper.TagsDialog
import com.devson.vedlink.ui.presentation.helper.copyToClipboard

/**
 * A dense, full-bleed portrait card for 2-column grid layouts.
 * It features a background image (or placeholder) with a dark bottom
 * gradient for text readability, plus a 3-dot context menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompactLinkCard(
    link: Link,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onFavoriteClick: () -> Unit,
    onCopyClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onRefreshClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onEditTagsClick: () -> Unit = {},
    showFavicon: Boolean = true,
    showUrl: Boolean = true,
    showTags: Boolean = true,
    showDate: Boolean = true,
    isCarousel: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    var showTagsDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    val baseSurface = MaterialTheme.colorScheme.surfaceContainerLow
    val containerColor = remember(link.accentColorHex, link.isPinned, isSelected, baseSurface) {
        when {
            isSelected -> baseSurface
            link.isPinned -> Color(ColorUtils.blendARGB(baseSurface.toArgb(), 0xFF7C5295.toInt(), 0.08f))
            link.accentColorHex != null -> Color(ColorUtils.blendARGB(baseSurface.toArgb(), link.accentColorHex, 0.10f))
            else -> baseSurface
        }
    }

    val cardShape = RoundedCornerShape(if (isCarousel) 16.dp else 20.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isCarousel) Modifier.fillMaxHeight() else Modifier)
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .then(
                if (isSelected) Modifier.border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = cardShape
                ) else Modifier
            ),
        shape = cardShape,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.then(if (isCarousel) Modifier.fillMaxSize() else Modifier.fillMaxWidth()),
            verticalArrangement = if (isCarousel) Arrangement.SpaceBetween else Arrangement.Top
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top portion: Image or Placeholder
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isCarousel) Modifier.height(86.dp)
                            else Modifier.aspectRatio(1.6f)
                        )
                ) {
                if (!link.imageUrl.isNullOrBlank()) {
                    val previewRequest = remember(link.imageUrl) {
                        ImageRequest.Builder(context)
                            .data(link.imageUrl)
                            .size(400, 250)
                            .scale(Scale.FILL)
                            .crossfade(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build()
                    }
                    AsyncImage(
                        model = previewRequest,
                        contentDescription = link.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = if (isSelectionMode && !isSelected) 0.6f else 1f
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        )
                    }
                }

                // If loading metadata, show loading state
                if (link.metadataState == com.devson.vedlink.domain.model.MetadataState.QUEUED ||
                    link.metadataState == com.devson.vedlink.domain.model.MetadataState.FETCHING ||
                    link.metadataState == com.devson.vedlink.domain.model.MetadataState.PROCESSING) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shimmerEffect()
                    )
                }

                // Top-left: Favourite badge (if not in selection mode and is favorite)
                if (!isSelectionMode && link.isFavorite) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                        shape = MaterialTheme.shapes.extraSmall,
                        color = Color(0xFFFF4081).copy(alpha = 0.9f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favourite",
                            modifier = Modifier.padding(4.dp).size(10.dp),
                            tint = Color.White
                        )
                    }
                }

                // Top-right: Selection checkbox
                if (isSelectionMode) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                                contentDescription = if (isSelected) "Selected" else "Not selected",
                                modifier = Modifier.size(16.dp),
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Bottom-right: Tag overlay (if showTags is true and tags exist, show only the first tag)
                // Removed single tag overlay from image in favor of full tag row below description
            }

            // Middle portion: Metadata and text
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (isCarousel) PaddingValues(horizontal = 8.dp, vertical = 6.dp) else PaddingValues(10.dp)),
                verticalArrangement = Arrangement.spacedBy(if (isCarousel) 2.dp else 4.dp)
            ) {
                // Favicon & Domain Row
                if (showFavicon || showUrl) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (showFavicon) {
                            if (!link.faviconUrl.isNullOrBlank()) {
                                val faviconRequest = remember(link.faviconUrl) {
                                    ImageRequest.Builder(context)
                                        .data(link.faviconUrl)
                                        .crossfade(true)
                                        .build()
                                }
                                AsyncImage(
                                    model = faviconRequest,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(if (isCarousel) 10.dp else 12.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(if (isCarousel) 10.dp else 11.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                )
                            }
                        }
                        if (showUrl) {
                            Text(
                                text = link.domain ?: "Unknown",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCarousel) 9.sp else 10.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Title
                val displayTitle = link.noteTitle?.takeIf { it.isNotBlank() } ?: link.title ?: "Untitled Link"
                Text(
                    text = displayTitle,
                    style = if (isCarousel) {
                        MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            lineHeight = 15.sp
                        )
                    } else {
                        MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 16.sp
                        )
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Brief Snippet/Description (hidden in carousel mode)
                if (!isCarousel && !link.description.isNullOrBlank()) {
                    Text(
                        text = link.description,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Inline tags if any exist (hidden in carousel mode)
                if (!isCarousel && showTags && link.tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        link.tags.forEach { tag ->
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom portion: Actions and Date (pinned to bottom in carousel mode)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isCarousel) PaddingValues(start = 8.dp, end = 6.dp, bottom = 4.dp) else PaddingValues(horizontal = 10.dp, vertical = 2.dp)),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDate) {
                Text(
                    text = formatTimeAgo(link.createdAt),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = if (isCarousel) 9.sp else 10.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    maxLines = 1
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            if (!isSelectionMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCarousel) 2.dp else 4.dp)
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFavoriteClick()
                        },
                        modifier = Modifier.size(if (isCarousel) 26.dp else 28.dp)
                    ) {
                        Icon(
                            imageVector = if (link.isFavorite) Icons.Filled.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Toggle favourite",
                            modifier = Modifier.size(if (isCarousel) 13.dp else 15.dp),
                            tint = if (link.isFavorite) Color(0xFFFF4081) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(if (isCarousel) 26.dp else 28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options",
                                modifier = Modifier.size(if (isCarousel) 13.dp else 15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        LinkOptionsMenu(
                            expanded = showMenu,
                            onDismiss = { showMenu = false },
                            isFavorite = link.isFavorite,
                            onFavoriteClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFavoriteClick()
                                showMenu = false
                            },
                            onCopyClick = { onCopyClick(); showMenu = false },
                            onShareClick = { onShareClick(); showMenu = false },
                            onRefreshClick = { onRefreshClick(); showMenu = false },
                            onDeleteClick = { onDeleteClick(); showMenu = false },
                            tags = link.tags,
                            onViewTagsClick = { showTagsDialog = true; showMenu = false },
                            onEditTagsClick = { onEditTagsClick(); showMenu = false }
                        )
                    }
                }
            }
        }
    }
}

    if (showTagsDialog) {
        TagsDialog(
            tags = link.tags,
            onDismiss = { showTagsDialog = false },
            onCopyAll = {
                copyToClipboard(context, link.tags.joinToString(", "))
                showTagsDialog = false
            },
            onCopySingleTag = { tag ->
                copyToClipboard(context, tag)
                showTagsDialog = false
            }
        )
    }
}

private fun formatTimeAgo(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000         -> "Just now"
        diff < 3_600_000      -> "${diff / 60_000}m ago"
        diff < 86_400_000     -> "${diff / 3_600_000}h ago"
        diff < 604_800_000    -> "${diff / 86_400_000}d ago"
        diff < 2_592_000_000  -> "${diff / 604_800_000}w ago"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))
    }
}