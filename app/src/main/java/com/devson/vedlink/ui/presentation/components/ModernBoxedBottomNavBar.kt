package com.devson.vedlink.ui.presentation.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devson.vedlink.ui.presentation.navigation.Screen

data class ModernNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

@Composable
fun ModernBoxedBottomNavBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    ModernBoxedBottomNavBar(
        currentRoute = currentRoute,
        isNavBarTransparent = false,
        onNavigate = onNavigate,
        onCaptureClick = {}
    )
}

@Composable
fun ModernBoxedBottomNavBar(
    currentRoute: String?,
    isNavBarTransparent: Boolean = false,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    onCaptureClick: () -> Unit = {}
) {
    val leftItems = remember {
        listOf(
            ModernNavItem(Screen.Home.route, "Home", Icons.Outlined.Home, Icons.Filled.Home),
            ModernNavItem(Screen.SavedLinks.route, "Saved", Icons.Outlined.Bookmarks, Icons.Filled.Bookmarks)
        )
    }

    val rightItems = remember {
        listOf(
            ModernNavItem(Screen.Notes.route, "Notes", Icons.Outlined.Description, Icons.Filled.Description),
            ModernNavItem(Screen.Library.route, "Library", Icons.Outlined.FolderSpecial, Icons.Filled.FolderSpecial)
        )
    }

    val dockShape = RoundedCornerShape(32.dp)
    val backgroundColor = if (isNavBarTransparent) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 12.dp,
                    shape = dockShape,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                ),
            shape = dockShape,
            color = backgroundColor,
            tonalElevation = 4.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left 2 items (Home, Saved)
                leftItems.forEach { item ->
                    val isSelected = currentRoute == item.route
                    ModernBoxedNavItem(
                        item = item,
                        isSelected = isSelected,
                        onClick = {
                            if (currentRoute != item.route) {
                                onNavigate(item.route)
                            }
                        }
                    )
                }

                // Prominent Center Capture Action (Does not overlap content or navigation)
                Surface(
                    onClick = onCaptureClick,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Capture Link or Note",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Right 2 items (Notes, Library)
                rightItems.forEach { item ->
                    val isSelected = currentRoute == item.route || 
                        (item.route == Screen.Library.route && currentRoute in listOf(Screen.Folders.route, Screen.Favorites.route))
                    ModernBoxedNavItem(
                        item = item,
                        isSelected = isSelected,
                        onClick = {
                            if (currentRoute != item.route) {
                                onNavigate(item.route)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernBoxedNavItem(
    item: ModernNavItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    val pillContainerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pillContainerColor"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "contentColor"
    )

    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "iconScale"
    )

    val horizontalPadding by animateDpAsState(
        targetValue = if (isSelected) 12.dp else 8.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "horizontalPadding"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(22.dp),
        color = pillContainerColor,
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isSelected) item.selectedIcon else item.icon,
                contentDescription = item.label,
                modifier = Modifier
                    .size(20.dp)
                    .scale(iconScale),
                tint = contentColor
            )

            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn(spring(dampingRatio = Spring.DampingRatioLowBouncy)) +
                        expandHorizontally(spring(dampingRatio = Spring.DampingRatioLowBouncy)),
                exit = fadeOut(tween(150)) + shrinkHorizontally(tween(150))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = contentColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}