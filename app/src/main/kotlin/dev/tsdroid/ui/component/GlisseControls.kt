package dev.tsdroid.ui.component

import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.snap
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.semantics.error
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.ui.theme.GlisseMotion
import dev.tsdroid.ui.theme.Haptic
import dev.tsdroid.ui.theme.rememberHaptics
import dev.tsdroid.han.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.disabled
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.lerp
import kotlin.math.roundToInt

// The app's Liquid Glass controls, after Glisse (https://glisse.kelvinzhang.ca): every control is
// made of the same field glass, sized from three heights, and coloured only through the palette in
// GlisseColors. Screens use these instead of Material's Button / Switch / Slider / chips / text
// fields, so the whole app speaks one visual language.

/** Control heights: Glisse's 28 / 32 / 40 px, scaled up one step for touch. */
enum class GlassControlSize(val height: Dp, val padding: Dp, val fontSize: TextUnit) {
    Small(32.dp, 12.dp, 13.sp),
    Medium(40.dp, 16.dp, 15.sp),
    Large(48.dp, 20.dp, 16.sp),
}

/**
 * True inside a dialog or a sheet: the controls there sit on a pane of light glass already, and a
 * second light translucent layer on top of it washes out (Apple: never stack a light translucent
 * surface on another). Buttons and fields then use a darker, quieter fill.
 */
val LocalOnGlassPanel = compositionLocalOf { false }

/** The fill of a field or glass button: field glass on the page, the dialog-action tint on a pane. */
@Composable
@ReadOnlyComposable
private fun controlFill(pressed: Boolean): Color {
    val g = Glisse.colors
    return if (LocalOnGlassPanel.current) {
        if (pressed) g.dialogAction.copy(alpha = (g.dialogAction.alpha * 1.6f).coerceAtMost(1f)) else g.dialogAction
    } else {
        if (pressed) g.fieldActive else g.field
    }
}

/** How far a plain button dims under the finger. */
private const val PRESSED_PLAIN_ALPHA = 0.45f

enum class GlassButtonVariant {
    /** The default: field glass with a foreground label. */
    Glass,
    /** The one primary action in a view: accent fill, white label. */
    Filled,
    /** No glass at all: an accent label, for links and low-weight actions inside cards. */
    Plain,
}

/**
 * Glisse's light rim on field glass: lit along the top and bottom edges, with the faint hairline
 * outside it. Drawn over a translucent fill, so it reads as one piece of glass.
 */
private fun Modifier.fieldGlass(fill: Color, outline: Color, rim: Float, shape: androidx.compose.ui.graphics.Shape) =
    this
        .clip(shape)
        .background(fill)
        .background(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = rim),
                0.18f to Color.Transparent,
                0.82f to Color.Transparent,
                1f to Color.White.copy(alpha = rim * 0.5f),
            )
        )
        .border(0.75.dp, outline, shape)

