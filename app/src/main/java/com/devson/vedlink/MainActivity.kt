package com.devson.vedlink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.devson.vedlink.data.preferences.ThemePreferences
import com.devson.vedlink.data.network.scraper.MetadataPipeline
import android.content.ClipboardManager
import android.content.Context
import com.devson.vedlink.domain.repository.FolderRepository
import com.devson.vedlink.domain.repository.LinkRepository
import com.devson.vedlink.domain.usecase.SaveLinkUseCase
import com.devson.vedlink.domain.usecase.AddSearchTopicUseCase
import com.devson.vedlink.domain.util.LinkExtractor
import com.devson.vedlink.ui.presentation.components.EnhancedAddLinkBottomSheet
import com.devson.vedlink.ui.presentation.components.ExpandableMultiFab
import com.devson.vedlink.ui.presentation.components.CapsuleNavigationBar
import com.devson.vedlink.ui.presentation.components.CapsuleSelectionBar
import com.devson.vedlink.ui.presentation.components.SelectionBottomBarConfig
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.devson.vedlink.ui.presentation.navigation.NavGraph
import com.devson.vedlink.ui.presentation.navigation.Screen
import com.devson.vedlink.ui.theme.VedLinkTheme
import com.devson.vedlink.ui.theme.AppThemePalette
import android.content.Intent
import com.devson.vedlink.domain.model.SaveStatus
import com.devson.vedlink.domain.usecase.CreateNoteUseCase
import com.devson.vedlink.domain.usecase.capture.ClassifyInputUseCase
import com.devson.vedlink.domain.usecase.capture.InputClassification
import com.devson.vedlink.domain.usecase.capture.SaveMultipleLinksUseCase
import com.devson.vedlink.domain.usecase.capture.CheckClipboardCaptureUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape

