package com.zerrio.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Silky-smooth, draggable right-edge fast scrollbar for long LazyColumn lists (e.g., 3,000+ chapters).
 * Uses sub-pixel scroll interpolation for the thumb and coalesced snapshotFlow updates during drags
 * so scrubbing never stutters or fights the pointer.
 */
@Composable
fun LazyListFastScrollBar(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    headerItemCount: Int = 0,
    labelProvider: ((itemIndex: Int) -> String?)? = null
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragTargetIndex by remember { mutableIntStateOf(-1) }
    var showBar by remember { mutableStateOf(false) }

    val totalItems by remember { derivedStateOf { listState.layoutInfo.totalItemsCount } }
    val visibleItems by remember { derivedStateOf { listState.layoutInfo.visibleItemsInfo.size } }

    // Sub-pixel smooth scroll fraction while scrolling normally
    val scrollFraction by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo
            if (total <= visible.size || visible.isEmpty()) {
                0f
            } else {
                val first = visible.first()
                val avgSize = visible.sumOf { it.size }.toFloat() / visible.size
                val itemFraction = if (avgSize > 0f) {
                    (listState.firstVisibleItemScrollOffset / avgSize).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val denom = (total - visible.size).coerceAtLeast(1).toFloat()
                ((first.index + itemFraction) / denom).coerceIn(0f, 1f)
            }
        }
    }

    // Coalesce drag targets through a single collector so rapid drags never spawn overlapping coroutines
    LaunchedEffect(listState) {
        snapshotFlow { dragTargetIndex }
            .distinctUntilChanged()
            .filter { it >= 0 }
            .collect { target ->
                listState.scrollToItem(target)
            }
    }

    val isScrolling by remember { derivedStateOf { listState.isScrollInProgress } }
    LaunchedEffect(isScrolling, isDragging) {
        if (isScrolling || isDragging) {
            showBar = true
        } else if (showBar) {
            delay(1300)
            showBar = false
        }
    }

    if (totalItems <= visibleItems + 4) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(34.dp)
            .padding(vertical = 8.dp)
    ) {
        val trackHeightPx = with(density) { maxHeight.toPx() }
        val thumbHeightDp = 42.dp
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
        val maxOffsetPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)

        val displayFraction = if (isDragging) dragFraction else scrollFraction
        val thumbOffsetY = (displayFraction * maxOffsetPx).roundToInt()

        val activeIndex = (displayFraction * (totalItems - 1)).roundToInt()
            .coerceIn(0, (totalItems - 1).coerceAtLeast(0))

        val thumbWidth by animateDpAsState(
            targetValue = if (isDragging) 9.dp else 5.dp,
            animationSpec = tween(120),
            label = "scrollbar_width"
        )

        AnimatedVisibility(
            visible = showBar || isDragging,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(34.dp)
                    .pointerInput(totalItems, maxOffsetPx) {
                        detectTapGestures { offset ->
                            val frac = ((offset.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                            val target = (frac * (totalItems - 1)).roundToInt()
                                .coerceIn(0, (totalItems - 1).coerceAtLeast(0))
                            scope.launch { listState.scrollToItem(target) }
                        }
                    }
                    .pointerInput(totalItems, maxOffsetPx) {
                        detectVerticalDragGestures(
                            onDragStart = { start ->
                                isDragging = true
                                val frac = ((start.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                                dragFraction = frac
                                dragTargetIndex = (frac * (totalItems - 1)).roundToInt()
                                    .coerceIn(0, (totalItems - 1).coerceAtLeast(0))
                            },
                            onDragEnd = {
                                isDragging = false
                                dragTargetIndex = -1
                            },
                            onDragCancel = {
                                isDragging = false
                                dragTargetIndex = -1
                            },
                            onVerticalDrag = { change, _ ->
                                change.consume()
                                val frac = ((change.position.y - thumbHeightPx / 2f) / maxOffsetPx).coerceIn(0f, 1f)
                                dragFraction = frac
                                dragTargetIndex = (frac * (totalItems - 1)).roundToInt()
                                    .coerceIn(0, (totalItems - 1).coerceAtLeast(0))
                            }
                        )
                    }
            ) {
                // Subtle slim track groove
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 5.dp)
                        .width(3.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                )

                // Sleek draggable thumb
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(0, thumbOffsetY) }
                        .padding(end = 4.dp)
                        .width(thumbWidth)
                        .height(thumbHeightDp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isDragging) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        )
                )

                // Floating chapter indicator pill while scrubbing
                if (isDragging && labelProvider != null) {
                    val label = labelProvider((activeIndex - headerItemCount).coerceAtLeast(0))
                    if (!label.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset { IntOffset((-42.dp.toPx()).roundToInt(), thumbOffsetY + 6) }
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
