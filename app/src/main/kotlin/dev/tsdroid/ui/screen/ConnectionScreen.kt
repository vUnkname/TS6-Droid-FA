package dev.tsdroid.ui.screen

import dev.tsdroid.ui.component.GlassNotice
import androidx.compose.ui.layout.onSizeChanged
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.tsdroid.ui.component.scrollEdgeFade
import dev.tsdroid.ui.component.AnchoredMenu
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateDpAsState
import dev.tsdroid.ui.component.glassPressGlow
import dev.tsdroid.ui.component.glassPressGestures
import dev.tsdroid.ui.component.rememberGlassPress
import dev.tsdroid.ui.theme.rememberReduceMotion
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tsdroid.data.TsServerLink
import dev.tsdroid.han.R
import dev.tsdroid.service.TsConnectionService
import dev.tsdroid.ui.component.AnimeBackground
import dev.tsdroid.ui.component.BadgeColors
import dev.tsdroid.ui.component.ChannelTree
import dev.tsdroid.ui.component.CompactTopBar
import dev.tsdroid.ui.component.GlassBottomSheet
import dev.tsdroid.ui.component.GlassButton
import dev.tsdroid.ui.component.GlassButtonVariant
import dev.tsdroid.ui.component.GlassCard
import dev.tsdroid.ui.component.GlassMaterial
import dev.tsdroid.ui.component.GlassControlSize
import dev.tsdroid.ui.component.GlassDialog
import dev.tsdroid.ui.component.GlassDialogButton
import dev.tsdroid.ui.component.GlassEmptyState
import dev.tsdroid.ui.component.GlassMenuItem
import dev.tsdroid.ui.component.GlassMenuSeparator
import dev.tsdroid.ui.component.GlassSpinner
import dev.tsdroid.ui.component.GlassTextField
import dev.tsdroid.ui.component.LiquidGlassNavBar
import dev.tsdroid.ui.component.LiquidGlassNavItem
import dev.tsdroid.ui.component.rememberGlassBackdrop
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Haptic
import dev.tsdroid.ui.theme.rememberHaptics
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.viewmodel.ConnectionViewModel
import dev.tslib.ConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Width of the frosted bookmark menu. */
private val MenuWidth = 220.dp