data class NavigationItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_NAVIGATE_LINK_ID = "com.devson.vedlink.EXTRA_NAVIGATE_LINK_ID"
        const val EXTRA_NAVIGATE_NOTE_ID = "com.devson.vedlink.EXTRA_NAVIGATE_NOTE_ID"
    }

    @Inject
    lateinit var themePreferences: ThemePreferences

    @Inject
    lateinit var linkRepository: LinkRepository

    @Inject
    lateinit var folderRepository: FolderRepository

    @Inject
    lateinit var saveLinkUseCase: SaveLinkUseCase

    @Inject
    lateinit var createNoteUseCase: CreateNoteUseCase

    @Inject
    lateinit var saveMultipleLinksUseCase: SaveMultipleLinksUseCase

    @Inject
    lateinit var checkClipboardCaptureUseCase: CheckClipboardCaptureUseCase

    @Inject
    lateinit var classifyInputUseCase: ClassifyInputUseCase

    @Inject
    lateinit var metadataPipeline: MetadataPipeline

    @Inject
    lateinit var addSearchTopicUseCase: AddSearchTopicUseCase

    private val currentIntentState = mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        currentIntentState.value = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentIntentState.value = intent

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            // Collect all theme preferences
            val themeMode by themePreferences.themeMode.collectAsState(initial = 0)
            val colorSchemePref by themePreferences.colorScheme.collectAsState(initial = 0)
            val dynamicColor by themePreferences.dynamicColor.collectAsState(initial = false)
            val isNavBarTransparent by themePreferences.navBarTransparent.collectAsState(initial = false)
            val isLiquidGlassEnabled by themePreferences.liquidGlassEnabled.collectAsState(initial = true)

            val forceDark = when (themeMode) {
                1 -> false
                2 -> true
                else -> null
            }
            
            val palette = AppThemePalette.entries.getOrElse(colorSchemePref) {
                AppThemePalette.BLUE
            }

            VedLinkTheme(
                forceDark = forceDark,
                dynamicColor = dynamicColor,
                palette = palette,
                isNavBarTransparent = isNavBarTransparent
            ) {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }
                var showAddDialog by remember { mutableStateOf(false) }
                var prefillAddUrl by remember { mutableStateOf<String?>(null) }
                var showAddTopicDialog by remember { mutableStateOf(false) }
                var onNewFolderClickAction by remember { mutableStateOf<(() -> Unit)?>(null) }
                var noteIdToEdit by remember { mutableStateOf<Long?>(null) }

                val pagerState = rememberPagerState(pageCount = { 4 })
                var scrollJob by remember { mutableStateOf<Job?>(null) }
                val activeIntent by currentIntentState

                LaunchedEffect(activeIntent) {
                    val current = activeIntent ?: return@LaunchedEffect

                    // 1. Direct link details navigation extra
                    val targetLinkId = current.getIntExtra(EXTRA_NAVIGATE_LINK_ID, -1)
                    if (targetLinkId > 0) {
                        current.removeExtra(EXTRA_NAVIGATE_LINK_ID)
                        navController.navigate(Screen.LinkDetails.createRoute(targetLinkId))
                        return@LaunchedEffect
                    }

                    // 2. Direct note editor navigation extra
                    val targetNoteId = current.getLongExtra(EXTRA_NAVIGATE_NOTE_ID, -1L)
                    if (targetNoteId > 0) {
                        current.removeExtra(EXTRA_NAVIGATE_NOTE_ID)
                        scrollJob?.cancel()
                        scrollJob = scope.launch {
                            pagerState.scrollToPage(2) // Notes tab
                        }
                        noteIdToEdit = targetNoteId
                        return@LaunchedEffect
                    }

                    val action = current.action
                    when (action) {
                        Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE -> {
                            val text = current.getStringExtra(Intent.EXTRA_TEXT)
                                ?: current.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                            val subject = current.getStringExtra(Intent.EXTRA_SUBJECT)
                                ?: current.getStringExtra(Intent.EXTRA_TITLE)

                            val classification = classifyInputUseCase(
                                rawText = text ?: "",
                                subject = subject
                            )
                            when (classification) {
                                is InputClassification.PureUrl -> {
                                    scope.launch {
                                        val res = saveLinkUseCase(
                                            url = classification.url,
                                            title = classification.automatedTitle,
                                            checkDuplicate = true
                                        )
                                        res.onSuccess { saveResult ->
                                            val msg = if (saveResult.status == SaveStatus.ALREADY_EXISTS) {
                                                "Link already exists in library"
                                            } else {
                                                "Link saved Successfully"
                                            }
                                            snackbarHostState.showSnackbar(msg)
                                            navController.navigate(Screen.LinkDetails.createRoute(saveResult.linkId.toInt()))
                                        }.onFailure { err ->
                                            snackbarHostState.showSnackbar("Failed to save link: ${err.message ?: "Invalid URL"}")
                                        }
                                    }
                                }
                                is InputClassification.UrlWithText -> {
                                    scope.launch {
                                        val noteRes = createNoteUseCase(
                                            title = classification.suggestedTitle ?: "",
                                            content = classification.fullContent
                                        )
                                        try {
                                            saveLinkUseCase(
                                                url = classification.url,
                                                noteBodyMarkdown = classification.fullContent,
                                                checkDuplicate = true
                                            )
                                        } catch (ignored: Exception) {}

                                        noteRes.onSuccess { createdNote ->
                                            snackbarHostState.showSnackbar("Note saved successfully")
                                            pagerState.scrollToPage(2)
                                            noteIdToEdit = createdNote.id
                                        }.onFailure { err ->
                                            snackbarHostState.showSnackbar("Failed to save note: ${err.message}")
                                        }
                                    }
                                }
                                is InputClassification.PlainText -> {
                                    scope.launch {
                                        val noteRes = createNoteUseCase(
                                            title = classification.suggestedTitle ?: "",
                                            content = classification.content
                                        )
                                        noteRes.onSuccess { createdNote ->
                                            snackbarHostState.showSnackbar("Note saved successfully")
                                            pagerState.scrollToPage(2)
                                            noteIdToEdit = createdNote.id
                                        }.onFailure { err ->
                                            snackbarHostState.showSnackbar("Failed to save note: ${err.message}")
                                        }
                                    }
                                }
                                is InputClassification.MultipleUrls -> {
                                    scope.launch {
                                        val batchRes = saveMultipleLinksUseCase(
                                            urls = classification.urls,
                                            noteContext = classification.remainingText.takeIf { it.isNotBlank() }
                                        )
                                        snackbarHostState.showSnackbar("${batchRes.savedCount} link(s) saved")
                                        pagerState.scrollToPage(1)
                                    }
                                }
                                is InputClassification.Empty -> {}
                            }
                        }
                        com.devson.vedlink.ui.widget.QuickCaptureWidgetProvider.ACTION_QUICK_SAVE_LINK -> {
                            prefillAddUrl = null
                            showAddDialog = true
                        }
                        com.devson.vedlink.ui.widget.QuickCaptureWidgetProvider.ACTION_QUICK_CREATE_NOTE -> {
                            scrollJob?.cancel()
                            scrollJob = scope.launch {
                                pagerState.scrollToPage(2) // Notes tab
                            }
                        }
                        com.devson.vedlink.ui.widget.QuickCaptureWidgetProvider.ACTION_QUICK_CLIPBOARD_CAPTURE -> {
                            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
                            if (!clipText.isNullOrBlank()) {
                                val classification = classifyInputUseCase(clipText)
                                when (classification) {
                                    is InputClassification.PureUrl -> {
                                        scope.launch {
                                            val res = saveLinkUseCase(classification.url, checkDuplicate = true)
                                            res.onSuccess { saveResult ->
                                                val msg = if (saveResult.status == SaveStatus.ALREADY_EXISTS) {
                                                    "Link already exists in library"
                                                } else {
                                                    "Link saved Successfully"
                                                }
                                                snackbarHostState.showSnackbar(msg)
                                                navController.navigate(Screen.LinkDetails.createRoute(saveResult.linkId.toInt()))
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar("Failed to save link: ${err.message}")
                                            }
                                        }
                                    }
                                    is InputClassification.UrlWithText -> {
                                        scope.launch {
                                            val noteRes = createNoteUseCase(
                                                title = classification.suggestedTitle ?: "",
                                                content = classification.fullContent
                                            )
                                            try {
                                                saveLinkUseCase(
                                                    url = classification.url,
                                                    noteBodyMarkdown = classification.fullContent,
                                                    checkDuplicate = true
                                                )
                                            } catch (ignored: Exception) {}

                                            noteRes.onSuccess { createdNote ->
                                                snackbarHostState.showSnackbar("Note saved successfully")
                                                pagerState.scrollToPage(2)
                                                noteIdToEdit = createdNote.id
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar("Failed to save note: ${err.message}")
                                            }
                                        }
                                    }
                                    is InputClassification.PlainText -> {
                                        scope.launch {
                                            val noteRes = createNoteUseCase(
                                                title = classification.suggestedTitle ?: "",
                                                content = classification.content
                                            )
                                            noteRes.onSuccess { createdNote ->
                                                snackbarHostState.showSnackbar("Note saved successfully")
                                                pagerState.scrollToPage(2)
                                                noteIdToEdit = createdNote.id
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar("Failed to save note: ${err.message}")
                                            }
                                        }
                                    }
                                    is InputClassification.MultipleUrls -> {
                                        scope.launch {
                                            val batchRes = saveMultipleLinksUseCase(classification.urls)
                                            snackbarHostState.showSnackbar("${batchRes.savedCount} link(s) saved")
                                            pagerState.scrollToPage(1)
                                        }
                                    }
                                    is InputClassification.Empty -> {
                                        prefillAddUrl = null
                                        showAddDialog = true
                                    }
                                }
                            } else {
                                prefillAddUrl = null
                                showAddDialog = true
                            }
                        }
                        com.devson.vedlink.ui.widget.SearchWidgetProvider.ACTION_OPEN_SEARCH -> {
                            scrollJob?.cancel()
                            scrollJob = scope.launch {
                                pagerState.scrollToPage(0) // Home search tab
                            }
                        }
                        com.devson.vedlink.ui.widget.RecentItemsWidgetProvider.ACTION_OPEN_RECENT_ITEM -> {
                            val itemId = current.getLongExtra(com.devson.vedlink.ui.widget.RecentItemsWidgetProvider.EXTRA_ITEM_ID, -1L)
                            val itemType = current.getStringExtra(com.devson.vedlink.ui.widget.RecentItemsWidgetProvider.EXTRA_ITEM_TYPE)
                            if (itemType == "LINK" && itemId > 0) {
                                navController.navigate(Screen.LinkDetails.createRoute(itemId.toInt()))
                            } else if (itemType == "NOTE") {
                                scrollJob?.cancel()
                                scrollJob = scope.launch {
                                    pagerState.scrollToPage(2) // Notes tab
                                }
                            }
                        }
                    }
                }
                val mainPages = remember {
                    listOf(
                        Screen.Home.route,
                        Screen.SavedLinks.route,
                        Screen.Notes.route,
                        Screen.Library.route
                    )
                }

                val effectiveRoute = if (currentRoute == Screen.Home.route) {
                    mainPages.getOrElse(pagerState.currentPage) { Screen.Home.route }
                } else {
                    currentRoute
                }

                // Handle back press to jump directly to Home page if in main pager
                androidx.activity.compose.BackHandler(enabled = currentRoute == Screen.Home.route && pagerState.currentPage > 0) {
                    scrollJob?.cancel()
                    scrollJob = scope.launch {
                        pagerState.scrollToPage(0)
                    }
                }

                // Gather recent links and folders reactively for the AddLink Bottom Sheet
                val allLinks by linkRepository.getAllLinks().collectAsState(initial = emptyList())
                val allFolders by folderRepository.getAllFolders().collectAsState(initial = emptyList())
                val recentLinks = remember(allLinks) {
                    allLinks.sortedByDescending { it.createdAt }.take(10)
                }

                var selectionBottomBarConfig by remember { mutableStateOf(SelectionBottomBarConfig()) }
                val showBottomBar = effectiveRoute in listOf(
                    Screen.Home.route,
                    Screen.SavedLinks.route,
                    Screen.Notes.route,
                    Screen.Library.route,
                    Screen.Folders.route,
                    Screen.Favorites.route
                )
                LaunchedEffect(effectiveRoute, showBottomBar) {
                    if (!showBottomBar) {
                        selectionBottomBarConfig = SelectionBottomBarConfig()
                    }
                }

                val backdropLayer = rememberGraphicsLayer()
                var containerOffsetInRoot by remember { mutableStateOf(Offset.Zero) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            containerOffsetInRoot = coords.positionInRoot()
                        }
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                CapsuleNavigationBar(
                                    visible = showBottomBar && !selectionBottomBarConfig.isSelectionMode,
                                    currentRoute = effectiveRoute,
                                    liquidGlassEnabled = isLiquidGlassEnabled,
                                    backdropLayer = if (isLiquidGlassEnabled) backdropLayer else null,
                                    containerOffsetInRoot = containerOffsetInRoot,
                                    onNavigate = { route ->
                                        val targetIndex = mainPages.indexOf(route)
                                        if (targetIndex != -1) {
                                            if (currentRoute != Screen.Home.route) {
                                                navController.popBackStack(Screen.Home.route, false)
                                            }
                                            scrollJob?.cancel()
                                            scrollJob = scope.launch {
                                                pagerState.scrollToPage(targetIndex)
                                            }
                                        }
                                    },
                                    onCaptureClick = {
                                        prefillAddUrl = null
                                        showAddDialog = true
                                    }
                                )

                                CapsuleSelectionBar(
                                    visible = showBottomBar && selectionBottomBarConfig.isSelectionMode,
                                    actions = selectionBottomBarConfig.actions,
                                    liquidGlassEnabled = isLiquidGlassEnabled,
                                    backdropLayer = if (isLiquidGlassEnabled) backdropLayer else null,
                                    containerOffsetInRoot = containerOffsetInRoot
                                )
                            }
                        }
                    ) { _ ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (showBottomBar && isLiquidGlassEnabled) {
                                        Modifier.drawWithContent {
                                            backdropLayer.record {
                                                this@drawWithContent.drawContent()
                                            }
                                            drawLayer(backdropLayer)
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                             NavGraph(
                                 navController = navController,
                                 pagerState = pagerState,
                                 onNavigateToDetails = { linkId ->
                                     navController.navigate(Screen.LinkDetails.createRoute(linkId))
                                 },
                                 onShowNewFolderAction = { onNewFolderClickAction = it },
                                 onOpenAddLink = { url ->
                                     prefillAddUrl = url
                                     showAddDialog = true
                                 },
                                 noteIdToEdit = noteIdToEdit,
                                 onNoteEdited = { noteIdToEdit = null },
                                 onUpdateSelectionBottomBar = { selectionBottomBarConfig = it }
                             )
                        }
                    }

                    if (showAddTopicDialog) {
                        var topicQuery by remember { mutableStateOf("") }
                        AlertDialog(
                            onDismissRequest = {
                                showAddTopicDialog = false
                                topicQuery = ""
                            },
                            title = {
                                Text(
                                    text = "Save Search Topic",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            text = {
                                OutlinedTextField(
                                    value = topicQuery,
                                    onValueChange = { topicQuery = it },
                                    label = { Text("Topic or Keyword") },
                                    placeholder = { Text("Type query to search later...") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Lightbulb,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        val queryToSave = topicQuery.trim()
                                        if (queryToSave.isNotBlank()) {
                                            scope.launch {
                                                try {
                                                    addSearchTopicUseCase(queryToSave)
                                                    snackbarHostState.showSnackbar("Topic saved offline")
                                                } catch (e: Exception) {
                                                    snackbarHostState.showSnackbar("Error: ${e.message}")
                                                }
                                            }
                                            showAddTopicDialog = false
                                            topicQuery = ""
                                        }
                                    }
                                ) {
                                    Text("Save")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        showAddTopicDialog = false
                                        topicQuery = ""
                                    }
                                ) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }

                    // Unified Add Link & Note Dialog Interface
                    if (showAddDialog) {
                        EnhancedAddLinkBottomSheet(
                            recentLinks = recentLinks,
                            folders = allFolders,
                            urlInputValue = prefillAddUrl ?: "",
                            onDismiss = {
                                showAddDialog = false
                                prefillAddUrl = null
                            },
                            onConfirm = { url, metadata ->
                                showAddDialog = false
                                prefillAddUrl = null
                                scope.launch {
                                    saveLinkUseCase(
                                        url = url,
                                        title = metadata?.title,
                                        description = metadata?.description,
                                        imageUrl = metadata?.imageUrl,
                                        checkDuplicate = true
                                    ).onSuccess { saveResult ->
                                        val msg = if (saveResult.status == SaveStatus.ALREADY_EXISTS) {
                                            "Link already exists in library"
                                        } else {
                                            "Link saved Successfully"
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                        navController.navigate(Screen.LinkDetails.createRoute(saveResult.linkId.toInt()))
                                    }.onFailure { e ->
                                        snackbarHostState.showSnackbar("Error: ${e.message ?: "Failed to save link"}")
                                    }
                                }
                            },
                            onSaveLinkNote = { url, noteTitle, noteBody, isPinned, folderId, tags, metadata ->
                                showAddDialog = false
                                prefillAddUrl = null
                                scope.launch {
                                    saveLinkUseCase(
                                        url = url,
                                        title = metadata?.title ?: noteTitle,
                                        description = metadata?.description,
                                        imageUrl = metadata?.imageUrl,
                                        folderId = folderId,
                                        tags = tags,
                                        noteTitle = noteTitle,
                                        noteBodyMarkdown = noteBody,
                                        isPinned = isPinned,
                                        checkDuplicate = true
                                    ).onSuccess { saveResult ->
                                        val msg = if (saveResult.status == SaveStatus.ALREADY_EXISTS) {
                                            "Link already exists in library"
                                        } else {
                                            "Link saved Successfully"
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                        navController.navigate(Screen.LinkDetails.createRoute(saveResult.linkId.toInt()))
                                    }.onFailure { e ->
                                        snackbarHostState.showSnackbar("Error: ${e.message ?: "Failed to save"}")
                                    }
                                }
                            },
                            onSaveNote = { title, content, folderId, tags, isPinned ->
                                showAddDialog = false
                                prefillAddUrl = null
                                scope.launch {
                                    createNoteUseCase(
                                        title = title,
                                        content = content,
                                        folderId = folderId,
                                        isPinned = isPinned
                                    ).onSuccess { createdNote ->
                                        snackbarHostState.showSnackbar("Note saved successfully")
                                        pagerState.scrollToPage(2)
                                        noteIdToEdit = createdNote.id
                                    }.onFailure { e ->
                                        snackbarHostState.showSnackbar("Error: ${e.message ?: "Failed to save note"}")
                                    }
                                }
                            },
                            onSaveMultipleLinks = { urls, noteTitle, noteBody, isPinned, folderId, tags ->
                                showAddDialog = false
                                prefillAddUrl = null
                                scope.launch {
                                    val batchRes = saveMultipleLinksUseCase(
                                        urls = urls,
                                        folderId = folderId,
                                        tags = tags,
                                        noteContext = noteBody,
                                        isPinned = isPinned
                                    )
                                    val summary = buildString {
                                        append("${batchRes.savedCount} saved")
                                        if (batchRes.alreadyExistingCount > 0) {
                                            append(", ${batchRes.alreadyExistingCount} duplicates")
                                        }
                                        if (batchRes.errorCount > 0) {
                                            append(", ${batchRes.errorCount} failed")
                                        }
                                    }
                                    snackbarHostState.showSnackbar(summary)
                                }
                            },
                            onCheckExistingLink = { url ->
                                saveLinkUseCase.checkExistingLink(url)
                            },
                            onUpdateExistingLink = { existing, noteBody, tags ->
                                showAddDialog = false
                                prefillAddUrl = null
                                scope.launch {
                                    saveLinkUseCase(
                                        url = existing.url,
                                        noteBodyMarkdown = noteBody,
                                        tags = tags,
                                        updateExistingIfDuplicate = true
                                    ).onSuccess {
                                        snackbarHostState.showSnackbar("Existing link updated")
                                    }.onFailure { e ->
                                        snackbarHostState.showSnackbar("Error: ${e.message ?: "Failed to update link"}")
                                    }
                                }
                            },
                            onOpenExistingLink = { linkId ->
                                navController.navigate(Screen.LinkDetails.createRoute(linkId))
                            },
                            onCheckClipboard = { clipText ->
                                checkClipboardCaptureUseCase.checkClipboard(clipText)
                            },
                            onDismissClipboard = { text ->
                                scope.launch {
                                    checkClipboardCaptureUseCase.dismiss(text)
                                }
                            },
                            onAutoPaste = {},
                            onFetchPreview = { url ->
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
        }
    }
}