package dev.tsdroid.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.tsdroid.han.R
import dev.tsdroid.ui.component.AnimeBackground
import dev.tsdroid.ui.component.AnimeWallpaperState
import dev.tsdroid.ui.component.GlassSpinner
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.ui.component.prewarmFrostedWallpaper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeSource

/**
 * No artificial minimum: when everything is ready before the first frame, the app opens at once
 * (Apple: kill latency; never hold people behind a timer). Kept as a named zero so the hand-over
 * below still reads as a deliberate choice.
 */
private const val MINIMUM_VISIBLE_MS = 0L

/**
 * How long the wallpaper is waited for before the app is let in anyway.
 *
 * Enough for a cached image to be decoded and frosted (the usual case, well under this), but short:
 * the wallpaper is decoration, and people must be able to start working at once (Apple: something
 * appears immediately while loading). Past it the app opens on the built-in colour field and the
 * image fades in when it lands — it was 8s, which a slow network turned into an 8-second wall.
 */
private const val WALLPAPER_TIMEOUT_MS = 1_000L

/**
 * The startup gate.
 *
 * It stays up until the app has what it needs to look finished, which — with the wallpaper switched
 * on — means the image has been downloaded, decoded and turned into the theme colour behind it.
 * Previously this screen was decoration: it ran on fixed delays while the app behind it started from
 * an empty background and downloaded the same image a second time, so the wallpaper was still
 * visibly arriving long after the splash was gone.
 *
 * [animeBackground] is the setting the caller has already read, or `null` while that read is still in
 * flight. The splash waits for it on purpose: whether there is anything to wait for at all depends on
 * it, and the screen that follows starts from the same answer (see [AppNavigation]).
 */
@Composable
fun SplashScreen(animeBackground: Boolean?, onReady: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val shownAt = remember { TimeSource.Monotonic.markNow() }

    // The root this screen lays out in is the window-sized root the app will use — the wallpaper
    // fills it and every pane measures its frosted backdrop against it.
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    // The spinner is honest: it turns while something is actually pending and never otherwise. With
    // the wallpaper switched off there is nothing to prepare, so it does not flash at all.
    val preparing = when (animeBackground) {
        null -> true // the setting itself is still being read
        true -> AnimeWallpaperState.paintReady.not()
        false -> false
    }

    LaunchedEffect(animeBackground) {
        val wanted = animeBackground ?: return@LaunchedEffect
        AnimeWallpaperState.ensureFetched(context, wanted = wanted)

        if (wanted) {
            // The pipeline outlives this screen, so giving up here only ends the wait: an image that
            // arrives later still paints, with a fade instead of the cold start this waits away.
            withTimeoutOrNull(WALLPAPER_TIMEOUT_MS) {
                val wallpaper = snapshotFlow { AnimeWallpaperState.activeBitmap }
                    .filterNotNull()
                    .first()
                // The frosted material the panes build from it, baked here rather than on the app's
                // first frames — they would otherwise open as transparent holes over the wallpaper
                // and only grow their finish afterwards. Layout has happened by now in practice; if
                // it has not, this waits for the size instead of guessing one.
                val size = snapshotFlow { rootSize }.first { it.width > 0 && it.height > 0 }
                prewarmFrostedWallpaper(wallpaper, size, density)
            }
        }

        val remaining = MINIMUM_VISIBLE_MS - shownAt.elapsedNow().inWholeMilliseconds
        if (remaining > 0) delay(remaining)
        onReady()
    }

    val g = Glisse.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootSize = it.size },
        contentAlignment = Alignment.Center,
    ) {
        // The same wallpaper the app opens on — the built-in colour field, and the user's own image
        // fading in over it once it is decoded — so handing over changes nothing behind the content.
        AnimeBackground(enabled = animeBackground == true)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The launcher icon as the system draws it: the adaptive foreground over its own colour,
            // cropped to a rounded square, floating on a soft shadow.
            Box(
                modifier = Modifier
                    .size(SplashIconSize)
                    .shadow(18.dp, SplashIconShape, ambientColor = g.shadow, spotColor = g.shadow)
                    .clip(SplashIconShape)
                    .background(colorResource(R.color.ic_launcher_background)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    // An adaptive foreground is 108 units with the visible icon in the middle 72.
                    modifier = Modifier.requiredSize(SplashIconSize * 1.5f),
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "TS6 Droid",
                style = MaterialTheme.typography.headlineMedium,
                color = g.foreground,
            )

            Spacer(Modifier.height(28.dp))

            // Reserved even while idle, so the icon and the name do not jump when it comes and goes.
            Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                if (preparing) {
                    GlassSpinner(size = 24.dp, color = g.foreground.copy(alpha = 0.7f))
                }
            }
        }
    }
}

private val SplashIconSize = 96.dp
private val SplashIconShape = RoundedCornerShape(24.dp)
