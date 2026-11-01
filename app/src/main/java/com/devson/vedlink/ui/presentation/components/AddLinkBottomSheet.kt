package com.devson.vedlink.ui.presentation.components

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.devson.vedlink.domain.model.Folder
import com.devson.vedlink.domain.model.Link
import com.devson.vedlink.domain.model.ScrapedMetadata
import com.devson.vedlink.domain.model.capture.CaptureType
import com.devson.vedlink.domain.model.capture.RecognizedCapture
import com.devson.vedlink.domain.usecase.capture.RecognizeCaptureUseCase
import com.devson.vedlink.domain.util.LinkExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EnhancedAddLinkBottomSheet(
    recentLinks: List<Link>,
    onDismiss: () -> Unit,
    onConfirm: (String, ScrapedMetadata?) -> Unit,
    onAutoPaste: () -> Unit = {},
    onFetchPreview: suspend (String) -> ScrapedMetadata?,
    urlInputValue: String = "",
    onUrlChange: (String) -> Unit = {},
    folders: List<Folder> = emptyList(),
    onSaveLinkNote: ((
        url: String,
        noteTitle: String?,
        noteBody: String?,
        isPinned: Boolean,
        folderId: Int?,
        tags: List<String>,
        metadata: ScrapedMetadata?
    ) -> Unit)? = null,
    onSaveNote: ((
        title: String,
        content: String,
        folderId: Int?,
        tags: List<String>,
        isPinned: Boolean
    ) -> Unit)? = null,
    onSaveMultipleLinks: ((
        urls: List<String>,
        noteTitle: String?,
        noteBody: String?,
        isPinned: Boolean,
        folderId: Int?,
        tags: List<String>
    ) -> Unit)? = null,
    onCheckExistingLink: (suspend (String) -> Link?)? = null,
    onUpdateExistingLink: ((Link, String?, List<String>) -> Unit)? = null,
    onOpenExistingLink: ((Int) -> Unit)? = null,
    onCheckClipboard: (suspend (String?) -> RecognizedCapture?)? = null,
    onDismissClipboard: ((String) -> Unit)? = null
) {
    var noteTitle by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf(urlInputValue) }
    var localUrl by remember { mutableStateOf(urlInputValue) }

    val updateUrl: (String) -> Unit = {
        localUrl = it
        onUrlChange(it)
    }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var isValidUrl by remember { mutableStateOf(true) }
    var isPinned by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<Int?>(null) }
    var folderMenuExpanded by remember { mutableStateOf(false) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }
    var showRecentLinks by remember { mutableStateOf(false) }

    // Clipboard suggestion state (hash-checked to prevent spamming)
    var clipboardSuggestion by remember { mutableStateOf<RecognizedCapture?>(null) }
    var clipboardRawText by remember { mutableStateOf<String?>(null) }

    // Real-time Recognized Capture Pipeline
    val linkExtractor = remember { LinkExtractor() }
    val recognizeUseCase = remember { RecognizeCaptureUseCase(linkExtractor) }
    var recognizedCapture by remember { mutableStateOf<RecognizedCapture?>(null) }

    // Multi-URL selection
    var selectedUrls by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Duplicate detection state
    var existingLink by remember { mutableStateOf<Link?>(null) }
    var duplicateOption by remember { mutableIntStateOf(0) } // 0: Update note & tags, 1: Save separate copy

    // Setup state and scope for animation
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    // Internal Preview State
    var previewMetadata by remember { mutableStateOf<ScrapedMetadata?>(null) }
    var isPreviewLoading by remember { mutableStateOf(false) }

    // Check clipboard safely on mount
    LaunchedEffect(Unit) {
        try {
            val clipText = clipboardManager.getText()?.text
            if (!clipText.isNullOrBlank() && clipText != urlInputValue) {
                if (onCheckClipboard != null) {
                    val suggestion = onCheckClipboard(clipText)
                    if (suggestion != null) {
                        clipboardSuggestion = suggestion
                        clipboardRawText = clipText
                    }
                } else {
                    val rec = recognizeUseCase(clipText)
                    if (rec.type != CaptureType.EMPTY) {
                        clipboardSuggestion = rec
                        clipboardRawText = clipText
                    }
                }
            }
        } catch (e: Exception) {
            // Ignore clipboard errors safely
        }
    }

    // 300ms debounced live recognition from noteText and localUrl
    LaunchedEffect(noteText, localUrl, noteTitle) {
        delay(300)
        val textToScan = when {
            noteText.isNotBlank() && localUrl.isNotBlank() && !noteText.contains(localUrl) -> "$localUrl\n$noteText"
            noteText.isNotBlank() -> noteText
            else -> localUrl
        }

        val parsed = recognizeUseCase(textToScan, noteTitle.takeIf { it.isNotBlank() })
        recognizedCapture = parsed

        if (parsed.type == CaptureType.MULTIPLE_URLS) {
            // Auto-select all detected URLs initially
            selectedUrls = parsed.urls.toSet()
        }

        // Duplicate check for single URLs
        if (parsed.type == CaptureType.SINGLE_URL || parsed.type == CaptureType.TEXT_AND_URL) {
            val primary = parsed.primaryUrl
            if (primary != null && onCheckExistingLink != null) {
                existingLink = onCheckExistingLink(primary)
            } else {
                existingLink = null
            }
        } else {
            existingLink = null
        }
    }

    // Fetch preview when primary URL is resolved
    val activeUrl = recognizedCapture?.primaryUrl
    LaunchedEffect(activeUrl) {
        if (!activeUrl.isNullOrBlank() && isValidUrl(activeUrl)) {
            isPreviewLoading = true
            previewMetadata = null
            previewMetadata = withContext(Dispatchers.IO) {
                onFetchPreview(activeUrl)
            }
            isPreviewLoading = false
        } else {
            previewMetadata = null
            isPreviewLoading = false
        }
    }

    // Animation state for FAB (Plus -> Cross)
    var isLaunched by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isLaunched = true
    }

    val rotation by animateFloatAsState(
        targetValue = if (isLaunched) 45f else 0f,
        animationSpec = tween(durationMillis = 400, delayMillis = 100)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color.Transparent,
        dragHandle = null
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Main Content Surface
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                ) {
                    CustomDragHandle()

                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Quick Capture",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val subtitle = when (recognizedCapture?.type) {
                                CaptureType.PLAIN_TEXT -> "Draft standalone note with tags"
                                CaptureType.MULTIPLE_URLS -> "Batch save ${recognizedCapture?.urls?.size} detected links"
                                CaptureType.TEXT_AND_URL -> "Save link with associated thoughts"
                                else -> "Save links, notes & thoughts in real time"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Top Paste Button
                        FloatingActionButton(
                            onClick = {
                                val clipText = clipboardManager.getText()?.text
                                if (!clipText.isNullOrBlank()) {
                                    val extracted = linkExtractor.extractUrls(clipText).firstOrNull() ?: clipText
                                    val newText = if (noteText.isBlank()) {
                                        extracted
                                    } else {
                                        "$noteText\n$extracted"
                                    }
                                    noteText = newText
                                    updateUrl(extracted)
                                    onAutoPaste()
                                }
                            },
                            modifier = Modifier.size(44.dp),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = CircleShape
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Auto Paste",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // One-Tap Dismissible Clipboard Suggestion Chip (Animated)
                    AnimatedVisibility(
                        visible = clipboardSuggestion != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        clipboardSuggestion?.let { suggestion ->
                            val rawText = clipboardRawText ?: ""
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (suggestion.hasUrls) Icons.Default.Link else Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                if (noteText.isBlank()) {
                                                    noteText = rawText
                                                } else if (!noteText.contains(rawText)) {
                                                    noteText = "$noteText\n$rawText"
                                                }
                                                suggestion.primaryUrl?.let { updateUrl(it) }
                                                clipboardSuggestion = null
                                            }
                                    ) {
                                        Text(
                                            text = if (suggestion.hasUrls) "Clipboard link: ${suggestion.primaryUrl?.let { linkExtractor.extractDomain(it) } ?: "URL"}"
                                            else "Clipboard text: ${suggestion.contextText.take(24)}...",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Tap to paste into composer",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                        )
                                    }

                                    // Quick One-Tap Save Action
                                    FilledTonalButton(
                                        onClick = {
                                            clipboardSuggestion = null
                                            if (suggestion.type == CaptureType.PLAIN_TEXT) {
                                                onSaveNote?.invoke(
                                                    suggestion.sharedTitle ?: "Clipboard Note",
                                                    suggestion.contextText,
                                                    selectedFolderId,
                                                    selectedTags,
                                                    isPinned
                                                )
                                            } else if (suggestion.primaryUrl != null) {
                                                if (onSaveLinkNote != null) {
                                                    onSaveLinkNote(
                                                        suggestion.primaryUrl,
                                                        suggestion.sharedTitle,
                                                        suggestion.contextText.takeIf { it.isNotBlank() },
                                                        isPinned,
                                                        selectedFolderId,
                                                        selectedTags,
                                                        null
                                                    )
                                                } else {
                                                    onConfirm(suggestion.primaryUrl, null)
                                                }
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Save", style = MaterialTheme.typography.labelSmall)
                                    }

                                    // Dismiss button
                                    IconButton(
                                        onClick = {
                                            clipboardSuggestion = null
                                            onDismissClipboard?.invoke(rawText)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss suggestion",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Duplicate Detection Alert Banner
                    AnimatedVisibility(
                        visible = existingLink != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        existingLink?.let { existing ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Link already exists in your library",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }

                                    Text(
                                        text = existing.title ?: existing.domain ?: existing.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilterChip(
                                            selected = duplicateOption == 0,
                                            onClick = { duplicateOption = 0 },
                                            label = { Text("Update & Add Context", style = MaterialTheme.typography.labelSmall) }
                                        )

                                        FilterChip(
                                            selected = duplicateOption == 1,
                                            onClick = { duplicateOption = 1 },
                                            label = { Text("Save Copy", style = MaterialTheme.typography.labelSmall) }
                                        )

                                        if (onOpenExistingLink != null) {
                                            Spacer(modifier = Modifier.weight(1f))
                                            TextButton(
                                                onClick = {
                                                    onDismiss()
                                                    onOpenExistingLink(existing.id)
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp)
                                            ) {
                                                Text("Open", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Note Composer Surface (Title + Multi-line Input)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            // 1. Note Title Field (Optional, bold titleLarge borderless)
                            TextField(
                                value = noteTitle,
                                onValueChange = { noteTitle = it },
                                placeholder = {
                                    Text(
                                        text = if (recognizedCapture?.type == CaptureType.PLAIN_TEXT) "Note Title (Optional)..." else "Title or context headline (optional)...",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                    )
                                },
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            // 2. Note & Link Input Field (Multi-line borderless)
                            TextField(
                                value = noteText,
                                onValueChange = {
                                    noteText = it
                                    updateUrl(it)
                                    isValidUrl = true
                                },
                                placeholder = {
                                    Text(
                                        text = "Paste URLs, write notes, or capture thoughts with links...",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        )
                                    )
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth(),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    disabledContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                        }
                    }

                    // Validation Error Text
                    AnimatedVisibility(visible = !isValidUrl) {
                        Text(
                            text = "Please enter valid text or URL to capture",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                        )
                    }

                    // Multi-URL Batch Selection Panel
                    AnimatedVisibility(
                        visible = recognizedCapture?.type == CaptureType.MULTIPLE_URLS,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        recognizedCapture?.let { cap ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Detected URLs (${cap.urls.size})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        TextButton(
                                            onClick = {
                                                selectedUrls = if (selectedUrls.size == cap.urls.size) emptySet() else cap.urls.toSet()
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Text(if (selectedUrls.size == cap.urls.size) "Deselect All" else "Select All")
                                        }
                                    }

                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 140.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(cap.urls) { u ->
                                            val isChecked = selectedUrls.contains(u)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        selectedUrls = if (isChecked) selectedUrls - u else selectedUrls + u
                                                    }
                                                    .padding(vertical = 4.dp, horizontal = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        selectedUrls = if (checked) selectedUrls + u else selectedUrls - u
                                                    },
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = u,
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
                            }
                        }
                    }

                    // Live Detected Link Pill (For single URLs)
                    AnimatedVisibility(
                        visible = recognizedCapture?.primaryUrl != null && recognizedCapture?.type != CaptureType.MULTIPLE_URLS,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        recognizedCapture?.primaryUrl?.let { url ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(32.dp),
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "URL Detected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = linkExtractor.extractDomain(url),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "Normalized",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    // Pin toggle button
                                    FilterChip(
                                        selected = isPinned,
                                        onClick = { isPinned = !isPinned },
                                        label = {
                                            Text(
                                                text = if (isPinned) "Pinned" else "Pin",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = "Pin Note",
                                                modifier = Modifier.size(14.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Folder & Tag Selector Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Folder Dropdown Button
                        Box {
                            val selectedFolderName = folders.find { it.id == selectedFolderId }?.name ?: "No Folder"
                            AssistChip(
                                onClick = { folderMenuExpanded = true },
                                label = {
                                    Text(
                                        text = selectedFolderName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (selectedFolderId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (selectedFolderId != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )

                            DropdownMenu(
                                expanded = folderMenuExpanded,
                                onDismissRequest = { folderMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("None (No Folder)") },
                                    onClick = {
                                        selectedFolderId = null
                                        folderMenuExpanded = false
                                    }
                                )
                                folders.forEach { folder ->
                                    DropdownMenuItem(
                                        text = { Text(folder.name) },
                                        onClick = {
                                            selectedFolderId = folder.id
                                            folderMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Add Tag Button
                        AssistChip(
                            onClick = { showAddTagDialog = true },
                            label = { Text("Add Tag") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    }

                    // Display Selected Tags (if any)
                    if (selectedTags.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedTags.forEach { tag ->
                                InputChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { selectedTags = selectedTags - tag },
                                            modifier = Modifier.size(16.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove tag",
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Preview Area (Skeleton or Card)
                    AnimatedVisibility(
                        visible = isPreviewLoading,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        LinkPreviewSkeleton(modifier = Modifier.padding(bottom = 12.dp))
                    }

                    val currentMetadata = previewMetadata
                    AnimatedVisibility(
                        visible = !isPreviewLoading && currentMetadata != null && (!currentMetadata.title.isNullOrBlank() || !currentMetadata.imageUrl.isNullOrBlank()),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        currentMetadata?.let {
                            LinkPreviewCard(metadata = it, modifier = Modifier.padding(bottom = 12.dp))
                        }
                    }

                    // Save Button (Polished dynamic actions based on recognized input)
                    val captureType = recognizedCapture?.type
                    val isMultiple = captureType == CaptureType.MULTIPLE_URLS
                    val isNoteOnly = captureType == CaptureType.PLAIN_TEXT

                    Button(
                        onClick = {
                            when {
                                isMultiple -> {
                                    val urlsList = selectedUrls.toList()
                                    if (urlsList.isNotEmpty()) {
                                        onSaveMultipleLinks?.invoke(
                                            urlsList,
                                            noteTitle.trim().takeIf { it.isNotBlank() },
                                            noteText.trim().takeIf { it.isNotBlank() },
                                            isPinned,
                                            selectedFolderId,
                                            selectedTags
                                        )
                                    }
                                }
                                isNoteOnly -> {
                                    val contentToSave = noteText.trim()
                                    if (contentToSave.isNotBlank()) {
                                        val titleToSave = noteTitle.trim().ifBlank {
                                            contentToSave.lines().firstOrNull()?.take(40)?.trim() ?: "Quick Note"
                                        }
                                        onSaveNote?.invoke(
                                            titleToSave,
                                            contentToSave,
                                            selectedFolderId,
                                            selectedTags,
                                            isPinned
                                        )
                                    }
                                }
                                captureType == CaptureType.TEXT_AND_URL -> {
                                    val contentToSave = noteText.trim().ifBlank { localUrl.trim() }
                                    if (contentToSave.isNotBlank()) {
                                        val titleToSave = noteTitle.trim().ifBlank {
                                            recognizedCapture?.sharedTitle ?: contentToSave.lines().firstOrNull()?.take(40)?.trim() ?: "Note"
                                        }
                                        onSaveNote?.invoke(
                                            titleToSave,
                                            contentToSave,
                                            selectedFolderId,
                                            selectedTags,
                                            isPinned
                                        )
                                    }
                                }
                                else -> {
                                    // Single Pure URL
                                    val candidateUrl = recognizedCapture?.primaryUrl
                                        ?: (if (isValidUrl(noteText.trim())) noteText.trim() else null)
                                        ?: (if (isValidUrl(localUrl.trim())) localUrl.trim() else null)

                                    if (candidateUrl != null && isValidUrl(candidateUrl)) {
                                        if (existingLink != null && duplicateOption == 0) {
                                            onUpdateExistingLink?.invoke(
                                                existingLink!!,
                                                null,
                                                selectedTags
                                            )
                                        } else {
                                            val titleToSave = noteTitle.trim().takeIf { it.isNotBlank() }
                                            if (onSaveLinkNote != null) {
                                                onSaveLinkNote(
                                                    candidateUrl,
                                                    titleToSave,
                                                    null,
                                                    isPinned,
                                                    selectedFolderId,
                                                    selectedTags,
                                                    previewMetadata
                                                )
                                            } else {
                                                onConfirm(candidateUrl, previewMetadata)
                                            }
                                        }
                                    } else {
                                        isValidUrl = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        enabled = (isMultiple && selectedUrls.isNotEmpty()) ||
                                (isNoteOnly && noteText.isNotBlank()) ||
                                (captureType == CaptureType.TEXT_AND_URL && (noteText.isNotBlank() || localUrl.isNotBlank())) ||
                                (!isMultiple && !isNoteOnly && (noteText.isNotBlank() || localUrl.isNotBlank() || recognizedCapture?.primaryUrl != null)),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        val iconVector = when {
                            isMultiple -> Icons.Default.Bookmarks
                            isNoteOnly || captureType == CaptureType.TEXT_AND_URL -> Icons.Default.NoteAdd
                            else -> Icons.Default.BookmarkAdded
                        }
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val buttonText = when {
                            isMultiple -> "Save Selected (${selectedUrls.size})"
                            isNoteOnly || captureType == CaptureType.TEXT_AND_URL -> "Save Note"
                            existingLink != null && duplicateOption == 0 -> "Update Link Context"
                            else -> "Save Link"
                        }
                        Text(
                            text = buttonText,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    // Recent Links
                    if (recentLinks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent ${recentLinks.size} Links",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            TextButton(
                                onClick = { showRecentLinks = !showRecentLinks }
                            ) {
                                Text(if (showRecentLinks) "Hide" else "Show")
                            }
                        }

                        AnimatedVisibility(visible = showRecentLinks) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(recentLinks.take(10)) { link ->
                                    RecentLinkItem(link = link)
                                }
                            }
                        }
                    }
                }
            }

            // Close FAB - Animates from Add (Plus) to Close (X)
            FloatingActionButton(
                onClick = {
                    previewMetadata = null
                    scope.launch { sheetState.hide() }.invokeOnCompletion {
                        if (!sheetState.isVisible) {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(64.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 8.dp,
                    pressedElevation = 12.dp
                ),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Close",
                    modifier = Modifier
                        .size(32.dp)
                        .rotate(rotation)
                )
            }
        }
    }

    // Add Tag Dialog
    if (showAddTagDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddTagDialog = false
                newTagName = ""
            },
            title = { Text("Add Tag") },
            text = {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text("Tag name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newTagName.trim()
                        if (trimmed.isNotBlank() && !selectedTags.contains(trimmed)) {
                            selectedTags = selectedTags + trimmed
                        }
                        showAddTagDialog = false
                        newTagName = ""
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddTagDialog = false
                        newTagName = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun CustomDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp),
            shape = RoundedCornerShape(2.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ) {}
    }
}

@Composable
fun RecentLinkItem(link: Link) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = link.title ?: "No Title",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = link.domain ?: "Unknown",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = formatTimeAgo(link.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatTimeAgo(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000 -> "now"
        diff < 3_600_000 -> "${diff / 60_000}m"
        diff < 86_400_000 -> "${diff / 3_600_000}h"
        else -> "${diff / 86_400_000}d"
    }
}

private fun isValidUrl(url: String): Boolean {
    if (url.isBlank()) return false
    return try {
        val patternMatches = try {
            android.util.Patterns.WEB_URL.matcher(url).matches()
        } catch (e: Exception) {
            url.matches(Regex("""https?://[a-zA-Z0-9.\-]+(?::\d+)?(?:[/?#][^\s]*)?"""))
        }
        patternMatches || url.startsWith("http://") || url.startsWith("https://")
    } catch (e: Exception) {
        false
    }
}

@Composable
fun LinkPreviewCard(
    metadata: ScrapedMetadata,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            if (!metadata.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = metadata.imageUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .width(100.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!metadata.faviconUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = metadata.faviconUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = metadata.websiteName ?: extractDomain(metadata.imageUrl ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = metadata.title ?: "No Title",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metadata.description ?: "No description available",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun extractDomain(url: String): String {
    return try {
        val uri = java.net.URI(url)
        uri.host?.removePrefix("www.") ?: url
    } catch (e: Exception) {
        url
    }
}

@Composable
fun LinkPreviewSkeleton(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "shimmer")
    val shimmerTranslate by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        start = Offset(shimmerTranslate - 200f, shimmerTranslate - 200f),
        end = Offset(shimmerTranslate, shimmerTranslate)
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(100.dp)
                    .fillMaxHeight()
                    .background(shimmerBrush)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(14.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(shimmerBrush)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(10.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(shimmerBrush)
                )
            }
        }
    }
}