@Composable
fun ConnectionScreen(
    onConnected: () -> Unit,
    onNavigateToAbout: () -> Unit,
    /** What startup read, so the first frame already paints the wallpaper the splash prepared. */
    initialAnimeBackground: Boolean,
    serverLink: TsServerLink? = null,
    onServerLinkConsumed: () -> Unit = { },
    viewModel: ConnectionViewModel = viewModel(),
) {
    val address by viewModel.address.collectAsStateWithLifecycle()
    val nickname by viewModel.nickname.collectAsStateWithLifecycle()
    val password by viewModel.password.collectAsStateWithLifecycle()
    val channel by viewModel.channel.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val bookmarkIcons by viewModel.bookmarkIcons.collectAsStateWithLifecycle()
    val autoReconnect by viewModel.autoReconnect.collectAsStateWithLifecycle()
    val editingIndex by viewModel.editingIndex.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val browsedChannels by viewModel.browsedChannels.collectAsStateWithLifecycle()
    val isBrowsing by viewModel.isBrowsing.collectAsStateWithLifecycle()
    val showChannelPicker by viewModel.showChannelPicker.collectAsStateWithLifecycle()
    var deleteConfirmIndex by remember { mutableStateOf<Int?>(null) }
    var showBottomSheet by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }

    // Frosted bookmark menu: which bookmark it belongs to, and the button it hangs from — both in
    // root pixels, because the menu is positioned by hand inside this composition.
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var menuAnchor by remember { mutableStateOf(Rect.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    // The menu lives inside this screen instead of a window of its own, so it has to claim the back
    // gesture itself. The sheet and the dialogs handle theirs.
    BackHandler(enabled = menuIndex != null) { menuIndex = null }

    // The two tabs are pages: swipe left/right to switch them, and the floating bar follows. Tapping
    // the bar animates the pager, swiping the pager moves the selection — both directions, one state.
    val pagerState = rememberPagerState(pageCount = { 2 })
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { selectedTab = it }
    }
    val scope = rememberCoroutineScope()

    val isConnecting = connectionState == ConnectionState.CONNECTING
    val haptics = rememberHaptics()
    // A connect the person asked for ends in a felt result: a confirm as the server screen opens,
    // a reject with the error below. Silent resumes and auto-reconnects stay silent.
    val onConnectedByHand = {
        haptics.perform(Haptic.Confirm)
        onConnected()
    }
    val context = LocalContext.current
    val settingsStore = remember { dev.tsdroid.data.SettingsStore(context) }
    val animeBackground by settingsStore.animeBackground
        .collectAsStateWithLifecycle(initialValue = initialAnimeBackground)

    // Permissions are asked for at the moment they are needed, not on first launch (Apple: ask at
    // the right moment, only for what is needed): the microphone and the session notification on
    // the first connect. The connect goes ahead whatever the answer — without the microphone the
    // user can still listen.
    var afterPermissions by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        afterPermissions?.invoke()
        afterPermissions = null
    }
    val withConnectPermissions: (() -> Unit) -> Unit = { action ->
        val missing = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) {
            action()
        } else {
            afterPermissions = action
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(Unit) {
        // Only once per process: coming back here while a session runs must stay here, not bounce
        // straight back into the server screen. A link outranks even that.
        if (serverLink == null) {
            viewModel.resumeExistingConnectionOnce(onConnected)
        }
    }

    LaunchedEffect(autoReconnect) {
        if (autoReconnect && serverLink == null) {
            viewModel.tryAutoReconnect(onConnected)
        }
    }

    LaunchedEffect(serverLink) {
        serverLink?.let { link ->
            viewModel.applyServerLink(link)
            scope.launch { pagerState.animateScrollToPage(0) }
            showBottomSheet = true
            onServerLinkConsumed()
        }
    }

    // A session that is still running lives in the service, which is the only thing that knows when
    // it ends — the server screen is gone by then. Tracking it here keeps the pill above honest.
    LaunchedEffect(Unit) {
        // Coming back here after disconnecting: the service has already stopped itself, so the
        // "connected" state this screen still holds from before is stale. Clear it before waiting.
        if (TsConnectionService.instance?.hasActiveConnection() != true) {
            viewModel.observeServiceState(ConnectionState.DISCONNECTED)
        }
        var attempts = 0
        while (TsConnectionService.instance == null && attempts < 50) {
            delay(100)
            attempts++
        }
        val service = TsConnectionService.instance ?: return@LaunchedEffect
        service.tsClient.state.collect { viewModel.observeServiceState(it) }
    }
    val sessionRunning = connectionState == ConnectionState.CONNECTED

    LaunchedEffect(error) {
        error?.let {
            haptics.perform(Haptic.Reject)
            // Same notice as everywhere else in the app, kept up a little longer: it is a failure
            // the person may need to read twice.
            GlassNotice.show(it, long = true)
            viewModel.clearError()
        }
    }

    val backdrop = rememberGlassBackdrop(animeBackground)
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Room the floating tab bar takes at the bottom of the screen: content scrolls under it, but its
    // last row must still be able to come to rest above it.
    val bottomClearance = navBarInset + 96.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            // The root's own size, in pixels: the frosted menu below is positioned against it.
            .onGloballyPositioned { rootSize = it.size },
    ) {
        AnimeBackground(enabled = animeBackground)

        // While the bookmark menu is open, the screen under it is out of TalkBack's reach.
        val coveredByMenu = if (menuIndex != null) Modifier.clearAndSetSemantics {} else Modifier
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Clear of a display cutout at the sides in landscape; the wallpaper still runs under it.
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .then(coveredByMenu),
        ) {
            CompactTopBar(
                title = if (selectedTab == 0) stringResource(R.string.app_name)
                else stringResource(R.string.tab_settings),
                large = true,
                actions = {
                    // A session is running but the user is here, so give them the way back into it:
                    // a connection in the service is not visible anywhere else.
                    if (sessionRunning) {
                        RunningSessionPill(onClick = onConnected, wallpaper = backdrop)
                    }
                },
            )
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    // Scroll edge effect: content scrolling up under the title fades out instead of
                    // being cut off on a hard line, and content scrolling down under the floating tab
                    // bar fades away before it reaches the glass, so the bar never sits over
                    // half-covered text.
                    .scrollEdgeFade(
                        top = 18.dp,
                        bottomFadeStart = bottomClearance + 8.dp,
                        bottomFadeEnd = navBarInset + 40.dp,
                    ),
                // Keep the off-screen tab composed: its scroll position and expansion state would
                // otherwise reset every time the user swipes away and back.
                beyondViewportPageCount = 1,
            ) { page ->
                if (page == 0) {
                    if (bookmarks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = bottomClearance),
                            contentAlignment = Alignment.Center,
                        ) {
                            GlassEmptyState(
                                icon = Solar.Server,
                                title = stringResource(R.string.no_connection),
                                message = stringResource(R.string.empty_home_message),
                                action = {
                                    GlassButton(
                                        onClick = { showBottomSheet = true },
                                        text = stringResource(R.string.manual_connection),
                                        icon = Solar.Add,
                                        variant = GlassButtonVariant.Filled,
                                    )
                                },
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                                .padding(top = 4.dp, bottom = bottomClearance),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            bookmarks.forEachIndexed { index, bookmark ->
                                BookmarkCard(
                                    name = bookmark.serverName ?: bookmark.name,
                                    icon = if (bookmark.iconId != 0L) bookmarkIcons[bookmark.iconId] else null,
                                    connectEnabled = !isConnecting,
                                    wallpaper = backdrop,
                                    onConnect = {
                                        withConnectPermissions { viewModel.connectBookmark(bookmark, onConnectedByHand) }
                                    },
                                    onMore = { bounds ->
                                        // The menu itself is drawn at the root of this screen, further
                                        // down: a DropdownMenu lives in its own window, where there is
                                        // no wallpaper to frost.
                                        menuIndex = index
                                        menuAnchor = bounds
                                    },
                                )
                            }
                        }
                    }
                } else {
                    SettingsPage(
                        onNavigateToAbout = onNavigateToAbout,
                        autoReconnect = autoReconnect,
                        onAutoReconnectChange = { viewModel.setAutoReconnect(it) },
                    )
                }
            }
        }

        // Floating tab bar with the add button beside it: Glisse's TabBar with an accessory. The
        // button only means something on the home tab; on the settings tab it fades out but keeps
        // its slot, so the capsule does not jump sideways when the tabs change.
        val accessoryVisible = selectedTab == 0
        val accessoryAlpha by animateFloatAsState(if (accessoryVisible) 1f else 0f, label = "addButtonAlpha")
        LiquidGlassNavBar(
            items = listOf(
                LiquidGlassNavItem(Solar.Server, stringResource(R.string.tab_servers), selectedIcon = Solar.ServerBold),
                LiquidGlassNavItem(Solar.Settings, stringResource(R.string.tab_settings), selectedIcon = Solar.SettingsBold),
            ),
            selectedIndex = selectedTab,
            onSelect = { index ->
                selectedTab = index
                scope.launch { pagerState.animateScrollToPage(index) }
            },
            wallpaper = backdrop,
            modifier = Modifier.align(Alignment.BottomCenter).then(coveredByMenu),
            accessory = {
                // Glisse's touch press, as on every glass button: it grows, lights under the finger
                // and springs back past its size when let go.
                val press = rememberGlassPress()
                GlassCard(
                    material = GlassMaterial.Glass,
                    modifier = Modifier
                        .fillMaxSize()
                        .glassPressGestures(press, accessoryVisible, rememberReduceMotion()) { showBottomSheet = true }
                        .graphicsLayer {
                            alpha = accessoryAlpha
                            val scale = 0.8f + 0.2f * accessoryAlpha
                            scaleX = scale * press.scaleX.value
                            scaleY = scale * press.scaleY.value
                            translationX = press.shiftX.value
                            translationY = press.shiftY.value
                        }
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Button
                            if (accessoryVisible) onClick { showBottomSheet = true; true } else invisibleToUser()
                        },
                    wallpaper = backdrop,
                    shape = CircleShape,
                    elevation = 12.dp,
                ) {
                    // The screen's one primary action: colour on the background, a white symbol on it
                    // (Apple: on glass, colour the background rather than the symbol).
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(CircleShape)
                            // Pressed, the fill darkens as a filled button's does.
                            .background(if (press.pressed) lerp(Glisse.colors.fillSolid, Color.Black, 0.15f) else Glisse.colors.fillSolid)
                            .glassPressGlow(press),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Solar.Add,
                            contentDescription = stringResource(R.string.manual_connection),
                            tint = Color.White,
                            modifier = Modifier.size(IconSize.Large),
                        )
                    }
                }
            },
        )

        deleteConfirmIndex?.let { idx ->
            val bookmarkName = bookmarks.getOrNull(idx)?.let { it.serverName ?: it.name } ?: ""
            GlassDialog(
                onDismissRequest = { deleteConfirmIndex = null },
                title = stringResource(R.string.remove),
                wallpaper = backdrop,
                body = {
                    Text(
                        text = stringResource(R.string.confirm_delete, bookmarkName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                },
                dismissButton = {
                    GlassDialogButton(text = stringResource(R.string.cancel), onClick = { deleteConfirmIndex = null })
                },
                confirmButton = {
                    GlassDialogButton(
                        text = stringResource(R.string.remove),
                        primary = true,
                        destructive = true,
                        onClick = {
                            viewModel.removeBookmark(idx)
                            deleteConfirmIndex = null
                        },
                    )
                },
            )
        }

        // Manual connection / edit bookmark, in the floating glass sheet.
        if (showBottomSheet) {
            ConnectionSheet(
                isEditing = editingIndex >= 0,
                address = address,
                nickname = nickname,
                password = password,
                channel = channel,
                isConnecting = isConnecting,
                isBrowsing = isBrowsing,
                wallpaper = backdrop,
                onAddressChange = { viewModel.address.value = it },
                onNicknameChange = { viewModel.nickname.value = it },
                onPasswordChange = { viewModel.password.value = it },
                onChannelChange = { viewModel.channel.value = it },
                onBrowseChannels = { viewModel.browseChannels() },
                onDismiss = {
                    showBottomSheet = false
                    viewModel.cancelEdit()
                },
                onConnect = {
                    showBottomSheet = false
                    withConnectPermissions { viewModel.connect(onConnectedByHand) }
                },
                onSaveBookmark = {
                    viewModel.saveBookmark()
                    showBottomSheet = false
                },
            )
        }

        // Declared after the sheet so that it stacks above it: the picker is opened from the sheet.
        if (showChannelPicker) {
            GlassDialog(
                onDismissRequest = { viewModel.showChannelPicker.value = false },
                title = stringResource(R.string.select_channel),
                wallpaper = backdrop,
                body = {
                    ChannelTree(
                        channels = browsedChannels,
                        users = emptyList(),
                        onChannelClick = { viewModel.selectChannel(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            // Up to 400dp, but it gives way when the dialog is capped by the screen
                            // (landscape, large text) instead of pushing the buttons off it.
                            .heightIn(max = 400.dp)
                            .weight(1f, fill = false),
                    )
                },
                dismissButton = {
                    GlassDialogButton(
                        text = stringResource(R.string.cancel),
                        onClick = { viewModel.showChannelPicker.value = false },
                    )
                },
            )
        }

        // Bookmark menu, drawn here rather than as a DropdownMenu: a popup lives in its own window,
        // where there is no wallpaper behind it to frost. Same material as the cards, hung from the
        // button it belongs to, and it grows out of that button and shrinks back into it.
        val menuRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val closeLabel = stringResource(R.string.close)
        AnchoredMenu(
            target = menuIndex,
            anchor = menuAnchor.center,
            modifier = Modifier.fillMaxSize().zIndex(3f),
        ) { index, cardModifier ->
            var menuHeight by remember { mutableIntStateOf(0) }
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Swallows the dismissing tap and keeps what is behind it out of reach.
                        // For TalkBack it is the menu's "Close" button.
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { menuIndex = null }
                        .semantics { contentDescription = closeLabel },
                )
                GlassCard(
                    material = GlassMaterial.Glass,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        // A fixed width: a card measures itself from its widest child, so without it
                        // the rows would fill the whole screen.
                        .width(MenuWidth)
                        .onSizeChanged { menuHeight = it.height }
                        .offset {
                            val menuWidthPx = MenuWidth.toPx()
                            val maxX = (rootSize.width - menuWidthPx).coerceAtLeast(0f)
                            // Hung from the button's outer edge (its right one, or its left one in
                            // RTL, where the button sits on the left), kept on screen both ways.
                            val x = if (menuRtl) menuAnchor.left else menuAnchor.right - menuWidthPx
                            // Below the button when it fits above the tab bar, otherwise above it:
                            // the last bookmarks no longer push the menu off screen or under the bar.
                            val gap = 6.dp.roundToPx()
                            val below = menuAnchor.bottom.toInt() + gap
                            val limit = rootSize.height - bottomClearance.roundToPx()
                            val y = if (below + menuHeight <= limit) below
                            else (menuAnchor.top.toInt() - gap - menuHeight).coerceAtLeast(gap)
                            IntOffset(x = x.coerceIn(0f, maxX).toInt(), y = y)
                        }
                        .then(cardModifier),
                    wallpaper = backdrop,
                    shape = RoundedCornerShape(20.dp),
                    elevation = 16.dp,
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    Column {
                        GlassMenuItem(Solar.Edit, stringResource(R.string.edit)) {
                            menuIndex = null
                            // The list can have changed under the menu; never index into it blindly.
                            bookmarks.getOrNull(index)?.let { bookmark ->
                                viewModel.editBookmark(bookmark, index)
                                showBottomSheet = true
                            }
                        }
                        GlassMenuSeparator()
                        GlassMenuItem(
                            icon = Solar.Trash,
                            label = stringResource(R.string.remove),
                            destructive = true,
                        ) {
                            menuIndex = null
                            deleteConfirmIndex = index
                        }
                    }
                }
            }
        }
    }
}

