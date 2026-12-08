package dev.tsdroid.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown
import dev.tsdroid.han.R
import dev.tsdroid.ui.component.BadgeColors
import dev.tsdroid.ui.component.GlassDialog
import dev.tsdroid.ui.component.GlassDialogButton
import dev.tsdroid.ui.component.GlassProgress
import dev.tsdroid.ui.component.GlassRow
import dev.tsdroid.ui.component.GlassSpinner
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.update.InAppUpdater
import dev.tsdroid.update.UpdateChecker
import dev.tsdroid.update.UpdateInfo
import dev.tsdroid.update.UpdateWatch
import kotlinx.coroutines.launch

/** A new release: its notes, and a button that downloads and installs it. */
@Composable
fun UpdateDialog(update: UpdateInfo, wallpaper: ImageBitmap?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    GlassDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        title = stringResource(R.string.update_available, update.versionName),
        wallpaper = wallpaper,
        body = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (isDownloading) {
                    if (downloadProgress >= 0f) {
                        Text(stringResource(R.string.update_downloading_percent, (downloadProgress * 100).toInt()), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        GlassProgress(progress = downloadProgress, modifier = Modifier.fillMaxWidth())
                    } else {
                        // Total size unknown (chunked transfer) — indeterminate progress.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassSpinner(size = 18.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.update_downloading), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    downloadError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = Glisse.colors.destructive)
                        Spacer(Modifier.height(8.dp))
                    }
                    val changelog = update.changelog
                    if (changelog.isBlank()) {
                        Text(text = stringResource(R.string.update_no_changelog), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Markdown(content = changelog.take(4000), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        dismissButton = {
            GlassDialogButton(text = stringResource(R.string.update_later), onClick = onDismiss)
        },
        confirmButton = if (!isDownloading) {
            {
                GlassDialogButton(
                    text = stringResource(R.string.update_download),
                    primary = true,
                    onClick = {
                        isDownloading = true
                        downloadError = null
                        downloadProgress = 0f
                        scope.launch {
                            InAppUpdater.downloadAndInstall(
                                context = context,
                                downloadUrl = update.downloadUrl,
                                onProgress = { progress ->
                                    downloadProgress = progress.progress
                                    if (progress.state == InAppUpdater.DownloadState.FAILED) {
                                        // The updater's text is English developer text; the person gets a sentence they can act on.
                                        downloadError = context.getString(R.string.update_download_failed)
                                    } else if (progress.state == InAppUpdater.DownloadState.DONE) {
                                        onDismiss()
                                    }
                                },
                            )
                            isDownloading = false
                        }
                    },
                )
            }
        } else {
            null
        },
    )
}

/** "Check for updates": asks GitHub now and shows the result at the end of the row. */
@Composable
fun UpdateCheckRow(wallpaper: ImageBitmap?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var isLatestVersion by remember { mutableStateOf(false) }

    val shownUpdate = updateInfo
    if (showUpdateDialog && shownUpdate != null) {
        UpdateDialog(shownUpdate, wallpaper, onDismiss = { showUpdateDialog = false })
    }

    val g = Glisse.colors
    GlassRow(
        title = stringResource(R.string.update_check),
        icon = Solar.CloudDownload,
        iconColor = BadgeColors.Teal,
        onClick = {
            if (!isCheckingUpdate) {
                isCheckingUpdate = true; isLatestVersion = false; updateInfo = null; updateError = null
                scope.launch {
                    val result = UpdateChecker.checkForUpdate(UpdateWatch.installedVersion(context))
                    updateInfo = result.update
                    updateError = result.error?.let { context.getString(R.string.update_check_failed) }
                    if (result.update != null) showUpdateDialog = true
                    else if (result.error == null) isLatestVersion = true
                    isCheckingUpdate = false
                }
            }
        },
        trailing = when {
            isCheckingUpdate -> {
                { GlassSpinner(size = 18.dp) }
            }
            updateInfo != null -> {
                { StatusText(stringResource(R.string.update_found), g.fill) }
            }
            updateError != null -> {
                { StatusText(updateError!!, g.destructive) }
            }
            isLatestVersion -> {
                { StatusText(stringResource(R.string.update_already_latest), LocalContentColor.current.copy(alpha = 0.72f)) }
            }
            else -> null
        },
    )
}

/** The short state shown at the end of the update row. */
@Composable
private fun StatusText(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        maxLines = 2,
        modifier = Modifier.widthIn(max = 160.dp),
    )
}
