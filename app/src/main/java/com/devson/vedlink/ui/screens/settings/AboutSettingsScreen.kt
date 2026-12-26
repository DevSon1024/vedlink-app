package com.devson.vedlink.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devson.vedlink.BuildConfig
import com.devson.vedlink.ui.components.ExpressiveCard
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.components.ExpressiveSectionHeader
import com.devson.vedlink.ui.components.ExpressiveSegmentedGroup
import com.devson.vedlink.ui.components.ExpressiveSegmentedRow

@Composable
fun AboutSettingsScreen(
    onNavigateBack: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val context = LocalContext.current

    ExpressiveScaffold(
        title = "About VedLink",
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
            ExpressiveCard(
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "VedLink",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "High-performance, offline-first Android link manager and personal knowledge workspace.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ExpressiveSectionHeader(title = "Privacy & Legal")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Privacy Policy",
                    subtitle = "100% local storage, zero tracking or telemetry",
                    icon = Icons.Rounded.PrivacyTip,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                    showChevron = true,
                    onClick = onOpenPrivacyPolicy
                )
            }

            ExpressiveSectionHeader(title = "Open Source & Details")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Open Source Licenses",
                    subtitle = "Jetpack, Compose, Room, Hilt, OkHttp, Coil, Jsoup, ZXing",
                    icon = Icons.Rounded.Verified,
                    showChevron = true,
                    onClick = onOpenLicenses
                )
                ExpressiveSegmentedRow(
                    title = "App Info & Build",
                    subtitle = "Package, SDK, database version, and architecture",
                    icon = Icons.Rounded.Info,
                    showChevron = true,
                    onClick = onOpenAppInfo
                )
                ExpressiveSegmentedRow(
                    title = "Source Code on GitHub",
                    subtitle = "github.com/devson/vedlink",
                    icon = Icons.Rounded.Code,
                    showChevron = true,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/devson/vedlink"))
                            )
                        }
                    }
                )
            }
        }
    }
}
