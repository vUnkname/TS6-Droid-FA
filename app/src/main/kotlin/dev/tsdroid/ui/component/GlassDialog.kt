package dev.tsdroid.ui.component

import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import dev.tsdroid.ui.icon.Solar
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import dev.tsdroid.han.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import dev.tsdroid.ui.theme.rememberReduceMotion
import dev.tsdroid.ui.theme.GlisseMotion
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.tsdroid.ui.theme.Glisse

/**
 * One overlay on the screen. It stays in the host after its owner leaves the composition, while it
 * plays its exit animation, and is removed once the panel reports through [finish] that it is gone.
 */
@Stable
internal class OverlayEntry(val key: Any, val pushesBack: Boolean, block: @Composable () -> Unit) {
    var block by mutableStateOf(block)
    /** False once the owner has left: the panel animates out, then calls [finish]. */
    var visible by mutableStateOf(true)
    internal var onFinished: () -> Unit = {}
    fun finish() = onFinished()
}

/**
 * The screen's overlay slot.
 */
@Stable
class GlassOverlayHostState {
    /**
     * Open overlays, bottom first. A stack rather than one slot: a dialog opened from inside a sheet
     * (the channel picker over the connection sheet) must cover the sheet, and closing it must give
     * the sheet back instead of clearing the screen.
     */
    internal val entries = mutableStateListOf<OverlayEntry>()

    internal fun show(key: Any, pushesBack: Boolean = false, block: @Composable () -> Unit) {
        val existing = entries.firstOrNull { it.key === key }
        if (existing != null) {
            existing.block = block
            // Shown again while it was still leaving: it turns round from where it is.
            existing.visible = true
        } else {
            val entry = OverlayEntry(key, pushesBack, block)
            entry.onFinished = { if (!entry.visible) entries.remove(entry) }
            entries.add(entry)
        }
    }

    internal fun clear(key: Any) {
        entries.firstOrNull { it.key === key }?.visible = false
    }

    /** True while any overlay is on screen (or arriving): what is under it must leave TalkBack's reach. */
    val hasVisible: Boolean get() = entries.any { it.visible }

    /**
     * True while a sheet is up. A sheet is a new layer of the same task, so the screen under it
     * steps back, as a page sheet does on iOS; a dialog is only a question and leaves it in place.
     */
    val hasSheet: Boolean get() = entries.any { it.visible && it.pushesBack }
}

/**
 * What a panel needs to animate itself in and out: whether it should be on screen, and whom to tell
 * when its exit animation is over.
 */
@Stable
internal class OverlayPresence(visible: () -> Boolean, val onExited: () -> Unit) {
    private val visibleRead = visible
    val visible: Boolean get() = visibleRead()
}

private val LocalOverlayPresence = compositionLocalOf<OverlayPresence?> { null }

/** In-place panels (no host) are only ever on screen: they enter, and leave with their owner. */
private val AlwaysPresent = OverlayPresence(visible = { true }, onExited = {})

@Composable
fun rememberGlassOverlayHostState(): GlassOverlayHostState = remember { GlassOverlayHostState() }

/**
 * Where [GlassDialog] draws itself.
 *
 * A dialog declared deep in the tree — inside a settings tab, inside a panel that slides over the
 * screen — would otherwise be clipped by whatever contains it, and the floating bar (a sibling of the
 * content, drawn above it) would sit on top of its scrim. Through this host the dialog is composed at
 * the screen root instead, wherever in the tree it was declared.
 */
val LocalGlassOverlayHost = compositionLocalOf<GlassOverlayHostState?> { null }

/**
 * Renders whatever [GlassDialog] currently wants on top. Put one at the root of a screen, after the
 * screen's content so that it draws last.
 */
