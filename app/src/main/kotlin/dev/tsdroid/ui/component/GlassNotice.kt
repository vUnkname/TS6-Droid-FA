package dev.tsdroid.ui.component

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tsdroid.ui.theme.GlisseMotion
import dev.tsdroid.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The app's short notices ("Copied", "Saved", "Whisper list full"): a capsule that drops in under
 * the status bar inside the app instead of a system Toast at the bottom, where it covered the
 * floating bar, ignored the theme and vanished after two seconds whatever its length.
 *
 * Callable from anywhere, view models included. A new notice replaces the one on screen.
 */
object GlassNotice {
    internal class Notice(val text: String, val long: Boolean, val id: Long)

    internal var current by mutableStateOf<Notice?>(null)
    private var nextId = 0L

    fun show(text: String, long: Boolean = false) {
        current = Notice(text, long, nextId++)
    }

    fun show(context: Context, @StringRes text: Int, long: Boolean = false) =
        show(context.getString(text), long)

    internal fun dismiss(id: Long) {
        if (current?.id == id) current = null
    }
}

/** Shortest time a notice stays up, before reading time and the accessibility setting are added. */
private const val NOTICE_BASE_MS = 4_000L
private const val NOTICE_LONG_EXTRA_MS = 2_000L

/** About how long a person needs per character to read a short phrase twice. */
private const val NOTICE_MS_PER_CHAR = 50L
private const val NOTICE_MAX_MS = 10_000L

/**
 * Draws the current [GlassNotice]. Place once, above everything else in the window.
 *
 * It stays up long enough to read (longer text, longer stay) and, on top of that, for as long as
 * the person asked in Android's "Time to take action" accessibility setting. It is announced
 * politely by TalkBack, closes when tapped or flicked up, and arrives and leaves on the standard
 * spring, or with a plain fade under reduced motion.
 */
@Composable
fun GlassNoticeHost() {
    val notice = GlassNotice.current
    var shown by remember { mutableStateOf<GlassNotice.Notice?>(null) }
    val progress = remember { Animatable(0f) }
    val reduceMotion = rememberReduceMotion()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dragY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(notice) {
        if (notice == null) {
            progress.animateTo(0f, GlisseMotion.standard())
            shown = null
            return@LaunchedEffect
        }
        if (shown != null && shown?.id != notice.id) progress.animateTo(0f, GlisseMotion.press())
        shown = notice
        dragY = 0f
        progress.animateTo(1f, GlisseMotion.standard())
        val reading = (NOTICE_BASE_MS + notice.text.length * NOTICE_MS_PER_CHAR +
            if (notice.long) NOTICE_LONG_EXTRA_MS else 0L).coerceAtMost(NOTICE_MAX_MS)
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val stay = manager?.getRecommendedTimeoutMillis(
            reading.toInt(),
            AccessibilityManager.FLAG_CONTENT_TEXT,
        )?.toLong() ?: reading
        delay(stay)
        GlassNotice.dismiss(notice.id)
    }

    val visible = shown ?: return
    val dark = isSystemInDarkTheme()
    // A capsule on one line; a fixed radius keeps two-line notices from turning into an oval.
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .heightIn(min = 48.dp)
                .graphicsLayer {
                    val p = progress.value
                    if (reduceMotion) {
                        alpha = p
                    } else {
                        materialize(p, startScale = 0.8f, reduceMotion = false)
                        translationY = -(1f - p) * 24.dp.toPx() + dragY.coerceAtMost(0f)
                    }
                }
                // A thick, near-opaque material: it can land on glass, and glass on glass is mud.
                .shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.2f))
                .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFFDFDFD), shape)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { GlassNotice.dismiss(visible.id) }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta -> dragY = (dragY + delta).coerceAtMost(0f) },
                    onDragStopped = { velocity ->
                        if (dragY + GlisseMotion.project(velocity) < -48.dp.value * context.resources.displayMetrics.density) {
                            GlassNotice.dismiss(visible.id)
                        } else {
                            scope.launch {
                                androidx.compose.animation.core.animate(dragY, 0f, animationSpec = GlisseMotion.reposition()) { v, _ -> dragY = v }
                            }
                        }
                    },
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = visible.text,
                color = if (dark) Color.White else Color(0xFF1C1C1E),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
