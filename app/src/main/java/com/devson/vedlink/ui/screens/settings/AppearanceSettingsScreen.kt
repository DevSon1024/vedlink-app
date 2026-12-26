package com.devson.vedlink.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devson.vedlink.data.preferences.ThemeMode
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.components.ExpressiveSectionHeader
import com.devson.vedlink.ui.components.ExpressiveSegmentedGroup
import com.devson.vedlink.ui.components.ExpressiveSegmentedRow

@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ExpressiveScaffold(
        title = "Appearance",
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
            ExpressiveSectionHeader(title = "Theme Mode")
            ExpressiveSegmentedGroup {
                val modes = listOf(
                    Triple(ThemeMode.SYSTEM, "System default", Icons.Rounded.SettingsBrightness),
                    Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                    Triple(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode),
                    Triple(ThemeMode.AMOLED, "AMOLED Black", Icons.Rounded.Contrast)
                )
                modes.forEach { (mode, label, icon) ->
                    ExpressiveSegmentedRow(
                        title = label,
                        icon = icon,
                        iconContainerColor = if (uiState.themeMode == mode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        iconTint = if (uiState.themeMode == mode) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        trailingContent = {
                            RadioButton(
                                selected = uiState.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) }
                            )
                        },
                        onClick = { viewModel.setThemeMode(mode) }
                    )
                }
            }

            ExpressiveSectionHeader(title = "Navigation Bar")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Liquid Glass Navigation Bar",
                    subtitle = "Translucent frosted capsule bar with specular rim (uses solid surface when off or on low-RAM/older devices)",
                    icon = Icons.Rounded.AutoAwesome,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    trailingContent = {
                        Switch(
                            checked = uiState.liquidGlassNavBar,
                            onCheckedChange = viewModel::setLiquidGlassNavBar
                        )
                    },
                    onClick = { viewModel.setLiquidGlassNavBar(!uiState.liquidGlassNavBar) }
                )
            }

            ExpressiveSectionHeader(title = "Browsing")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Open Links in In-App Custom Tab",
                    subtitle = "Opens saved links in Chrome Custom Tabs instead of external browser",
                    icon = Icons.Rounded.OpenInBrowser,
                    trailingContent = {
                        Switch(
                            checked = uiState.useCustomTabs,
                            onCheckedChange = viewModel::setUseCustomTabs
                        )
                    },
                    onClick = { viewModel.setUseCustomTabs(!uiState.useCustomTabs) }
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ExpressiveSectionHeader(title = "Material You")
                ExpressiveSegmentedGroup {
                    ExpressiveSegmentedRow(
                        title = "Dynamic Color",
                        subtitle = "Adapt surfaces and accents to your wallpaper",
                        icon = Icons.Rounded.Palette,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        trailingContent = {
                            Switch(
                                checked = uiState.dynamicColor,
                                onCheckedChange = viewModel::setDynamicColor
                            )
                        },
                        onClick = { viewModel.setDynamicColor(!uiState.dynamicColor) }
                    )
                }
            }
        }
    }
}
