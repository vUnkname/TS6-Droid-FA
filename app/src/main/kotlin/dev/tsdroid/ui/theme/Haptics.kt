package dev.tsdroid.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * The moments that earn a haptic, after Apple's audio-haptic rules: causality (fire on the event
 * that caused it), harmony (same frame as the visual change) and utility (only meaningful moments;
 * over-feedback trains people to ignore it). Nothing else in the app should buzz.
 */
enum class Haptic {
    /** A switch turned on. */
    ToggleOn,
    /** A switch turned off. */
    ToggleOff,
    /** A discrete value changed: a segment picked, a slider crossing a stop. */
    Tick,
    /** A held gesture began: push-to-talk opened the microphone. */
    GestureStart,
    /** A held gesture ended: push-to-talk released. */
    GestureEnd,
    /** Something succeeded and is now committed: connected, saved. */
    Confirm,
    /** Something was refused or failed. */
    Reject,
}

/**
 * Plays [Haptic]s through the view, so the system "touch feedback" setting is respected and the
 * device's own tuned effects are used. Newer effects fall back to the closest older constant.
 */
class GlisseHaptics(private val view: View) {
    fun perform(haptic: Haptic) {
        val api = Build.VERSION.SDK_INT
        val constant = when (haptic) {
            Haptic.ToggleOn -> if (api >= 34) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.CLOCK_TICK
            Haptic.ToggleOff -> if (api >= 34) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.CLOCK_TICK
            Haptic.Tick -> if (api >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
            Haptic.GestureStart -> if (api >= 30) HapticFeedbackConstants.GESTURE_START else HapticFeedbackConstants.VIRTUAL_KEY
            Haptic.GestureEnd -> if (api >= 30) HapticFeedbackConstants.GESTURE_END else HapticFeedbackConstants.CLOCK_TICK
            Haptic.Confirm -> if (api >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
            Haptic.Reject -> if (api >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberHaptics(): GlisseHaptics {
    val view = LocalView.current
    return remember(view) { GlisseHaptics(view) }
}