/**
 * One saved server on the home tab: its icon, its name, a Connect button and the overflow menu.
 *
 * Deliberately no address line: the home list is the screen users screenshot most, and a server's
 * address is exactly what should not travel with that screenshot.
 */
@Composable
private fun BookmarkCard(
    name: String,
    icon: ImageBitmap?,
    connectEnabled: Boolean,
    wallpaper: ImageBitmap?,
    onConnect: () -> Unit,
    /** Gets the overflow button's bounds in root pixels: the menu hangs from it and grows out of it. */
    onMore: (bounds: Rect) -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), wallpaper = wallpaper, shape = RoundedCornerShape(24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(BadgeColors.Blue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Solar.ServerBold, contentDescription = null, tint = Color.White, modifier = Modifier.size(IconSize.Medium))
                }
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            GlassButton(
                onClick = onConnect,
                text = stringResource(R.string.connect),
                size = GlassControlSize.Small,
                // Neutral glass: a blue label on every row would spend the accent on a whole column
                // of equal buttons (Apple: tint the one primary action, never a row of them).
                enabled = connectEnabled,
            )
            var anchor by remember { mutableStateOf(Rect.Zero) }
            Box(
                modifier = Modifier.onGloballyPositioned { coordinates -> anchor = coordinates.boundsInRoot() },
            ) {
                GlassButton(
                    onClick = { onMore(anchor) },
                    icon = Solar.More,
                    // It opens a menu with Edit and Remove, so it is "More options", not "Edit".
                    contentDescription = stringResource(R.string.more_options),
                    variant = GlassButtonVariant.Plain,
                )
            }
        }
    }
}

