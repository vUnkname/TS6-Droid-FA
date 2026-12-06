package dev.tsdroid.ui.component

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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.shadow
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

/** How much glass grows under the finger. */
private const val PRESSED_SCALE = 1.04f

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
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Feedback lives on the press itself, the moment the finger lands: glass lights up and grows a
    // little, as Glisse's and iOS 26's glass does; a plain (label-only) button dims instead, as iOS
    // plain buttons do. Critically damped: nothing was thrown, so nothing should wobble.
    val pressedNow = pressed && enabled && !loading
    val scale by animateFloatAsState(
        targetValue = if (pressedNow && variant != GlassButtonVariant.Plain) PRESSED_SCALE else 1f,
        animationSpec = GlisseMotion.press(),
        label = "glassButtonScale",
    )
    val pressDim by animateFloatAsState(
        targetValue = if (pressedNow && variant == GlassButtonVariant.Plain) PRESSED_PLAIN_ALPHA else 1f,
        animationSpec = GlisseMotion.press(),
        label = "glassButtonDim",
    )
    val iconOnly = text == null && icon != null
    val shape = CircleShape

    // A destructive action is never the prominent filled button (Apple: don't give the primary role
    // to a destructive action): it is neutral glass with a red label.
    val (fill, contentColor) = when {
        destructive && variant != GlassButtonVariant.Plain -> controlFill(pressed) to g.destructive
        variant == GlassButtonVariant.Filled -> (tint ?: g.fillSolid) to Color.White
        variant == GlassButtonVariant.Plain -> Color.Transparent to (if (destructive) g.destructive else tint ?: g.fill)
        else -> controlFill(pressed) to (tint ?: g.foreground)
    }

    val base = modifier
        // Every button keeps its look but gets at least the 48dp touch area (Apple: 44pt; Material:
        // 48dp), small text buttons and 40dp circles included.
        .minimumInteractiveComponentSize()
        .scale(scale)
        .alpha((if (enabled) 1f else 0.4f) * pressDim)
        // An icon-only circle keeps its exact size; a labelled button grows taller with the system
        // text size instead of clipping its label (Apple: scale layout with Dynamic Type).
        .let {
            if (iconOnly) it.size(size.height)
            else it.heightIn(min = size.height).defaultMinSize(minWidth = size.height)
        }
    val surfaced = when (variant) {
        GlassButtonVariant.Plain -> base.clip(shape)
        else -> base.fieldGlass(
            fill = fill,
            outline = if (variant == GlassButtonVariant.Glass || destructive) g.fieldOutline else Color.White.copy(alpha = 0.18f),
            rim = if (g.isDark) 0.10f else 0.45f,
            shape = shape,
        )
    }

    Row(
        modifier = surfaced
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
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
 * iOS 26's switch: a wide capsule track (`--lg-on` when on) with a white glass pill for a thumb,
 * which stretches under the finger.
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val g = Glisse.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val trackWidth = 60.dp
    val trackHeight = 28.dp
    val inset = 2.dp
    val thumbWidth by animateDpAsState(
        targetValue = if (pressed) 42.dp else 36.dp,
        animationSpec = GlisseMotion.press(),
        label = "switchThumbWidth",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - inset - thumbWidth else inset,
        animationSpec = GlisseMotion.reposition(),
        label = "switchThumbOffset",
    )
    val track by animateColorAsState(if (checked) g.on else g.off, label = "switchTrack")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = rememberHaptics()

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .size(trackWidth, trackHeight)
            .clip(CircleShape)
            .background(track)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        interactionSource = interaction,
                        indication = null,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = { on ->
                            haptics.perform(if (on) Haptic.ToggleOn else Haptic.ToggleOff)
                            onCheckedChange(on)
                        },
                    )
                } else Modifier
            ),
    ) {
        Box(
            modifier = Modifier
                .align(if (rtl) Alignment.CenterEnd else Alignment.CenterStart)
                .offset(x = if (rtl) -thumbOffset else thumbOffset)
                .size(width = thumbWidth, height = trackHeight - inset * 2)
                .shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.25f))
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * Glisse's slider: a 6dp rail with an accent fill and a white glass pill for a thumb. [steps] works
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
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    var dragging by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val thumbWidth = 38.dp
    val thumbHeight = 24.dp
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.12f else 1f,
        animationSpec = GlisseMotion.press(),
        label = "sliderThumb",
    )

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
        val thumbPx = with(density) { thumbWidth.toPx() }
        val travel = (widthPx - thumbPx).coerceAtLeast(1f)
        fun valueAt(x: Float): Float {
            val f = ((x - thumbPx / 2f) / travel).coerceIn(0f, 1f)
            val directed = if (rtl) 1f - f else f
            return snap(valueRange.start + directed * span)
        }
        val gestures = if (enabled) {
            Modifier
                .pointerInput(valueRange, steps, rtl, widthPx) {
                    detectTapGestures(onTap = { offset ->
                        emit(valueAt(offset.x))
                        currentOnFinished?.invoke()
                    })
                }
                .pointerInput(valueRange, steps, rtl, widthPx) {
                    // Where on the thumb it was caught: a thumb grabbed off-centre keeps that offset
                    // under the finger instead of jumping so its centre lands there (Apple: respect
                    // the offset from where they grabbed it). A drag that starts on the bare rail
                    // takes the thumb to the finger.
                    var grabOffset = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            val f = ((currentValue - valueRange.start) / span).coerceIn(0f, 1f)
                            val thumbCenter = thumbPx / 2f + (if (rtl) 1f - f else f) * travel
                            grabOffset = if (kotlin.math.abs(offset.x - thumbCenter) <= thumbPx / 2f + viewConfiguration.touchSlop) {
                                offset.x - thumbCenter
                            } else 0f
                            emit(valueAt(offset.x - grabOffset))
                        },
                        onDragEnd = {
                            dragging = false
                            currentOnFinished?.invoke()
                        },
                        onDragCancel = {
                            dragging = false
                            currentOnFinished?.invoke()
                        },
                        // Absolute position rather than summed deltas: the first delta already
                        // includes the touch slop that onDragStart's position accounts for.
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            emit(valueAt(change.position.x - grabOffset))
                        },
                    )
                }
        } else Modifier

        Box(modifier = Modifier.fillMaxSize().then(gestures)) {
            // Rail, inset by half a thumb so the fill starts and ends under the thumb's centre.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = thumbWidth / 2)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(g.rail),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .fillMaxWidth(shownFraction)
                        .clip(CircleShape)
                        .background(g.fill),
                )
            }
            val thumbX = with(density) { (travel * shownFraction).toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbX)
                    .scale(thumbScale)
                    .size(thumbWidth, thumbHeight)
                    .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.22f))
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.75.dp, Color.Black.copy(alpha = 0.04f), CircleShape),
            )
        }
    }
}

