package dev.tsdroid.ui.component

import dev.tsdroid.han.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import dev.tsdroid.ui.theme.GlisseMotion
import dev.tsdroid.ui.theme.rememberReduceMotion

/**
 * Glass that arrives as a material rather than a plain fade (Apple: "materialize, don't just fade";
 * animate blur and scale together). At [progress] 0 the surface is small, transparent and out of
 * focus; at 1 it is sharp and in place. Under reduced motion only the opacity changes. The blur
 * needs API 31; older devices get scale and opacity.
 */
fun GraphicsLayerScope.materialize(
    progress: Float,
    startScale: Float,
    reduceMotion: Boolean,
    maxBlurPx: Float = MATERIALIZE_BLUR_DP * density,
) {
    val p = progress.coerceIn(0f, 1f)
    alpha = p
    if (reduceMotion) {
        scaleX = 1f
        scaleY = 1f
        renderEffect = null
        return
    }
    val scale = startScale + (1f - startScale) * p
    scaleX = scale
    scaleY = scale
    val radius = (1f - p) * maxBlurPx
    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5f) {
        BlurEffect(radius, radius, TileMode.Decal)
    } else null
}

/** How out of focus glass is at the very start of its entrance. */
const val MATERIALIZE_BLUR_DP = 12f

/** How small a menu starts before it grows out of its button. */
private const val MENU_START_SCALE = 0.4f

/**
 * Shows a menu for [target] while it is non-null, and keeps the last one on screen while it animates
 * away. The menu grows out of [anchor] (the button that opened it, in root pixels) and shrinks back
 * into it — Apple: anchor a menu to its source, enter and exit along the same path. One spring
 * drives it from wherever it is, so closing a menu that is still opening turns it round.
 *
 * [modifier] goes on the full-screen layer that holds the menu (give it the z-index there).
 * [content] gets the item and a modifier for the menu's card (it carries the transform and must go
 * on the card itself, not on a full-screen box). While the menu leaves, taps go through to nothing:
 * a row cannot be triggered for an item that is already being dismissed.
 */
@Composable
fun <T : Any> AnchoredMenu(
    target: T?,
    anchor: Offset,
    modifier: Modifier = Modifier,
    content: @Composable (item: T, cardModifier: Modifier) -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val menuTitle = stringResource(R.string.a11y_menu)
    val last = remember { object { var item: T? = null } }
    if (target != null) last.item = target
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target != null) {
        progress.animateTo(if (target != null) 1f else 0f, GlisseMotion.standard())
        if (target == null) last.item = null
    }
    val item = last.item ?: return
    if (target == null && progress.value <= 0f) return

    var cardTopLeft by remember { mutableStateOf(Offset.Zero) }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    val leaving = target == null
    val cardModifier = Modifier
        // Measured outside the transform, so the origin is computed against the card's real place.
        .onGloballyPositioned {
            cardTopLeft = it.positionInRoot()
            cardSize = it.size
        }
        .graphicsLayer {
            if (cardSize.width > 0 && cardSize.height > 0) {
                transformOrigin = TransformOrigin(
                    (anchor.x - cardTopLeft.x) / cardSize.width,
                    (anchor.y - cardTopLeft.y) / cardSize.height,
                )
            }
            materialize(progress.value, MENU_START_SCALE, reduceMotion)
        }
        // Announced as a menu when it opens.
        .semantics { paneTitle = menuTitle }

    Box(
        modifier = if (leaving) {
            modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
        } else modifier,
    ) {
        content(item, cardModifier)
    }
}
