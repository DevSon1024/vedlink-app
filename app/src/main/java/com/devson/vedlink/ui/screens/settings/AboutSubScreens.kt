package com.devson.vedlink.ui.screens.settings

import android.os.Build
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devson.vedlink.BuildConfig
import com.devson.vedlink.ui.components.ExpressiveCard
import com.devson.vedlink.ui.components.ExpressiveScaffold
import com.devson.vedlink.ui.components.ExpressiveSectionHeader
import com.devson.vedlink.ui.components.ExpressiveSegmentedGroup
import com.devson.vedlink.ui.components.ExpressiveSegmentedRow
import com.devson.vedlink.ui.theme.appSurfaces

@Composable
fun PrivacyPolicyScreen(onNavigateBack: () -> Unit) {
    ExpressiveScaffold(
        title = "Privacy Policy",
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
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Your Data Stays Yours",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "VedLink is designed from the ground up as an offline-first application. We do not operate user accounts, telemetry servers, analytics SDKs, or ad networks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ExpressiveSectionHeader(title = "Data & Permissions")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Zero Telemetry & Zero Tracking",
                    subtitle = "No analytics, crashlytics, advertising IDs, or behavioral profiling are collected.",
                    icon = Icons.Rounded.CloudOff,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                ExpressiveSegmentedRow(
                    title = "100% Local Database",
                    subtitle = "Links, folders, tags, and notes are stored locally on your device in Room SQLite and DataStore.",
                    icon = Icons.Rounded.Lock
                )
                ExpressiveSegmentedRow(
                    title = "Direct Network Requests",
                    subtitle = "Internet access is used solely to fetch link titles, favicons, preview images, and Reader Mode text for URLs you save.",
                    icon = Icons.Rounded.Public
                )
                ExpressiveSegmentedRow(
                    title = "User-Controlled Backups",
                    subtitle = "JSON and HTML bookmark exports are written only to locations you explicitly choose via Android's file picker.",
                    icon = Icons.Rounded.Backup
                )
            }
        }
    }
}

@Immutable
private data class OpenSourceLibrary(
    val name: String,
    val author: String,
    val licenseName: String,
    val summary: String
)

private val openSourceLibraries = listOf(
    OpenSourceLibrary(
        name = "AndroidX Jetpack & Compose",
        author = "The Android Open Source Project",
        licenseName = "Apache-2.0",
        summary = "Core KTX, Lifecycle, Activity Compose, Navigation Compose, Material 3, Room, WorkManager, DataStore, and Browser Custom Tabs."
    ),
    OpenSourceLibrary(
        name = "Dagger Hilt",
        author = "Google LLC",
        licenseName = "Apache-2.0",
        summary = "Compile-time dependency injection for Android and ViewModels."
    ),
    OpenSourceLibrary(
        name = "Kotlin & Kotlinx Coroutines",
        author = "JetBrains s.r.o.",
        licenseName = "Apache-2.0",
        summary = "Kotlin standard library and structured concurrency primitives."
    ),
    OpenSourceLibrary(
        name = "OkHttp",
        author = "Square, Inc.",
        licenseName = "Apache-2.0",
        summary = "HTTP client for streaming link metadata and Reader Mode extraction."
    ),
    OpenSourceLibrary(
        name = "Coil Compose",
        author = "Coil Contributors",
        licenseName = "Apache-2.0",
        summary = "Asynchronous image loading and memory/disk caching for link previews and favicons."
    ),
    OpenSourceLibrary(
        name = "Jsoup",
        author = "Jonathan Hedley",
        licenseName = "MIT",
        summary = "HTML parser used for OpenGraph/meta extraction, Reader Mode, and Netscape HTML bookmarks."
    ),
    OpenSourceLibrary(
        name = "Gson",
        author = "Google LLC",
        licenseName = "Apache-2.0",
        summary = "JSON serialization for oEmbed fast-paths and VedLink JSON backups."
    ),
    OpenSourceLibrary(
        name = "ZXing Core",
        author = "ZXing Authors",
        licenseName = "Apache-2.0",
        summary = "On-device QR code bitmap generation for sharing links."
    )
)

@Composable
fun OpenSourceLicensesScreen(onNavigateBack: () -> Unit) {
    var selectedLibrary by remember { mutableStateOf<OpenSourceLibrary?>(null) }

    ExpressiveScaffold(
        title = "Open Source Licenses",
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
            ExpressiveSectionHeader(title = "Third-Party Libraries (${openSourceLibraries.size})")
            ExpressiveSegmentedGroup {
                openSourceLibraries.forEach { lib ->
                    ExpressiveSegmentedRow(
                        title = lib.name,
                        subtitle = lib.author,
                        icon = Icons.Rounded.Code,
                        trailingContent = {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.appSurfaces.nestedContainer
                            ) {
                                Text(
                                    text = lib.licenseName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        },
                        onClick = { selectedLibrary = lib }
                    )
                }
            }
        }
    }

    selectedLibrary?.let { lib ->
        AlertDialog(
            onDismissRequest = { selectedLibrary = null },
            containerColor = MaterialTheme.appSurfaces.cardContainer,
            shape = RoundedCornerShape(28.dp),
            title = { Text(lib.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Author: ${lib.author}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "License: ${lib.licenseName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = lib.summary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedLibrary = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun AppInfoScreen(onNavigateBack: () -> Unit) {
    ExpressiveScaffold(
        title = "App Info",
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
            ExpressiveSectionHeader(title = "Application")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Version",
                    subtitle = "${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                    icon = Icons.Rounded.Code
                )
                ExpressiveSegmentedRow(
                    title = "Package Name",
                    subtitle = BuildConfig.APPLICATION_ID,
                    icon = Icons.Rounded.Storage
                )
                ExpressiveSegmentedRow(
                    title = "Build Type",
                    subtitle = BuildConfig.BUILD_TYPE.replaceFirstChar { it.uppercase() },
                    icon = Icons.Rounded.Code
                )
            }

            ExpressiveSectionHeader(title = "Environment")
            ExpressiveSegmentedGroup {
                ExpressiveSegmentedRow(
                    title = "Android Version",
                    subtitle = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    icon = Icons.Rounded.Storage
                )
                ExpressiveSegmentedRow(
                    title = "Database Schema",
                    subtitle = "Room SQLite v8 (5 core entities)",
                    icon = Icons.Rounded.Storage
                )
            }
        }
    }
}
