package com.devson.vedlink.ui.presentation.screens

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import com.devson.vedlink.ui.presentation.components.SettingsCard
import com.devson.vedlink.ui.presentation.components.SettingsDivider
import com.devson.vedlink.ui.presentation.components.SettingsNavRow
import com.devson.vedlink.ui.presentation.components.SettingsSectionLabel
import com.devson.vedlink.ui.presentation.components.SettingsSwitchItem
import com.devson.vedlink.ui.viewmodel.SettingsViewModel
import com.devson.vedlink.ui.theme.AppThemePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val isDark        by settingsViewModel.isDarkTheme.collectAsStateWithLifecycle()
    val dynamicColor  by settingsViewModel.dynamicColor.collectAsStateWithLifecycle()
    val selectedPalette by settingsViewModel.selectedPalette.collectAsStateWithLifecycle()
    val navBarTransparent by settingsViewModel.isNavBarTransparent.collectAsStateWithLifecycle()
    val isLiquidGlassEnabled by settingsViewModel.isLiquidGlassEnabled.collectAsStateWithLifecycle()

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

    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    //  Theme picker dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            shape = MaterialTheme.shapes.small,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text("Dark Theme", style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(modifier = Modifier.selectableGroup()) {
                    ThemeOption(
                        text        = "Light",
                        selected    = isDark == false,
                        icon        = Icons.Default.LightMode,
                        onClick     = {
                            settingsViewModel.setDarkTheme(false)
                            showThemeDialog = false
                        }
                    )
                    ThemeOption(
                        text        = "Dark",
                        selected    = isDark == true,
                        icon        = Icons.Default.DarkMode,
                        onClick     = {
                            settingsViewModel.setDarkTheme(true)
                            showThemeDialog = false
                        }
                    )
                    ThemeOption(
                        text        = "System Default",
                        selected    = isDark == null,
                        icon        = Icons.Default.SettingsBrightness,
                        onClick     = {
                            settingsViewModel.resetDarkTheme()
                            showThemeDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    //  Language picker dialog
    if (showLanguageDialog) {
        val currentLocales = AppCompatDelegate.getApplicationLocales()
        val isMarathi = currentLocales.toLanguageTags().contains("mr")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            shape = MaterialTheme.shapes.small,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text("Language", style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(modifier = Modifier.selectableGroup()) {
                    ThemeOption(
                        text        = "English",
                        selected    = !isMarathi,
                        icon        = Icons.Default.Check,
                        onClick     = {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                            showLanguageDialog = false
                        }
                    )
                    ThemeOption(
                        text        = "मराठी (Marathi)",
                        selected    = isMarathi,
                        icon        = Icons.Default.Check,
                        onClick     = {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("mr"))
                            showLanguageDialog = false
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Close") }
            }
        )
    }

    //  Main scaffold
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Appearance Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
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
            Spacer(Modifier.height(4.dp))

            //  Colour preview strip 
            ColorPreviewStrip()

            Spacer(Modifier.height(20.dp))

            //  COLOUR PALETTE section
            SettingsSectionLabel("Colour Palette")
            PalettePickerGrid(
                selected    = selectedPalette,
                isDark      = isDark ?: false,
                onSelect    = { settingsViewModel.setSelectedPalette(it) }
            )
 
            Spacer(Modifier.height(24.dp))
 
            //  THEME section 
            SettingsSectionLabel("Theme")
            SettingsCard {
                SettingsNavRow(
                    icon     = when (isDark) {
                        true  -> Icons.Default.DarkMode
                        false -> Icons.Default.LightMode
                        else  -> Icons.Default.SettingsBrightness
                    },
                    title    = "Dark Theme",
                    subtitle = when (isDark) {
                        true  -> "Dark"
                        false -> "Light"
                        null  -> "System Default"
                    },
                    onClick  = { showThemeDialog = true }
                )
 
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsDivider()
                    SettingsSwitchItem(
                        icon      = Icons.Default.Palette,
                        title     = "Dynamic Colour",
                        subtitle  = "Use wallpaper colours (Android 12+)",
                        checked   = dynamicColor,
                        onCheckedChange = { settingsViewModel.setDynamicColor(it) }
                    )
                }
 
                SettingsDivider()
                SettingsSwitchItem(
                    icon      = Icons.Default.WebAsset,
                    title     = "Transparent Navigation Bar",
                    subtitle  = "Content scrolls behind the system nav bar",
                    checked   = navBarTransparent,
                    onCheckedChange = { settingsViewModel.setNavBarTransparent(it) }
                )

                SettingsDivider()
                SettingsSwitchItem(
                    icon      = Icons.Default.BlurOn,
                    title     = "Liquid Glass Navigation Bar",
                    subtitle  = "Blur backdrop and semi-transparent glass capsule (disable for solid color)",
                    checked   = isLiquidGlassEnabled,
                    onCheckedChange = { settingsViewModel.setLiquidGlassEnabled(it) }
                )
            }
 
            Spacer(Modifier.height(24.dp))
 
            //  LANGUAGE section 
            SettingsSectionLabel("Language")
            SettingsCard {
                val currentLocales = AppCompatDelegate.getApplicationLocales()
                val isMarathi = currentLocales.toLanguageTags().contains("mr")
                SettingsNavRow(
                    icon     = Icons.Default.Language,
                    title    = "Display Language",
                    subtitle = if (isMarathi) "मराठी" else "English",
                    onClick  = { showLanguageDialog = true }
                )
            }
 
            Spacer(Modifier.height(24.dp))

            //  INFO chip
            Surface(
                modifier       = Modifier.fillMaxWidth(),
                shape          = MaterialTheme.shapes.extraSmall,
                color          = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier              = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint     = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text  = "App may restart when changing language",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

//  Palette Picker Grid

@Composable
private fun PalettePickerGrid(
    selected: AppThemePalette,
    isDark: Boolean,
    onSelect: (AppThemePalette) -> Unit
) {
    // Lay out in rows of 2
    val palettes = AppThemePalette.entries
    val rows = palettes.chunked(2)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { palette ->
                    PaletteCard(
                        palette  = palette,
                        isDark   = isDark,
                        isSelected = palette == selected,
                        modifier   = Modifier.weight(1f),
                        onClick    = { onSelect(palette) }
                    )
                }
                // Fill blank slot in last row if odd count
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PaletteCard(
    palette: AppThemePalette,
    isDark: Boolean,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val primary   = if (isDark) palette.darkPrimary   else palette.lightPrimary
    val secondary = if (isDark) palette.darkSecondary else palette.lightSecondary

    val borderWidth by animateDpAsState(
        targetValue   = if (isSelected) 2.5.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label         = "paletteBorder"
    )
    val borderColor by animateColorAsState(
        targetValue   = if (isSelected) primary else Color.Transparent,
        animationSpec = tween(250),
        label         = "paletteBorderColor"
    )

    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .border(borderWidth, borderColor, MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onClick),
        shape          = MaterialTheme.shapes.extraSmall,
        color          = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = if (isSelected) 4.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Swatch row: gradient bar of primary + secondary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.horizontalGradient(listOf(primary, secondary))
                    )
            ) {
                if (isSelected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint     = Color.White,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .size(18.dp)
                    )
                }
            }

            // Palette name row (emoji removed, dot accent used instead)
            Row(
                verticalAlignment      = Alignment.CenterVertically,
                horizontalArrangement  = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(primary)
                )
                Text(
                    text  = palette.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) primary
                            else MaterialTheme.colorScheme.onSurface
                )
            }

            // Dot accents row
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(primary)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(secondary)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.4f))
                )
            }
        }
    }
}

//  Shared private composables

@Composable
private fun ColorPreviewStrip() {
    val swatches = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer,
        MaterialTheme.colorScheme.surfaceContainerHigh,
        MaterialTheme.colorScheme.outline,
    )

    Surface(
        modifier       = Modifier.fillMaxWidth(),
        shape          = MaterialTheme.shapes.extraSmall,
        color          = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text  = "Current Palette",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                swatches.forEach { raw ->
                    val animColor by animateColorAsState(
                        targetValue   = raw,
                        animationSpec = tween(400),
                        label         = "swatchAnim"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(animColor)
                    )
                }
            }
        }
    }
}


@Composable
private fun ThemeOption(
    text: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier          = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = null,
            modifier           = Modifier.size(20.dp),
            tint               = if (selected) MaterialTheme.colorScheme.primary
                                 else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        RadioButton(selected = selected, onClick = null)
    }
}
