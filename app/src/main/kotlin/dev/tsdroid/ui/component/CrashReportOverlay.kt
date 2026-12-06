package dev.tsdroid.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.widget.Toast
import dev.tsdroid.han.R
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val CRASH_FILE = "last_crash.txt"

/**
 * 上次崩溃报告浮层：启动时读取 filesDir/last_crash.txt（由 TsDroidApp 的
 * 崩溃陷阱写入），存在则悬浮展示，支持一键复制回传排障、删除清除。
 */
@Composable
fun CrashReportOverlay(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var crashText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        crashText = withContext(Dispatchers.IO) {
            val file = File(context.filesDir, CRASH_FILE)
            if (file.exists()) runCatching { file.readText() }.getOrNull() else null
        }
    }

    crashText?.let { crash ->
        val g = Glisse.colors
        // Frosts whatever wallpaper the app is painting behind it (the built-in colour field when
        // the user's is off or not loaded), like every other pane.
        val backdrop = rememberGlassBackdrop(AnimeWallpaperState.activeBitmap != null)
        GlassCard(
            material = GlassMaterial.Glass,
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            wallpaper = backdrop,
            shape = RoundedCornerShape(24.dp),
            elevation = 12.dp,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassIconBadge(Solar.Bug, g.destructive)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.crash_report_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = g.destructive,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = crash.takeLast(2000),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassButton(
                        onClick = {
                            runCatching { context.filesDir.resolve(CRASH_FILE).delete() }
                            crashText = null
                        },
                        text = stringResource(R.string.close),
                        icon = Solar.X,
                        modifier = Modifier.weight(1f),
                    )
                    // Handing the stack over is what this card is for: the one filled action.
                    GlassButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(crash))
                            Toast.makeText(context, R.string.common_copied, Toast.LENGTH_SHORT).show()
                        },
                        text = stringResource(R.string.common_copy),
                        icon = Solar.Copy,
                        variant = GlassButtonVariant.Filled,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
