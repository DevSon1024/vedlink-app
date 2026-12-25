package com.devson.vedlink.ui.theme

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.devson.vedlink.data.preferences.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = VedLinkPrimaryLight,
    onPrimary = VedLinkOnPrimaryLight,
    primaryContainer = VedLinkPrimaryContainerLight,
    onPrimaryContainer = VedLinkOnPrimaryContainerLight,
    secondary = VedLinkSecondaryLight,
    secondaryContainer = VedLinkSecondaryContainerLight,
    onSecondaryContainer = VedLinkOnSecondaryContainerLight,
    background = VedLinkBackgroundLight,
    surface = VedLinkSurfaceLight,
    surfaceContainerLowest = VedLinkSurfaceLowestLight,
    surfaceContainerLow = VedLinkSurfaceLowLight,
    surfaceContainer = VedLinkSurfaceContainerLight,
    surfaceContainerHigh = VedLinkSurfaceHighLight,
    surfaceContainerHighest = VedLinkSurfaceHighestLight,
    outlineVariant = VedLinkOutlineVariantLight
)

private val DarkColorScheme = darkColorScheme(
    primary = VedLinkPrimaryDark,
    onPrimary = VedLinkOnPrimaryDark,
    primaryContainer = VedLinkPrimaryContainerDark,
    onPrimaryContainer = VedLinkOnPrimaryContainerDark,
    secondary = VedLinkSecondaryDark,
    secondaryContainer = VedLinkSecondaryContainerDark,
    onSecondaryContainer = VedLinkOnSecondaryContainerDark,
    background = VedLinkBackgroundDark,
    surface = VedLinkSurfaceDark,
    surfaceContainerLow = VedLinkSurfaceLowDark,
    surfaceContainer = VedLinkSurfaceContainerDark,
    surfaceContainerHigh = VedLinkSurfaceHighDark,
    surfaceContainerHighest = VedLinkSurfaceHighestDark,
    outlineVariant = VedLinkOutlineVariantDark
)

val LocalReducedMotion = staticCompositionLocalOf { false }

val VedLinkShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VedLinkTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val colorScheme = if (themeMode == ThemeMode.AMOLED) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0E0E10),
            surfaceContainer = Color(0xFF17171A),
            surfaceContainerHigh = Color(0xFF1E1E22),
            surfaceContainerHighest = Color(0xFF26262B)
        )
    } else {
        baseScheme
    }

    val appSurfaces = remember(colorScheme) { resolveAppSurfaceTokens(colorScheme) }
    val context = LocalContext.current
    val isReducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(
        LocalAppSurfaceTokens provides appSurfaces,
        LocalReducedMotion provides isReducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = VedLinkShapes,
            content = content
        )
    }
}
