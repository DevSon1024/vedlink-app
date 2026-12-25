package com.devson.vedlink.ui.presentation.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    data object Links : Screen("links")
    data object Collections : Screen("collections")
    data object Notes : Screen("notes")
    data object Settings : Screen("settings")

    data object AppearanceSettings : Screen("settings/appearance")
    data object DataBackupSettings : Screen("settings/data")
    data object AboutSettings : Screen("settings/about")

    data object LinkDetails : Screen("link_details/{linkId}") {
        fun createRoute(linkId: Long) = "link_details/$linkId"
    }

    data object FolderDetail : Screen("folder_detail?folderId={folderId}&domain={domain}") {
        fun createFolderRoute(folderId: Long) = "folder_detail?folderId=$folderId"
        fun createDomainRoute(domain: String) = "folder_detail?domain=${Uri.encode(domain)}"
    }

    data object NoteEditor : Screen("note_editor?noteId={noteId}") {
        fun createRoute(noteId: Long? = null) =
            if (noteId != null) "note_editor?noteId=$noteId" else "note_editor"
    }
}
