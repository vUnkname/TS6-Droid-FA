package dev.tsdroid.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.tsdroid.han.R
import dev.tslib.ServerInfo

/**
 * Read-only server details, opened from the server screen's top bar.
 *
 * Everything shown here comes from the [ServerInfo] snapshot the client already
 * refreshes with every state update, so the sheet needs no extra polling and no
 * native call of its own.
 */
@Composable
fun ServerInfoSheet(
    info: ServerInfo?,
    address: String?,
    wallpaper: ImageBitmap?,
    onDismiss: () -> Unit,
    /**
     * Clients and channels the client can see right now. Some servers (TeaSpeak among them)
     * report zero in the server info, so the sheet never shows less than what is on screen.
     */
    visibleClients: Int = 0,
    visibleChannels: Int = 0,
) {
    GlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.server_info),
        wallpaper = wallpaper,
        body = {
            // Bounded, so a long welcome message scrolls inside the alert instead of pushing the
            // close button off the screen.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (info == null) {
                    Text(
                        text = stringResource(R.string.server_platform_version) + ": —",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                    )
                    return@Column
                }

                SheetInsetGroup {
                    SheetInfoRow(stringResource(R.string.server), info.name, valueMaxLines = 3)
                    address?.takeIf { it.isNotBlank() }?.let {
                        SheetInfoRow(stringResource(R.string.server_address), it, valueMaxLines = 3)
                    }
                    SheetInfoRow(
                        stringResource(R.string.server_platform_version),
                        "${info.platform} / ${info.version}",
                        valueMaxLines = 3,
                    )
                    SheetInfoRow(
                        stringResource(R.string.server_clients),
                        stringResource(
                            R.string.server_clients_format,
                            maxOf(info.clientsOnline, visibleClients),
                            info.maxClients,
                        ),
                    )
                    SheetInfoRow(stringResource(R.string.server_channels), maxOf(info.channelsOnline, visibleChannels).toString())
                    if (info.uptime > 0L) {
                        SheetInfoRow(stringResource(R.string.server_uptime), formatUptime(info.uptime))
                    }
                }

                val welcome = stripBbCode(info.welcomeMessage)
                if (welcome.isNotBlank()) {
                    Spacer(Modifier.height(22.dp))
                    GlassSectionHeader(stringResource(R.string.server_welcome))
                    SheetInsetGroup {
                        Text(
                            text = welcome,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        },
        dismissButton = {
            GlassDialogButton(
                text = stringResource(R.string.close),
                onClick = onDismiss,
            )
        },
    )
}

/**
 * Server welcome messages are BBCode. The sheet shows them as plain text, so the
 * tags are dropped rather than displayed literally. Line breaks survive.
 */
internal fun stripBbCode(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace(Regex("\\[/?[A-Za-z*][^\\]]*\\]"), "")
        .replace("\r\n", "\n")
        .trim()
}

/**
 * "3d 4h", "4h 12m", "12m 30s" — the two most significant units are enough to
 * read uptime at a glance, and shorter strings fit the row.
 */
internal fun formatUptime(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return "—"
    val days = totalSeconds / 86_400
    val hours = (totalSeconds % 86_400) / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}
