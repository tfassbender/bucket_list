package com.tfassbender.bucketlist.ui.common

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.tfassbender.bucketlist.R
import com.tfassbender.bucketlist.domain.afterIdInOrder
import com.tfassbender.bucketlist.ui.theme.AppTheme
import com.tfassbender.bucketlist.ui.theme.Dimens

/**
 * Drag-and-drop reordering by handle (lists on the home page, items on the list page); the port of the
 * web's SortableList (dnd-kit). The result is reported as "move X after Y" ([onMove], null = to the top),
 * never as a full order (doc/sync.md, "Reorder"). Screen readers get "move up/down" actions on the handle.
 *
 * [row] draws one entry; it gets whether the entry is being dragged and the handle to place.
 */
@Composable
fun <T> SortableColumn(
    items: List<T>,
    key: (T) -> String,
    handleLabel: @Composable (T) -> String,
    onMove: (id: String, afterId: String?) -> Unit,
    gap: Dp = Dimens.space2,
    row: @Composable (item: T, dragging: Boolean, handle: @Composable () -> Unit) -> Unit,
) {
    val byKey = items.associateBy(key)
    var dragOrder by remember { mutableStateOf<List<String>?>(null) }
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val order = (dragOrder ?: items.map(key)).filter { it in byKey }
    val currentOrder by rememberUpdatedState(order)
    val currentItems by rememberUpdatedState(items)
    val currentOnMove by rememberUpdatedState(onMove)
    val gapPx = with(LocalDensity.current) { gap.toPx() }
    val moveUp = stringResource(R.string.app_sortable_moveUp)
    val moveDown = stringResource(R.string.app_sortable_moveDown)

    fun moveTo(itemKey: String, keys: List<String>) {
        if (keys != currentItems.map(key)) currentOnMove(itemKey, afterIdInOrder(keys, itemKey))
    }

    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        order.forEachIndexed { index, itemKey ->
            key(itemKey) {
                val item = byKey.getValue(itemKey)
                val dragging = itemKey == draggedKey
                val label = handleLabel(item)
                val handle: @Composable () -> Unit = {
                    val colors = AppTheme.colors
                    Box(
                        Modifier
                            .width(Dimens.check)
                            .height(Dimens.touch)
                            .semantics {
                                contentDescription = label
                                customActions = listOfNotNull(
                                    if (index > 0) CustomAccessibilityAction(moveUp) {
                                        moveTo(itemKey, currentOrder.toMutableList().apply { add(index - 1, removeAt(index)) }); true
                                    } else null,
                                    if (index < order.lastIndex) CustomAccessibilityAction(moveDown) {
                                        moveTo(itemKey, currentOrder.toMutableList().apply { add(index + 1, removeAt(index)) }); true
                                    } else null,
                                )
                            }
                            .pointerInput(itemKey) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragOrder = currentOrder
                                        draggedKey = itemKey
                                        offset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        offset += amount.y
                                        val keys = dragOrder?.toMutableList() ?: return@detectDragGestures
                                        var i = keys.indexOf(itemKey)
                                        // Swap with a neighbour once the row is dragged over half of it.
                                        while (i < keys.lastIndex && offset > ((heights[keys[i + 1]] ?: 0) + gapPx) / 2f) {
                                            offset -= (heights[keys[i + 1]] ?: 0) + gapPx
                                            keys.add(i + 1, keys.removeAt(i))
                                            i++
                                        }
                                        while (i > 0 && offset < -((heights[keys[i - 1]] ?: 0) + gapPx) / 2f) {
                                            offset += (heights[keys[i - 1]] ?: 0) + gapPx
                                            keys.add(i - 1, keys.removeAt(i))
                                            i--
                                        }
                                        dragOrder = keys
                                    },
                                    onDragEnd = {
                                        dragOrder?.let { moveTo(itemKey, it) }
                                        dragOrder = null
                                        draggedKey = null
                                        offset = 0f
                                    },
                                    onDragCancel = {
                                        dragOrder = null
                                        draggedKey = null
                                        offset = 0f
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        FaIcon(R.drawable.fa_grip_vertical, tint = if (dragging) Color.Unspecified else colors.textFaint)
                    }
                }
                Box(
                    Modifier
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging) offset else 0f }
                        .onSizeChanged { heights[itemKey] = it.height },
                ) {
                    row(item, dragging, handle)
                }
            }
        }
    }
}
