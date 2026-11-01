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
import com.devson.vedlink.ui.presentation.components.ModernBoxedBottomNavBar
import com.devson.vedlink.ui.presentation.components.VedLinkBottomNavBar
import com.devson.vedlink.ui.presentation.navigation.NavGraph
import com.devson.vedlink.ui.presentation.navigation.Screen
import com.devson.vedlink.ui.theme.VedLinkTheme
import com.devson.vedlink.ui.theme.AppThemePalette
import android.content.Intent
import com.devson.vedlink.domain.usecase.CreateNoteUseCase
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
    lateinit var metadataPipeline: MetadataPipeline

    @Inject
    lateinit var addSearchTopicUseCase: AddSearchTopicUseCase

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            // Collect all theme preferences
            val themeMode by themePreferences.themeMode.collectAsState(initial = 0)
            val colorSchemePref by themePreferences.colorScheme.collectAsState(initial = 0)
            val dynamicColor by themePreferences.dynamicColor.collectAsState(initial = false)
            val isNavBarTransparent by themePreferences.navBarTransparent.collectAsState(initial = false)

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

                val pagerState = rememberPagerState(pageCount = { 4 })
                var scrollJob by remember { mutableStateOf<Job?>(null) }

                LaunchedEffect(intent) {
                    val action = intent?.action
                    when (action) {
                        Intent.ACTION_SEND -> {
                            val text = intent?.getStringExtra(Intent.EXTRA_TEXT)
                                ?: intent?.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                            if (!text.isNullOrBlank()) {
                                prefillAddUrl = text
                                showAddDialog = true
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
                            val clipResult = checkClipboardCaptureUseCase.checkClipboard(clipText)
                            if (clipResult != null) {
                                prefillAddUrl = clipResult.rawInput
                                showAddDialog = true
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
                            val itemId = intent?.getLongExtra(com.devson.vedlink.ui.widget.RecentItemsWidgetProvider.EXTRA_ITEM_ID, -1L) ?: -1L
                            val itemType = intent?.getStringExtra(com.devson.vedlink.ui.widget.RecentItemsWidgetProvider.EXTRA_ITEM_TYPE)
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

                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            val showBottomBar = effectiveRoute in listOf(
                                Screen.Home.route,
                                Screen.SavedLinks.route,
                                Screen.Notes.route,
                                Screen.Library.route,
                                Screen.Folders.route,
                                Screen.Favorites.route
                            )
                            if (showBottomBar) {
                                ModernBoxedBottomNavBar(
                                    currentRoute = effectiveRoute,
                                    isNavBarTransparent = isNavBarTransparent,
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
                            }
                        }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = paddingValues.calculateBottomPadding())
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
                                 }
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
                                        imageUrl = metadata?.imageUrl
                                    ).onSuccess {
                                        snackbarHostState.showSnackbar("Link saved successfully")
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
                                        title = metadata?.title,
                                        description = metadata?.description,
                                        imageUrl = metadata?.imageUrl,
                                        folderId = folderId,
                                        tags = tags,
                                        noteTitle = noteTitle,
                                        noteBodyMarkdown = noteBody,
                                        isPinned = isPinned
                                    ).onSuccess {
                                        snackbarHostState.showSnackbar("Link & Note saved successfully")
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
                                    ).onSuccess {
                                        snackbarHostState.showSnackbar("Note saved successfully")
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