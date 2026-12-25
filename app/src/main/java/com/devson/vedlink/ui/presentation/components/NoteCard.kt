package com.devson.vedlink.ui.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devson.vedlink.domain.model.Note
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    checklistSummary: Pair<Int, Int>? = null,
    tagNames: List<String> = emptyList(),
    isCarousel: Boolean = false
) {
    val cardShape = RoundedCornerShape(if (isCarousel) 16.dp else 20.dp)
    val customColor = note.colorHex?.let { Color(it) }

    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        customColor != null -> customColor.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        customColor != null -> customColor.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }

    val formattedDate = remember(note.updatedAt) {
        val sdf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        sdf.format(Date(note.updatedAt))
    }

    Surface(
        shape = cardShape,
        color = containerColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        tonalElevation = if (note.isPinned) 4.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(if (isCarousel) Modifier.fillMaxHeight() else Modifier)
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .then(if (isCarousel) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(if (isCarousel) 10.dp else 16.dp),
            verticalArrangement = if (isCarousel) Arrangement.SpaceBetween else Arrangement.Top
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header: Title & Pin/Archive status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (note.title.isNotBlank()) {
                        Text(
                            text = note.title,
                            style = if (isCarousel) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    else MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (note.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned Note",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(if (isCarousel) 15.dp else 18.dp)
                            )
                        }

                        if (note.isArchived) {
                            Icon(
                                imageVector = Icons.Outlined.Archive,
                                contentDescription = "Archived Note",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(if (isCarousel) 15.dp else 18.dp)
                            )
                        }

                        if (isSelectionMode) {
                            Icon(
                                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Filled.CheckBox,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Body preview
                if (note.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(if (isCarousel) 4.dp else 8.dp))
                    Text(
                        text = note.content,
                        style = if (isCarousel) MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp)
                                else MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isCarousel) 2 else 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Associated Link Preview Pill (if note contains a URL)
                val detectedUrl = remember(note.content) {
                    Regex("""https?://[^\s()<>]+""", RegexOption.IGNORE_CASE).find(note.content)?.value
                }
                if (detectedUrl != null) {
                    val domain = remember(detectedUrl) {
                        try {
                            val uri = android.net.Uri.parse(detectedUrl)
                            uri.host?.removePrefix("www.") ?: detectedUrl
                        } catch (e: Exception) {
                            detectedUrl
                        }
                    }
                    Spacer(modifier = Modifier.height(if (isCarousel) 4.dp else 8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "Associated Link",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = domain,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Checklist indicator if checklistSummary exists
                if (checklistSummary != null && checklistSummary.second > 0) {
                    Spacer(modifier = Modifier.height(if (isCarousel) 4.dp else 10.dp))
                    val completed = checklistSummary.first
                    val total = checklistSummary.second
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckBox,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = if (completed == total) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "$completed/$total",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Tags row (only when not in carousel)
                if (!isCarousel && tagNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tagNames.take(3).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Footer: Date
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = if (isCarousel) 9.sp else 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = if (isCarousel) 4.dp else 12.dp)
            )
        }
    }
}
