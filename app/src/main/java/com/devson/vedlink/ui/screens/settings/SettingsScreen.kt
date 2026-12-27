package com.devson.vedlink.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.BuildConfig
import com.devson.vedlink.data.ai.AiFeatureState
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.components.ExpressiveSectionHeader
import com.devson.vedlink.ui.components.ExpressiveSegmentedGroup
import com.devson.vedlink.ui.components.ExpressiveSegmentedRow
import java.util.Locale

@Composable
fun SettingsScreen(
    onOpenAppearance: () -> Unit,
    onOpenDataBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshAiFeatureStatus()
    }

    val themeLabel = remember(uiState.themeMode) {
        uiState.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }
    }
    val cacheLabel = remember(uiState.cacheSizeBytes) {
        val mb = uiState.cacheSizeBytes / (1024.0 * 1024.0)
        String.format(Locale.getDefault(), "%.1f MB cached", mb)
    }

    ExpressiveScaffold(title = "Settings") { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveSectionHeader(title = "Personalization")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Appearance",
                    subtitle = "Theme: $themeLabel",
                    icon = Icons.Rounded.Palette,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    showChevron = true,
                    onClick = onOpenAppearance
                )
            }

            ExpressiveSectionHeader(title = "Library & Storage")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Data & Storage",
                    subtitle = "JSON & HTML backups - $cacheLabel",
                    icon = Icons.Rounded.Storage,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    showChevron = true,
                    onClick = onOpenDataBackup
                )
            }

            val showSemanticToggle = uiState.semanticFeatureState is AiFeatureState.Available ||
                uiState.semanticFeatureState is AiFeatureState.Downloadable ||
                uiState.semanticFeatureState is AiFeatureState.Downloading

            if (showSemanticToggle) {
                ExpressiveSectionHeader(title = "Smart Features (Beta)")
                ExpressiveSegmentedGroup {
                    ExpressiveSegmentedRow(
                        title = "Semantic Search (Search by Meaning)",
                        subtitle = "Find saved links by intent offline using EmbeddingGemma 2",
                        icon = Icons.Rounded.Psychology,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        trailingContent = {
                            Switch(
                                checked = uiState.semanticSearchEnabled,
                                onCheckedChange = viewModel::setSemanticSearchEnabled
                            )
                        },
                        onClick = {
                            viewModel.setSemanticSearchEnabled(!uiState.semanticSearchEnabled)
                        }
                    )

                    if (uiState.semanticSearchEnabled) {
                        ExpressiveSegmentedRow(
                            title = "Rebuild Search Index",
                            subtitle = "${uiState.semanticIndexedCount} links indexed",
                            icon = Icons.Rounded.Refresh,
                            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = viewModel::rebuildSemanticIndex
                        )
                    }
                }
            }

            ExpressiveSectionHeader(title = "Application")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "About VedLink",
                    subtitle = "v${BuildConfig.VERSION_NAME} - Offline-first PKM",
                    icon = Icons.Rounded.Info,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    showChevron = true,
                    onClick = onOpenAbout
                )
            }
        }
    }
}
