package dev.tsdroid.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.tsdroid.ui.theme.GlisseMotion
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Glisse's touch press (press.ts), the iOS 26 glass button: pressed, the glass grows until its
 * longer side is 15dp bigger and lights up under the finger; dragged, it stretches along the way,
 * squashes across it and is pulled a little after the finger; let go, it springs back past its
 * resting size. The press holds while the finger moves: dragged more than 24dp off the control it
 * lets go, and dragged back it is pressed again, and only a release on (or near) the control clicks.
 */
@Stable
internal class GlassPressState(private val scope: CoroutineScope) {
    val scaleX = Animatable(1f)
    val scaleY = Animatable(1f)
    val shiftX = Animatable(0f)
    val shiftY = Animatable(0f)
    val glow = Animatable(0f)

    /** True while a finger holds the control (and is on or near it). */
    var pressed by mutableStateOf(false)
        internal set

    /** Where the finger is, in the control's own coordinates: the centre of the light. */
    var at by mutableStateOf(Offset.Unspecified)
        internal set

    internal fun shapeTo(sx: Float, sy: Float, tx: Float, ty: Float, spec: AnimationSpec<Float>) {
        scope.launch { scaleX.animateTo(sx, spec) }
        scope.launch { scaleY.animateTo(sy, spec) }
        scope.launch { shiftX.animateTo(tx, spec) }
        scope.launch { shiftY.animateTo(ty, spec) }
    }

    /** Lit at once when pressed, as on iOS; faded over 220ms when let go (styles.css .lg-glass::after). */
    internal fun light(on: Boolean) {
        scope.launch {
            if (on) glow.snapTo(1f) else glow.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        }
    }
}

@Composable
internal fun rememberGlassPress(): GlassPressState {
    val scope = rememberCoroutineScope()
    return remember { GlassPressState(scope) }
}

/**
 * Takes the control's touches for [state]: put it after the control's size and before
 * [glassPressTransform], so it sees the control's own, untransformed bounds. Clicks call [onClick].
 * The control should also carry its own semantics (role, onClick): this adds none.
 */
@Composable
internal fun Modifier.glassPressGestures(
    state: GlassPressState,
    enabled: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    if (!enabled) {
        // Disabled mid-press (a button that starts loading): it is let go.
        if (state.pressed) SideEffect {
            state.pressed = false
            state.light(false)
            state.shapeTo(1f, 1f, 0f, 0f, GlisseMotion.pressOut)
        }
        return this
    }
    return pointerInput(reduceMotion) {
        val grow = 15.dp.toPx()
        val reach = 24.dp.toPx()
        val stretchBy = 6.dp.toPx()
        val pull = 8.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            // The touch is the control's: a row or card around it must not light up as well.
            down.consume()
            val w = size.width.toFloat().coerceAtLeast(1f)
            val h = size.height.toFloat().coerceAtLeast(1f)
            fun near(p: Offset) = p.x >= -reach && p.x <= w + reach && p.y >= -reach && p.y <= h + reach
            fun track(p: Offset) {
                state.at = p
                if (reduceMotion) return
                val base = 1f + grow / max(w, h)
                val aspect = w / h
                val dx = (p.x - down.position.x) / aspect
                val dy = p.y - down.position.y
                val length = hypot(dx, dy)
                if (length == 0f) return state.shapeTo(base, base, 0f, 0f, GlisseMotion.pressIn)
                val nx = dx / length
                val ny = dy / length
                val rubber = 1f - 1f / (1f + length / h / (5f * aspect))
                val stretch = 1f + (stretchBy / h) * rubber * abs(abs(nx) - abs(ny))
                val horizontal = abs(nx) > abs(ny)
                state.shapeTo(
                    base * (if (horizontal) stretch else 1f / stretch),
                    base * (if (horizontal) 1f / stretch else stretch),
                    nx * pull * rubber,
                    ny * pull * rubber,
                    GlisseMotion.pressIn,
                )
            }
            fun press(p: Offset) {
                state.pressed = true
                state.light(true)
                track(p)
            }
            fun release() {
                state.pressed = false
                state.light(false)
                state.shapeTo(1f, 1f, 0f, 0f, GlisseMotion.pressOut)
            }

            press(down.position)
            var armed = true
            try {
                while (true) {
                    // The final pass: by now a scroll around the control has had its say.
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    // The down itself comes round again in this pass, consumed by us above.
                    if (change.pressed && !change.previousPressed) continue
                    if (!change.pressed) {
                        if (armed && !change.isConsumed && near(change.position)) {
                            change.consume()
                            currentOnClick()
                        }
                        break
                    }
                    // The page scrolled with the finger: it is not a press any more.
                    if (change.isConsumed) break
                    val onIt = near(change.position)
                    if (onIt != armed) {
                        armed = onIt
                        if (armed) press(change.position) else release()
                    } else if (armed) {
                        track(change.position)
                    }
                }
            } finally {
                if (state.pressed) release()
            }
        }
    }
}

/** Grows, stretches and pulls the control as [state] says. */
internal fun Modifier.glassPressTransform(state: GlassPressState): Modifier = graphicsLayer {
    scaleX = state.scaleX.value
    scaleY = state.scaleY.value
    translationX = state.shiftX.value
    translationY = state.shiftY.value
}

/** The light under the finger, over the control's content; put it inside the control's clip. */
internal fun Modifier.glassPressGlow(state: GlassPressState): Modifier = drawWithContent {
    drawContent()
    val amount = state.glow.value
    val at = state.at
    if (amount > 0f && at.isSpecified) {
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.2f * amount),
                0.55f to Color.White.copy(alpha = 0.07f * amount),
                1f to Color.Transparent,
                center = at,
                radius = 180.dp.toPx(),
            ),
        )
    }
}
