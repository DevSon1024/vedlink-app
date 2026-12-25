package com.devson.vedlink.data.receiver

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.repository.FolderRepository
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.worker.WorkManagerHelper
import com.devson.vedlink.ui.theme.VedLinkTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LinkReceiverActivity : ComponentActivity() {

    @Inject
    lateinit var urlSanitizer: UrlSanitizer

    @Inject
    lateinit var linkRepository: LinkRepository

    @Inject
    lateinit var folderRepository: FolderRepository

    @Inject
    lateinit var workManagerHelper: WorkManagerHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rawText = extractSharedText(intent)
        val sanitizedUrl = urlSanitizer.extractFirstUrl(rawText)

        if (sanitizedUrl == null) {
            Toast.makeText(this, "No valid link found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val domain = urlSanitizer.extractDomain(sanitizedUrl)
        val subject = intent?.getStringExtra(Intent.EXTRA_SUBJECT)
            ?: intent?.getStringExtra(Intent.EXTRA_TITLE)

        lifecycleScope.launch {
            val existing = linkRepository.getLinkByNormalizedUrl(sanitizedUrl)
            val savedId = if (existing != null) {
                existing.id
            } else {
                val now = System.currentTimeMillis()
                val newId = linkRepository.insertLink(
                    LinkEntity(
                        url = sanitizedUrl,
                        originalUrl = sanitizedUrl,
                        normalizedUrl = sanitizedUrl,
                        title = subject?.takeIf { it.isNotBlank() },
                        domain = domain,
                        metadataStatus = MetadataStatus.PENDING.name,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                workManagerHelper.enqueueMetadataFetch(newId, sanitizedUrl)
                newId
            }

            setContent {
                VedLinkTheme {
                    QuickShareDialog(
                        url = sanitizedUrl,
                        alreadyExists = existing != null,
                        initialFolderId = existing?.folderId,
                        folderRepository = folderRepository,
                        onSelectFolder = { folderId ->
                            lifecycleScope.launch {
                                linkRepository.moveToFolder(listOf(savedId), folderId)
                            }
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent == null) return null
        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return null

        intent.getStringExtra(Intent.EXTRA_TEXT)?.let { if (it.isNotBlank()) return it }
        intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.let { if (it.isNotBlank()) return it }
        intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.firstOrNull { it.isNotBlank() }?.let { return it }

        val clip = intent.clipData ?: return null
        for (i in 0 until clip.itemCount) {
            val text = clip.getItemAt(i).coerceToText(this)?.toString()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickShareDialog(
    url: String,
    alreadyExists: Boolean,
    initialFolderId: Long?,
    folderRepository: FolderRepository,
    onSelectFolder: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val folders by folderRepository.getAllFolders().collectAsState(initial = emptyList<FolderEntity>())
    var selectedFolderId by remember { mutableStateOf(initialFolderId) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = if (alreadyExists) "Already in VedLink" else "Saved to VedLink",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (folders.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        folders.forEach { folder ->
                            val isSelected = selectedFolderId == folder.id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val next = if (isSelected) null else folder.id
                                    selectedFolderId = next
                                    scope.launch { onSelectFolder(next) }
                                },
                                label = { Text(folder.name, maxLines = 1) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                    Button(onClick = onDismiss) {
                        Text("Done")
                    }
                }
            }
        }
    }
}