@Composable
fun GlassOverlayHost(state: GlassOverlayHostState) {
    // Only the topmost overlay is reachable by a screen reader: a sheet under a dialog is covered,
    // exactly like the screen under the sheet (Apple: a modal prevents interaction with the parent).
    val top = state.entries.lastOrNull { it.visible }
    state.entries.forEach { entry ->
        key(entry.key) {
            val presence = remember(entry) { OverlayPresence(visible = { entry.visible }, onExited = entry::finish) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (entry === top) Modifier else Modifier.clearAndSetSemantics {}),
            ) {
                CompositionLocalProvider(LocalOverlayPresence provides presence) { entry.block() }
            }
        }
    }
}

/**
 * A dialog drawn inside the screen it belongs to instead of in a window of its own.
 *
 * Android gives `Dialog` — and so `AlertDialog`, a `DropdownMenu` and a `ModalBottomSheet` — its own
 * window. The wallpaper is painted in the activity's window, so nothing inside a dialog window has a
 * backdrop to blur: those surfaces could only ever be opaque slabs. This one is the same frosted
 * material as the cards, over a dimming scrim that is part of the composition, which is what lets it
 * blur what is really behind it.
 *
 * Compose it inside an `if` to own its lifetime. It renders through [LocalGlassOverlayHost] when the
 * surrounding screen provides one — recommended, it then covers the whole screen, floating bar
 * included — and in place otherwise.
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    wallpaper: ImageBitmap? = null,
    shape: Shape = RoundedCornerShape(30.dp),
    zIndex: Float = 4f,
    /** Shown between the title and the buttons: a list, a tree, text fields — anything. */
    body: (@Composable ColumnScope.() -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    confirmButton: (@Composable () -> Unit)? = null,
) {
    val host = LocalGlassOverlayHost.current
    if (host == null) {
        GlassDialogPanel(
            onDismissRequest = onDismissRequest,
            title = title,
            modifier = modifier,
            wallpaper = wallpaper,
            shape = shape,
            zIndex = zIndex,
            body = body,
            dismissButton = dismissButton,
            confirmButton = confirmButton,
        )
        return
    }

    // Hand this dialog to the screen's slot, and drop it again when the dialog leaves the composition.
    // The lambda keeps its identity while its captures are stable, so this does not churn the host.
    val overlayKey = remember { Any() }
    SideEffect {
        host.show(overlayKey) {
            GlassDialogPanel(
                onDismissRequest = onDismissRequest,
                title = title,
                modifier = modifier,
                wallpaper = wallpaper,
                shape = shape,
                zIndex = zIndex,
                body = body,
                dismissButton = dismissButton,
                confirmButton = confirmButton,
            )
        }
    }
    DisposableEffect(host) { onDispose { host.clear(overlayKey) } }
}

