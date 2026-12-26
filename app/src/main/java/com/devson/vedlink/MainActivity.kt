package com.devson.vedlink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.devson.vedlink.data.preferences.AppPreferences
import com.devson.vedlink.data.preferences.ThemeMode
import com.devson.vedlink.ui.components.AddEditLinkSheet
import com.devson.vedlink.ui.components.CapsuleNavItem
import com.devson.vedlink.ui.components.CapsuleNavigationBar
import com.devson.vedlink.ui.components.CapsuleSelectionBar
import com.devson.vedlink.ui.components.SelectionBarState
import com.devson.vedlink.ui.components.rememberFloatingNavScrollBehavior
import com.devson.vedlink.ui.navigation.NavGraph
import com.devson.vedlink.ui.navigation.Screen
import com.devson.vedlink.ui.screens.links.LinksViewModel
import com.devson.vedlink.ui.theme.VedLinkTheme
import com.devson.vedlink.ui.theme.appSurfaces
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val navItems = listOf(
        CapsuleNavItem(
            route = Screen.Links.route,
            label = "Links",
            outlinedIcon = Icons.Outlined.Link,
            filledIcon = Icons.Rounded.Link
        ),
        CapsuleNavItem(
            route = Screen.Collections.route,
            label = "Collections",
            outlinedIcon = Icons.Outlined.Folder,
            filledIcon = Icons.Rounded.Folder
        ),
        CapsuleNavItem(
            route = "add_link_action",
            label = "Add Link",
            outlinedIcon = Icons.Rounded.Add,
            filledIcon = Icons.Rounded.Add,
            isCenterAction = true
        ),
        CapsuleNavItem(
            route = Screen.Notes.route,
            label = "Notes",
            outlinedIcon = Icons.Outlined.Description,
            filledIcon = Icons.Rounded.Description
        ),
        CapsuleNavItem(
            route = Screen.Settings.route,
            label = "Settings",
            outlinedIcon = Icons.Outlined.Settings,
            filledIcon = Icons.Rounded.Settings
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by appPreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val dynamicColor by appPreferences.dynamicColor.collectAsStateWithLifecycle(initialValue = false)
            val liquidGlassNavBar by appPreferences.liquidGlassNavBar.collectAsStateWithLifecycle(initialValue = true)

            VedLinkTheme(themeMode = themeMode, dynamicColor = dynamicColor) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                val showBottomBar = currentRoute in setOf(
                    Screen.Links.route,
                    Screen.Collections.route,
                    Screen.Notes.route,
                    Screen.Settings.route
                )

                val navScrollBehavior = rememberFloatingNavScrollBehavior(enabled = false)
                var selectionBarState by remember { mutableStateOf(SelectionBarState()) }
                LaunchedEffect(currentRoute) {
                    navScrollBehavior.expand()
                    selectionBarState = SelectionBarState()
                }

                val backdropLayer = rememberGraphicsLayer()
                var containerOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
                var showQuickAddLinkSheet by rememberSaveable { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.appSurfaces.pageBackground)
                        .nestedScroll(navScrollBehavior.nestedScrollConnection)
                        .onGloballyPositioned { coords ->
                            containerOffsetInRoot = coords.positionInRoot()
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if ((showBottomBar || selectionBarState.isSelectionMode) && liquidGlassNavBar) {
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
                            onUpdateSelectionBar = { selectionBarState = it }
                        )
                    }

                    CapsuleNavigationBar(
                        items = navItems,
                        currentRoute = currentRoute,
                        visible = showBottomBar && !selectionBarState.isSelectionMode,
                        liquidGlassEnabled = liquidGlassNavBar,
                        backdropLayer = if (liquidGlassNavBar) backdropLayer else null,
                        containerOffsetInRoot = containerOffsetInRoot,
                        scrollBehavior = navScrollBehavior,
                        onNavigate = { route ->
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onCenterActionClick = { showQuickAddLinkSheet = true },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    CapsuleSelectionBar(
                        state = selectionBarState,
                        liquidGlassEnabled = liquidGlassNavBar,
                        backdropLayer = if (liquidGlassNavBar) backdropLayer else null,
                        containerOffsetInRoot = containerOffsetInRoot,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    if (showQuickAddLinkSheet) {
                        val linksViewModel: LinksViewModel = hiltViewModel()
                        val linksUiState by linksViewModel.uiState.collectAsStateWithLifecycle()
                        AddEditLinkSheet(
                            editingLink = null,
                            folders = linksUiState.folders,
                            existingTags = linksUiState.tags,
                            onFetchPreview = linksViewModel::fetchPreview,
                            onSanitizeClipboard = linksViewModel::sanitizeUrl,
                            onCreateFolderInline = linksViewModel::createFolderInline,
                            onSave = { url, title, desc, img, fav, folderId, note, tagNames ->
                                linksViewModel.saveLink(
                                    editingId = null,
                                    originalUrl = null,
                                    rawUrl = url,
                                    title = title,
                                    description = desc,
                                    previewImageUrl = img,
                                    faviconUrl = fav,
                                    folderId = folderId,
                                    personalNote = note,
                                    tagNames = tagNames
                                )
                            },
                            onDismiss = { showQuickAddLinkSheet = false }
                        )
                    }
                }
            }
        }
    }
}
