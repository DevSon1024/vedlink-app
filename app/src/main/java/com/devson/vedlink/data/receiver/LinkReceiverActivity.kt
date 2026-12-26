package com.devson.vedlink.data.receiver

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.devson.vedlink.data.local.entity.FolderEntity
import com.devson.vedlink.data.local.entity.LinkEntity
import com.devson.vedlink.data.local.entity.MetadataStatus
import com.devson.vedlink.data.local.entity.TagEntity
import com.devson.vedlink.data.network.LinkMetadata
import com.devson.vedlink.data.network.LinkMetadataFetcher
import com.devson.vedlink.data.network.UrlSanitizer
import com.devson.vedlink.data.repository.FolderRepository
import com.devson.vedlink.data.repository.LinkRepository
import com.devson.vedlink.data.repository.TagRepository
import com.devson.vedlink.ui.theme.VedLinkTheme
import com.devson.vedlink.ui.theme.appSurfaces
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LinkReceiverActivity : ComponentActivity() {

    @Inject
    lateinit var urlSanitizer: UrlSanitizer

    @Inject
    lateinit var metadataFetcher: LinkMetadataFetcher

    @Inject
    lateinit var linkRepository: LinkRepository

    @Inject
    lateinit var folderRepository: FolderRepository

    @Inject
    lateinit var tagRepository: TagRepository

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
                linkRepository.triggerImmediateAndWorkerFetch(newId, sanitizedUrl)
                newId
            }

            setContent {
                VedLinkTheme {
                    QuickShareSheetDialog(
                        url = sanitizedUrl,
                        initialTitle = existing?.title ?: subject,
                        alreadyExists = existing != null,
                        initialFolderId = existing?.folderId,
                        initialFavorite = existing?.isFavorite ?: false,
                        folderRepository = folderRepository,
                        tagRepository = tagRepository,
                        onFetchLivePreview = { runCatching { metadataFetcher.fetch(sanitizedUrl) }.getOrNull() },
                        onSelectFolder = { folderId ->
                            lifecycleScope.launch { linkRepository.moveToFolder(listOf(savedId), folderId) }
                        },
                        onToggleFavorite = { nextFav ->
                            lifecycleScope.launch { linkRepository.setFavorite(savedId, nextFav) }
                        },
                        onToggleTag = { tagName, attach ->
                            lifecycleScope.launch {
                                if (attach) {
                                    tagRepository.addTagToLink(savedId, tagName)
                                } else {
                                    tagRepository.getTagByName(tagName)?.let {
                                        tagRepository.removeTagFromLink(savedId, it.id)
                                    }
                                }
                            }
                        },
                        onDone = {
                            Toast.makeText(
                                this@LinkReceiverActivity,
                                if (existing != null) "Updated in VedLink" else "Saved to VedLink",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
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
private fun QuickShareSheetDialog(
    url: String,
    initialTitle: String?,
    alreadyExists: Boolean,
    initialFolderId: Long?,
    initialFavorite: Boolean,
    folderRepository: FolderRepository,
    tagRepository: TagRepository,
    onFetchLivePreview: suspend () -> LinkMetadata?,
    onSelectFolder: (Long?) -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onToggleTag: (String, Boolean) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val surfaces = MaterialTheme.appSurfaces
    val scope = rememberCoroutineScope()

    val folders by folderRepository.getAllFolders().collectAsState(initial = emptyList<FolderEntity>())
    val allTags by tagRepository.getAllTags().collectAsState(initial = emptyList<TagEntity>())

    var selectedFolderId by remember { mutableStateOf(initialFolderId) }
    var isFavorite by remember { mutableStateOf(initialFavorite) }
    var selectedTagNames by remember { mutableStateOf(emptySet<String>()) }
    var liveMeta by remember { mutableStateOf<LinkMetadata?>(null) }
    var isLoadingPreview by remember { mutableStateOf(true) }

    LaunchedEffect(url) {
        liveMeta = onFetchLivePreview()
        isLoadingPreview = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = surfaces.cardContainer,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (alreadyExists) "Already in VedLink" else "Saved to VedLink",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = {
                        isFavorite = !isFavorite
                        onToggleFavorite(isFavorite)
                    }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isLoadingPreview) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = surfaces.nestedContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(surfaces.cardContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            val img = liveMeta?.previewImageUrl ?: liveMeta?.faviconUrl
                            if (!img.isNullOrBlank()) {
                                val req = remember(img) {
                                    ImageRequest.Builder(context).data(img).size(120, 120).crossfade(false).build()
                                }
                                AsyncImage(
                                    model = req,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.Language, contentDescription = null)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = liveMeta?.title ?: initialTitle ?: url,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = liveMeta?.domain ?: url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (folders.isNotEmpty()) {
                    Text("Folder", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        folders.forEach { folder ->
                            val selected = selectedFolderId == folder.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) null else folder.id
                                    selectedFolderId = next
                                    scope.launch { onSelectFolder(next) }
                                },
                                label = { Text(folder.name, maxLines = 1) }
                            )
                        }
                    }
                }

                if (allTags.isNotEmpty()) {
                    Text("Tags", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allTags.take(10).forEach { tag ->
                            val selected = tag.name in selectedTagNames
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedTagNames = if (selected) selectedTagNames - tag.name else selectedTagNames + tag.name
                                    onToggleTag(tag.name, !selected)
                                },
                                label = { Text("#${tag.name}", maxLines = 1) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = onDone) { Text("Done") }
                }
            }
        }
    }
}
