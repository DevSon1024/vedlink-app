package com.devson.vedlink.ui.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.devson.vedlink.ui.presentation.screens.LinksScreen

@Composable
fun NavGraph(navController: NavHostController) {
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
                }
            )
        }

        composable(Screen.Collections.route) {
            PhasePlaceholderScreen(title = "Collections")
        }

        composable(Screen.Notes.route) {
            PhasePlaceholderScreen(title = "Notes")
        }

        composable(Screen.Settings.route) {
            PhasePlaceholderScreen(title = "Settings")
        }

        composable(
            route = Screen.LinkDetails.route,
            arguments = listOf(navArgument("linkId") { type = NavType.LongType })
        ) { backStackEntry ->
            val linkId = backStackEntry.arguments?.getLong("linkId") ?: 0L
            PhasePlaceholderScreen(title = "Link Details #$linkId")
        }

        composable(
            route = Screen.FolderDetail.route,
            arguments = listOf(navArgument("folderId") { type = NavType.LongType })
        ) { backStackEntry ->
            val folderId = backStackEntry.arguments?.getLong("folderId") ?: 0L
            PhasePlaceholderScreen(title = "Folder #$folderId")
        }

        composable(
            route = Screen.NoteEditor.route,
            arguments = listOf(
                navArgument("noteId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) {
            PhasePlaceholderScreen(title = "Note Editor")
        }
    }
}

@Composable
private fun PhasePlaceholderScreen(title: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
    }
}
