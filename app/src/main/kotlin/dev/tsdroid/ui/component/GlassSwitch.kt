package dev.tsdroid.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.tsdroid.ui.component.GlassLens.capsuleRim
import dev.tsdroid.ui.component.GlassLens.capsuleShadow
import dev.tsdroid.ui.component.GlassLens.clipPathCapsule
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.ui.theme.GlisseMotion
import dev.tsdroid.ui.theme.Haptic
import dev.tsdroid.ui.theme.rememberHaptics
import dev.tsdroid.ui.theme.rememberReduceMotion
import kotlin.math.abs
import kotlinx.coroutines.launch

// Glisse's switch (switch.tsx, styles.css .lg-switch), in its own drawing units: the switch is drawn
// 160 by 67 units and its thumb 146 by 92, shown at 0.65 at rest and 0.9 while held, travelling 57.9.
private val UNIT = 0.4.dp
private const val TRACK_W = 160f
private const val TRACK_H = 67f
private const val THUMB_W = 146f
private const val THUMB_H = 92f
private const val THUMB_REST_CENTER = -21.95f + THUMB_W / 2f
private const val TRAVEL = 57.9f
private const val SCALE_REST = 0.65f
private const val SCALE_LIFTED = 0.9f

/** How long a touch rests on the switch before it keeps the touch from the page's scroll (hold.ts). */
private const val HOLD_MS = 150L