@Composable
private fun GlassDialogPanel(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier,
    wallpaper: ImageBitmap?,
    shape: Shape,
    zIndex: Float,
    body: (@Composable ColumnScope.() -> Unit)?,
    dismissButton: (@Composable () -> Unit)?,
    confirmButton: (@Composable () -> Unit)?,
) {
    val presence = LocalOverlayPresence.current ?: AlwaysPresent
    val visible = presence.visible
    val reduceMotion = rememberReduceMotion()

    // 0 = gone, 1 = on screen. One spring drives the scrim and the panel together, and it always
    // starts from where the dialog is now, so closing a dialog that is still arriving turns it round
    // instead of finishing the entrance first.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            progress.animateTo(1f, GlisseMotion.standard())
        } else {
            progress.animateTo(0f, GlisseMotion.standard())
            presence.onExited()
        }
    }

    // Without this a dialog the user cannot dismiss with the back gesture is a trap. A dialog on its
    // way out no longer takes the gesture: it belongs to whatever is underneath.
    BackHandler(enabled = visible) { onDismissRequest() }

    Box(modifier = modifier.fillMaxSize().zIndex(zIndex)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(Glisse.colors.scrim)
                // The scrim is a touch target only; the panel itself carries "dismiss" for TalkBack.
                .clearAndSetSemantics {}
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissRequest,
                        )
                    } else Modifier
                ),
        )
        LiquidGlassPanel(
            modifier = Modifier
                .align(Alignment.Center)
                // Stays inside the safe area (status bar, cutout, navigation bar) and centred in the
                // space above the keyboard when a field in it is typed in; a tall dialog is capped
                // there instead of running off screen in landscape or at large text sizes.
                .safeDrawingPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp)
                .widthIn(max = 400.dp)
                // Materialises rather than just fading: the pane grows into place from a little
                // smaller and comes into focus, and leaves the same way (Apple: "if something
                // disappears one way, we expect it to emerge from where it came"; animate blur and
                // scale together). With reduced motion it only fades.
                .graphicsLayer { materialize(progress.value, DIALOG_START_SCALE, reduceMotion) }
                // Announced as a pane when it opens, and closable with TalkBack's dismiss action.
                .semantics {
                    paneTitle = title
                    dismiss { onDismissRequest(); true }
                },
            wallpaper = wallpaper,
            shape = shape,
            elevation = 24.dp,
            contentPadding = PaddingValues(0.dp),
        ) { contentColor ->
            CompositionLocalProvider(LocalContentColor provides contentColor, LocalOnGlassPanel provides true) {
                Column(modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 18.dp)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    body?.invoke(this)
                    // Glisse's alert actions: equal-width capsules along the bottom edge, the one to
                    // press last at the end.
                    if (dismissButton != null || confirmButton != null) {
                        DialogActions(
                            dismissButton = dismissButton,
                            confirmButton = confirmButton,
                            modifier = Modifier.padding(top = 20.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * A dialog's buttons: side by side in equal halves when both labels fit, stacked full width (the
 * confirming one on top, as iOS alerts stack) when either would not — at a large text size or with a
 * long translation — so a label is never squeezed or cut.
 */
@Composable
private fun DialogActions(
    dismissButton: (@Composable () -> Unit)?,
    confirmButton: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val buttons = listOfNotNull(dismissButton, confirmButton)
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = { buttons.forEach { button -> Box { button() } } },
    ) { measurables, constraints ->
        val gap = 10.dp.roundToPx()
        val width = constraints.maxWidth
        val half = if (measurables.size > 1) (width - gap) / 2 else width
        val stack = measurables.size > 1 && measurables.any { it.maxIntrinsicWidth(Constraints.Infinity) > half }
        if (!stack) {
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(half)) }
            val height = placeables.maxOf { it.height }
            layout(width, height) {
                var x = 0
                placeables.forEach { p ->
                    // Relative, so right-to-left languages get the mirrored order: the confirm
                    // button on the leading (left) side, where an RTL reader finishes the row.
                    p.placeRelative(x, (height - p.height) / 2)
                    x += half + gap
                }
            }
        } else {
            // Stacked: confirm first, then dismiss.
            val placeables = measurables.reversed().map { it.measure(Constraints.fixedWidth(width)) }
            val height = placeables.sumOf { it.height } + gap * (placeables.size - 1)
            layout(width, height) {
                var y = 0
                placeables.forEach { p ->
                    p.placeRelative(0, y)
                    y += p.height + gap
                }
            }
        }
    }
}

/** How small a dialog starts before it grows into place. */
private const val DIALOG_START_SCALE = 0.92f

/**
 * A button for [GlassDialog]'s action row: fills its slot, `--lg-dialog-action` glass, or the accent
 * when it is the [primary] answer, or red when it is [destructive].
 */
@Composable
fun GlassDialogButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    GlassButton(
        onClick = onClick,
        text = text,
        variant = if (primary) GlassButtonVariant.Filled else GlassButtonVariant.Glass,
        destructive = destructive,
        enabled = enabled,
        loading = loading,
        size = GlassControlSize.Large,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The small round close button at the end of a sheet's header. Every sheet has one, so a swipe, a
 * tap on the scrim or the back gesture is never the only way out (Apple: a sheet has a visible way
 * to close it).
 */
@Composable
fun GlassSheetCloseButton(onClick: () -> Unit) {
    GlassButton(
        onClick = onClick,
        icon = Solar.X,
        contentDescription = stringResource(R.string.close),
        size = GlassControlSize.Small,
    )
}

/**
 * A bottom sheet in the app's frosted material.
 *
 * Material's `ModalBottomSheet` opens a window of its own, so — exactly like `AlertDialog` — there
 * is no wallpaper inside it to blur and it can only ever be an opaque slab. This draws the same
 * [LiquidGlassPanel] the dialogs use, anchored to the bottom edge, and routes through
 * [LocalGlassOverlayHost] so it covers the floating bars too.
 *
 * Compose it inside an `if` to own its lifetime. Drag down (or tap the scrim, or use the back
 * gesture) to dismiss.
 */
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    wallpaper: ImageBitmap? = null,
    modifier: Modifier = Modifier,
    zIndex: Float = 4f,
    body: @Composable ColumnScope.() -> Unit,
) {
    val host = LocalGlassOverlayHost.current
    if (host == null) {
        GlassBottomSheetPanel(onDismissRequest, wallpaper, modifier, zIndex, body)
        return
    }

    val overlayKey = remember { Any() }
    SideEffect {
        host.show(overlayKey, pushesBack = true) {
            GlassBottomSheetPanel(onDismissRequest, wallpaper, modifier, zIndex, body)
        }
    }
    DisposableEffect(host) { onDispose { host.clear(overlayKey) } }
}

@Composable
private fun GlassBottomSheetPanel(
    onDismissRequest: () -> Unit,
    wallpaper: ImageBitmap?,
    modifier: Modifier,
    zIndex: Float,
    body: @Composable ColumnScope.() -> Unit,
) {
    val presence = LocalOverlayPresence.current ?: AlwaysPresent
    val visible = presence.visible
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val sheetPaneTitle = stringResource(R.string.a11y_sheet)
    val grabberLabel = stringResource(R.string.a11y_sheet_grabber)
    val closeLabel = stringResource(R.string.close)

    // How far the sheet is pushed down from its resting place, in px: the one value the finger and
    // every animation write to. Animations always start from it, so the sheet can be caught and
    // thrown back at any moment, mid-entrance or mid-exit included.
    var offset by remember { mutableFloatStateOf(0f) }
    // The distance that takes the sheet fully off screen: from its top edge to the bottom of the
    // container. Zero until the first layout pass.
    var travel by remember { mutableFloatStateOf(0f) }
    // Under reduced motion the sheet fades in place instead of travelling.
    val fade = remember { Animatable(if (reduceMotion) 0f else 1f) }
    var animation by remember { mutableStateOf<Job?>(null) }
    // The finger's speed when it let go, handed to the exit so a flick carries straight through.
    var releaseVelocity by remember { mutableFloatStateOf(0f) }
    var entered by remember { mutableStateOf(false) }
    // While the finger is past the resting place, the finger's own travel (the sheet follows it
    // less and less: rubber-banding).
    var fingerOffset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    fun animateOffset(target: Float, spec: AnimationSpec<Float>, velocity: Float = 0f, then: () -> Unit = {}) {
        animation?.cancel()
        animation = scope.launch {
            animate(initialValue = offset, targetValue = target, initialVelocity = velocity, animationSpec = spec) { value, _ ->
                offset = value
            }
            then()
        }
    }

    // The remembered scroll connection below outlives recompositions: it must call the latest
    // dismiss callback, not the one from the first frame.
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    // Let go: decide from where the flick would come to rest, not from where the finger let go, so a
    // short quick flick dismisses and a long slow drag that stops does not.
    suspend fun settle(velocity: Float) {
        dragging = false
        val projected = offset + GlisseMotion.project(velocity)
        if (travel > 0f && projected > travel * DISMISS_FRACTION) {
            releaseVelocity = velocity.coerceAtLeast(0f)
            currentOnDismiss()
            // The owner may refuse to close (a download still running): settle back.
            withFrameNanos { }
            if (presence.visible) {
                releaseVelocity = 0f
                animateOffset(0f, GlisseMotion.momentum(), velocity)
            }
        } else {
            animateOffset(0f, GlisseMotion.momentum(), velocity)
        }
    }

    // Scrolling content inside the sheet (a list, a long form) would otherwise swallow every drag
    // that starts on it. As on iOS: pulling down on content that is already at its top moves the
    // sheet, pushing a lowered sheet back up raises it before the content scrolls, and the fling
    // that ends the gesture belongs to the sheet while the sheet is out of place.
    val sheetScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y >= 0f || offset <= 0f) return Offset.Zero
                val consumed = available.y.coerceAtLeast(-offset)
                offset += consumed
                fingerOffset = offset
                return Offset(0f, consumed)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f || !presence.visible) return Offset.Zero
                if (!dragging) {
                    animation?.cancel()
                    dragging = true
                }
                offset += available.y
                fingerOffset = offset
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset <= 0f && !dragging) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }

    LaunchedEffect(visible, travel) {
        if (travel <= 0f) {
            // Never laid out: there is nothing to animate out of the way.
            if (!visible) presence.onExited()
            return@LaunchedEffect
        }
        if (visible) {
            when {
                reduceMotion -> {
                    entered = true
                    fade.animateTo(1f, tween(FADE_MILLIS))
                }
                !entered -> {
                    entered = true
                    offset = travel
                    animateOffset(0f, GlisseMotion.standard())
                }
                // Shown again while it was leaving: back up from wherever it is.
                offset != 0f && !dragging -> animateOffset(0f, GlisseMotion.standard())
            }
        } else if (reduceMotion) {
            animation?.cancel()
            fade.animateTo(0f, tween(FADE_MILLIS))
            presence.onExited()
        } else {
            // Out the way it came in. After a flick the drawer spring carries the finger's speed.
            val velocity = releaseVelocity
            animateOffset(
                target = travel,
                spec = if (velocity > 0f) GlisseMotion.momentum() else GlisseMotion.standard(),
                velocity = velocity,
                then = presence.onExited,
            )
        }
    }

    // A sheet on its way out no longer takes the back gesture.
    BackHandler(enabled = visible) { onDismissRequest() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(zIndex),
    ) {
        // The scrim follows the sheet the whole way, finger included: half dragged away, half dimmed.
        val shown = if (travel > 0f) (1f - offset / travel).coerceIn(0f, 1f) else 0f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = shown * fade.value }
                .background(Glisse.colors.scrim)
                .clearAndSetSemantics {}
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissRequest,
                        )
                    } else Modifier
                ),
        )
        LiquidGlassPanel(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // Glisse's sheet floats: inset from the sides and the bottom edge, rounded all round.
                // A tall sheet stops short of the status bar instead of growing under it.
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 16.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(8.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    val parentHeight = coordinates.parentLayoutCoordinates?.size?.height ?: 0
                    val top = coordinates.positionInParent().y
                    val distance = (parentHeight - top).coerceAtLeast(0f)
                    if (distance > 0f && distance != travel) travel = distance
                }
                .graphicsLayer {
                    // Hidden until it knows how far it has to travel, so it never flashes in place.
                    alpha = if (travel > 0f) fade.value else 0f
                    translationY = offset
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    enabled = visible,
                    onDragStarted = {
                        // Caught mid-flight: stop where it is and follow the finger from there.
                        animation?.cancel()
                        dragging = true
                        fingerOffset = offset
                    },
                    state = rememberDraggableState { delta ->
                        // 1:1 downwards; upwards past the resting place it resists more the further
                        // it goes instead of stopping dead.
                        fingerOffset += delta
                        offset = if (fingerOffset >= 0f) fingerOffset
                        else -GlisseMotion.rubberBand(-fingerOffset, travel.coerceAtLeast(1f))
                    },
                    onDragStopped = { velocity -> settle(velocity) },
                )
                .nestedScroll(sheetScroll)
                .semantics {
                    paneTitle = sheetPaneTitle
                    dismiss { onDismissRequest(); true }
                },
            wallpaper = wallpaper,
            shape = RoundedCornerShape(34.dp),
            elevation = 24.dp,
            contentPadding = PaddingValues(0.dp),
        ) { contentColor ->
            CompositionLocalProvider(LocalContentColor provides contentColor, LocalOnGlassPanel provides true) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp)
                        .padding(bottom = 20.dp),
                ) {
                    // Grabber: says the sheet can be dragged. For TalkBack it is a real control that
                    // dismisses the sheet (Apple: a grabber also works with VoiceOver).
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 12.dp)
                            .size(width = 36.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(LocalContentColor.current.copy(alpha = 0.22f))
                            .semantics {
                                contentDescription = grabberLabel
                                role = Role.Button
                                onClick(label = closeLabel) { onDismissRequest(); true }
                            },
                    )
                    body()
                }
            }
        }
    }
}