/** Same rule as ConnectionViewModel's: TeamSpeak refuses shorter nicknames. */
private const val MIN_NICKNAME_LENGTH = 3

/** The manual connection / edit bookmark form, in the floating glass sheet. */
@Composable
private fun ConnectionSheet(
    isEditing: Boolean,
    address: String,
    nickname: String,
    password: String,
    channel: String,
    isConnecting: Boolean,
    isBrowsing: Boolean,
    wallpaper: ImageBitmap?,
    onAddressChange: (String) -> Unit,
    onNicknameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onChannelChange: (String) -> Unit,
    onBrowseChannels: () -> Unit,
    onDismiss: () -> Unit,
    onConnect: () -> Unit,
    onSaveBookmark: () -> Unit,
) {
    // Checked here, in the form, before anything is sent: errors appear under their field once the
    // user has tried to connect, and Connect only works when the form can succeed. Previously the
    // sheet closed first and the error came back afterwards in a snackbar.
    var triedToConnect by remember { mutableStateOf(false) }
    val addressError = if (triedToConnect && address.isBlank()) stringResource(R.string.error_address_required) else null
    val nicknameError = when {
        !triedToConnect -> null
        nickname.isBlank() -> stringResource(R.string.error_nickname_required)
        nickname.trim().length < MIN_NICKNAME_LENGTH -> stringResource(R.string.error_nickname_too_short)
        else -> null
    }
    val formValid = address.isNotBlank() && nickname.trim().length >= MIN_NICKNAME_LENGTH
    GlassBottomSheet(onDismissRequest = onDismiss, wallpaper = wallpaper) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (isEditing) R.string.edit_bookmark else R.string.manual_connection),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            GlassButton(
                onClick = onDismiss,
                icon = Solar.X,
                contentDescription = stringResource(R.string.cancel),
                size = GlassControlSize.Small,
            )
        }
        Spacer(Modifier.height(16.dp))
        // When the keyboard squeezes the sheet, the fields soften out at an edge that has more
        // above or below it instead of being cut on a hard line over the buttons (Apple: scroll
        // edge effect). Nothing fades while everything fits.
        val fieldsScroll = rememberScrollState()
        val fadeTop by animateDpAsState(if (fieldsScroll.canScrollBackward) 16.dp else 0.dp, label = "sheetFadeTop")
        val fadeBottom by animateDpAsState(if (fieldsScroll.canScrollForward) 28.dp else 0.dp, label = "sheetFadeBottom")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // fill = false: the sheet wraps its content, and only when the keyboard squeezes it
                // do the fields start to scroll.
                .weight(1f, fill = false)
                .scrollEdgeFade(top = fadeTop, bottomFadeStart = fadeBottom)
                .verticalScroll(fieldsScroll),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GlassTextField(
                value = address,
                onValueChange = onAddressChange,
                label = stringResource(R.string.server_address),
                placeholder = stringResource(R.string.server_address_placeholder),
                leadingIcon = Solar.Server,
                keyboardType = KeyboardType.Uri,
                enabled = !isConnecting,
                error = addressError,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassTextField(
                value = nickname,
                onValueChange = onNicknameChange,
                label = stringResource(R.string.nickname),
                leadingIcon = Solar.User,
                enabled = !isConnecting,
                error = nicknameError,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = stringResource(R.string.password_optional),
                leadingIcon = Solar.Lock,
                password = true,
                enabled = !isConnecting,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassTextField(
                value = channel,
                onValueChange = onChannelChange,
                label = stringResource(R.string.channel_optional),
                placeholder = stringResource(R.string.default_channel),
                leadingIcon = Solar.Channel,
                imeAction = ImeAction.Done,
                enabled = !isConnecting,
                modifier = Modifier.fillMaxWidth(),
                trailing = {
                    if (isBrowsing) {
                        GlassSpinner(modifier = Modifier.padding(horizontal = 8.dp))
                    } else {
                        GlassButton(
                            onClick = onBrowseChannels,
                            icon = Solar.Search,
                            contentDescription = stringResource(R.string.browse_channels),
                            variant = GlassButtonVariant.Plain,
                            size = GlassControlSize.Small,
                            enabled = !isConnecting,
                        )
                    }
                },
            )
        }
        // Outside the scrolling block, so the actions never scroll out of reach. Connect is the
        // sheet's one filled action, on top; saving is secondary glass below it. Stacked rather
        // than side by side: half a sheet's width cut "Add bookmark" off in every language.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassButton(
                onClick = {
                    triedToConnect = true
                    if (formValid) onConnect()
                },
                text = stringResource(if (isConnecting) R.string.connecting else R.string.connect),
                variant = GlassButtonVariant.Filled,
                size = GlassControlSize.Large,
                loading = isConnecting,
                enabled = !isConnecting,
                modifier = Modifier.fillMaxWidth(),
            )
            GlassButton(
                onClick = onSaveBookmark,
                text = stringResource(if (isEditing) R.string.save else R.string.add_bookmark),
                icon = Solar.Star,
                size = GlassControlSize.Large,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * The way back into a session that is still running in the background.
 *
 * Leaving the server screen no longer disconnects, so the connection has to stay visible from here;
 * it rides in the top bar's action slot rather than in a row of its own.
 */
@Composable
private fun RunningSessionPill(
    onClick: () -> Unit,
    wallpaper: ImageBitmap?,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    GlassCard(
        material = GlassMaterial.Glass,
        modifier = Modifier
            .clip(CircleShape)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick, role = Role.Button),
        wallpaper = wallpaper,
        shape = CircleShape,
        elevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Glisse.colors.positive),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.session_running),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = if (rtl) Solar.Back else Solar.Forward,
                contentDescription = stringResource(R.string.back_to_session),
                modifier = Modifier.size(IconSize.Small),
            )
        }
    }
}