/**
 * A button. Pass [text], [icon] or both; with only an icon it is a circle (give it a
 * [contentDescription]). [loading] swaps the icon for a spinner and ignores presses, [destructive]
 * paints it red — never tint it by hand.
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: ImageVector? = null,
    contentDescription: String? = null,
    variant: GlassButtonVariant = GlassButtonVariant.Glass,
    size: GlassControlSize = GlassControlSize.Medium,
    destructive: Boolean = false,
    loading: Boolean = false,
    enabled: Boolean = true,
    /** Overrides the accent: a filled button's fill, or a glass button's label. */
    tint: Color? = null,
) {
    val g = Glisse.colors
    val press = rememberGlassPress()
    val reduceMotion = dev.tsdroid.ui.theme.rememberReduceMotion()
    val active = enabled && !loading
    // Feedback lives on the press itself, the moment the finger lands: glass lights up under the
    // finger, grows and is pulled after a drag (see [glassPressGestures]); a plain (label-only)
    // button dims instead, as iOS plain buttons do.
    val pressed = press.pressed && active
    val pressDim by animateFloatAsState(
        targetValue = if (pressed && variant == GlassButtonVariant.Plain) PRESSED_PLAIN_ALPHA else 1f,
        animationSpec = GlisseMotion.press(),
        label = "glassButtonDim",
    )
    val iconOnly = text == null && icon != null
    val shape = CircleShape

    // A destructive action is never the prominent filled button (Apple: don't give the primary role
    // to a destructive action): it is neutral glass with a red label.
    val (fill, contentColor) = when {
        destructive && variant != GlassButtonVariant.Plain -> controlFill(pressed) to g.destructive
        // Pressed, a filled button darkens: 85% of its fill mixed with black (styles.css .lg-button).
        variant == GlassButtonVariant.Filled -> (tint ?: g.fillSolid).let { if (pressed) lerp(it, Color.Black, 0.15f) else it } to Color.White
        variant == GlassButtonVariant.Plain -> Color.Transparent to (if (destructive) g.destructive else tint ?: g.fill)
        else -> controlFill(pressed) to (tint ?: g.foreground)
    }

    val base = modifier
        // Every button keeps its look but gets at least the 48dp touch area (Apple: 44pt; Material:
        // 48dp), small text buttons and 40dp circles included.
        .minimumInteractiveComponentSize()
        .semantics {
            role = Role.Button
            onClick(label = contentDescription) { if (active) onClick(); active }
            if (!active) disabled()
        }
        .focusable(enabled = active)
        .onKeyEvent { event ->
            val key = event.key
            if (active && event.type == KeyEventType.KeyUp && (key == Key.Enter || key == Key.NumPadEnter || key == Key.Spacebar || key == Key.DirectionCenter)) {
                onClick(); true
            } else false
        }
        // An icon-only circle keeps its exact size; a labelled button grows taller with the system
        // text size instead of clipping its label (Apple: scale layout with Dynamic Type).
        .let {
            if (iconOnly) it.size(size.height)
            else it.heightIn(min = size.height).defaultMinSize(minWidth = size.height)
        }
        .glassPressGestures(press, active, reduceMotion, onClick)
        .then(if (variant == GlassButtonVariant.Plain) Modifier else Modifier.glassPressTransform(press))
        .alpha((if (enabled) 1f else 0.4f) * pressDim)
    val surfaced = when (variant) {
        GlassButtonVariant.Plain -> base.clip(shape)
        else -> base.fieldGlass(
            fill = fill,
            outline = if (variant == GlassButtonVariant.Glass || destructive) g.fieldOutline else Color.White.copy(alpha = 0.18f),
            rim = if (g.isDark) 0.10f else 0.45f,
            shape = shape,
        ).glassPressGlow(press)
    }

    Row(
        modifier = surfaced
            .padding(horizontal = if (iconOnly) 0.dp else size.padding, vertical = if (iconOnly) 0.dp else 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            when {
                loading -> GlassSpinner(size = if (size == GlassControlSize.Small) 14.dp else 18.dp)
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = if (iconOnly) contentDescription else null,
                    modifier = Modifier.size(if (size == GlassControlSize.Small) IconSize.Small else IconSize.Medium),
                )
            }
            if (text != null) {
                if (icon != null || loading) Spacer(Modifier.width(8.dp))
                Text(
                    text = text,
                    fontSize = size.fontSize,
                    fontWeight = if (variant == GlassButtonVariant.Filled || destructive) FontWeight.SemiBold else FontWeight.Medium,
                    // Two lines before an ellipsis: a long label at a large text size wraps inside
                    // the (now growing) capsule instead of losing its end.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** An indeterminate spinner in the current content colour. */
@Composable
fun GlassSpinner(modifier: Modifier = Modifier, size: Dp = 20.dp, color: Color = LocalContentColor.current) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = color,
        trackColor = color.copy(alpha = 0.18f),
        strokeWidth = (size.value / 9f).coerceAtLeast(1.5f).dp,
    )
}

/** A determinate bar: `--lg-rail` track, accent fill. [progress] runs from 0 to 1. */
@Composable
fun GlassProgress(progress: Float, modifier: Modifier = Modifier) {
    val g = Glisse.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(g.rail),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(g.fill),
        )
    }
}

