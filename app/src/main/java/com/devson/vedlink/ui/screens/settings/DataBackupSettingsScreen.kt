package com.devson.vedlink.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.components.ExpressiveSectionHeader
import com.devson.vedlink.ui.components.ExpressiveSegmentedGroup
import com.devson.vedlink.ui.components.ExpressiveSegmentedRow
import com.devson.vedlink.ui.theme.appSurfaces
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

@Composable
fun DataBackupSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportJson) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importJson) }

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri -> uri?.let(viewModel::exportHtml) }

    val importHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importHtml) }

    val cacheFormatted = remember(uiState.cacheSizeBytes) {
        val mb = uiState.cacheSizeBytes / (1024.0 * 1024.0)
        String.format(Locale.getDefault(), "%.1f MB", mb)
    }

    ExpressiveScaffold(
        title = "Data & Storage",
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            ExpressiveSectionHeader(title = "VedLink JSON Backup")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Export JSON Backup",
                    subtitle = "Save links, folders, tags, and notes",
                    icon = Icons.Rounded.Upload,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { exportJsonLauncher.launch("vedlink_backup.json") }
                )
                ExpressiveSegmentedRow(
                    title = "Import JSON Backup",
                    subtitle = "Restore from a VedLink JSON file",
                    icon = Icons.Rounded.Download,
                    onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) }
                )
            }

            ExpressiveSectionHeader(title = "Browser Bookmarks (HTML)")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Export HTML Bookmarks",
                    subtitle = "Standard Netscape browser bookmark format",
                    icon = Icons.Rounded.Upload,
                    onClick = { exportHtmlLauncher.launch("vedlink_bookmarks.html") }
                )
                ExpressiveSegmentedRow(
                    title = "Import HTML Bookmarks",
                    subtitle = "Import bookmarks from Chrome, Firefox, or Brave",
                    icon = Icons.Rounded.Download,
                    onClick = { importHtmlLauncher.launch(arrayOf("text/html", "*/*")) }
                )
            }

            ExpressiveSectionHeader(title = "Metadata Maintenance")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Fetch Missing Previews",
                    subtitle = "Re-fetch titles and thumbnails for incomplete links",
                    icon = Icons.Rounded.Refresh,
                    trailingContent = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.appSurfaces.nestedContainer
                        ) {
                            Text(
                                text = "${uiState.missingMetadataCount} missing",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    },
                    onClick = { if (!uiState.isBusy) viewModel.fetchMissingPreviews() }
                )
            }

            ExpressiveSectionHeader(title = "Storage")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Clear Preview Cache",
                    subtitle = "Removes cached link thumbnails and favicons",
                    icon = Icons.Rounded.DeleteSweep,
                    trailingContent = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.appSurfaces.nestedContainer
                        ) {
                            Text(
                                text = cacheFormatted,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    },
                    onClick = viewModel::clearPreviewCache
                )
            }
        }
    }
}
