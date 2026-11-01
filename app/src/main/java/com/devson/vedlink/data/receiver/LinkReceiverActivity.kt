package com.devson.vedlink.data.receiver

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import com.devson.vedlink.data.network.scraper.MetadataPipeline
import com.devson.vedlink.data.preferences.ThemePreferences
import com.devson.vedlink.domain.model.Folder
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.SaveStatus
import com.devson.vedlink.domain.model.ScrapedMetadata
import com.devson.vedlink.domain.model.capture.CaptureType
import com.devson.vedlink.domain.model.capture.RecognizedCapture
import com.devson.vedlink.domain.repository.FolderRepository
import com.devson.vedlink.domain.usecase.CreateNoteUseCase
import com.devson.vedlink.domain.usecase.SaveLinkUseCase
import com.devson.vedlink.domain.usecase.capture.RecognizeCaptureUseCase
import com.devson.vedlink.domain.usecase.capture.SaveMultipleLinksUseCase
import com.devson.vedlink.ui.theme.AppThemePalette
import com.devson.vedlink.ui.theme.VedLinkTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class LinkReceiverActivity : ComponentActivity() {

    @Inject
    lateinit var recognizeCaptureUseCase: RecognizeCaptureUseCase

    @Inject
    lateinit var saveLinkUseCase: SaveLinkUseCase

    @Inject
    lateinit var saveMultipleLinksUseCase: SaveMultipleLinksUseCase

    @Inject
    lateinit var createNoteUseCase: CreateNoteUseCase

    @Inject
    lateinit var folderRepository: FolderRepository

    @Inject
    lateinit var themePreferences: ThemePreferences

    @Inject
    lateinit var metadataPipeline: MetadataPipeline

    private var isProcessed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawableResource(android.R.color.transparent)

        val capture = parseSharedIntent(intent)

        setContent {
            val themeMode by themePreferences.themeMode.collectAsState(initial = 0)
            val colorSchemePref by themePreferences.colorScheme.collectAsState(initial = 0)
            val dynamicColor by themePreferences.dynamicColor.collectAsState(initial = false)
            val allFolders by folderRepository.getAllFolders().collectAsState(initial = emptyList())

            val forceDark = when (themeMode) {
                1 -> false
                2 -> true
                else -> null
            }

            val palette = AppThemePalette.entries.getOrElse(colorSchemePref) {
                AppThemePalette.CINEMATIC
            }

            VedLinkTheme(
                forceDark = forceDark,
                dynamicColor = dynamicColor,
                palette = palette,
                isNavBarTransparent = true
            ) {
                UnifiedShareCaptureOverlay(
                    capture = capture,
                    folders = allFolders,
                    onDismiss = { finish() },
                    onSaveSingleLink = { url, noteBody, isPinned, folderId, allowDuplicate, updateExisting ->
                        handleSaveSingleLink(url, noteBody, isPinned, folderId, allowDuplicate, updateExisting)
                    },
                    onSaveNote = { title, content, isPinned, folderId ->
                        handleSaveNote(title, content, isPinned, folderId)
                    },
                    onSaveMultiple = { urls, noteBody, isPinned, folderId, allowDuplicate ->
                        handleSaveMultipleLinks(urls, noteBody, isPinned, folderId, allowDuplicate)
                    },
                    onCheckExisting = { url ->
                        saveLinkUseCase.checkExistingLink(url)
                    },
                    onFetchMetadata = { url ->
                        try {
                            metadataPipeline.resolveMetadata(url)
                        } catch (e: Exception) {
                            null
                        }
                    }
                )
            }
        }
    }

    private fun parseSharedIntent(intent: Intent?): RecognizedCapture {
        if (intent == null) {
            return RecognizedCapture(rawInput = "", type = CaptureType.EMPTY)
        }

        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
            return RecognizedCapture(rawInput = "", type = CaptureType.EMPTY)
        }

        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            ?: intent.getStringExtra(Intent.EXTRA_TITLE)

        val textParts = mutableListOf<String>()
        val mediaUris = mutableListOf<String>()

        // 1. Process single-send extras
        intent.getStringExtra(Intent.EXTRA_TEXT)?.let { textParts.add(it) }
        if (textParts.isEmpty()) {
            intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { textParts.add(it.toString()) }
        }

        // 2. Process multiple-send extras
        intent.getStringArrayListExtra(Intent.EXTRA_TEXT)?.let { textParts.addAll(it) }
        intent.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT)?.forEach { textParts.add(it.toString()) }

        // 3. Process stream URIs
        @Suppress("DEPRECATION")
        val singleStream = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        }
        singleStream?.let { mediaUris.add(it.toString()) }

        @Suppress("DEPRECATION")
        val streamList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        }
        streamList?.forEach { uri -> uri?.let { mediaUris.add(it.toString()) } }

        // 4. Inspect ClipData fallback
        val clipData = intent.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                val item = clipData.getItemAt(i)
                item.text?.let { textParts.add(it.toString()) }
                item.uri?.let { mediaUris.add(it.toString()) }
            }
        }

        val combinedRawText = textParts.distinct().joinToString("\n\n").trim()
        return recognizeCaptureUseCase(
            rawText = combinedRawText,
            sharedTitle = subject,
            mediaUris = mediaUris.distinct()
        )
    }

    private fun handleSaveSingleLink(
        url: String,
        noteBody: String?,
        isPinned: Boolean,
        folderId: Int?,
        allowDuplicate: Boolean,
        updateExisting: Boolean
    ) {
        if (isProcessed) return
        isProcessed = true

        lifecycleScope.launch {
            try {
                val result = saveLinkUseCase(
                    url = url,
                    noteBodyMarkdown = noteBody,
                    isPinned = isPinned,
                    folderId = folderId,
                    allowDuplicate = allowDuplicate,
                    updateExistingIfDuplicate = updateExisting
                )
                result.onSuccess { saveResult ->
                    val msg = when (saveResult.status) {
                        SaveStatus.NEWLY_SAVED -> "Link saved successfully"
                        SaveStatus.UPDATED_EXISTING -> "Existing link updated with note"
                        SaveStatus.ALREADY_EXISTS -> "Link already exists in library"
                    }
                    Toast.makeText(this@LinkReceiverActivity, msg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this@LinkReceiverActivity, "Save failed: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@LinkReceiverActivity, "Error saving link: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                finish()
            }
        }
    }

    private fun handleSaveNote(
        title: String,
        content: String,
        isPinned: Boolean,
        folderId: Int?
    ) {
        if (isProcessed) return
        isProcessed = true

        lifecycleScope.launch {
            try {
                val result = createNoteUseCase(
                    title = title,
                    content = content,
                    folderId = folderId,
                    isPinned = isPinned
                )
                result.onSuccess {
                    Toast.makeText(this@LinkReceiverActivity, "Note saved successfully", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this@LinkReceiverActivity, "Save failed: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@LinkReceiverActivity, "Error saving note: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                finish()
            }
        }
    }

    private fun handleSaveMultipleLinks(
        urls: List<String>,
        noteBody: String?,
        isPinned: Boolean,
        folderId: Int?,
        allowDuplicate: Boolean
    ) {
        if (isProcessed) return
        isProcessed = true

        lifecycleScope.launch {
            try {
                val batchResult = saveMultipleLinksUseCase(
                    urls = urls,
                    folderId = folderId,
                    noteContext = noteBody,
                    isPinned = isPinned,
                    allowDuplicates = allowDuplicate
                )
                val msg = buildString {
                    append("${batchResult.savedCount} saved")
                    if (batchResult.alreadyExistingCount > 0) {
                        append(", ${batchResult.alreadyExistingCount} duplicates")
                    }
                    if (batchResult.errorCount > 0) {
                        append(", ${batchResult.errorCount} failed")
                    }
                }
                Toast.makeText(this@LinkReceiverActivity, msg, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@LinkReceiverActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                finish()
            }
        }
    }
}

@Composable
private fun UnifiedShareCaptureOverlay(
    capture: RecognizedCapture,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onSaveSingleLink: (url: String, noteBody: String?, isPinned: Boolean, folderId: Int?, allowDuplicate: Boolean, updateExisting: Boolean) -> Unit,
    onSaveNote: (title: String, content: String, isPinned: Boolean, folderId: Int?) -> Unit,
    onSaveMultiple: (urls: List<String>, noteBody: String?, isPinned: Boolean, folderId: Int?, allowDuplicate: Boolean) -> Unit,
    onCheckExisting: suspend (String) -> Link?,
    onFetchMetadata: suspend (String) -> ScrapedMetadata?
) {
    BackHandler { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* Consume clicks */ }
                .shadow(16.dp, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        ) {
            when (capture.type) {
                CaptureType.PLAIN_TEXT -> {
                    SharePlainTextContent(
                        capture = capture,
                        folders = folders,
                        onDismiss = onDismiss,
                        onSave = onSaveNote
                    )
                }
                CaptureType.MULTIPLE_URLS -> {
                    ShareMultipleUrlsContent(
                        capture = capture,
                        folders = folders,
                        onDismiss = onDismiss,
                        onSave = onSaveMultiple
                    )
                }
                CaptureType.EMPTY -> {
                    ShareEmptyContent(onDismiss = onDismiss)
                }
                else -> {
                    // Single URL or Text + URL
                    val targetUrl = capture.primaryUrl ?: capture.urls.firstOrNull() ?: ""
                    ShareSingleUrlContent(
                        url = targetUrl,
                        initialNote = capture.contextText,
                        folders = folders,
                        onDismiss = onDismiss,
                        onSave = onSaveSingleLink,
                        onCheckExisting = onCheckExisting,
                        onFetchMetadata = onFetchMetadata
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareSingleUrlContent(
    url: String,
    initialNote: String,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onSave: (url: String, noteBody: String?, isPinned: Boolean, folderId: Int?, allowDuplicate: Boolean, updateExisting: Boolean) -> Unit,
    onCheckExisting: suspend (String) -> Link?,
    onFetchMetadata: suspend (String) -> ScrapedMetadata?
) {
    var noteBody by remember { mutableStateOf(initialNote) }
    var isPinned by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<Int?>(null) }
    var metadata by remember { mutableStateOf<ScrapedMetadata?>(null) }
    var isMetadataLoading by remember { mutableStateOf(true) }
    var existingLink by remember { mutableStateOf<Link?>(null) }
    var duplicateOption by remember { mutableStateOf(0) } // 0: Update/append, 1: Save separate copy

    val domain = remember(url) {
        try {
            Uri.parse(url).host?.removePrefix("www.") ?: url
        } catch (e: Exception) {
            url
        }
    }

    LaunchedEffect(url) {
        isMetadataLoading = true
        metadata = onFetchMetadata(url)
        isMetadataLoading = false
        existingLink = onCheckExisting(url)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = domain,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (initialNote.isNotBlank()) "Link with context" else "Quick capture",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { isPinned = !isPinned },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = "Pin Link",
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Duplicate Banner
        existingLink?.let { existing ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Link already exists in your library",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = duplicateOption == 0,
                            onClick = { duplicateOption = 0 },
                            label = { Text("Update & Append Note", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = duplicateOption == 1,
                            onClick = { duplicateOption = 1 },
                            label = { Text("Save Copy", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // Live Preview Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (metadata?.imageUrl != null) {
                    AsyncImage(
                        model = metadata?.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else if (isMetadataLoading) {
                    Box(
                        modifier = Modifier.size(46.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = metadata?.title ?: url,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metadata?.description ?: url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Note Input Field
        OutlinedTextField(
            value = noteBody,
            onValueChange = { noteBody = it },
            placeholder = {
                Text(
                    "Add note or context...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp, max = 130.dp),
            maxLines = 3,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Folder Chips
        if (folders.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedFolderId == null,
                    onClick = { selectedFolderId = null },
                    label = { Text("No Folder", style = MaterialTheme.typography.labelSmall) },
                    shape = RoundedCornerShape(12.dp)
                )

                folders.forEach { folder ->
                    FilterChip(
                        selected = selectedFolderId == folder.id,
                        onClick = { selectedFolderId = folder.id },
                        label = { Text(folder.name, style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = if (selectedFolderId == folder.id) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        // Bottom Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(0.4f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Dismiss")
            }

            Button(
                onClick = {
                    val allowDup = existingLink != null && duplicateOption == 1
                    val updateEx = existingLink != null && duplicateOption == 0
                    onSave(
                        url,
                        noteBody.takeIf { it.isNotBlank() },
                        isPinned,
                        selectedFolderId,
                        allowDup,
                        updateEx
                    )
                },
                modifier = Modifier.weight(0.6f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (existingLink != null && duplicateOption == 0) "Update Link" else "Save Link",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SharePlainTextContent(
    capture: RecognizedCapture,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, isPinned: Boolean, folderId: Int?) -> Unit
) {
    var title by remember { mutableStateOf(capture.sharedTitle ?: "") }
    var content by remember { mutableStateOf(capture.contextText) }
    var isPinned by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = "Create Standalone Note",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Shared text content",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { isPinned = !isPinned },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = "Pin Note",
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Title Input
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            placeholder = { Text("Note Title (Optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Content Input
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            placeholder = { Text("Note content...") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 90.dp, max = 160.dp),
            maxLines = 5,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Folder Chips
        if (folders.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedFolderId == null,
                    onClick = { selectedFolderId = null },
                    label = { Text("No Folder", style = MaterialTheme.typography.labelSmall) },
                    shape = RoundedCornerShape(12.dp)
                )

                folders.forEach { folder ->
                    FilterChip(
                        selected = selectedFolderId == folder.id,
                        onClick = { selectedFolderId = folder.id },
                        label = { Text(folder.name, style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = if (selectedFolderId == folder.id) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        // Bottom Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(0.4f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Dismiss")
            }

            Button(
                onClick = {
                    val finalTitle = title.trim().ifBlank {
                        content.lines().firstOrNull()?.take(40)?.trim() ?: "Quick Note"
                    }
                    onSave(finalTitle, content.trim(), isPinned, selectedFolderId)
                },
                modifier = Modifier.weight(0.6f),
                shape = RoundedCornerShape(14.dp),
                enabled = content.isNotBlank()
            ) {
                Icon(
                    imageVector = Icons.Default.NoteAdd,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Note", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ShareMultipleUrlsContent(
    capture: RecognizedCapture,
    folders: List<Folder>,
    onDismiss: () -> Unit,
    onSave: (urls: List<String>, noteBody: String?, isPinned: Boolean, folderId: Int?, allowDuplicate: Boolean) -> Unit
) {
    var selectedUrls by remember { mutableStateOf(capture.urls.toSet()) }
    var noteBody by remember { mutableStateOf(capture.contextText) }
    var isPinned by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column {
                    Text(
                        text = "Multiple Links Detected (${capture.urls.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${selectedUrls.size} of ${capture.urls.size} selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Toggle All Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Detected URLs",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            TextButton(
                onClick = {
                    selectedUrls = if (selectedUrls.size == capture.urls.size) {
                        emptySet()
                    } else {
                        capture.urls.toSet()
                    }
                }
            ) {
                Text(if (selectedUrls.size == capture.urls.size) "Deselect All" else "Select All")
            }
        }

        // URL Checkbox List
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(capture.urls) { url ->
                val isSelected = selectedUrls.contains(url)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedUrls = if (isSelected) selectedUrls - url else selectedUrls + url
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { checked ->
                                selectedUrls = if (checked) selectedUrls + url else selectedUrls - url
                            },
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Note context field (if any remaining text or user wants to add)
        OutlinedTextField(
            value = noteBody,
            onValueChange = { noteBody = it },
            placeholder = { Text("Shared context / note for these links...") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp, max = 100.dp),
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Bottom Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(0.4f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Dismiss")
            }

            Button(
                onClick = {
                    onSave(
                        selectedUrls.toList(),
                        noteBody.takeIf { it.isNotBlank() },
                        isPinned,
                        selectedFolderId,
                        false
                    )
                },
                modifier = Modifier.weight(0.6f),
                shape = RoundedCornerShape(14.dp),
                enabled = selectedUrls.isNotEmpty()
            ) {
                Icon(
                    imageVector = Icons.Default.BookmarkAdded,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Selected (${selectedUrls.size})", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ShareEmptyContent(onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = "No content detected in shared intent",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Button(
            onClick = onDismiss,
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Close")
        }
    }
}