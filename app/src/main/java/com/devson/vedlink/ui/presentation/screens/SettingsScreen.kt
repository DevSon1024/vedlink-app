package com.devson.vedlink.ui.presentation.screens

import android.app.Activity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.devson.vedlink.ui.presentation.components.SettingsCard
import com.devson.vedlink.ui.presentation.components.SettingsDivider
import com.devson.vedlink.ui.presentation.components.SettingsNavRow
import com.devson.vedlink.ui.presentation.components.SettingsSectionLabel
import com.devson.vedlink.ui.presentation.components.SettingsSwitchItem
import com.devson.vedlink.ui.viewmodel.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    isActive: Boolean = false,
    onUpdateTopBarConfig: (com.devson.vedlink.ui.presentation.components.TopBarConfig) -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToAppearance: () -> Unit = {},
    onNavigateToCustomizeHome: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isNavBarTransparent by viewModel.isNavBarTransparent.collectAsStateWithLifecycle()
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isDebug = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    val versionName = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
    } catch (e: Exception) {
        "1.0.0"
    }
    val versionText = "v$versionName" + if (isDebug) " (Debug)" else " (Stable)"

    LaunchedEffect(isActive) {
        if (isActive) {
            onUpdateTopBarConfig(
                com.devson.vedlink.ui.presentation.components.TopBarConfig(
                    title = "Settings"
                )
            )
        }
    }

    // Status bar color handling
    val view = LocalView.current
    if (!view.isInEditMode) {
        val backgroundColor = MaterialTheme.colorScheme.background
        val darkTheme = isDark ?: isSystemInDarkTheme()
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = backgroundColor.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
        }
    }

    val importPreview by viewModel.importPreview.collectAsStateWithLifecycle()
    var selectedConflictStrategy by remember {
        mutableStateOf(com.devson.vedlink.data.backup.model.ConflictStrategy.SKIP_DUPLICATES)
    }

    // Export Full Backup Launcher
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportData(context, it) }
    }

    // Import Backup Launcher
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.previewImport(context, it) }
    }

    // Import Bookmarks Launcher
    val bookmarksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importBookmarks(context, it) }
    }

    // Export Notes to Markdown Launcher
    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        uri?.let { viewModel.exportNotesMarkdown(context, it) }
    }

    // Observe toast messages
    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = paddingValues.calculateTopPadding(),
                    bottom = paddingValues.calculateBottomPadding() + 16.dp
                )
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // App Info Card (Pixchive Style)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(64.dp),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary,
                        tonalElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "VedLink",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$versionText",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Customize UI Section
            SettingsSectionLabel("Customize UI")
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Default.Home,
                    title = "Customize Home",
                    subtitle = "Toggle home page sections",
                    onClick = onNavigateToCustomizeHome
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Default.Palette,
                    title = "Appearance",
                    subtitle = "Theme, colours & fonts",
                    onClick = onNavigateToAppearance
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Data Management Section
            SettingsSectionLabel("Data Management & Backup")
            SettingsCard {
                SettingsSwitchItem(
                    icon = Icons.Default.Cloud,
                    title = "Auto Fetch Metadata",
                    subtitle = "Automatically fetch link previews",
                    checked = uiState.autoFetchMetadata,
                    onCheckedChange = { viewModel.toggleAutoFetchMetadata() }
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Default.FileDownload,
                    title = "Export Full Backup",
                    subtitle = "Versioned JSON (Links, Notes, Folders, Tags)",
                    onClick = {
                        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        exportLauncher.launch("vedlink_backup_v2_$timeStamp.json")
                    }
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Default.FileUpload,
                    title = "Restore Backup",
                    subtitle = "Preview & import with conflict resolution",
                    onClick = {
                        importLauncher.launch(arrayOf("application/json"))
                    }
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Default.Bookmark,
                    title = "Import Browser Bookmarks",
                    subtitle = "Netscape HTML bookmarks with folder tree",
                    onClick = {
                        bookmarksLauncher.launch(arrayOf("text/html"))
                    }
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Default.Description,
                    title = "Export Notes to Markdown",
                    subtitle = "Save notes & checklists as formatted .md",
                    onClick = {
                        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                        exportMarkdownLauncher.launch("vedlink_notes_$timeStamp.md")
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // About Section
            SettingsSectionLabel("About")
            SettingsCard {
                SettingsNavRow(
                    icon = Icons.Default.Info,
                    title = "About VedLink",
                    subtitle = "Version, Credits & More",
                    onClick = onNavigateToAbout
                )
            }

            Spacer(modifier = Modifier.height(120.dp))
        }
    }

    // Import Preview Dialog
    importPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelImportPreview() },
            title = {
                Text(
                    text = if (preview.isValid) "Restore Backup (v${preview.version})" else "Invalid Backup File",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!preview.isValid) {
                        Text(
                            text = preview.errorMessage ?: "The selected file is not a valid VedLink backup.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        val dateFormatted = remember(preview.exportedAt) {
                            if (preview.exportedAt > 0) {
                                SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(preview.exportedAt))
                            } else "Unknown"
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Exported: $dateFormatted",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Links: ${preview.totalLinks} (${preview.newLinks} new, ${preview.duplicateLinks} duplicates)",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "• Notes: ${preview.totalNotes} (${preview.newNotes} new, ${preview.duplicateNotes} duplicates)",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "• Folders: ${preview.totalFolders}  |  Tags: ${preview.totalTags}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        Text(
                            text = "Conflict Resolution Strategy",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedConflictStrategy = com.devson.vedlink.data.backup.model.ConflictStrategy.SKIP_DUPLICATES },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedConflictStrategy == com.devson.vedlink.data.backup.model.ConflictStrategy.SKIP_DUPLICATES,
                                    onClick = { selectedConflictStrategy = com.devson.vedlink.data.backup.model.ConflictStrategy.SKIP_DUPLICATES }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Skip Duplicates", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Keep existing items intact", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedConflictStrategy = com.devson.vedlink.data.backup.model.ConflictStrategy.OVERWRITE_EXISTING },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedConflictStrategy == com.devson.vedlink.data.backup.model.ConflictStrategy.OVERWRITE_EXISTING,
                                    onClick = { selectedConflictStrategy = com.devson.vedlink.data.backup.model.ConflictStrategy.OVERWRITE_EXISTING }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Overwrite Existing", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Update existing items with backup content", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedConflictStrategy = com.devson.vedlink.data.backup.model.ConflictStrategy.KEEP_BOTH },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedConflictStrategy == com.devson.vedlink.data.backup.model.ConflictStrategy.KEEP_BOTH,
                                    onClick = { selectedConflictStrategy = com.devson.vedlink.data.backup.model.ConflictStrategy.KEEP_BOTH }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Keep Both", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Import all duplicates as separate copies", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (preview.isValid) {
                    Button(
                        onClick = { viewModel.confirmImport(context, selectedConflictStrategy) }
                    ) {
                        Text("Restore Data")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.cancelImportPreview() }
                ) {
                    Text(if (preview.isValid) "Cancel" else "Dismiss")
                }
            }
        )
    }
}