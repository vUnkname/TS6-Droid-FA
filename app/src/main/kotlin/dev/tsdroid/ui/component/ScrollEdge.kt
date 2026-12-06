package dev.tsdroid.ui.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Apple's scroll edge effect: where scrolling content meets floating chrome it softly fades out
 * instead of being cut on a hard line or running into the glass. Give only the edges that actually
 * have chrome over them.
 *
 * [top] is the height of the fade under a title. At the bottom, content is fully visible down to
 * [bottomFadeStart] above the edge and fully gone at [bottomFadeEnd] above it, so a floating bar
 * sits over the wallpaper rather than over half-hidden text.
 */
fun Modifier.scrollEdgeFade(
    top: Dp = 0.dp,
    bottomFadeStart: Dp = 0.dp,
    bottomFadeEnd: Dp = 0.dp,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (top > 0.dp) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = top.toPx(),
                ),
                blendMode = BlendMode.DstIn,
            )
        }
        if (bottomFadeStart > bottomFadeEnd) {
            val start = size.height - bottomFadeStart.toPx()
            val end = size.height - bottomFadeEnd.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = start,
                    endY = end,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
    }