/**
 * Glisse's slider, motion included: a 6dp rail with an accent fill and, at rest, a small white
 * knob. When a finger lands the knob lifts on a quick spring into a larger lens of clear glass,
 * through which the rail shows thicker, as if magnified; it follows the finger and sinks back into
 * a knob on release (slider.tsx, styles.css .lg-slider). A tap moves it to the finger. [steps] works
 * like Material's (the number of stops between the ends); [onValueChangeFinished] fires on release.
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    /** What the slider sets, for TalkBack: the label shown above it. */
    label: String? = null,
    /** The value as it is shown on screen ("100%", "-6 dB"); without it TalkBack reads a share. */
    valueText: String? = null,
) {
    val g = Glisse.colors
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduceMotion = dev.tsdroid.ui.theme.rememberReduceMotion()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    var dragging by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val lift = remember { androidx.compose.animation.core.Animatable(0f) }

    fun snap(raw: Float): Float {
        val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
        if (steps <= 0) return clamped
        val span = valueRange.endInclusive - valueRange.start
        val stepSize = span / (steps + 1)
        return valueRange.start + ((clamped - valueRange.start) / stepSize).roundToInt() * stepSize
    }

    // A stepped slider ticks as the thumb lands on each stop, like a detent; a continuous one is
    // silent (a tick on every pixel would be noise, not information).
    fun emit(next: Float) {
        if (next == currentValue) return
        if (steps > 0) haptics.perform(Haptic.Tick)
        currentOnChange(next)
    }

    fun liftTo(target: Float) {
        scope.launch {
            if (reduceMotion) lift.snapTo(target) else lift.animateTo(target, GlisseMotion.lift)
        }
    }

    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    // Under the finger the thumb tracks 1:1; a tap on the rail moves it there on the reposition
    // spring instead of teleporting.
    val shownFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = if (dragging) snap() else GlisseMotion.reposition(),
        label = "sliderFraction",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            // 48dp of touch height around the 6dp rail, so the thumb is easy to catch.
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .semantics {
                if (label != null) contentDescription = label
                if (valueText != null) stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps)
                setProgress { target ->
                    currentOnChange(snap(target))
                    currentOnFinished?.invoke()
                    true
                }
            },
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val restPx = with(density) { (SLIDER_THUMB_W * SLIDER_SCALE_REST).toPx() }
        val travel = (widthPx - restPx).coerceAtLeast(1f)
        fun valueAt(x: Float): Float {
            val f = ((x - restPx / 2f) / travel).coerceIn(0f, 1f)
            val directed = if (rtl) 1f - f else f
            return snap(valueRange.start + directed * span)
        }
        fun thumbCenter(): Float {
            val f = ((currentValue - valueRange.start) / span).coerceIn(0f, 1f)
            return restPx / 2f + (if (rtl) 1f - f else f) * travel
        }
        val gestures = if (enabled) {
            Modifier.pointerInput(valueRange, steps, rtl, widthPx, reduceMotion) {
                val slop = viewConfiguration.touchSlop
                val reach = 24.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    // Where on the thumb it was caught: a thumb grabbed off-centre keeps that offset
                    // under the finger instead of jumping so its centre lands there. A drag that
                    // starts on the bare rail takes the thumb to the finger.
                    val centre = thumbCenter()
                    val onThumb = kotlin.math.abs(down.position.x - centre) <= restPx / 2f + slop
                    val grab = if (onThumb) down.position.x - centre else 0f
                    // A knob that was caught lifts at once; one touched on the bare rail lifts when
                    // the drag brings it to the finger, so it never lifts away from the finger.
                    if (onThumb) liftTo(1f)
                    var moved = false
                    var dx = 0f
                    var dy = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            val near = change.position.y >= -reach && change.position.y <= size.height + reach
                            if (!moved && near) emit(valueAt(change.position.x - grab))
                            if (moved || near) currentOnFinished?.invoke()
                            break
                        }
                        val delta = change.positionChange()
                        dx += delta.x
                        dy += delta.y
                        if (!moved) {
                            // A vertical swipe is the page scrolling: let it have the touch.
                            if (kotlin.math.abs(dy) > slop && kotlin.math.abs(dy) > kotlin.math.abs(dx)) break
                            if (kotlin.math.abs(dx) < slop) {
                                val final = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                                if (final.changes.any { it.id == down.id && it.isConsumed }) break
                                continue
                            }
                            moved = true
                            dragging = true
                            if (!onThumb) liftTo(1f)
                        }
                        change.consume()
                        emit(valueAt(change.position.x - grab))
                    }
                    dragging = false
                    liftTo(0f)
                }
            }
        } else Modifier

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(gestures)
                .drawBehind {
                    val l = lift.value
                    val dark = g.isDark
                    val cy = size.height / 2f
                    val inset = restPx / 2f
                    val cx = inset + (if (rtl) 1f - shownFraction else shownFraction) * travel
                    fun rail(thickness: Float, alpha: Float) {
                        val corner = androidx.compose.ui.geometry.CornerRadius(thickness / 2f)
                        drawRoundRect(
                            color = g.rail.copy(alpha = g.rail.alpha * alpha),
                            topLeft = Offset(inset, cy - thickness / 2f),
                            size = androidx.compose.ui.geometry.Size(size.width - 2f * inset, thickness),
                            cornerRadius = corner,
                        )
                        val from = if (rtl) cx else inset
                        val to = if (rtl) size.width - inset else cx
                        if (to > from) drawRoundRect(
                            color = g.fill.copy(alpha = g.fill.alpha * alpha),
                            topLeft = Offset(from, cy - thickness / 2f),
                            size = androidx.compose.ui.geometry.Size(to - from, thickness),
                            cornerRadius = corner,
                        )
                    }
                    rail(6.dp.toPx(), 1f)

                    // The thumb: 60 by 40, shown at 0.6 at rest and full size lifted.
                    val scale = SLIDER_SCALE_REST + (1f - SLIDER_SCALE_REST) * l
                    val w = SLIDER_THUMB_W.toPx() * scale
                    val h = SLIDER_THUMB_H.toPx() * scale
                    val topLeft = Offset(cx - w / 2f, cy - h / 2f)
                    val thumbSize = androidx.compose.ui.geometry.Size(w, h)
                    with(GlassLens) {
                        capsuleShadow(Color.Black.copy(alpha = 0.2f), blur = 24.dp.toPx() * scale, dy = 6.dp.toPx() * scale, size = thumbSize, topLeft = topLeft)
                        // Through the lifted glass the rail shows thicker, as if magnified.
                        if (l > 0.01f) clipPathCapsule(topLeft, thumbSize) {
                            rail(8.dp.toPx() * (0.6f + 0.4f * l), l.coerceIn(0f, 1f))
                        }
                        drawRoundRect(
                            color = Color.White.copy(alpha = (1f - 0.9f * l).coerceIn(0f, 1f)),
                            topLeft = topLeft,
                            size = thumbSize,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f),
                        )
                        capsuleRim(density.density, l, dark, topLeft, thumbSize)
                    }
                },
        )
    }
}

