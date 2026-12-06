package dev.tsdroid.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.tsdroid.han.R
import dev.tsdroid.bridge.TsFileEntry
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tslib.Channel
import dev.tslib.User
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class ShareTarget {
    data object Channel : ShareTarget()

    /** [peerKey] is the peer's permanent uid, not the session client id. */
    data class PrivateMessage(val peerKey: String, val nickname: String) : ShareTarget()
}

/** Gutter between the list and the panel's edges. */
private val ListGutter = 16.dp

/** Corner radius of the grouped file list. */
private val ListRadius = 24.dp

/** Where the hairline between two rows starts: past the row's icon badge (14 + 30 + 14). */
private val RowSeparatorInset = 58.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileManagerDialog(
    currentPath: String,
    files: List<TsFileEntry>,
    isLoading: Boolean,
    users: List<User>,
    permissionHints: Long = 0L,
    onNavigateToFolder: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onCreateDirectory: (String) -> Unit,
    onUploadFile: (String, ByteArray) -> Unit,
    onShareFile: (ShareTarget, String, Long) -> Unit,
    onDismiss: () -> Unit,
    onPreviewImage: (String) -> Unit = {},
    wallpaper: ImageBitmap? = null,
) {
    // Permission flags — write operations require explicit permission bits.
    // When permissionHints == 0 (server didn't send hints), hide write buttons.
    // Download/browse are always allowed (CommandError toast handles denials).
    val canUpload = (permissionHints and Channel.PERM_FILE_UPLOAD) != 0L
    val canDelete = (permissionHints and Channel.PERM_FILE_DELETE) != 0L
    val canRename = (permissionHints and Channel.PERM_FILE_RENAME) != 0L
    val canCreateDir = (permissionHints and Channel.PERM_FILE_DIRECTORY_CREATE) != 0L
    val hasHints = permissionHints != 0L
    val canDownload = !hasHints || (permissionHints and Channel.PERM_FILE_DOWNLOAD) != 0L
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var shareTarget by remember { mutableStateOf<Pair<String, Long>?>(null) }

    // The in-place frosted row menu: which entry, where its ⋯ sits (root pixels), plus the panel's own
    // origin and size — those turn the row's root coordinates into the overlay's.
    var menuEntry by remember { mutableStateOf<TsFileEntry?>(null) }
    var menuAnchorLeft by remember { mutableFloatStateOf(0f) }
    var menuAnchorTop by remember { mutableFloatStateOf(0f) }
    var menuAnchorRight by remember { mutableFloatStateOf(0f) }
    var menuAnchorBottom by remember { mutableFloatStateOf(0f) }
    var panelOrigin by remember { mutableStateOf(Offset.Zero) }
    var panelSize by remember { mutableStateOf(IntSize.Zero) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            var fileName: String? = null
            var data: ByteArray? = null
            var tooLarge = false
            // Reading (up to 10 MB) must not happen on the main thread
            withContext(Dispatchers.IO) {
                try {
                    val cursor = context.contentResolver.query(uri, null, null, null, null)
                    val nameIndex = cursor?.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME) ?: -1
                    val sizeIndex = cursor?.getColumnIndex(android.provider.OpenableColumns.SIZE) ?: -1
                    cursor?.moveToFirst()
                    fileName = if (nameIndex >= 0) cursor?.getString(nameIndex) ?: "file" else "file"
                    val fileSize = if (sizeIndex >= 0) cursor?.getLong(sizeIndex) ?: -1L else -1L
                    cursor?.close()
                    if (fileSize > 10_485_760) {
                        tooLarge = true
                        return@withContext
                    }
                    val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                        ?: return@withContext
                    if (bytes.size > 10_485_760) {
                        tooLarge = true
                    } else {
                        data = bytes
                    }
                } catch (_: Exception) {
                }
            }
            when {
                data != null && fileName != null -> onUploadFile(fileName!!, data!!)
                tooLarge -> Toast.makeText(context, R.string.file_too_large, Toast.LENGTH_SHORT).show()
                // else: unreadable content — previously silent, kept silent
            }
        }
    }

    // Sort: folders first, then files, alphabetically
    val sortedFiles = remember(files) {
        files.sortedWith(compareBy<TsFileEntry> { it.isFile }.thenBy { it.name.lowercase() })
    }

    // A row only offers its ⋯ when the menu behind it would hold something: an empty frosted card
    // hanging off a button reads as broken.
    val hasMenu: (TsFileEntry) -> Boolean = { entry ->
        (entry.isFile && canDownload) || canRename || canDelete
    }

    // The breadcrumb: the folder the user is in as the title, the whole path under it. A long path
    // in the title alone ellipsized away exactly the part that says where the user is.
    val folderName = currentPath.trimEnd('/').substringAfterLast('/').ifEmpty { "/" }
    val atRoot = currentPath == "/"
    // Back walks up the folder tree before it closes the file manager, and closes an open row menu
    // before anything else (registered later, so it wins).
    BackHandler(enabled = !atRoot) { onNavigateUp() }
    BackHandler(enabled = menuEntry != null) { menuEntry = null }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Full-screen glass panel: this used to be an opaque `colorScheme.surface` slab. The
    // `contentColor` comes from the wallpaper actually behind the glass, so everything below
    // adapts through LocalContentColor instead of assuming a light backdrop.
    LiquidGlassPanel(
        material = GlassMaterial.Content,
        modifier = Modifier
            .fillMaxSize()
            // While a row menu is open, the list under it is out of TalkBack's reach.
            .then(if (menuEntry != null) Modifier.clearAndSetSemantics {} else Modifier)
            .onGloballyPositioned { coordinates ->
                panelOrigin = coordinates.positionInRoot()
                panelSize = coordinates.size
            },
        wallpaper = wallpaper,
        shape = RoundedCornerShape(0.dp),
        elevation = 0.dp,
        contentPadding = PaddingValues(0.dp),
    ) { contentColor ->
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // The same compact bar as the rest of the app, but its title and actions keep
                    // taking their colour from the glass behind them instead of from the theme.
                    CompactTopBar(
                        title = folderName,
                        subtitle = if (atRoot) null else currentPath,
                        titleColor = LocalContentColor.current,
                        iconColor = LocalContentColor.current,
                        navigationIcon = if (atRoot) null else {
                            { GlassBackButton(onClick = onNavigateUp, contentDescription = stringResource(R.string.back)) }
                        },
                        actions = {
                            if (canCreateDir) {
                                GlassButton(
                                    onClick = { showNewFolderDialog = true },
                                    icon = Solar.FolderAdd,
                                    contentDescription = stringResource(R.string.new_folder),
                                )
                            }
                            GlassButton(
                                onClick = onRefresh,
                                icon = Solar.Refresh,
                                contentDescription = stringResource(R.string.refresh),
                            )
                            GlassButton(
                                onClick = onDismiss,
                                icon = Solar.X,
                                contentDescription = stringResource(R.string.close),
                            )
                        },
                    )

                    // Content
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        when {
                            isLoading -> {
                                GlassSpinner(
                                    modifier = Modifier.align(Alignment.Center),
                                    size = 28.dp,
                                )
                            }
                            sortedFiles.isEmpty() -> {
                                GlassEmptyState(
                                    icon = Solar.Folder,
                                    title = stringResource(R.string.no_files),
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(bottom = if (canUpload) UploadBarHeight else 0.dp),
                                )
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = ListGutter,
                                        end = ListGutter,
                                        top = 8.dp,
                                        // Clears the floating upload button and the gesture bar.
                                        bottom = navBarBottom + if (canUpload) UploadBarHeight + 16.dp else 24.dp,
                                    ),
                                ) {
                                    itemsIndexed(sortedFiles, key = { _, entry -> entry.name }) { index, entry ->
                                        FileEntryRow(
                                            entry = entry,
                                            index = index,
                                            count = sortedFiles.size,
                                            canDownload = canDownload,
                                            showMenu = hasMenu(entry),
                                            onFolderClick = { onNavigateToFolder(entry.name) },
                                            onDownload = { onDownload(entry.name) },
                                            onPreviewImage = { onPreviewImage(entry.name) },
                                            onOpenMenu = { left, top, right, bottom ->
                                                menuEntry = entry
                                                menuAnchorLeft = left
                                                menuAnchorTop = top
                                                menuAnchorRight = right
                                                menuAnchorBottom = bottom
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Upload is the one primary action of this view: a filled capsule floating over the
                // list's foot, where the thumb already is, instead of a fifth button in the top bar.
                if (canUpload) {
                    GlassButton(
                        onClick = { filePickerLauncher.launch("*/*") },
                        text = stringResource(R.string.upload),
                        icon = Solar.Upload,
                        variant = GlassButtonVariant.Filled,
                        size = GlassControlSize.Large,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp),
                    )
                }
            }
        }
    }
    // (end of LiquidGlassPanel) — menus and dialogs below are still inside the function

    // File row menu, drawn here rather than as a DropdownMenu: a popup is a window of its own, where
    // there is no wallpaper behind it to frost, and it would be clipped by the list it hangs from.
    // It grows out of the ⋯ it came from and shrinks back into it.
    val menuRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val closeLabel = stringResource(R.string.close)
    AnchoredMenu(
        target = menuEntry,
        anchor = Offset((menuAnchorLeft + menuAnchorRight) / 2f, (menuAnchorTop + menuAnchorBottom) / 2f),
        modifier = Modifier.fillMaxSize().zIndex(3f),
    ) { entry, cardModifier ->
        val rtl = menuRtl
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { menuEntry = null },
                    )
                    // For TalkBack it is the menu's "Close" button.
                    .semantics { contentDescription = closeLabel },
            )
            // Placed by hand, in absolute pixels: the card hangs under the ⋯ it came from, lined up
            // with the button's outer edge (the right one, or the left one in RTL), and opens upwards
            // when there is no room below — the old offset maths put it off-screen in RTL and let it
            // run past the bottom edge for the last rows.
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    GlassCard(
                        material = GlassMaterial.Glass,
                        modifier = Modifier.width(220.dp).then(cardModifier),
                        wallpaper = wallpaper,
                        shape = RoundedCornerShape(20.dp),
                        elevation = 8.dp,
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        Column {
                            val canFileActions = entry.isFile && canDownload
                            if (canFileActions) {
                                GlassMenuItem(Solar.Download, stringResource(R.string.download)) {
                                    menuEntry = null
                                    onDownload(entry.name)
                                }
                                GlassMenuItem(Solar.Share, stringResource(R.string.share_in_channel)) {
                                    menuEntry = null
                                    shareTarget = entry.name to entry.size
                                }
                            }
                            if (canRename) {
                                GlassMenuItem(Solar.Rename, stringResource(R.string.rename)) {
                                    menuEntry = null
                                    renameTarget = entry.name
                                }
                            }
                            if (canDelete) {
                                if (canFileActions || canRename) GlassMenuSeparator()
                                GlassMenuItem(
                                    icon = Solar.Trash,
                                    label = stringResource(R.string.delete_file),
                                    destructive = true,
                                ) {
                                    menuEntry = null
                                    deleteTarget = entry.name
                                }
                            }
                        }
                    }
                },
            ) { measurables, constraints ->
                val card = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val margin = 8.dp.roundToPx()
                    val maxX = (constraints.maxWidth - card.width - margin).coerceAtLeast(margin)
                    val maxY = (constraints.maxHeight - card.height - margin).coerceAtLeast(margin)
                    val x = if (rtl) {
                        menuAnchorLeft - panelOrigin.x
                    } else {
                        menuAnchorRight - panelOrigin.x - card.width
                    }.toInt().coerceIn(margin, maxX)
                    val below = (menuAnchorBottom - panelOrigin.y).toInt()
                    val above = (menuAnchorTop - panelOrigin.y).toInt() - card.height
                    val y = (if (below + card.height + margin <= constraints.maxHeight) below else above)
                        .coerceIn(margin, maxY)
                    card.place(x, y)
                }
            }
        }
    }

    // New folder dialog
    if (showNewFolderDialog) {
        InputDialog(
            title = stringResource(R.string.new_folder),
            label = stringResource(R.string.enter_folder_name),
            confirmText = stringResource(R.string.create),
            wallpaper = wallpaper,
            onConfirm = { name ->
                if (name.isNotBlank()) onCreateDirectory(name)
                showNewFolderDialog = false
            },
            onDismiss = { showNewFolderDialog = false },
        )
    }

    // Rename dialog
    renameTarget?.let { oldName ->
        InputDialog(
            title = stringResource(R.string.rename),
            label = stringResource(R.string.enter_new_name),
            initialValue = oldName,
            confirmText = stringResource(R.string.rename),
            wallpaper = wallpaper,
            onConfirm = { newName ->
                if (newName.isNotBlank() && newName != oldName) onRename(oldName, newName)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }

    // Delete confirmation dialog
    deleteTarget?.let { name ->
        GlassDialog(
            onDismissRequest = { deleteTarget = null },
            title = stringResource(R.string.delete_file),
            wallpaper = wallpaper,
            body = {
                Text(
                    text = stringResource(R.string.confirm_delete, name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalContentColor.current.copy(alpha = 0.78f),
                    modifier = Modifier.padding(top = 8.dp),
                )
            },
            dismissButton = {
                GlassDialogButton(
                    text = stringResource(R.string.cancel),
                    onClick = { deleteTarget = null },
                )
            },
            confirmButton = {
                GlassDialogButton(
                    text = stringResource(R.string.delete_file),
                    destructive = true,
                    onClick = {
                        onDelete(name)
                        deleteTarget = null
                    },
                )
            },
        )
    }

    // Share target selection dialog
    shareTarget?.let { (fileName, fileSize) ->
        ShareTargetDialog(
            fileName = fileName,
            users = users,
            wallpaper = wallpaper,
            onSelect = { target ->
                onShareFile(target, fileName, fileSize)
                shareTarget = null
            },
            onDismiss = { shareTarget = null },
        )
    }
}

/** Room the floating upload capsule takes at the foot of the list. */
private val UploadBarHeight = 64.dp

@Composable
private fun ShareTargetDialog(
    fileName: String,
    users: List<User>,
    wallpaper: ImageBitmap?,
    onSelect: (ShareTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.share_file_title, fileName),
        wallpaper = wallpaper,
        body = {
            LazyColumn(modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(max = 360.dp)) {
                // Channel option
                item {
                    ShareTargetRow(
                        icon = Solar.Channel,
                        color = BadgeColors.Blue,
                        label = stringResource(R.string.share_in_channel),
                        onClick = { onSelect(ShareTarget.Channel) },
                    )
                }
                // Users for PM
                itemsIndexed(users.filter { it.clientType.toInt() == 0 }, key = { _, user -> user.id }) { _, user ->
                    ShareTargetRow(
                        icon = Solar.User,
                        color = BadgeColors.Gray,
                        label = user.nickname,
                        onClick = { onSelect(ShareTarget.PrivateMessage(user.uid, user.nickname)) },
                    )
                }
            }
        },
        dismissButton = {
            GlassDialogButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
    )
}

/** One choice in [ShareTargetDialog]: a badge and a name, with a rounded lens under the finger. */
@Composable
private fun ShareTargetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: androidx.compose.ui.graphics.Color,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconBadge(icon, color)
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The shape of one row of the grouped list: the first and last rows carry its rounded corners. */
private fun groupedRowShape(index: Int, count: Int): Shape {
    val top = if (index == 0) ListRadius else 0.dp
    val bottom = if (index == count - 1) ListRadius else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun FileEntryRow(
    entry: TsFileEntry,
    index: Int,
    count: Int,
    canDownload: Boolean = true,
    showMenu: Boolean,
    onFolderClick: () -> Unit,
    onDownload: () -> Unit,
    onPreviewImage: () -> Unit,
    /** Hands the ⋯ button's bounds (root pixels) up, where the frosted menu is drawn. */
    onOpenMenu: (left: Float, top: Float, right: Float, bottom: Float) -> Unit,
) {
    val context = LocalContext.current
    val g = Glisse.colors
    val content = LocalContentColor.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val separator = content.copy(alpha = if (g.isDark) 0.14f else 0.12f)
    val isImage = entry.isFile && isImageFile(entry.name)

    // One continuous inset-grouped list, drawn row by row so it stays lazy: a translucent field fill
    // (not a second pane of glass on top of the panel), rounded at its two ends, with a hairline
    // between rows that starts past the icon badge.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(groupedRowShape(index, count))
            .background(g.field)
            .drawBehind {
                if (index > 0) {
                    val inset = RowSeparatorInset.toPx()
                    val start = if (rtl) 0f else inset
                    val end = if (rtl) size.width - inset else size.width
                    drawLine(separator, Offset(start, 0f), Offset(end, 0f), strokeWidth = 0.6.dp.toPx())
                }
            }
            .clickable {
                if (!entry.isFile) onFolderClick()
                else if (isImage) onPreviewImage()
                else if (canDownload) onDownload()
            }
            .defaultMinSize(minHeight = 60.dp)
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val (icon, badge) = when {
            !entry.isFile -> Solar.FolderBold to BadgeColors.Blue
            isImage -> Solar.Gallery to BadgeColors.Pink
            else -> Solar.FileBold to BadgeColors.Gray
        }
        val folderLabel = stringResource(R.string.folder)
        GlassIconBadge(
            icon = icon,
            color = badge,
            modifier = if (!entry.isFile) Modifier.semantics { contentDescription = folderLabel } else Modifier,
        )

        Spacer(Modifier.width(14.dp))

        // Name + details
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.isFile) {
                val date = formatTimestamp(entry.datetime)
                Text(
                    text = listOf(formatFileSize(context, entry.size), date)
                        .filter { it.isNotEmpty() }
                        .joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }

        Spacer(Modifier.width(6.dp))

        if (showMenu) {
            // Menu button — the menu itself is drawn at the root of this panel, further up: a
            // DropdownMenu is a window of its own (nothing behind it to frost) and would be clipped
            // by the list it belongs to.
            var anchorLeft by remember { mutableFloatStateOf(0f) }
            var anchorTop by remember { mutableFloatStateOf(0f) }
            var anchorRight by remember { mutableFloatStateOf(0f) }
            var anchorBottom by remember { mutableFloatStateOf(0f) }
            GlassButton(
                onClick = { onOpenMenu(anchorLeft, anchorTop, anchorRight, anchorBottom) },
                icon = Solar.More,
                contentDescription = stringResource(R.string.section_more),
                variant = GlassButtonVariant.Plain,
                tint = content.copy(alpha = 0.7f),
                modifier = Modifier.onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInRoot()
                    anchorLeft = position.x
                    anchorTop = position.y
                    anchorRight = position.x + coordinates.size.width
                    anchorBottom = position.y + coordinates.size.height
                },
            )
        } else if (!entry.isFile) {
            // No menu to offer: a folder still says that it leads somewhere.
            Icon(
                imageVector = Solar.Forward,
                contentDescription = null,
                tint = content.copy(alpha = 0.55f),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(IconSize.Small)
                    .then(if (rtl) Modifier.scale(-1f, 1f) else Modifier),
            )
        }
    }
}

@Composable
private fun InputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    confirmText: String,
    wallpaper: ImageBitmap? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initialValue) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        wallpaper = wallpaper,
        body = {
            GlassTextField(
                value = text,
                onValueChange = { text = it },
                label = label,
                singleLine = true,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onConfirm(text) }),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        },
        dismissButton = {
            GlassDialogButton(text = stringResource(R.string.cancel), onClick = onDismiss)
        },
        confirmButton = {
            GlassDialogButton(
                text = confirmText,
                onClick = { onConfirm(text) },
                primary = true,
                enabled = text.isNotBlank(),
            )
        },
    )
}

private fun isImageFile(name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return ext in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")
}

/**
 * File sizes go through string resources so the units follow the UI language
 * (the hardcoded "Ko"/"Mo"/"Go" were French-only).
 */
private fun formatFileSize(context: android.content.Context, bytes: Long): String {
    return when {
        bytes < 1024 -> context.getString(R.string.file_size_bytes, bytes)
        bytes < 1024 * 1024 -> context.getString(R.string.file_size_kb, bytes / 1024.0)
        bytes < 1024 * 1024 * 1024 -> context.getString(R.string.file_size_mb, bytes / (1024.0 * 1024.0))
        else -> context.getString(R.string.file_size_gb, bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

/** Locale-default short date + time instead of a hardcoded French day/month order. */
private fun formatTimestamp(unixSeconds: Long): String {
    return try {
        DateFormat.getDateTimeInstance(
            DateFormat.SHORT,
            DateFormat.SHORT,
            Locale.getDefault(),
        ).format(Date(unixSeconds * 1000))
    } catch (_: Exception) {
        ""
    }
}
