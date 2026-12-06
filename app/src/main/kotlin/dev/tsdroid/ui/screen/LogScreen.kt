package dev.tsdroid.ui.screen

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.tsdroid.data.AppLog
import dev.tsdroid.han.R
import dev.tsdroid.ui.component.AnimeBackground
import dev.tsdroid.ui.component.AnimeWallpaperState
import dev.tsdroid.ui.component.CompactTopBar
import dev.tsdroid.ui.component.GlassBackButton
import dev.tsdroid.ui.component.GlassButton
import dev.tsdroid.ui.component.GlassCard
import dev.tsdroid.ui.component.GlassEmptyState
import dev.tsdroid.ui.component.GlassSpinner
import dev.tsdroid.ui.component.rememberGlassBackdrop
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import kotlinx.coroutines.launch

/**
 * Full-screen in-app log viewer.
 *
 * Reads this process's own logcat tail (see [AppLog]) so a user without adb can
 * still hand over the reason a session went silent. Refreshing is manual and
 * happens on open, so nothing runs while the viewer is closed.
 */
@Composable
fun LogViewerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        loading = true
        AppLog.refresh()
        loading = false
    }

    // Keep the newest line in view as lines arrive.
    LaunchedEffect(AppLog.lines.size) {
        if (AppLog.lines.isNotEmpty()) {
            listState.animateScrollToItem(AppLog.lines.size - 1)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // A dialog is a window of its own, with nothing of the app's behind it: it paints the same
        // wallpaper the app shows (the user's, when one is in memory, or the built-in colour field),
        // so the glass below has something real to frost instead of sitting on an opaque slab.
        val wallpaperShown = AnimeWallpaperState.activeBitmap != null
        val backdrop = rememberGlassBackdrop(wallpaperShown)
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Box(modifier = Modifier.fillMaxSize()) {
            AnimeBackground(enabled = wallpaperShown)

            Column(modifier = Modifier.fillMaxSize()) {
                CompactTopBar(
                    title = stringResource(R.string.diag_log_title),
                    navigationIcon = {
                        GlassBackButton(onClick = onDismiss, contentDescription = stringResource(R.string.back))
                    },
                    actions = {
                        GlassButton(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    AppLog.refresh()
                                    loading = false
                                }
                            },
                            icon = Solar.Refresh,
                            contentDescription = stringResource(R.string.diag_log_refresh),
                            loading = loading,
                        )
                        GlassButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(AppLog.lines.joinToString("\n")))
                                Toast.makeText(context, R.string.common_copied, Toast.LENGTH_SHORT).show()
                            },
                            icon = Solar.Copy,
                            contentDescription = stringResource(R.string.common_copy),
                        )
                        GlassButton(
                            onClick = { AppLog.clear() },
                            icon = Solar.Trash,
                            contentDescription = stringResource(R.string.diag_log_clear),
                            tint = Glisse.colors.destructive,
                        )
                    },
                )

                Text(
                    text = stringResource(R.string.diag_log_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Glisse.colors.muted,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                )

                // The log itself: one pane of glass holding monospaced lines, filling the rest of the
                // screen, instead of a grey tile per line.
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp + navBarBottom),
                    wallpaper = backdrop,
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when {
                            AppLog.lines.isEmpty() && loading -> Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                GlassSpinner(size = 28.dp)
                                Text(
                                    text = stringResource(R.string.diag_log_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LocalContentColor.current.copy(alpha = 0.72f),
                                )
                            }
                            AppLog.lines.isEmpty() -> GlassEmptyState(
                                icon = Solar.FilePlain,
                                title = stringResource(R.string.diag_log_empty),
                                modifier = Modifier.align(Alignment.Center),
                            )
                            else -> LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                items(AppLog.lines) { line ->
                                    Text(
                                        text = line,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = LocalContentColor.current.copy(alpha = 0.88f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