/** Glisse's slider thumb at full size, while lifted; at rest it is shown at [SLIDER_SCALE_REST]. */
private val SLIDER_THUMB_W = 60.dp
private val SLIDER_THUMB_H = 40.dp
private const val SLIDER_SCALE_REST = 0.6f

/**
 * One of 2-5 options side by side (Glisse's SegmentedControl): a capsule track with a white thumb
 * under the chosen option. Pressing an option lifts the thumb into a glass lens under the finger,
 * which can be dragged across the options and settles on the one it is let go over (see
 * [selectionLensGestures]). Labels are kept to one line.
 */
@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: GlassControlSize = GlassControlSize.Medium,
) {
    if (options.isEmpty()) return
    val g = Glisse.colors
    val inset = 2.dp
    val lens = rememberSelectionLens()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnSelect by rememberUpdatedState(onSelect)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(size.height),
    ) {
        val slotPx = constraints.maxWidth.toFloat() / options.size
        // The track, clipped to its capsule; the lens is drawn outside it so it can grow past it.
        Box(
            modifier = Modifier
                .matchParentSize()
                .fieldGlass(
                    fill = g.segmentTrack,
                    outline = g.fieldOutline,
                    rim = if (g.isDark) 0.06f else 0.3f,
                    shape = CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .selectionLensGestures(
                    state = lens,
                    count = options.size,
                    selectedIndex = selectedIndex,
                    slotPx = slotPx,
                    startPx = 0f,
                    rtl = rtl,
                    onSelect = onSelect,
                )
                .drawBehind {
                    val insetPx = inset.toPx()
                    val x = lens.x.value
                    val area = this.size
                    val left = if (rtl) area.width - x - slotPx + insetPx else x + insetPx
                    drawSelectionLens(
                        topLeft = Offset(left, insetPx),
                        size = androidx.compose.ui.geometry.Size(slotPx - insetPx * 2, area.height - insetPx * 2),
                        lift = lens.lift.value,
                        restFill = g.segmentThumb,
                        restShadow = if (g.isDark) Color.Transparent else Color.Black.copy(alpha = 0.12f),
                        dark = g.isDark,
                        growX = 24.dp,
                        growY = 16.dp,
                    )
                },
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                options.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                this.selected = selected
                                onClick { currentOnSelect(index); true }
                            }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = g.foreground,
                            fontSize = if (size == GlassControlSize.Small) 12.sp else 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Glisse's Input: a capsule of field glass with an optional leading icon and trailing slot. [label]
 * sits above the field as a footnote, so a filled field still says what it holds.
 */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    label: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    password: Boolean = false,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    size: GlassControlSize = GlassControlSize.Large,
    /** What is wrong with the value and how to fix it, shown under the field (and to TalkBack). */
    error: String? = null,
) {
    val g = Glisse.colors
    var focused by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    val outline by animateColorAsState(
        when {
            error != null -> g.destructive
            focused -> g.fill.copy(alpha = 0.7f)
            else -> g.fieldOutline
        },
        label = "fieldOutline",
    )
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = g.muted,
                // Spoken as the field's own name below, not as a separate stop.
                modifier = Modifier.padding(start = 14.dp, bottom = 6.dp).clearAndSetSemantics {},
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = size.height)
                .alpha(if (enabled) 1f else 0.5f)
                .clip(if (singleLine) CircleShape else RoundedCornerShape(20.dp))
                .background(controlFill(pressed = focused))
                .border(if (focused) 1.25.dp else 0.75.dp, outline, if (singleLine) CircleShape else RoundedCornerShape(20.dp))
                .padding(start = if (leadingIcon != null) 12.dp else 16.dp, end = if (trailing != null || password) 6.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = g.muted, modifier = Modifier.size(IconSize.Small))
                Spacer(Modifier.width(10.dp))
            }
            Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty() && placeholder != null) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = g.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                val fieldName = label ?: placeholder
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = g.foreground),
                    cursorBrush = SolidColor(g.fill),
                    visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (password) KeyboardType.Password else keyboardType,
                        imeAction = imeAction,
                    ),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                        // The label (or the placeholder when there is none) is the field's name, so
                        // TalkBack says what the field is even once it holds a value.
                        .semantics {
                            if (fieldName != null) contentDescription = fieldName
                            if (error != null) error(error)
                        },
                )
            }
            if (password) {
                GlassButton(
                    onClick = { revealed = !revealed },
                    icon = Solar.Eye,
                    contentDescription = stringResource(if (revealed) R.string.hide_password else R.string.show_password),
                    variant = GlassButtonVariant.Plain,
                    size = GlassControlSize.Small,
                    tint = if (revealed) g.fill else g.muted,
                )
            }
            trailing?.invoke(this)
        }
        // Inline, right under the field it is about (Apple: validate inline, and say what went
        // wrong and how to fix it), instead of a snackbar after the form has gone.
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.labelMedium,
                color = g.destructive,
                modifier = Modifier.padding(start = 14.dp, top = 6.dp).clearAndSetSemantics {},
            )
        }
    }
}

