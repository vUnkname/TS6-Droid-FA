package dev.tsdroid.ui.component

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate

/**
 * Pieces of Glisse's lifted glass, drawn on a capsule that fills the draw scope. Glisse's thumbs and
 * selection lenses rest as an opaque face and, while a finger holds them, lift into clear glass: the
 * face fades, a rim of light comes up around the edge and the lens casts a soft drop shadow
 * (styles.css: .lg-switch-thumb, .lg-tab-lens, .lg-tab-rim).
 */
internal object GlassLens {
    /** A capsule's soft shadow, like CSS `0 [dy] [blur] color`, drawn under whatever comes next. */
    fun DrawScope.capsuleShadow(color: Color, blur: Float, dy: Float, size: Size = this.size, topLeft: Offset = Offset.Zero) {
        if (color.alpha <= 0f || blur <= 0f) return
        // Like a CSS box-shadow, only outside the shape: under clear glass it must not show through.
        val shape = Path().apply {
            addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + size.width, topLeft.y + size.height, CornerRadius(size.minDimension / 2f)))
        }
        clipPath(shape, clipOp = ClipOp.Difference) { drawShadowLayer(color, blur, dy, size, topLeft) }
    }

    private fun DrawScope.drawShadowLayer(color: Color, blur: Float, dy: Float, size: Size, topLeft: Offset) {
        drawIntoCanvas { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = android.graphics.Color.TRANSPARENT
                setShadowLayer(blur / 2f, 0f, dy, color.toArgb())
            }
            // Painted in a colour that is nearly invisible; only its shadow layer shows.
            paint.color = Color.Black.copy(alpha = 0.004f).toArgb()
            val radius = size.minDimension / 2f
            canvas.nativeCanvas.drawRoundRect(
                topLeft.x, topLeft.y, topLeft.x + size.width, topLeft.y + size.height,
                radius, radius, paint,
            )
        }
    }

    /**
     * Glisse's rim on a thumb: a 1.5px inner line of white at half strength, a brighter 2px light
     * along the top, a faint inner shade and a faint inner glow (the thumb's inset box-shadows).
     * [lift] adds the lens's refracting ring of light on top.
     */
    fun DrawScope.capsuleRim(density: Float, lift: Float, dark: Boolean, topLeft: Offset = Offset.Zero, size: Size = this.size) {
        translate(topLeft.x, topLeft.y) { rim(density, lift, dark, size) }
    }

    /** Clips [block] to the capsule at [topLeft] of [size]. */
    fun DrawScope.clipPathCapsule(topLeft: Offset, size: Size, block: DrawScope.() -> Unit) {
        val path = Path().apply {
            addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + size.width, topLeft.y + size.height, CornerRadius(size.minDimension / 2f)))
        }
        clipPath(path, block = block)
    }

    private fun DrawScope.rim(density: Float, lift: Float, dark: Boolean, size: Size) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = CornerRadius(size.minDimension / 2f)
        val line = 1.5f * density
        drawRoundRect(
            color = Color.White.copy(alpha = 0.5f),
            topLeft = Offset(line / 2f, line / 2f),
            size = Size(size.width - line, size.height - line),
            cornerRadius = CornerRadius(radius.x - line / 2f),
            style = Stroke(width = line),
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.45f),
                (2.5f * density / size.height).coerceIn(0.01f, 0.5f) to Color.Transparent,
                startY = 0f,
                endY = size.height,
            ),
            size = size,
            cornerRadius = radius,
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.06f),
                0.6f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.10f),
                startY = 0f,
                endY = size.height,
            ),
            size = size,
            cornerRadius = radius,
        )
        if (lift > 0.01f) {
            // The lens bends light at its rim: a bright ring that fades towards the middle.
            val ring = 4f * density
            drawRoundRect(
                brush = Brush.radialGradient(
                    0.55f to Color.Transparent,
                    1f to Color.White.copy(alpha = (if (dark) 0.22f else 0.38f) * lift),
                    center = center,
                    radius = size.maxDimension / 2f,
                ),
                size = size,
                cornerRadius = radius,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = (if (dark) 0.25f else 0.45f) * lift),
                topLeft = Offset(ring / 4f, ring / 4f),
                size = Size(size.width - ring / 2f, size.height - ring / 2f),
                cornerRadius = CornerRadius(radius.x - ring / 4f),
                style = Stroke(width = ring / 2f),
            )
        }
    }
}
