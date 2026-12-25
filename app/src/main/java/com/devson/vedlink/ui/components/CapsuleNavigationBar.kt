package com.devson.vedlink.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devson.vedlink.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

@Immutable
data class CapsuleNavItem(
    val route: String,
    val label: String,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
    val isCenterAction: Boolean = false
)

@Stable
class FloatingNavScrollBehavior(
    private val enabled: Boolean
) {
    var collapseFraction by mutableFloatStateOf(0f)
        private set

    private val collapseThresholdPx = 120f

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (!enabled) return Offset.Zero
            val dy = available.y
            if (dy < 0f) {
                collapseFraction = (collapseFraction + (-dy / collapseThresholdPx)).coerceIn(0f, 1f)
            } else if (dy > 0f) {
                collapseFraction = (collapseFraction - (dy * 1.35f / collapseThresholdPx)).coerceIn(0f, 1f)
            }
            return Offset.Zero
        }
    }

    fun expand() {
        collapseFraction = 0f
    }
}

@Composable
fun rememberFloatingNavScrollBehavior(enabled: Boolean = true): FloatingNavScrollBehavior {
    return remember(enabled) { FloatingNavScrollBehavior(enabled) }
}

@Composable
fun CapsuleNavigationBar(
    items: List<CapsuleNavItem>,
    currentRoute: String?,
    visible: Boolean,
    liquidGlassEnabled: Boolean,
    backdropLayer: GraphicsLayer?,
    containerOffsetInRoot: Offset,
    scrollBehavior: FloatingNavScrollBehavior,
    onNavigate: (String) -> Unit,
    onCenterActionClick: () -> Unit,
    onTabReselect: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()

    val isDark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val shouldShow = visible && !imeVisible

    val navItems = remember(items) { items.filter { !it.isCenterAction } }
    val activeNavIndex = navItems.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val activeSlotIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    var barWidthPx by remember { mutableFloatStateOf(0f) }
    val slotCount = items.size.coerceAtLeast(1)
    val horizontalInsetPx = with(density) { 6.dp.toPx() }
    val maxRubberBandPx = with(density) { 10.dp.toPx() }
    val collapseDistancePx = with(density) { 112.dp.toPx() }

    val leadingAnim = remember { Animatable(activeSlotIndex.toFloat()) }
    val trailingAnim = remember { Animatable(activeSlotIndex.toFloat()) }
    val rubberBandAnim = remember { Animatable(0f) }

    var isDragging by remember { mutableStateOf(false) }
    var dragHoveredNavIndex by remember { mutableIntStateOf(activeNavIndex) }

    // Sync pill animation on tap/route change
    LaunchedEffect(activeSlotIndex, reducedMotion) {
        if (!isDragging) {
            if (reducedMotion) {
                leadingAnim.snapTo(activeSlotIndex.toFloat())
                trailingAnim.snapTo(activeSlotIndex.toFloat())
            } else {
                val movingRight = activeSlotIndex > leadingAnim.value
                val leadingSpec = spring<Float>(dampingRatio = 0.76f, stiffness = 1600f)
                val trailingSpec = spring<Float>(dampingRatio = 0.82f, stiffness = 1100f)
                launch {
                    leadingAnim.animateTo(
                        activeSlotIndex.toFloat(),
                        if (movingRight) leadingSpec else trailingSpec
                    )
                }
                launch {
                    trailingAnim.animateTo(
                        activeSlotIndex.toFloat(),
                        if (movingRight) trailingSpec else leadingSpec
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = shouldShow,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(180)),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(150)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                .graphicsLayer {
                    translationY = scrollBehavior.collapseFraction * collapseDistancePx
                    alpha = (1f - scrollBehavior.collapseFraction * 0.9f).coerceIn(0f, 1f)
                    translationX = if (reducedMotion) 0f else rubberBandAnim.value
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .height(64.dp)
                    .onSizeChanged { barWidthPx = it.width.toFloat() }
                    .pointerInput(items, activeNavIndex, reducedMotion) {
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                isDragging = true
                                val usableW = (barWidthPx - horizontalInsetPx * 2f).coerceAtLeast(1f)
                                val slotW = usableW / slotCount
                                val rawSlot = ((startOffset.x - horizontalInsetPx) / slotW).coerceIn(
                                    0f,
                                    (slotCount - 1).toFloat()
                                )
                                val nearest = nearestNavSlot(items, rawSlot)
                                dragHoveredNavIndex = navItems.indexOf(items[nearest]).coerceAtLeast(0)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val usableW = (barWidthPx - horizontalInsetPx * 2f).coerceAtLeast(1f)
                                val slotW = usableW / slotCount
                                val rawSlot = (change.position.x - horizontalInsetPx) / slotW - 0.5f
                                val maxSlot = (slotCount - 1).toFloat()

                                val clampedSlot = rawSlot.coerceIn(0f, maxSlot)
                                val targetNavSlot = nearestNavSlot(items, clampedSlot)
                                val newNavIdx = navItems.indexOf(items[targetNavSlot]).coerceAtLeast(0)
                                if (newNavIdx != dragHoveredNavIndex) {
                                    dragHoveredNavIndex = newNavIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }

                                val overshootPx = when {
                                    rawSlot < 0f -> rawSlot * slotW
                                    rawSlot > maxSlot -> (rawSlot - maxSlot) * slotW
                                    else -> 0f
                                }

                                scope.launch {
                                    val dragSpec = spring<Float>(dampingRatio = 0.88f, stiffness = 3600f)
                                    launch {
                                        leadingAnim.animateTo(targetNavSlot.toFloat(), dragSpec)
                                    }
                                    launch {
                                        trailingAnim.animateTo(targetNavSlot.toFloat(), dragSpec)
                                    }
                                    if (!reducedMotion && overshootPx != 0f) {
                                        val damped = tanh(overshootPx / (maxRubberBandPx * 4f)) * maxRubberBandPx
                                        rubberBandAnim.snapTo(damped.coerceIn(-maxRubberBandPx, maxRubberBandPx))
                                    } else if (rubberBandAnim.value != 0f) {
                                        rubberBandAnim.snapTo(0f)
                                    }
                                }
                            },
                            onDragEnd = {
                                isDragging = false
                                val targetItem = navItems.getOrNull(dragHoveredNavIndex)
                                scope.launch {
                                    rubberBandAnim.animateTo(
                                        0f,
                                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 800f)
                                    )
                                }
                                if (targetItem != null) {
                                    if (targetItem.route == currentRoute) {
                                        onTabReselect(targetItem.route)
                                    } else {
                                        onNavigate(targetItem.route)
                                    }
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                scope.launch {
                                    rubberBandAnim.animateTo(0f, spring(stiffness = 800f))
                                    leadingAnim.animateTo(activeSlotIndex.toFloat())
                                    trailingAnim.animateTo(activeSlotIndex.toFloat())
                                }
                            }
                        )
                    }
            ) {
                LiquidGlassBarBackground(
                    shape = CircleShape,
                    liquidGlassEnabled = liquidGlassEnabled,
                    isDark = isDark,
                    backdropLayer = backdropLayer,
                    containerOffsetInRoot = containerOffsetInRoot
                )

                // Continuous sliding & stretching pill indicator
                val pillColor = if (liquidGlassEnabled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }

                if (barWidthPx > 0f) {
                    val usableW = (barWidthPx - horizontalInsetPx * 2f).coerceAtLeast(1f)
                    val slotW = usableW / slotCount
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 6.dp)
                            .graphicsLayer {
                                val minIdx = minOf(leadingAnim.value, trailingAnim.value)
                                val maxIdx = maxOf(leadingAnim.value, trailingAnim.value)
                                val spanSlots = (maxIdx - minIdx) + 1f
                                translationX = horizontalInsetPx + minIdx * slotW
                                scaleX = if (reducedMotion) 1f else spanSlots
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                            }
                            .width(with(density) { slotW.toDp() })
                            .clip(CircleShape)
                            .background(pillColor)
                    )
                }

                // Tab items + centered Add Link FAB
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    items.forEach { item ->
                        if (item.isCenterAction) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    onClick = onCenterActionClick,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = item.filledIcon,
                                            contentDescription = item.label,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            val selected = item.route == currentRoute
                            val contentColor = if (selected) {
                                if (liquidGlassEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            if (selected) onTabReselect(item.route) else onNavigate(item.route)
                                        }
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) item.filledIcon else item.outlinedIcon,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun nearestNavSlot(items: List<CapsuleNavItem>, rawSlot: Float): Int {
    val rounded = rawSlot.roundToInt().coerceIn(0, items.lastIndex)
    if (!items[rounded].isCenterAction) return rounded
    val left = (rounded - 1).coerceAtLeast(0)
    val right = (rounded + 1).coerceAtMost(items.lastIndex)
    return if (abs(rawSlot - left) <= abs(rawSlot - right) && !items[left].isCenterAction) {
        left
    } else if (!items[right].isCenterAction) {
        right
    } else {
        left
    }
}
