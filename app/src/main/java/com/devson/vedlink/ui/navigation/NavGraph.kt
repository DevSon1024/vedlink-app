package com.devson.vedlink.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.devson.vedlink.ui.components.SelectionBarState
import com.devson.vedlink.ui.screens.collections.CollectionsScreen
import com.devson.vedlink.ui.screens.collections.FolderDetailScreen
import com.devson.vedlink.ui.screens.details.LinkDetailsPagerScreen
import com.devson.vedlink.ui.screens.links.LinksScreen
import com.devson.vedlink.ui.screens.notes.NoteEditorScreen
import com.devson.vedlink.ui.screens.notes.NotesScreen
import com.devson.vedlink.ui.screens.settings.AboutSettingsScreen
import com.devson.vedlink.ui.screens.settings.AppInfoScreen
import com.devson.vedlink.ui.screens.settings.AppearanceSettingsScreen
import com.devson.vedlink.ui.screens.settings.DataBackupSettingsScreen
import com.devson.vedlink.ui.screens.settings.OpenSourceLicensesScreen
import com.devson.vedlink.ui.screens.settings.PrivacyPolicyScreen
import com.devson.vedlink.ui.screens.settings.SettingsScreen

@Composable
fun NavGraph(
    navController: NavHostController,
    onUpdateSelectionBar: (SelectionBarState) -> Unit = {}
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Links.route,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(Screen.Links.route) {
            LinksScreen(
                onLinkClick = { linkId ->
                    navController.navigate(Screen.LinkDetails.createRoute(linkId))
                },
                onUpdateSelectionBar = onUpdateSelectionBar
            )
        }

        composable(Screen.Collections.route) {
            CollectionsScreen(
                onOpenFolder = { folderId ->
                    navController.navigate(Screen.FolderDetail.createFolderRoute(folderId))
                },
                onOpenDomain = { domain ->
                    navController.navigate(Screen.FolderDetail.createDomainRoute(domain))
                }
            )
        }

        composable(Screen.Notes.route) {
            NotesScreen(
                onCreateNote = {
                    navController.navigate(Screen.NoteEditor.createRoute())
                },
                onOpenNote = { noteId ->
                    navController.navigate(Screen.NoteEditor.createRoute(noteId))
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onOpenAppearance = { navController.navigate(Screen.AppearanceSettings.route) },
                onOpenDataBackup = { navController.navigate(Screen.DataBackupSettings.route) },
                onOpenAbout = { navController.navigate(Screen.AboutSettings.route) }
            )
        }

        composable(Screen.AppearanceSettings.route) {
            AppearanceSettingsScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.DataBackupSettings.route) {
            DataBackupSettingsScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.AboutSettings.route) {
            AboutSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenPrivacyPolicy = { navController.navigate(Screen.PrivacyPolicy.route) },
                onOpenLicenses = { navController.navigate(Screen.OpenSourceLicenses.route) },
                onOpenAppInfo = { navController.navigate(Screen.AppInfo.route) }
            )
        }

        composable(Screen.PrivacyPolicy.route) {
            PrivacyPolicyScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.OpenSourceLicenses.route) {
            OpenSourceLicensesScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(Screen.AppInfo.route) {
            AppInfoScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(
            route = Screen.LinkDetails.route,
            arguments = listOf(navArgument("linkId") { type = NavType.LongType })
        ) {
            LinkDetailsPagerScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.FolderDetail.route,
            arguments = listOf(
                navArgument("folderId") {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument("domain") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val folderId = backStackEntry.arguments?.getLong("folderId")?.takeIf { it > 0L }
            val domain = backStackEntry.arguments?.getString("domain")
            FolderDetailScreen(
                folderId = folderId,
                domain = domain,
                onNavigateBack = { navController.popBackStack() },
                onLinkClick = { linkId ->
                    navController.navigate(Screen.LinkDetails.createRoute(linkId))
                },
                onUpdateSelectionBar = onUpdateSelectionBar
            )
        }

        composable(
            route = Screen.NoteEditor.route,
            arguments = listOf(
                navArgument("noteId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getLong("noteId")?.takeIf { it > 0L }
            NoteEditorScreen(
                noteId = noteId,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