/**
 * One of 2-5 options side by side (Glisse's SegmentedControl): a capsule track with a glass thumb
 * that slides to the selected option. Labels are kept to one line and shrink to fit.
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
    val haptics = rememberHaptics()
    val inset = 3.dp
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(size.height)
            .fieldGlass(
                fill = g.segmentTrack,
                outline = g.fieldOutline,
                rim = if (g.isDark) 0.06f else 0.3f,
                shape = CircleShape,
            ),
    ) {
        val slot = (maxWidth - inset * 2) / options.size
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val thumbX by animateDpAsState(
            targetValue = slot * selectedIndex.coerceIn(0, options.lastIndex),
            animationSpec = GlisseMotion.reposition(),
            label = "segmentThumb",
        )
        Box(
            modifier = Modifier
                .align(if (rtl) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = inset)
                .offset(x = if (rtl) -thumbX else thumbX)
                .width(slot)
                .fillMaxHeight()
                .padding(vertical = inset)
                .shadow(if (g.isDark) 0.dp else 2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                .clip(CircleShape)
                .background(g.segmentThumb),
        )
        Row(modifier = Modifier.fillMaxSize().padding(horizontal = inset)) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                // Press state: the label dims and dips under the finger before the thumb moves.
                val segmentInteraction = remember { MutableInteractionSource() }
                val segmentPressed by segmentInteraction.collectIsPressedAsState()
                val segmentScale by animateFloatAsState(
                    targetValue = if (segmentPressed) 0.94f else 1f,
                    animationSpec = GlisseMotion.press(),
                    label = "segmentPress$index",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .scale(segmentScale)
                        .alpha(if (segmentPressed && !selected) 0.7f else 1f)
                        .selectable(
                            selected = selected,
                            interactionSource = segmentInteraction,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                if (index != selectedIndex) haptics.perform(Haptic.Tick)
                                onSelect(index)
                            },
                        )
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
        trailing = { GlassSwitch(checked = checked, onCheckedChange = null, enabled = enabled) },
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
