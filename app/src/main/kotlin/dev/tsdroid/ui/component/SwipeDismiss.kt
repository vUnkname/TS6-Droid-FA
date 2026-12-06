package dev.tsdroid.ui.component

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.tsdroid.ui.theme.GlisseMotion
import kotlinx.coroutines.launch

/** How far a panel is held down by the finger, in px. Zero at rest. */
@Stable
class SwipeDismissState {
    var offset by mutableFloatStateOf(0f)
        internal set

    /** Called by the host once the panel has finished leaving, so it comes back from the top. */
    fun reset() {
        offset = 0f
    }
}

@Composable
fun rememberSwipeDismissState(): SwipeDismissState = remember { SwipeDismissState() }

/**
 * Pull a full-height panel down to close it, the way a sheet closes on iOS. The panel follows the
 * finger 1:1 from its header and from any list inside it that is already scrolled to the top; let
 * go and it closes when the release, projected by its velocity, has travelled past [threshold],
 * and springs back otherwise.
 *
 * The host draws the panel lowered by [SwipeDismissState.offset]. On a close the offset is left in
 * place, so the host's own exit animation can carry on from where the finger let go (take the
 * larger of the two translations), and the host calls [SwipeDismissState.reset] once it is gone.
 */
@Composable
fun Modifier.swipeDownToDismiss(
    state: SwipeDismissState,
    onDismiss: () -> Unit,
    threshold: androidx.compose.ui.unit.Dp = 120.dp,
): Modifier {
    val scope = rememberCoroutineScope()
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }

    fun settle(velocity: Float) {
        val projected = state.offset + GlisseMotion.project(velocity)
        if (state.offset > 0f && projected > thresholdPx) {
            onDismiss()
        } else if (state.offset > 0f) {
            scope.launch {
                animate(
                    initialValue = state.offset,
                    targetValue = 0f,
                    initialVelocity = velocity,
                    animationSpec = GlisseMotion.momentum(),
                ) { value, _ -> state.offset = value.coerceAtLeast(0f) }
            }
        }
    }

    val connection = remember(state) {
        object : NestedScrollConnection {
            // While the panel is held down, an upward drag lifts the panel before it scrolls the list.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (state.offset > 0f && available.y < 0f && source == NestedScrollSource.UserInput) {
                    val used = maxOf(available.y, -state.offset)
                    state.offset += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            // A downward drag the list could not use (it is at the top) pulls the panel down.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    state.offset += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.offset <= 0f) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }

    return this
        .nestedScroll(connection)
        .draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta ->
                state.offset = (state.offset + delta).coerceAtLeast(0f)
            },
            onDragStopped = { velocity -> settle(velocity) },
        )
}
