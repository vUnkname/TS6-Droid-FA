package dev.tsdroid.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tsdroid.ui.component.GlassLens.capsuleShadow
import dev.tsdroid.ui.theme.GlisseMotion
import dev.tsdroid.ui.theme.Haptic
import dev.tsdroid.ui.theme.rememberHaptics
import dev.tsdroid.ui.theme.rememberReduceMotion
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Glisse's selection lens (segments.tsx), shared by the segmented control and the tab bar.
 *
 * At rest it is the selection under the chosen option. When a finger lands on any option the lens
 * jumps under the finger and lifts: it grows past its slot and turns into clear glass with a rim of
 * light and a soft drop shadow. It follows the finger across the options; on release the option it
 * was let go over is chosen and the lens settles back down into a selection. A tap is a short press
 * and release. All of it runs on Glisse's own springs, with tighter ones while a finger drags.
 */
@Stable
internal class SelectionLensState {
    /** The lens's offset from the first slot, in px along the reading direction. */
    val x = Animatable(0f)
    val lift = Animatable(0f)
    var dragging by mutableStateOf(false)
    var placed = false
}

@Composable
internal fun rememberSelectionLens(): SelectionLensState = remember { SelectionLensState() }

/**
 * Keeps the lens on [selectedIndex] while no finger holds it, and handles the press, drag and
 * release over [count] slots of [slotPx] each, starting [startPx] in from the leading edge.
 */
@Composable
internal fun Modifier.selectionLensGestures(
    state: SelectionLensState,
    count: Int,
    selectedIndex: Int,
    slotPx: Float,
    startPx: Float,
    rtl: Boolean,
    onSelect: (Int) -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val reduceMotion = rememberReduceMotion()
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(selectedIndex, slotPx) {
        if (slotPx <= 0f || state.dragging) return@LaunchedEffect
        val target = selectedIndex.coerceIn(0, count - 1) * slotPx
        if (!state.placed || reduceMotion) {
            state.x.snapTo(target)
            state.placed = true
        } else {
            state.x.animateTo(target, GlisseMotion.lensSlide)
        }
    }

    return this.pointerInput(count, slotPx, startPx, rtl, reduceMotion) {
        if (slotPx <= 0f || count <= 0) return@pointerInput
        val maxX = slotPx * (count - 1)
        val dragStart = 6.dp.toPx()
        val reach = 24.dp.toPx()
        fun along(x: Float) = if (rtl) size.width - x else x
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            val pressed = ((along(down.position.x) - startPx) / slotPx).toInt().coerceIn(0, count - 1)
            val anchor = pressed * slotPx
            var dx = 0f
            var dy = 0f
            var moved = false
            var nearest = pressed
            state.dragging = true
            scope.launch {
                if (reduceMotion) state.x.snapTo(anchor) else state.x.animateTo(anchor, GlisseMotion.lensDragSlide)
            }
            if (!reduceMotion) scope.launch { state.lift.animateTo(1f, GlisseMotion.lensDragLift) }
            var chosen: Int? = null
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    change.consume()
                    val position = (anchor + dx).coerceIn(0f, maxX)
                    val near = change.position.y >= -reach && change.position.y <= size.height + reach
                    if (moved || near) chosen = (position / slotPx).roundToInt().coerceIn(0, count - 1)
                    break
                }
                val delta = change.positionChange()
                dx += if (rtl) -delta.x else delta.x
                dy += delta.y
                val held = moved || change.uptimeMillis - down.uptimeMillis >= 150L
                if (!held && abs(dy) > 10.dp.toPx() && abs(dy) > abs(dx) + 4.dp.toPx()) break
                if (!moved && abs(dx) <= dragStart) {
                    val final = awaitPointerEvent(PointerEventPass.Final)
                    if (final.changes.any { it.id == down.id && it.isConsumed }) break
                    continue
                }
                moved = true
                change.consume()
                val position = (anchor + dx).coerceIn(0f, maxX)
                scope.launch {
                    if (reduceMotion) state.x.snapTo(position) else state.x.animateTo(position, GlisseMotion.lensDragSlide)
                }
                val over = (position / slotPx).roundToInt().coerceIn(0, count - 1)
                if (over != nearest) {
                    nearest = over
                    haptics.perform(Haptic.Tick)
                }
            }
            state.dragging = false
            val pick = chosen
            if (pick != null && pick != currentSelected) {
                if (!moved) haptics.perform(Haptic.Tick)
                currentOnSelect(pick)
            }
            scope.launch {
                if (reduceMotion) state.lift.snapTo(0f) else state.lift.animateTo(0f, GlisseMotion.lensLift)
            }
            scope.launch {
                // The owner may take the new choice or turn it down; settle on whatever it shows
                // a frame later.
                withFrameNanos { }
                val target = currentSelected.coerceIn(0, count - 1) * slotPx
                if (reduceMotion) state.x.snapTo(target) else state.x.animateTo(target, GlisseMotion.lensSlide)
            }
        }
    }
}

/**
 * Draws the lens at [topLeft] of [size] (its resting size), grown by [growX] x [growY] at full lift.
 * [restFill] is the selection at rest (the segmented thumb, the tab bar's grey); lifted, it gives
 * way to nearly clear glass with a rim of light and Glisse's drop shadow (none on a dark page).
 */
internal fun DrawScope.drawSelectionLens(
    topLeft: Offset,
    size: Size,
    lift: Float,
    restFill: Color,
    restShadow: Color,
    dark: Boolean,
    growX: Dp,
    growY: Dp,
) {
    val l = lift.coerceIn(0f, 1f)
    val w = size.width + growX.toPx() * lift
    val h = size.height + growY.toPx() * lift
    val tl = Offset(topLeft.x + (size.width - w) / 2f, topLeft.y + (size.height - h) / 2f)
    val grown = Size(w, h)
    val radius = CornerRadius(h / 2f)

    // At rest the selection's own small shadow; lifted, `0 7px 11px` of the lens drop.
    if (restShadow.alpha > 0f) capsuleShadow(restShadow.copy(alpha = restShadow.alpha * (1f - l)), blur = 3.dp.toPx(), dy = 1.dp.toPx(), size = grown, topLeft = tl)
    if (!dark && l > 0f) capsuleShadow(Color.Black.copy(alpha = 0.11f * l), blur = 11.dp.toPx(), dy = 7.dp.toPx(), size = grown, topLeft = tl)

    val lensTint = if (dark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.03f)
    drawRoundRect(color = lerp(restFill, lensTint, l), topLeft = tl, size = grown, cornerRadius = radius)

    if (l > 0.01f) {
        drawRoundRect(
            brush = Brush.radialGradient(
                0.6f to Color.Transparent,
                1f to Color.White.copy(alpha = (if (dark) 0.18f else 0.42f) * l),
                center = Offset(tl.x + w / 2f, tl.y + h / 2f),
                radius = maxOf(w, h) / 2f,
            ),
            topLeft = tl,
            size = grown,
            cornerRadius = radius,
        )
        val line = 1.dp.toPx()
        drawRoundRect(
            color = Color.White.copy(alpha = (if (dark) 0.3f else 0.7f) * l),
            topLeft = Offset(tl.x + line / 2f, tl.y + line / 2f),
            size = Size(w - line, h - line),
            cornerRadius = CornerRadius(radius.x - line / 2f),
            style = Stroke(width = line),
        )
    }
}