/** Past this share of its height (projected from the flick), a released sheet is dismissed. */
private const val DISMISS_FRACTION = 0.5f

/** The cross-fade that replaces the slide under reduced motion. */
private const val FADE_MILLIS = 200

/**
 * A full-screen look at a picture, in the app's overlay slot rather than a dialog window of its own:
 * it materialises over a dark scrim, has a visible close button inside the safe area, closes with
 * Back, a tap outside the picture or TalkBack's dismiss action, and can be zoomed with two fingers
 * or a double tap (and panned while zoomed).
 */
@Composable
fun GlassImageViewer(
    bitmap: ImageBitmap,
    contentDescription: String?,
    onDismissRequest: () -> Unit,
) {
    val host = LocalGlassOverlayHost.current
    if (host == null) {
        GlassImageViewerPanel(bitmap, contentDescription, onDismissRequest)
        return
    }
    val overlayKey = remember { Any() }
    SideEffect {
        host.show(overlayKey) { GlassImageViewerPanel(bitmap, contentDescription, onDismissRequest) }
    }
    DisposableEffect(host) { onDispose { host.clear(overlayKey) } }
}

@Composable
private fun GlassImageViewerPanel(
    bitmap: ImageBitmap,
    contentDescription: String?,
    onDismissRequest: () -> Unit,
) {
    val presence = LocalOverlayPresence.current ?: AlwaysPresent
    val visible = presence.visible
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) {
            progress.animateTo(1f, GlisseMotion.standard())
        } else {
            progress.animateTo(0f, GlisseMotion.standard())
            presence.onExited()
        }
    }
    BackHandler(enabled = visible) { onDismissRequest() }

    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    val title = contentDescription ?: stringResource(R.string.a11y_image)

    Box(modifier = Modifier.fillMaxSize().zIndex(5f)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(Color.Black.copy(alpha = 0.92f))
                .clearAndSetSemantics {}
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissRequest,
                        )
                    } else Modifier
                ),
        )
        androidx.compose.foundation.Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.Center)
                .safeDrawingPadding()
                .padding(16.dp)
                .graphicsLayer {
                    materialize(progress.value, DIALOG_START_SCALE, reduceMotion)
                    scaleX *= zoom
                    scaleY *= zoom
                    translationX = pan.x
                    translationY = pan.y
                }
                .semantics {
                    paneTitle = title
                    dismiss { onDismissRequest(); true }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            val target = if (zoom > 1.01f) 1f else IMAGE_DOUBLE_TAP_ZOOM
                            val startZoom = zoom
                            val startPan = pan
                            scope.launch {
                                animate(0f, 1f, animationSpec = GlisseMotion.reposition()) { t, _ ->
                                    zoom = startZoom + (target - startZoom) * t
                                    pan = startPan * (1f - t)
                                }
                            }
                        },
                        // A tap on the picture itself does nothing; only the scrim closes.
                        onTap = {},
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, panChange, zoomChange, _ ->
                        zoom = (zoom * zoomChange).coerceIn(1f, IMAGE_MAX_ZOOM)
                        pan = if (zoom > 1f) pan + panChange else Offset.Zero
                    }
                },
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(12.dp)
                .graphicsLayer { alpha = progress.value },
        ) {
            GlassSheetCloseButton(onClick = onDismissRequest)
        }
    }
}

private const val IMAGE_DOUBLE_TAP_ZOOM = 2.5f
private const val IMAGE_MAX_ZOOM = 5f
