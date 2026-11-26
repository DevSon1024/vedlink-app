package com.devson.vedlink.ui.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class SelectionActionItem(
    val icon: ImageVector,
    val label: String,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

@Immutable
data class SelectionBottomBarConfig(
    val isSelectionMode: Boolean = false,
    val actions: List<SelectionActionItem> = emptyList()
)

@Composable
fun CapsuleSelectionBar(
    visible: Boolean,
    actions: List<SelectionActionItem>,
    modifier: Modifier = Modifier,
    liquidGlassEnabled: Boolean = true,
    backdropLayer: GraphicsLayer? = null,
    containerOffsetInRoot: Offset = Offset.Zero
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var pillOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var pillSizePx by remember { mutableStateOf(IntSize.Zero) }
    val barBorderBrush = rememberLiquidGlassBorderBrush(
        isDark = isDark,
        liquidGlassEnabled = liquidGlassEnabled
    )

    AnimatedVisibility(
        visible = visible && actions.isNotEmpty(),
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it }
        ) + fadeIn(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        ) + scaleIn(
            animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
            initialScale = 0.90f
        ),
        exit = slideOutVertically(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
            targetOffsetY = { it }
        ) + fadeOut(
            animationSpec = spring(stiffness = Spring.StiffnessMedium)
        ) + scaleOut(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium),
            targetScale = 0.90f
        ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 12.dp, start = 14.dp, end = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = if (liquidGlassEnabled) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, barBorderBrush),
                tonalElevation = if (liquidGlassEnabled) 0.dp else 6.dp,
                shadowElevation = if (liquidGlassEnabled) 12.dp else 10.dp,
                modifier = Modifier
                    .wrapContentWidth()
                    .onGloballyPositioned { coords ->
                        pillOffsetInRoot = coords.positionInRoot()
                        pillSizePx = coords.size
                    }
            ) {
                Box(
                    modifier = Modifier
                        .wrapContentWidth()
                        .clip(CircleShape)
                ) {
                    LiquidGlassBarBackground(
                        liquidGlassEnabled = liquidGlassEnabled,
                        isDark = isDark,
                        backdropLayer = backdropLayer,
                        pillOffsetInRoot = pillOffsetInRoot,
                        containerOffsetInRoot = containerOffsetInRoot,
                        pillSizePx = pillSizePx
                    )

                    Row(
                        modifier = Modifier
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = 0.65f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        actions.forEach { action ->
                            SelectionActionColumn(action = action)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionActionColumn(
    action: SelectionActionItem
) {
    val contentColor = if (action.isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true)
            ) { action.onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = action.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = action.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}
