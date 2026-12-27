package com.devson.vedlink.ui.screens.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import com.devson.vedlink.data.ai.AiFeatureState
import com.devson.vedlink.ui.theme.appSurfaces
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSheet(
    readerState: ReaderUiState,
    smartFeaturesEnabled: Boolean = false,
    aiFeatureState: AiFeatureState = AiFeatureState.Unavailable,
    summaryState: ArticleSummaryUiState = ArticleSummaryUiState.Idle,
    onSummarize: (String) -> Unit = {},
    onCopySummary: (String) -> Unit = {},
    onSaveSummaryToNote: (String) -> Unit = {},
    onOpenInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fontSizeSp by rememberSaveable { mutableIntStateOf(16) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.appSurfaces.cardContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        when (readerState) {
            is ReaderUiState.Idle, is ReaderUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is ReaderUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Reader Mode unavailable for this page",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "This site may block article extraction or require JavaScript.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = {
                        onDismiss()
                        onOpenInBrowser()
                    }) {
                        Text("Open Original in Browser")
                    }
                }
            }

            is ReaderUiState.Success -> {
                val article = readerState.article
                val articleBody = remember(article) { article.paragraphs.joinToString("\n\n") }
                val canSummarize = smartFeaturesEnabled &&
                    aiFeatureState == AiFeatureState.Available &&
                    articleBody.length >= 400

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.headlineSmall
                    )

                    val metaLine = buildString {
                        if (!article.byline.isNullOrBlank()) {
                            append(article.byline)
                            append(" · ")
                        }
                        append("${article.readingTimeMinutes} min read")
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            enabled = fontSizeSp > 12,
                            onClick = { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(12) }
                        ) {
                            Text("A-")
                        }
                        Text(
                            text = "${fontSizeSp}sp",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.material3.OutlinedButton(
                            enabled = fontSizeSp < 26,
                            onClick = { fontSizeSp = (fontSizeSp + 2).coerceAtMost(26) }
                        ) {
                            Text("A+")
                        }
                        if (canSummarize) {
                            Spacer(modifier = Modifier.weight(1f))
                            AssistChip(
                                enabled = summaryState !is ArticleSummaryUiState.Loading,
                                onClick = { onSummarize(articleBody) },
                                label = { Text("Summarize") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }

                    if (canSummarize && summaryState !is ArticleSummaryUiState.Idle) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "On-Device Summary",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                when (summaryState) {
                                    ArticleSummaryUiState.Loading -> {
                                        Text(
                                            text = "Summarizing offline...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                    is ArticleSummaryUiState.Success -> {
                                        Text(
                                            text = summaryState.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(onClick = { onCopySummary(summaryState.summary) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.size(4.dp))
                                                Text("Copy")
                                            }
                                            TextButton(onClick = { onSaveSummaryToNote(summaryState.summary) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.BookmarkAdd,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.size(4.dp))
                                                Text("Save to Link Note")
                                            }
                                        }
                                    }
                                    is ArticleSummaryUiState.Error -> {
                                        Text(
                                            text = summaryState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    ArticleSummaryUiState.Idle -> Unit
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    article.paragraphs.forEach { paragraph ->
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp + 8).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