/**
 * Glisse's switch, motion included. At rest it is a white capsule knob on the track. When a finger
 * lands the knob lifts on a quick spring: it grows past the track and turns into clear glass, with a
 * rim of light, through which the track shows, a little smaller. It follows the finger along the
 * track (resisting past the ends), the track colour changes as it crosses the middle, and on release
 * it settles where it was let go and sinks back into a knob. A tap flips it. The slide and the colour
 * run on Glisse's own springs, so a flip can be caught and turned round mid-way.
 *
 * Pass [onCheckedChange] null for a switch that only shows a state. [semanticsFromParent] is for a
 * row that already speaks for the switch (see [GlassSwitchRow]): the switch still takes its own
 * taps and drags but adds nothing to the accessibility tree.
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    semanticsFromParent: Boolean = false,
) {
    val g = Glisse.colors
    val haptics = rememberHaptics()
    val reduceMotion = rememberReduceMotion()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)
    val interactive = enabled && onCheckedChange != null

    val position = remember { Animatable(if (checked) 1f else 0f) }
    val color = remember { Animatable(if (checked) 1f else 0f) }
    val lift = remember { Animatable(0f) }

    fun slideTo(target: Float, alsoColour: Boolean = true) {
        scope.launch {
            if (reduceMotion) position.snapTo(target) else position.animateTo(target, GlisseMotion.switchSlide)
        }
        if (alsoColour) scope.launch {
            val c = target.coerceIn(0f, 1f).let { if (it > 0.5f) 1f else 0f }
            if (reduceMotion) color.snapTo(c) else color.animateTo(c, GlisseMotion.switchSlide)
        }
    }

    // The state can change from outside (a row tap, a setting restored): the knob goes with it.
    LaunchedEffect(checked) { slideTo(if (checked) 1f else 0f) }

    fun toggle(next: Boolean) {
        haptics.perform(if (next) Haptic.ToggleOn else Haptic.ToggleOff)
        currentOnChange?.invoke(next)
    }

    val gestures = if (interactive) {
        Modifier.pointerInput(rtl, reduceMotion) {
            val travelPx = TRAVEL * UNIT.toPx()
            val slop = 4.dp.toPx()
            val reach = 24.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                val from = if (currentChecked) 1f else 0f
                if (!reduceMotion) scope.launch { lift.animateTo(1f, GlisseMotion.lift) }
                var moved = false
                var dx = 0f
                var dy = 0f
                var side = currentChecked
                var outcome: Boolean? = null
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        val value = from + dx / travelPx
                        val near = change.position.y >= -reach && change.position.y <= size.height + reach
                        outcome = when {
                            moved -> value > 0.5f
                            near -> !currentChecked
                            else -> null
                        }
                        break
                    }
                    val delta = change.positionChange()
                    dx += if (rtl) -delta.x else delta.x
                    dy += delta.y
                    val held = moved || change.uptimeMillis - down.uptimeMillis >= HOLD_MS
                    // A quick vertical swipe is the page scrolling: let it have the touch.
                    if (!held && abs(dy) > 10.dp.toPx() && abs(dy) > abs(dx) + slop) break
                    if (!moved && abs(dx) < slop) {
                        // Not ours yet: if the page's scroll has taken the touch, step aside.
                        val final = awaitPointerEvent(PointerEventPass.Final)
                        if (final.changes.any { it.id == down.id && it.isConsumed }) break
                        continue
                    }
                    moved = true
                    change.consume()
                    val value = from + dx / travelPx
                    val overshoot = when {
                        value < 0f -> value
                        value > 1f -> value - 1f
                        else -> 0f
                    }
                    scope.launch { position.animateTo(value.coerceIn(0f, 1f) + overshoot / 22f, GlisseMotion.switchSlide) }
                    val onSide = value > 0.5f
                    if (onSide != side) {
                        side = onSide
                        haptics.perform(Haptic.Tick)
                        scope.launch { color.animateTo(if (onSide) 1f else 0f, GlisseMotion.switchSlide) }
                    }
                }
                scope.launch {
                    if (reduceMotion) lift.snapTo(0f) else lift.animateTo(0f, GlisseMotion.lift)
                }
                val next = outcome
                if (next != null && next != currentChecked) {
                    if (moved) currentOnChange?.invoke(next) else toggle(next)
                    // Rests where it was let go even if the owner turns the change down.
                    slideTo(if (next) 1f else 0f)
                } else {
                    slideTo(if (currentChecked) 1f else 0f)
                }
            }
        }
    } else Modifier

    val semantics = when {
        semanticsFromParent -> Modifier.clearAndSetSemantics {}
        else -> Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
            if (!enabled) disabled()
            if (interactive) onClick { toggle(!currentChecked); true }
        }
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else 0.35f)
            .then(semantics)
            .then(gestures)
            .size(UNIT * TRACK_W, UNIT * TRACK_H)
            .drawBehind {
                val u = UNIT.toPx()
                val dark = g.isDark
                val trackColour = lerp(g.off, g.on, color.value.coerceIn(0f, 1f))
                val height = size.height
                // The track.
                drawRoundRect(color = trackColour, cornerRadius = CornerRadius(height / 2f))

                // The thumb, drawn in the switch's own space so it can grow past the track.
                val l = lift.value
                val scale = SCALE_REST + (SCALE_LIFTED - SCALE_REST) * l
                val w = THUMB_W * u * scale
                val h = THUMB_H * u * scale
                val travelled = (THUMB_REST_CENTER + position.value * TRAVEL) * u
                val cx = if (rtl) size.width - travelled else travelled
                val cy = height / 2f
                val topLeft = Offset(cx - w / 2f, cy - h / 2f)
                val thumbSize = Size(w, h)
                val radius = CornerRadius(h / 2f)

                // Glisse: `0 6px 24px rgb(0 0 0 / 0.2)`, scaled with the thumb.
                capsuleShadow(Color.Black.copy(alpha = 0.2f), blur = 24f * u * scale * 1.6f, dy = 6f * u * scale * 1.6f, size = thumbSize, topLeft = topLeft)

                // Through the lifted glass the track shows a little smaller, ringed by the glass
                // (styles.css .lg-switch-inset): 95% as wide and three quarters as tall.
                if (l > 0.01f) {
                    val insetW = size.width * (0.85f + 0.1f * l)
                    val insetH = height * 0.75f * (0.525f + 0.45f * l)
                    clipPathCapsule(topLeft, thumbSize) {
                        drawRoundRect(
                            color = lerp(Color.White, trackColour.copy(alpha = 1f), 0.25f).copy(alpha = 0.18f * l),
                            topLeft = topLeft,
                            size = thumbSize,
                            cornerRadius = radius,
                        )
                        drawRoundRect(
                            color = trackColour.copy(alpha = (trackColour.alpha + 0.35f).coerceAtMost(1f) * l),
                            topLeft = Offset(size.width / 2f - insetW / 2f, cy - insetH / 2f),
                            size = Size(insetW, insetH),
                            cornerRadius = CornerRadius(insetH / 2f),
                        )
                    }
                }

                // The white face, fading as the thumb lifts into glass.
                drawRoundRect(
                    color = Color.White.copy(alpha = 1f - 0.85f * l),
                    topLeft = topLeft,
                    size = thumbSize,
                    cornerRadius = radius,
                )
                capsuleRim(density, l, dark, topLeft, thumbSize)
            },
    )
}
