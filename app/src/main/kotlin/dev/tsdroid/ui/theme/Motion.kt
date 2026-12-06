package dev.tsdroid.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.abs

/**
 * The app's motion, in Apple's terms (WWDC 2018, "Designing Fluid Interfaces").
 *
 * Apple describes a spring by two numbers instead of mass / stiffness / damping:
 * - **damping ratio**: 1.0 settles without overshoot, below 1.0 overshoots;
 * - **response**: roughly how many seconds the value takes to get to the target. It is not a
 *   duration; the settle time comes out of the two numbers.
 *
 * Compose's [spring] takes a damping ratio and a stiffness for a unit mass, so a response converts
 * as `stiffness = (2π / response)²`.
 *
 * The rule the tokens encode: everything is critically damped by default, and bounce is kept for
 * motion that a gesture threw (a flicked sheet), never for something that just appeared.
 */
object GlisseMotion {
    /** Apple's `response` as a Compose stiffness, for a unit mass. */
    fun stiffness(response: Float): Float {
        val omega = 2f * PI.toFloat() / response
        return omega * omega
    }

    /** The default for UI that moves on its own: no overshoot, about a third of a second. */
    fun <T> standard(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = stiffness(0.35f))

    /** Moving something to a new place (a selection lens, a thumb): no overshoot, a little slower. */
    fun <T> reposition(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = stiffness(0.4f))

    /** After a gesture carried momentum (a sheet let go mid-flick): Apple's drawer spring. */
    fun <T> momentum(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = stiffness(0.3f))

    /** Press feedback: fast enough to read as instant, still a spring so a release can reverse it. */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = stiffness(0.15f))

    /**
     * Where a flick would come to rest: Apple's projection, the same exponential decay a scroll
     * view decelerates with. [velocity] is in px/s; the result is the distance in px from the
     * release point. Choose the target nearest `release + project(velocity)`, not the target
     * nearest the release point, so a quick flick throws the surface.
     */
    fun project(velocity: Float, decelerationRate: Float = 0.998f): Float =
        (velocity / 1000f) * decelerationRate / (1f - decelerationRate)

    /**
     * Resistance past a boundary: the further past it, the less the surface follows the finger,
     * the way real things slow down before they stop. [overshoot] is how far the finger went past
     * the boundary, [dimension] the size of the surface along that axis.
     */
    fun rubberBand(overshoot: Float, dimension: Float, constant: Float = 0.55f): Float {
        if (dimension <= 0f) return 0f
        return (overshoot * dimension * constant) / (dimension + constant * abs(overshoot))
    }
}

/**
 * Whether the person asked the system for less motion: "Remove animations" in Android's
 * accessibility settings, which sets the animator duration scale to 0.
 *
 * Reduced motion keeps the feedback and swaps the travel for a cross-fade: surfaces fade in place
 * instead of sliding or scaling.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
