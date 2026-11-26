package com.devson.vedlink.ui.presentation.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.devson.vedlink.ui.presentation.components.SelectionBottomBarConfig
import com.devson.vedlink.ui.presentation.components.TopBarConfig
import com.devson.vedlink.ui.presentation.screens.*
import com.devson.vedlink.ui.presentation.util.LinkDetailsPagerScreen
import kotlinx.coroutines.launch

@Composable
fun NavGraph(
    navController: NavHostController,
    pagerState: PagerState,
    onNavigateToDetails: (Int) -> Unit,
    onShowNewFolderAction: (((() -> Unit)?) -> Unit),
    onOpenAddLink: ((String?) -> Unit)? = null,
    noteIdToEdit: Long? = null,
    onNoteEdited: () -> Unit = {},
    onUpdateSelectionBottomBar: (SelectionBottomBarConfig) -> Unit = {}
) {
    val scope = rememberCoroutineScope()

    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        enterTransition = {
            val targetRoute = targetState.destination.route
            if (targetRoute != null && (targetRoute.startsWith("link_details") || targetRoute == Screen.About.route || targetRoute == Screen.Appearance.route || targetRoute == Screen.CustomizeHome.route || targetRoute == Screen.SearchTopics.route || targetRoute == Screen.Settings.route || targetRoute == Screen.Folders.route || targetRoute == Screen.Favorites.route)) {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            } else {
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            }
        },
        exitTransition = {
            val targetRoute = targetState.destination.route
            if (targetRoute != null && (targetRoute.startsWith("link_details") || targetRoute == Screen.About.route || targetRoute == Screen.Appearance.route || targetRoute == Screen.CustomizeHome.route || targetRoute == Screen.SearchTopics.route || targetRoute == Screen.Settings.route || targetRoute == Screen.Folders.route || targetRoute == Screen.Favorites.route)) {
                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            } else {
                scaleOut(
                    targetScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            }
        },
        popEnterTransition = {
            val initialRoute = initialState.destination.route
            if (initialRoute != null && (initialRoute.startsWith("link_details") || initialRoute == Screen.About.route || initialRoute == Screen.Appearance.route || initialRoute == Screen.CustomizeHome.route || initialRoute == Screen.SearchTopics.route || initialRoute == Screen.Settings.route || initialRoute == Screen.Folders.route || initialRoute == Screen.Favorites.route)) {
                fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            } else {
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            }
        },
        popExitTransition = {
            val initialRoute = initialState.destination.route
            if (initialRoute != null && (initialRoute.startsWith("link_details") || initialRoute == Screen.About.route || initialRoute == Screen.Appearance.route || initialRoute == Screen.CustomizeHome.route || initialRoute == Screen.SearchTopics.route || initialRoute == Screen.Settings.route || initialRoute == Screen.Folders.route || initialRoute == Screen.Favorites.route)) {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            } else {
                scaleOut(
                    targetScale = 0.94f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            }
        }
    ) {
        @OptIn(ExperimentalMaterial3Api::class)
        composable(Screen.Home.route) {
            var topBarConfig by remember { mutableStateOf(TopBarConfig()) }

            Scaffold(
                topBar = {
                    AnimatedContent(
                        targetState = topBarConfig,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                        },
                        label = "TopBarAnimation"
                    ) { config ->
                        TopAppBar(
                            title = {
                                Text(
                                    text = config.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            navigationIcon = config.navigationIcon,
                            actions = config.actions,
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            ),
                            windowInsets = WindowInsets.statusBars
                        )
                    }
                },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { paddingValues ->
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = paddingValues.calculateTopPadding())
                ) { page ->
                    val isActive = pagerState.currentPage == page
                    val onUpdateConfig = { config: TopBarConfig ->
                        if (isActive) {
                            topBarConfig = config
                        }
                    }
                    when (page) {
                        0 -> HomeScreen(
                            isActive = isActive,
                            onUpdateTopBarConfig = onUpdateConfig,
                            onNavigateToSavedLinks = { scope.launch { pagerState.scrollToPage(1) } },
                            onNavigateToNotes = { scope.launch { pagerState.scrollToPage(2) } },
                            onNavigateToLibrary = { scope.launch { pagerState.scrollToPage(3) } },
                            onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                            onNavigateToSearchTopics = { navController.navigate(Screen.SearchTopics.route) },
                            onNavigateToDetails = onNavigateToDetails,
                            onOpenAddLink = onOpenAddLink
                        )
                        1 -> SavedLinksScreen(
                            isActive = isActive,
                            onUpdateTopBarConfig = onUpdateConfig,
                            onUpdateSelectionBottomBar = onUpdateSelectionBottomBar,
                            onNavigateToDetails = { linkId, linkIds ->
                                navController.navigate(Screen.LinkDetailsPager.createRoute(linkId, linkIds))
                            }
                        )
                        2 -> NotesScreen(
                            isActive = isActive,
                            onUpdateTopBarConfig = onUpdateConfig,
                            onUpdateSelectionBottomBar = onUpdateSelectionBottomBar,
                            noteIdToEdit = noteIdToEdit,
                            onNoteEdited = onNoteEdited
                        )
                        3 -> LibraryScreen(
                            isActive = isActive,
                            onUpdateTopBarConfig = onUpdateConfig,
                            onNavigateToFavorites = { navController.navigate(Screen.Favorites.route) },
                            onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                            onNavigateToFolderDetails = { navController.navigate(Screen.Folders.route) },
                            onNavigateToSmartCollection = { navController.navigate(Screen.SearchTopics.route) }
                        )
                    }
                }
            }
        }

        composable(Screen.Notes.route) {
            NotesScreen(isActive = true)
        }

        composable(Screen.Library.route) {
            LibraryScreen(
                isActive = true,
                onNavigateToFavorites = { navController.navigate(Screen.Favorites.route) },
                onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                onNavigateToFolderDetails = { navController.navigate(Screen.Folders.route) },
                onNavigateToSmartCollection = { navController.navigate(Screen.SearchTopics.route) }
            )
        }

        composable(Screen.Folders.route) {
            FoldersScreen(
                isActive = true,
                onUpdateSelectionBottomBar = onUpdateSelectionBottomBar,
                onNavigateToDetails = onNavigateToDetails,
                onShowNewFolderAction = onShowNewFolderAction
            )
        }

        composable(Screen.Favorites.route) {
            FavoritesScreen(
                isActive = true,
                onUpdateSelectionBottomBar = onUpdateSelectionBottomBar,
                onNavigateToDetails = onNavigateToDetails
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                isActive = true,
                onNavigateToAbout = { navController.navigate(Screen.About.route) },
                onNavigateToAppearance = { navController.navigate(Screen.Appearance.route) },
                onNavigateToCustomizeHome = { navController.navigate(Screen.CustomizeHome.route) }
            )
        }

        composable(Screen.About.route) {
            AboutScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.Appearance.route) {
            AppearanceSettingsScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.CustomizeHome.route) {
            CustomizeHomeScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.SearchTopics.route) {
            SearchTopicsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDetails = { linkId, linkIds ->
                    navController.navigate(Screen.LinkDetailsPager.createRoute(linkId, linkIds))
                }
            )
        }

        // Legacy single-link details (kept for back-compat from FavoritesScreen / FoldersScreen)
        composable(
            route = Screen.LinkDetails.route,
            arguments = listOf(navArgument("linkId") { type = NavType.IntType })
        ) { backStackEntry ->
            val linkId = backStackEntry.arguments?.getInt("linkId") ?: return@composable
            LinkDetailsPagerScreen(
                initialLinkId = linkId,
                linkIds = listOf(linkId),
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Swipeable pager details (used by SavedLinksScreen / HomeScreen)
        composable(
            route = Screen.LinkDetailsPager.route,
            arguments = listOf(
                navArgument("initialLinkId") { type = NavType.IntType },
                navArgument("linkIds") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val initialLinkId = backStackEntry.arguments?.getInt("initialLinkId")
                ?: return@composable
            val linkIdsRaw = backStackEntry.arguments?.getString("linkIds") ?: return@composable
            val linkIds = linkIdsRaw
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
            if (linkIds.isEmpty()) return@composable

            LinkDetailsPagerScreen(
                initialLinkId = initialLinkId,
                linkIds = linkIds,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}