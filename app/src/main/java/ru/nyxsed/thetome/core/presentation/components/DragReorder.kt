package ru.nyxsed.thetome.core.presentation.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex

/**
 * Reordering of a part of a lazy list: hold an item and drag it. Items change places while the
 * finger moves, the new order is reported once, when the finger is lifted.
 * Items whose keys are not in [keys] (headers and so on) stay where they are.
 */
class DragReorderState<T : Any>(val listState: LazyListState, initial: List<T>) {
    var keys by mutableStateOf(initial)
    var draggingKey by mutableStateOf<T?>(null)
        private set

    /** Where the top of the dragged item is, in the coordinates of the list. */
    private var draggedTop by mutableFloatStateOf(0f)

    /** The layout the latest move was made from: no more moves until the list is laid out again. */
    private var movedFrom: LazyListLayoutInfo? = null
    private var orderChanged = false

    private fun itemOf(key: Any?): LazyListItemInfo? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun start(y: Float): Boolean {
        val item = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return false
        draggingKey = keys.firstOrNull { it == item.key } ?: return false
        draggedTop = item.offset.toFloat()
        movedFrom = null
        orderChanged = false
        return true
    }

    fun drag(deltaY: Float) {
        if (draggingKey == null) return
        draggedTop += deltaY
        moveIfPassed()
    }

    private fun moveIfPassed() {
        val layout = listState.layoutInfo
        if (layout === movedFrom) return
        val dragged = itemOf(draggingKey) ?: return
        val center = draggedTop + dragged.size / 2f
        val target = layout.visibleItemsInfo.firstOrNull {
            it.key != draggingKey && it.key in keys && center >= it.offset && center < it.offset + it.size
        } ?: return
        val from = keys.indexOfFirst { it == draggingKey }
        val to = keys.indexOfFirst { it == target.key }
        movedFrom = layout
        orderChanged = true
        // without this the list follows the first visible item when it is the one that moves
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        keys = keys.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Scrolls the list while the dragged item is held beyond its edge. */
    suspend fun autoScroll() {
        while (draggingKey != null) {
            withFrameNanos { }
            val size = itemOf(draggingKey)?.size ?: continue
            val layout = listState.layoutInfo
            val above = draggedTop - layout.viewportStartOffset
            val below = draggedTop + size - layout.viewportEndOffset
            val overshoot = if (above < 0) above else if (below > 0) below else continue
            if (listState.scrollBy(overshoot * 0.2f) != 0f) moveIfPassed()
        }
    }

    /** Returns the new order, or null if nothing has moved. */
    fun finish(): List<T>? {
        draggingKey = null
        return keys.takeIf { orderChanged }.also { orderChanged = false }
    }

    fun offsetOf(key: Any): Float = itemOf(key)?.let { draggedTop - it.offset } ?: 0f
}

/** [keys] is the stored order, the list is reset to it whenever it changes. */
@Composable
fun <T : Any> rememberDragReorderState(listState: LazyListState, keys: List<T>): DragReorderState<T> {
    val state = remember(listState) { DragReorderState(listState, keys) }
    var stored by remember { mutableStateOf(keys) }
    if (stored != keys) {
        stored = keys
        state.keys = keys
    }
    LaunchedEffect(state.draggingKey) { state.autoScroll() }
    return state
}

/** For the lazy list itself: its items may leave the screen while being dragged over. */
@Composable
fun <T : Any> Modifier.dragReorder(state: DragReorderState<T>, onReordered: (List<T>) -> Unit): Modifier {
    val haptic = LocalHapticFeedback.current
    val report by rememberUpdatedState(onReordered)
    return pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            if (!state.start(press.position.y)) return@awaitEachGesture
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                do {
                    // taken before the list and its items see it: no scrolling and no click
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    state.drag(change.positionChange().y)
                    change.consume()
                } while (change.pressed)
            } finally {
                state.finish()?.let { report(it) }
            }
        }
    }
}

/** For an item that can be dragged. */
fun <T : Any> Modifier.draggedItem(state: DragReorderState<T>, key: T): Modifier =
    if (state.draggingKey == key) {
        zIndex(1f).graphicsLayer {
            translationY = state.offsetOf(key)
            scaleX = 1.03f
            scaleY = 1.03f
        }
    } else {
        this
    }