/** A footnote-sized heading over a [GlassSection]. */
@Composable
fun GlassSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = LocalContentColor.current.copy(alpha = 0.72f),
        modifier = modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp),
    )
}

/**
 * A grouped list in the iOS Settings manner: an optional [title] above, a pane of glass holding the
 * rows, and an optional [footer] below. Hairline separators are drawn between the rows by the layout
 * itself — inset to clear the row icons — so call sites never place dividers by hand.
 */
@Composable
fun GlassSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    wallpaper: androidx.compose.ui.graphics.ImageBitmap? = null,
    separatorInset: Dp = 58.dp,
    content: @Composable () -> Unit,
) {
    val g = Glisse.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) GlassSectionHeader(title)
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            wallpaper = wallpaper,
            shape = RoundedCornerShape(26.dp),
        ) {
            val separator = LocalContentColor.current.copy(alpha = if (g.isDark) 0.14f else 0.12f)
            val density = LocalDensity.current
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val boundaries = remember { mutableListOf<Int>() }
            Layout(
                content = content,
                modifier = Modifier.drawWithContent {
                    drawContent()
                    val inset = with(density) { separatorInset.toPx() }
                    val stroke = with(density) { 0.6.dp.toPx() }
                    boundaries.forEach { y ->
                        val start = if (rtl) 0f else inset
                        val end = if (rtl) size.width - inset else size.width
                        drawLine(separator, Offset(start, y.toFloat()), Offset(end, y.toFloat()), strokeWidth = stroke)
                    }
                },
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
                val width = constraints.maxWidth
                val height = placeables.sumOf { it.height }
                layout(width, height) {
                    boundaries.clear()
                    var y = 0
                    var visibleBefore = false
                    placeables.forEach { placeable ->
                        if (placeable.height > 0) {
                            if (visibleBefore) boundaries.add(y)
                            visibleBefore = true
                        }
                        placeable.place(0, y)
                        y += placeable.height
                    }
                }
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp),
            )
        }
    }
}

