package com.devson.vedlink.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.BuildConfig
import com.devson.vedlink.data.ai.AiFeatureState
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.components.ExpressiveSectionHeader
import com.devson.vedlink.ui.components.ExpressiveSegmentedGroup
import com.devson.vedlink.ui.components.ExpressiveSegmentedRow
import com.devson.vedlink.ui.theme.appSurfaces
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

            ExpressiveSectionHeader(title = "Smart Features (Beta)")
            ExpressiveSegmentedGroup {
                when (val aiState = uiState.aiFeatureState) {
                    AiFeatureState.Unavailable -> {
                        ExpressiveSegmentedRow(
                            title = "On-Device Article Summaries",
                            subtitle = "On-device AI is not supported on this device",
                            icon = Icons.Rounded.AutoAwesome,
                            iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            trailingContent = {
                                Switch(checked = false, onCheckedChange = null, enabled = false)
                            }
                        )
                    }
                    AiFeatureState.Checking -> {
                        ExpressiveSegmentedRow(
                            title = "On-Device Article Summaries",
                            subtitle = "Checking device AI capability...",
                            icon = Icons.Rounded.AutoAwesome,
                            iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AiFeatureState.Available,
                    AiFeatureState.Downloadable,
                    is AiFeatureState.Downloading -> {
                        ExpressiveSegmentedRow(
                            title = "On-Device Article Summaries",
                            subtitle = "Summarize articles offline using Gemini Nano. Nothing leaves your phone.",
                            icon = Icons.Rounded.AutoAwesome,
                            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                            trailingContent = {
                                Switch(
                                    checked = uiState.smartFeaturesEnabled,
                                    onCheckedChange = viewModel::setSmartFeaturesEnabled
                                )
                            },
                            onClick = {
                                viewModel.setSmartFeaturesEnabled(!uiState.smartFeaturesEnabled)
                            }
                        )

                        if (uiState.smartFeaturesEnabled) {
                            Surface(
                                color = MaterialTheme.appSurfaces.cardContainer,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when (aiState) {
                                        AiFeatureState.Downloadable -> {
                                            Button(onClick = viewModel::downloadAiModel) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Download,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.size(8.dp))
                                                Text("Download AI Model")
                                            }
                                        }
                                        is AiFeatureState.Downloading -> {
                                            Text(
                                                text = "Downloading Gemini Nano model...",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        }
                                        AiFeatureState.Available -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = Color(0xFF2E7D32),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Ready offline",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = Color(0xFF2E7D32)
                                                )
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        }
                    }
                }

                val showSemanticToggle = uiState.semanticFeatureState is AiFeatureState.Available ||
                    uiState.semanticFeatureState is AiFeatureState.Downloadable ||
                    uiState.semanticFeatureState is AiFeatureState.Downloading

                if (showSemanticToggle) {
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
