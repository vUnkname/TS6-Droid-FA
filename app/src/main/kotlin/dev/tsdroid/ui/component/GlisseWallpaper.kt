package dev.tsdroid.ui.component

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Color as AColor

/**
 * The wallpaper the glass sits on when the user has not chosen one.
 *
 * Liquid Glass is defined by what it does to what is behind it: over a flat page it reads as a faint
 * outline and nothing else (Glisse's first rule, "glass needs something behind it"). With the
 * online wallpaper switched off — the default since v2.1.5 — every card, bar and sheet in the app
 * used to sit on a plain theme colour and fell back to an opaque slab. This paints a soft colour field
 * in the spirit of Glisse's showcase instead: warm on dark, pastel on light, smooth enough that the
 * frosted copy of it carries colour without any detail competing with the text on top.
 *
 * Drawn procedurally, once per appearance, and shared: the frosted-glass cache keys on the bitmap's
 * identity, so handing out the same instance keeps the blur from being rebuilt.
 */
object GlisseWallpaper {

    /** Portrait, roughly a phone's aspect; laid out with ContentScale.Crop like any wallpaper. */
    private const val WIDTH = 720
    private const val HEIGHT = 1560

    private var light: ImageBitmap? = null
    private var dark: ImageBitmap? = null

    @Synchronized
    fun bitmap(isDark: Boolean): ImageBitmap =
        if (isDark) dark ?: paint(isDark = true).also { dark = it }
        else light ?: paint(isDark = false).also { light = it }

    private class Blob(val x: Float, val y: Float, val radius: Float, val color: Int)

    private fun paint(isDark: Boolean): ImageBitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = WIDTH.toFloat()
        val h = HEIGHT.toFloat()

        // Base: a gentle vertical wash, so the corners the blobs miss are never flat.
        val base = Paint().apply {
            shader = if (isDark) {
                LinearGradient(0f, 0f, 0f, h, AColor.rgb(18, 8, 16), AColor.rgb(8, 6, 14), Shader.TileMode.CLAMP)
            } else {
                LinearGradient(0f, 0f, 0f, h, AColor.rgb(232, 240, 255), AColor.rgb(252, 238, 244), Shader.TileMode.CLAMP)
            }
        }
        canvas.drawRect(0f, 0f, w, h, base)

        val blobs = if (isDark) {
            listOf(
                Blob(0.12f * w, 0.22f * h, 0.85f * w, AColor.argb(235, 255, 106, 26)),
                Blob(0.95f * w, 0.42f * h, 0.80f * w, AColor.argb(210, 228, 36, 94)),
                Blob(0.70f * w, 0.02f * h, 0.55f * w, AColor.argb(190, 255, 170, 60)),
                Blob(0.25f * w, 0.80f * h, 0.85f * w, AColor.argb(170, 122, 31, 255)),
                Blob(0.90f * w, 0.98f * h, 0.60f * w, AColor.argb(150, 255, 72, 120)),
            )
        } else {
            listOf(
                Blob(0.08f * w, 0.14f * h, 0.85f * w, AColor.argb(210, 120, 192, 255)),
                Blob(0.98f * w, 0.36f * h, 0.75f * w, AColor.argb(200, 255, 176, 208)),
                Blob(0.65f * w, 0.00f * h, 0.50f * w, AColor.argb(170, 168, 214, 255)),
                Blob(0.22f * w, 0.82f * h, 0.85f * w, AColor.argb(170, 186, 168, 255)),
                Blob(0.88f * w, 0.98f * h, 0.62f * w, AColor.argb(190, 255, 210, 150)),
            )
        }
        val blobPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (blob in blobs) {
            blobPaint.shader = RadialGradient(
                blob.x, blob.y, blob.radius,
                intArrayOf(blob.color, blob.color and 0x00FFFFFF),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(blob.x, blob.y, blob.radius, blobPaint)
        }

        // A single soft diagonal sweep of light across the field, the way Apple's wallpapers fold.
        val sweep = Paint().apply {
            shader = LinearGradient(
                0f, 0.25f * h, w, 0.75f * h,
                intArrayOf(
                    AColor.TRANSPARENT,
                    if (isDark) AColor.argb(46, 255, 214, 170) else AColor.argb(90, 255, 255, 255),
                    AColor.TRANSPARENT,
                ),
                floatArrayOf(0.3f, 0.5f, 0.7f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, sweep)

        return bitmap.asImageBitmap()
    }
}