/** The tinted rounded square a settings row's icon sits in. */
@Composable
fun GlassIconBadge(icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                Brush.verticalGradient(listOf(color.copy(alpha = 0.92f), color))
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = BadgeColors.glyphOn(color), modifier = Modifier.size(IconSize.Small))
    }
}

/**
 * One row of a [GlassSection]: icon badge, title and optional subtitle, then [value] and/or a
 * [trailing] control. Clickable rows without their own trailing control get a chevron, so every row
 * that leads somewhere says so the same way.
 */
@Composable
fun GlassRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color = Glisse.colors.fill,
    subtitle: String? = null,
    value: String? = null,
    destructive: Boolean = false,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    /**
     * False for an action that is not available yet: the row dims and TalkBack reads it as a
     * disabled button, instead of it looking dim but saying nothing, or vanishing from the list.
     */
    enabled: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val g = Glisse.colors
    val content = LocalContentColor.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else DISABLED_ROW_ALPHA)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier)
            .defaultMinSize(minHeight = 54.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            GlassIconBadge(icon, if (destructive) g.destructive else iconColor)
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (destructive) g.destructive else content,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = content.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        } else if (onClick != null && showChevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Solar.Forward,
                contentDescription = null,
                tint = content.copy(alpha = 0.55f),
                modifier = Modifier
                    .size(IconSize.Small)
                    .then(if (LocalLayoutDirection.current == LayoutDirection.Rtl) Modifier.scale(-1f, 1f) else Modifier),
            )
        }
    }
}

/** A [GlassRow] whose whole width toggles a [GlassSwitch]. */
@Composable
fun GlassSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color = Glisse.colors.fill,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val haptics = rememberHaptics()
    GlassRow(
        title = title,
        icon = icon,
        iconColor = iconColor,
        subtitle = subtitle,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = { on ->
                haptics.perform(if (on) Haptic.ToggleOn else Haptic.ToggleOff)
                onCheckedChange(on)
            },
        ),
        // The switch takes its own taps and drags (so its knob lifts and follows the finger); the
        // rest of the row toggles it too, and the row speaks for both.
        trailing = {
            GlassSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                semanticsFromParent = true,
            )
        },
    )
}

/** A block inside a [GlassSection] that is not a row: a slider with its caption, a picker, a note. */
@Composable
fun GlassSectionBlock(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        content = content,
    )
}

/** Caption of a slider: label on one side, its value on the other. */
@Composable
fun GlassValueLabel(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null, iconColor: Color = Glisse.colors.fill) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            GlassIconBadge(icon, iconColor)
            Spacer(Modifier.width(14.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = LocalContentColor.current.copy(alpha = 0.72f),
        )
    }
}

/** Badge colours for the settings rows: Apple's system palette, one hue per kind of setting. */
object BadgeColors {
    val Blue = Color(0xFF0A84FF)
    val Indigo = Color(0xFF5E5CE6)
    val Purple = Color(0xFFBF5AF2)
    val Pink = Color(0xFFFF375F)
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9F0A)
    val Yellow = Color(0xFFFFCC00)
    val Green = Color(0xFF30D158)
    val Teal = Color(0xFF40C8E0)
    val Cyan = Color(0xFF64D2FF)
    val Gray = Color(0xFF8E8E93)

    /**
     * The glyph colour on a badge of [background]: white where white keeps 3:1, a near-black where
     * it would not (yellow, cyan, teal, green, orange).
     */
    fun glyphOn(background: Color): Color =
        if (background.luminance() > 0.3f) Color(0xFF1C1C1E) else Color.White
}

/** A large hero icon in a glass disc, for empty states. */
@Composable
fun GlassEmptyState(
    icon: ImageVector,
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val g = Glisse.colors
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .fieldGlass(g.field, g.fieldOutline, if (g.isDark) 0.12f else 0.5f, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = g.fill, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (message != null) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(6.dp))
            action()
        }
    }
}

/** The lens drawn under a selected row in a glass list. */
fun Modifier.glassSelection(selected: Boolean, color: Color, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp)): Modifier =
    if (selected) this.clip(shape).background(color) else this

/** How far a row that is not available yet dims (iOS's tertiary label). */
private const val DISABLED_ROW_ALPHA = 0.4f
