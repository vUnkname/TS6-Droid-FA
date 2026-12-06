package dev.tsdroid.ui.screen

import dev.tsdroid.ui.component.swipeDownToDismiss
import dev.tsdroid.ui.component.rememberSwipeDismissState
import dev.tsdroid.ui.component.scrollEdgeFade
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.core.animate
import dev.tsdroid.ui.component.GlassDialogButton
import dev.tsdroid.ui.component.GlassDialog
import androidx.activity.compose.BackHandler
import dev.tsdroid.data.AwayStatus
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.role
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.tsdroid.bridge.AudioBridge
import dev.tsdroid.bridge.MicMode
import dev.tsdroid.data.PrivateConversations
import dev.tsdroid.han.R
import dev.tsdroid.service.WhisperManager
import dev.tsdroid.service.WhisperRouting
import dev.tsdroid.service.WhisperTargets
import dev.tsdroid.ui.component.AnimeBackground
import dev.tsdroid.ui.component.AwayStatusSheet
import dev.tsdroid.ui.component.ChannelPasswordDialog
import dev.tsdroid.ui.component.ChannelTree
import dev.tsdroid.ui.component.ChatView
import dev.tsdroid.ui.component.CompactTopBar
import dev.tsdroid.ui.component.FileManagerDialog
import dev.tsdroid.ui.component.GlassBackButton
import dev.tsdroid.ui.component.GlassButton
import dev.tsdroid.ui.component.GlassButtonVariant
import dev.tsdroid.ui.component.GlassCard
import dev.tsdroid.ui.component.GlassMaterial
import dev.tsdroid.ui.component.GlassControlSize
import dev.tsdroid.ui.component.GlassSegmentedControl
import dev.tsdroid.ui.component.GlassTextField
import dev.tsdroid.ui.component.LiquidGlassPanel
import dev.tsdroid.ui.component.LocalGlassWallpaper
import dev.tsdroid.ui.component.NicknameDialog
import dev.tsdroid.ui.component.ServerInfoSheet
import dev.tsdroid.ui.component.ShareTarget
import dev.tsdroid.ui.component.UserPanelSheet
import dev.tsdroid.ui.component.WhisperListSheet
import dev.tsdroid.ui.component.awayStatusColor
import dev.tsdroid.ui.component.parseSpacer
import dev.tsdroid.ui.component.rememberGlassBackdrop
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.rememberReduceMotion
import dev.tsdroid.ui.theme.Haptic
import dev.tsdroid.ui.theme.rememberHaptics
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.ui.theme.GlisseMotion
import dev.tsdroid.viewmodel.ChatMessage
import dev.tsdroid.viewmodel.DownloadState
import dev.tsdroid.viewmodel.FileAttachment
import dev.tsdroid.viewmodel.ServerViewModel
import dev.tslib.Channel
import dev.tslib.ConnectionState
import dev.tslib.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerScreen(
    onBackToHome: () -> Unit,
    onNavigateToAbout: () -> Unit,
    /** What startup read, so this screen opens on the wallpaper instead of an empty frame. */
    initialAnimeBackground: Boolean,
    viewModel: ServerViewModel = viewModel(),
) {
    val reduceMotion = rememberReduceMotion()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val channelIcons by viewModel.channelIcons.collectAsStateWithLifecycle()
    val userAvatars by viewModel.avatars.collectAsStateWithLifecycle()
    val serverInfo by viewModel.serverInfo.collectAsStateWithLifecycle()
    val channelMessages by viewModel.channelMessages.collectAsStateWithLifecycle()
    val privateMessages by viewModel.privateMessages.collectAsStateWithLifecycle()
    val isPttMode by viewModel.isPttMode.collectAsStateWithLifecycle()
    val micMode by viewModel.micMode.collectAsStateWithLifecycle()
    val userVolumes by viewModel.userVolumes.collectAsStateWithLifecycle()
    val isOutputMuted by viewModel.isOutputMuted.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val unreadChannel by viewModel.unreadChannel.collectAsStateWithLifecycle()
    val unreadPrivate by viewModel.unreadPrivate.collectAsStateWithLifecycle()
    val audioGain by viewModel.audioGain.collectAsStateWithLifecycle()
    val showLinkThumbnails by viewModel.showLinkThumbnails.collectAsStateWithLifecycle()
    val autoLoadImages by viewModel.autoLoadImages.collectAsStateWithLifecycle()
    val animeBackground by viewModel.animeBackground
        .collectAsStateWithLifecycle(initialValue = initialAnimeBackground)
    val noiseSuppression by viewModel.noiseSuppression.collectAsStateWithLifecycle()
    val mutedUserIds by viewModel.mutedUserIds.collectAsStateWithLifecycle()
    val whisperTalkingUserIds by viewModel.whisperTalkingUserIds.collectAsStateWithLifecycle()
    val serverGroups by viewModel.serverGroups.collectAsStateWithLifecycle()

    // Channel groups (id + name) for the member panel's channel-group row.
    val channelGroups by viewModel.channelGroups.collectAsStateWithLifecycle()
    val fileManagerOpen by viewModel.fileManagerOpen.collectAsStateWithLifecycle()
    val fileList by viewModel.fileList.collectAsStateWithLifecycle()
    val previewImageBitmap by viewModel.previewImageBitmap.collectAsStateWithLifecycle()
    val previewImageName by viewModel.previewImageName.collectAsStateWithLifecycle()
    val currentFilePath by viewModel.currentFilePath.collectAsStateWithLifecycle()
    val fileManagerLoading by viewModel.fileManagerLoading.collectAsStateWithLifecycle()
    val channelPermissions by viewModel.currentChannelPermissions.collectAsStateWithLifecycle()
    val reconnectStatus by viewModel.reconnectStatus.collectAsStateWithLifecycle()
    val micStatus by viewModel.micStatus.collectAsStateWithLifecycle()

    var chatOpen by remember { mutableStateOf(false) }
    var chatEverOpened by remember { mutableStateOf(false) }
    // The back gesture closes what was opened last before it leaves the server: the chat panel,
    // then the file manager (Apple: how do I get out? never trap the user — and never throw them
    // further out than they meant to go).
    BackHandler(enabled = fileManagerOpen) { viewModel.closeFileManager() }
    BackHandler(enabled = chatOpen) { chatOpen = false }
    var chatTab by remember { mutableIntStateOf(0) }
    var messageText by remember { mutableStateOf("") }
    // Conversations are identified by the peer's permanent uid, not by the session
    // client id: a reconnect used to reassign the client id and split one person
    // into several conversation chips.
    var pmTargetUid by remember { mutableStateOf<String?>(null) }
    var showServerInfo by remember { mutableStateOf(false) }

    // Resolve pmTarget User from users list
    val pmTarget = pmTargetUid?.let { uid -> users.find { it.uid == uid } }

    // 密聊 target list lives in the manager singleton; reading its Compose state
    // here is what repaints the indicators when a target is added or dropped.
    val whisperTargets = WhisperManager.targets
    val whisperHasTargets = whisperTargets.isNotEmpty
    val whisperLabel = whisperTargetLabel(whisperTargets, users, channels, serverGroups)
    var whisperSheetOpen by remember { mutableStateOf(false) }
    // Channel waiting for its password (TS3 refuses the move without it).
    var channelPasswordTarget by remember { mutableStateOf<dev.tslib.Channel?>(null) }
    // Temporary-nickname dialog (own row's panel → 修改临时昵称).
    var nicknameDialogOpen by remember { mutableStateOf(false) }
    // 状态 (online / away / do-not-disturb), the desktop client's status menu.
    val awayStatus by viewModel.awayStatus.collectAsStateWithLifecycle()
    val awayMessage by viewModel.awayMessage.collectAsStateWithLifecycle()
    var awaySheetOpen by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }


    // Build PM conversation list (uid → display name) from the message map + users list
    val context = LocalContext.current
    val pmConversationUsers: List<Pair<String, String>> = remember(privateMessages, users) {
        privateMessages.keys.map { peerKey ->
            val name = users.find { it.uid == peerKey }?.nickname
                ?: privateMessages[peerKey]?.lastOrNull { !it.isMe }?.sender
                // A conversation that never resolved to a uid (the peer was not in
                // the user list yet) keeps the old generic label.
                ?: if (PrivateConversations.isLegacy(peerKey)) {
                    context.getString(
                        R.string.user_fallback,
                        PrivateConversations.clientIdOf(peerKey) ?: 0,
                    )
                } else {
                    peerKey
                }
            peerKey to name
        }
    }

    val totalUnreadPrivate = unreadPrivate.values.sum()

    // One entry point for the whisper toggle, shared by the member row's inline
    // button and the long-press panel, so the feedback toast is identical.
    val toggleWhisperWithFeedback: (User) -> Unit = { user ->
        val toggled = viewModel.toggleWhisper(user)
        val key = PrivateConversations.keyFor(user.uid, user.id)
        val message = when {
            viewModel.whisperTargets.hasClient(key) ->
                context.getString(R.string.whisper_member_added, user.nickname)
            toggled ->
                context.getString(R.string.whisper_member_removed, user.nickname)
            else ->
                context.getString(R.string.whisper_list_full, WhisperRouting.MAX_TARGETS)
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    val whisperSelectedMembers = whisperTargets.clients.map { key ->
        key to (users.firstOrNull { PrivateConversations.keyFor(it.uid, it.id) == key }?.nickname
            ?: context.getString(R.string.whisper_target_offline))
    }

    // Sync chat state to ViewModel for unread tracking
    LaunchedEffect(chatOpen, chatTab, pmTargetUid) {
        viewModel.setChatState(chatOpen, chatTab, pmTargetUid)
    }

    DisposableEffect(Unit) {
        viewModel.bindToService()
        onDispose {}
    }
    // Leave this screen — home button or a session that ended on its own. Going home never drops the
    // connection; only the disconnect button above does that.
    // While the service is auto-reconnecting we stay here and show a banner instead.
    LaunchedEffect(connectionState, reconnectStatus.active) {
        if (connectionState == ConnectionState.DISCONNECTED && !reconnectStatus.active) {
            onBackToHome()
        }
    }
    if (connectionState == ConnectionState.DISCONNECTED && !reconnectStatus.active) return

    // The floating window is no longer driven from here: it belongs to the service, which shows it
    // when the app goes to the background. See TsConnectionService.setAppInForeground.

    val totalUnread = unreadChannel + totalUnreadPrivate
    val serverAddressLabel by viewModel.serverAddressLabel.collectAsStateWithLifecycle()

    // Backdrop for the liquid-glass surfaces on this screen: only when the wallpaper is actually
    // painted behind them, exactly like ConnectionScreen does.
    val glassWallpaper = rememberGlassBackdrop(animeBackground)

    // Per-user panel (volume / mute / info) — opened by long-pressing a row
    var userPanelUserId by remember { mutableStateOf<Int?>(null) }

    if (showServerInfo) {
        ServerInfoSheet(
            info = serverInfo,
            address = serverAddressLabel,
            wallpaper = glassWallpaper,
            onDismiss = { showServerInfo = false },
            visibleClients = users.size,
            visibleChannels = channels.size,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimeBackground(enabled = animeBackground)

        Scaffold(
            containerColor = Color.Transparent,
        topBar = {
            Column {
                // Who is here, under the server's name: "Clients online: 5 / 32", or the address
                // until the first server snapshot arrives.
                val topSubtitle = serverInfo?.let {
                    stringResource(R.string.server_clients) + ": " +
                        stringResource(R.string.server_clients_format, maxOf(it.clientsOnline, users.size), it.maxClients)
                } ?: serverAddressLabel?.takeIf { it.isNotBlank() }
                CompactTopBar(
                    title = serverInfo?.name ?: stringResource(R.string.server),
                    subtitle = topSubtitle,
                    // Leaving the server screen is not disconnecting: the session keeps running in
                    // the service, so it can be picked up again from the home screen.
                    navigationIcon = {
                        GlassBackButton(
                            onClick = onBackToHome,
                            contentDescription = stringResource(R.string.back_to_home),
                        )
                    },
                    actions = {
                        // The screen's actions as one Glisse toolbar group: a single capsule of
                        // field glass holding round icon buttons.
                        GlassToolbarGroup {
                            // 密聊: green while a target set is live, and the way into
                            // the whisper list editor (desktop's whisper list).
                            GlassButton(
                                onClick = { whisperSheetOpen = true },
                                icon = if (whisperHasTargets) Solar.WhisperBold else Solar.Whisper,
                                contentDescription = stringResource(R.string.whisper_list_title),
                                variant = GlassButtonVariant.Plain,
                                tint = if (whisperHasTargets) Glisse.colors.whisper else Glisse.colors.foreground,
                            )
                            GlassButton(
                                onClick = { showServerInfo = true },
                                icon = Solar.Info,
                                contentDescription = stringResource(R.string.server_info),
                                variant = GlassButtonVariant.Plain,
                                tint = Glisse.colors.foreground,
                            )
                            GlassButton(
                                onClick = { viewModel.toggleFileManager() },
                                icon = if (fileManagerOpen) Solar.FolderBold else Solar.Folder,
                                contentDescription = stringResource(R.string.file_manager),
                                variant = GlassButtonVariant.Plain,
                                tint = if (fileManagerOpen) Glisse.colors.fill else Glisse.colors.foreground,
                            )
                            GlassButton(
                                // Ending the session cannot be undone from here, and the button
                                // sits right beside the file manager: ask first (Apple: destructive,
                                // irreversible actions get a warning and a Cancel).
                                onClick = { confirmDisconnect = true },
                                icon = Solar.Exit,
                                contentDescription = stringResource(R.string.disconnect),
                                variant = GlassButtonVariant.Plain,
                                destructive = true,
                            )
                        }
                    },
                )
                // Connection / microphone health, so a silent failure is never invisible again
                if (reconnectStatus.active) {
                    StatusBanner(
                        text = stringResource(
                            R.string.reconnect_in_progress,
                            maxOf(reconnectStatus.attempt, 1),
                        ),
                        accent = Glisse.colors.destructive,
                        wallpaper = glassWallpaper,
                    )
                } else if (micStatus == AudioBridge.MicStatus.UNAVAILABLE) {
                    StatusBanner(
                        text = stringResource(R.string.mic_unavailable_warning),
                        accent = Glisse.colors.warning,
                        wallpaper = glassWallpaper,
                    )
                }
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Glisse's Toolbar: one floating capsule of glass holding round icon buttons, the
                // active state carried by the accent tint and the bold icon. (The navigation-bar
                // inset used to be applied twice, inflating the bar on gesture-nav phones.)
                LiquidGlassPanel(
                    wallpaper = glassWallpaper,
                    shape = CircleShape,
                    elevation = 8.dp,
                    contentPadding = PaddingValues(6.dp),
                ) { barContent ->
                    CompositionLocalProvider(LocalContentColor provides barContent) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // 状态 entry where the desktop client keeps its status menu:
                            // the dot is the current state, one tap opens the sheet.
                            StatusDotButton(
                                status = awayStatus,
                                color = awayStatusColor(awayStatus),
                                onClick = { awaySheetOpen = true },
                            )

                            // Chat with its unread badge
                            Box {
                                GlassButton(
                                    onClick = { chatOpen = !chatOpen },
                                    icon = if (chatOpen) Solar.ChatBold else Solar.Chat,
                                    contentDescription = stringResource(R.string.chat),
                                    variant = GlassButtonVariant.Plain,
                                    tint = if (chatOpen) Glisse.colors.fill else barContent,
                                )
                                if (totalUnread > 0) {
                                    UnreadBadge(
                                        count = totalUnread,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 4.dp, y = (-2).dp),
                                    )
                                }
                            }

                            // Hold-to-whisper microphone, immediately before the main
                            // one: a second push-to-talk that only reaches the whisper
                            // list, so nothing has to be switched on beforehand.
                            WhisperHoldMic(
                                enabled = whisperHasTargets,
                                // The empty check happens in the ViewModel, at press
                                // time: this gesture handler is created once and would
                                // otherwise keep a stale "no targets" answer forever.
                                onHold = {
                                    if (!viewModel.beginWhisperHold()) {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.whisper_need_targets),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                                onRelease = { viewModel.endWhisperHold() },
                            )

                            // Main button: PTT or Mute depending on MODE (not mute state)
                            if (isPttMode) {
                                // PTT mode: hold to talk. Idle it is field glass; while held it
                                // fills with the accent and the microphone turns bold.
                                HoldToTalkButton(
                                    onPressChange = { pressed -> viewModel.setPushToTalk(pressed) },
                                )
                            } else {
                                // Voice activity mode: the microphone is live (accent fill); a tap
                                // mutes it and goes back to PTT.
                                MainMicCircle(
                                    active = true,
                                    contentDescription = stringResource(R.string.mute_mic),
                                    modifier = Modifier.clickable(
                                        role = Role.Button,
                                        onClick = { viewModel.toggleVoiceMode() },
                                    ),
                                )
                            }

                            // Switch from push-to-talk to a live microphone. Only offered in
                            // push-to-talk: once live, the main microphone itself is the way back
                            // (one control per action — two buttons doing the same thing read as
                            // two different things). Neutral, not red: it is a mode, not a danger.
                            if (isPttMode) {
                                GlassButton(
                                    onClick = { viewModel.toggleVoiceMode() },
                                    icon = if (micMode == MicMode.VAD) Solar.Soundwave else Solar.MicBold,
                                    contentDescription = stringResource(
                                        if (micMode == MicMode.VAD) R.string.switch_to_voice_activation else R.string.unmute_mic
                                    ),
                                    variant = GlassButtonVariant.Plain,
                                    tint = barContent,
                                )
                            }

                            // Output mute: amber while muted, the app's colour for "muted".
                            GlassButton(
                                onClick = { viewModel.toggleOutputMute() },
                                icon = if (isOutputMuted) Solar.SpeakerOffBold else Solar.Speaker,
                                contentDescription = stringResource(if (isOutputMuted) R.string.unmute_speaker else R.string.mute_speaker),
                                variant = GlassButtonVariant.Plain,
                                tint = if (isOutputMuted) Glisse.colors.warning else barContent,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Channel tree on one pane of glass, so its rows no longer sit straight on the wallpaper
            // with whatever contrast it happens to give.
            GlassCard(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                wallpaper = glassWallpaper,
                shape = RoundedCornerShape(26.dp),
            ) {
            ChannelTree(
                channels = channels,
                users = users,
                onChannelClick = { channelId ->
                    // A protected channel needs its password before the server
                    // will accept the move; asking here keeps the tap from ending
                    // in a bare server error.
                    val channel = channels.find { it.id == channelId }
                    if (channel?.hasPassword == true) {
                        channelPasswordTarget = channel
                    } else {
                        viewModel.moveToChannel(channelId)
                    }
                },
                onUserClick = { user ->
                    pmTargetUid = user.uid
                    chatTab = 1
                    chatOpen = true
                },
                onUserLongClick = { user -> viewModel.toggleMuteUser(user.id) },
                onUserLongPress = { user ->
                    // The own row opens the same panel to read your own server
                    // groups; the interactive sections hide themselves for self.
                    userPanelUserId = user.id
                },
                onChannelLongPress = { channel ->
                    // Long-press a channel to whisper to everyone in it (TS3 whisper
                    // list semantics: whole channels are targets too).
                    val toggled = viewModel.toggleChannelWhisper(channel.id)
                    val message = when {
                        viewModel.whisperTargets.hasChannel(channel.id) ->
                            context.getString(R.string.whisper_channel_added, channel.name)
                        toggled ->
                            context.getString(R.string.whisper_channel_removed, channel.name)
                        else ->
                            context.getString(
                                R.string.whisper_list_full,
                                WhisperRouting.MAX_TARGETS,
                            )
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                onWhisperClick = { user -> toggleWhisperWithFeedback(user) },
                mutedUserIds = mutedUserIds,
                whisperChannelIds = whisperTargets.channels.toSet(),
                whisperTargetKeys = whisperTargets.clients.toSet(),
                whisperTalkingUserIds = whisperTalkingUserIds,
                whisperModeActive = WhisperManager.isRouted,
                channelIcons = channelIcons,
                userAvatars = userAvatars,
                selfId = viewModel.myClientId,
                // Rows fade out at the card's rounded edges instead of being cut on a hard line;
                // the padding keeps them fully visible at rest.
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdgeFade(top = 12.dp, bottomFadeStart = 12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
            )
            }

            // File manager —slides up from bottom, fills content area. A critically damped spring
            // rather than a fixed-length tween: it can be turned round mid-flight from where it is,
            // and leaves along the path it came in by. With reduced motion it fades in place.
            val fileManagerProgress by animateFloatAsState(
                targetValue = if (fileManagerOpen) 0f else 1f,
                animationSpec = GlisseMotion.standard(),
                label = "fileManager",
            )
            // Pulled down from its header or from the top of its list, it closes like a sheet.
            val fileManagerSwipe = rememberSwipeDismissState()
            val fileManagerGone = !fileManagerOpen && fileManagerProgress >= 1f
            LaunchedEffect(fileManagerGone) { if (fileManagerGone) fileManagerSwipe.reset() }
            if (fileManagerOpen || fileManagerProgress < 1f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (reduceMotion) {
                                alpha = 1f - fileManagerProgress
                                translationY = fileManagerSwipe.offset
                            } else {
                                // The exit carries on from where the finger let go.
                                translationY = maxOf(size.height * fileManagerProgress, fileManagerSwipe.offset)
                            }
                        }
                        .swipeDownToDismiss(fileManagerSwipe, onDismiss = { viewModel.closeFileManager() }),
                ) {
                    FileManagerDialog(
                        currentPath = currentFilePath,
                        wallpaper = glassWallpaper,
                        files = fileList,
                        isLoading = fileManagerLoading,
                        users = users,
                        permissionHints = channelPermissions,
                        onNavigateToFolder = { viewModel.navigateToFolder(it) },
                        onNavigateUp = { viewModel.navigateUp() },
                        onRefresh = { viewModel.refreshFileList() },
                        onDownload = { viewModel.downloadFileFromManager(it) },
                        onDelete = { viewModel.deleteFileInChannel(it) },
                        onRename = { old, new -> viewModel.renameFileInChannel(old, new) },
                        onCreateDirectory = { viewModel.createDirectoryInChannel(it) },
                        onUploadFile = { name, data -> viewModel.uploadFileToChannel(name, data) },
                        onShareFile = { target, name, size ->
                            when (target) {
                                is ShareTarget.Channel -> viewModel.shareFile(null, name, size)
                                is ShareTarget.PrivateMessage -> viewModel.shareFile(target.peerKey, name, size)
                            }
                        },
                        onDismiss = { viewModel.closeFileManager() },
                        onPreviewImage = { fileName ->
                            viewModel.previewImageFile(fileName)
                        },
                    )
                }
            }

            // Chat panel —slides up from bottom, fills content area
            // Once opened, stay composed so re-opening is instant (no recomposition)
            if (chatOpen) chatEverOpened = true
            val chatProgress by animateFloatAsState(
                targetValue = if (chatOpen) 0f else 1f,
                animationSpec = GlisseMotion.standard(),
                label = "chat",
            )
            val chatSwipe = rememberSwipeDismissState()
            val chatGone = !chatOpen && chatProgress >= 1f
            LaunchedEffect(chatGone) { if (chatGone) chatSwipe.reset() }
            if (chatEverOpened) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // The input row rides on top of the keyboard; the panel shrinks above it
                        // instead of the whole window being panned up under the status bar.
                        .imePadding()
                        .clipToBounds()
                        .graphicsLayer {
                            if (reduceMotion) {
                                alpha = 1f - chatProgress
                                // Stays composed when closed: park it off screen so the invisible
                                // panel cannot take touches meant for the tree under it.
                                translationY = if (chatProgress >= 1f) size.height else chatSwipe.offset
                            } else {
                                translationY = maxOf(size.height * chatProgress, chatSwipe.offset)
                            }
                        }
                        .swipeDownToDismiss(chatSwipe, onDismiss = { chatOpen = false }),
                ) {
                    ChatPanel(
                        chatTab = chatTab,
                        onTabChange = { chatTab = it },
                        wallpaper = glassWallpaper,
                        channelMessages = channelMessages,
                        privateMessages = pmTargetUid?.let { uid ->
                            privateMessages[uid] ?: emptyList()
                        } ?: privateMessages.values.flatten().sortedBy { it.timestamp },
                        messageText = messageText,
                        onMessageChange = { messageText = it },
                        pmTarget = pmTarget,
                        pmConversationUsers = pmConversationUsers,
                        onSelectPmUser = { uid -> pmTargetUid = uid },
                        onClearPmTarget = { pmTargetUid = null },
                        onSend = {
                            when {
                                // While密聊 is live the microphone is on the target
                                // set, so the text follows the voice: it goes to
                                // those same people as private messages.
                                whisperHasTargets -> viewModel.sendWhisperMessage(messageText)
                                chatTab == 0 -> viewModel.sendChannelMessage(messageText)
                                else -> pmTargetUid?.let { viewModel.sendPrivateMessage(it, messageText) }
                            }
                            messageText = ""
                        },
                        onClose = { chatOpen = false },
                        unreadChannel = unreadChannel,
                        unreadPrivateTotal = totalUnreadPrivate,
                        unreadPrivatePerUser = unreadPrivate,
                        showLinkThumbnails = showLinkThumbnails,
                        autoLoadImages = autoLoadImages,
                        canUploadFiles = (channelPermissions and dev.tslib.Channel.PERM_FILE_UPLOAD) != 0L,
                        onUploadFile = { fileName, data ->
                            viewModel.uploadAndSendFile(fileName, data, chatTab == 1, pmTargetUid)
                        },
                        onDownload = { attachment -> viewModel.downloadAttachment(attachment) },
                        isWhisperActive = whisperHasTargets,
                        whisperTargetName = whisperLabel,
                    )
                }
            }
        }
    }

    // 密聊 list editor — desktop-equivalent target picker (clients / channels / groups)
    if (whisperSheetOpen) {
        LaunchedEffect(Unit) { viewModel.refreshGroupLists() }
        WhisperListSheet(
            targets = whisperTargets,
            groups = serverGroups,
            // Spacer channels are decoration, not destinations: nobody sits in them.
            channels = channels.filter { parseSpacer(it.name) == null },
            selectedMembers = whisperSelectedMembers,
            membersOfGroup = { groupId -> viewModel.onlineMembersOfGroup(groupId) },
            onToggleGroup = { groupId ->
                // A group is one entry, so the cap only refuses a full list.
                if (!viewModel.toggleGroupWhisper(groupId)) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.whisper_list_full, WhisperRouting.MAX_TARGETS),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onToggleChannel = { channelId ->
                if (!viewModel.toggleChannelWhisper(channelId)) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.whisper_list_full, WhisperRouting.MAX_TARGETS),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onRemoveMember = { key ->
                users.firstOrNull { PrivateConversations.keyFor(it.uid, it.id) == key }
                    ?.let { toggleWhisperWithFeedback(it) }
            },
            onStop = { viewModel.stopWhisper() },
            onDismiss = { whisperSheetOpen = false },
            wallpaper = glassWallpaper,
        )
    }

    // Temporary nickname: applies to this connection only, and the identity file
    // is never touched (see ServerViewModel.changeTemporaryNickname).
    if (nicknameDialogOpen) {
        val selfName = users.firstOrNull { it.id == viewModel.myClientId }?.nickname ?: "AndroidUser"
        NicknameDialog(
            currentNickname = selfName,
            wallpaper = glassWallpaper,
            onConfirm = { nickname -> viewModel.changeTemporaryNickname(nickname) },
            onDismiss = { nicknameDialogOpen = false },
        )
    }

    // Password prompt for a protected channel: without it the tap only produced
    // a server error and the client stayed where it was.
    channelPasswordTarget?.let { channel ->
        ChannelPasswordDialog(
            channelName = channel.name,
            wallpaper = glassWallpaper,
            onConfirm = { password ->
                viewModel.moveToChannel(channel.id, password)
                channelPasswordTarget = null
            },
            onDismiss = { channelPasswordTarget = null },
        )
    }

    // Per-user panel (volume / mute / info) — long-press a user row
    val panelUser = users.find { it.id == userPanelUserId }

    // The panel names the member's groups, and the answers to both group list
    // requests may not have arrived yet when it opens.
    LaunchedEffect(userPanelUserId) {
        if (userPanelUserId != null) viewModel.refreshGroupLists()
    }
    UserPanelSheet(
        user = panelUser,
        avatar = panelUser?.uid?.let { userAvatars[it] },
        volumeDb = userPanelUserId?.let { userVolumes[it] } ?: 0f,
        isMuted = userPanelUserId != null && userPanelUserId in mutedUserIds,
        onVolumeChange = { db -> userPanelUserId?.let { viewModel.setUserVolumeDb(it, db, commit = false) } },
        onVolumeCommit = { db -> userPanelUserId?.let { viewModel.setUserVolumeDb(it, db, commit = true) } },
        onToggleMute = { userPanelUserId?.let { viewModel.toggleMuteUser(it) } },
        onPrivateMessage = {
            val id = userPanelUserId
            if (id != null) {
                // Open the conversation under the peer's uid, matching every other
                // entry point into private chat.
                users.find { it.id == id }?.let { pmTargetUid = it.uid }
                chatTab = 1
                chatOpen = true
            }
            userPanelUserId = null
        },
        onDismiss = { userPanelUserId = null },
        isWhisperTarget = panelUser?.let {
            viewModel.whisperTargets.hasClient(PrivateConversations.keyFor(it.uid, it.id))
        } ?: false,
        onToggleWhisper = { panelUser?.let { toggleWhisperWithFeedback(it) } },
        isSelf = panelUser != null && panelUser.id == viewModel.myClientId,
        knownServerGroups = serverGroups,
        knownChannelGroups = channelGroups,
        onChangeNickname = {
            // Close the panel first: two glass overlays stacked read as a bug.
            userPanelUserId = null
            nicknameDialogOpen = true
        },
        onChangeStatus = {
            userPanelUserId = null
            awaySheetOpen = true
        },
        wallpaper = glassWallpaper,
    )

    // 状态 sheet (online / away / do-not-disturb), opened from the bottom bar's
    // dot or from the own row's panel.
    if (confirmDisconnect) {
        GlassDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = stringResource(R.string.disconnect_confirm_title),
            wallpaper = glassWallpaper,
            body = {
                Text(
                    text = stringResource(R.string.disconnect_confirm_message),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            },
            dismissButton = {
                GlassDialogButton(
                    text = stringResource(R.string.cancel),
                    onClick = { confirmDisconnect = false },
                )
            },
            confirmButton = {
                GlassDialogButton(
                    text = stringResource(R.string.disconnect),
                    destructive = true,
                    onClick = {
                        confirmDisconnect = false
                        viewModel.disconnect()
                    },
                )
            },
        )
    }

    if (awaySheetOpen) {
        AwayStatusSheet(
            status = awayStatus,
            message = awayMessage,
            onSelect = { viewModel.setAwayStatus(it) },
            onMessageChange = { viewModel.setAwayMessage(it) },
            onDismiss = { awaySheetOpen = false },
            wallpaper = glassWallpaper,
        )
    }

    // Image preview overlay (bitmap is pre-decoded off the main thread)
    if (previewImageBitmap != null) {
        Dialog(onDismissRequest = { viewModel.closePreview() }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .clipToBounds()
                    .clickable { viewModel.closePreview() },
                contentAlignment = Alignment.Center,
            ) {
                previewImageBitmap?.let { bitmap ->
                    androidx.compose.foundation.Image(
                        bitmap = bitmap,
                        contentDescription = previewImageName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatPanel(
    chatTab: Int,
    onTabChange: (Int) -> Unit,
    wallpaper: ImageBitmap? = null,
    channelMessages: List<ChatMessage>,
    privateMessages: List<ChatMessage>,
    messageText: String,
    onMessageChange: (String) -> Unit,
    pmTarget: User?,
    pmConversationUsers: List<Pair<String, String>>,
    onSelectPmUser: (String) -> Unit,
    onClearPmTarget: () -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
    unreadChannel: Int,
    unreadPrivateTotal: Int,
    unreadPrivatePerUser: Map<String, Int>,
    showLinkThumbnails: Boolean,
    autoLoadImages: Boolean = true,
    canUploadFiles: Boolean = true,
    onUploadFile: (String, ByteArray) -> Unit = { _, _ -> },
    onDownload: ((FileAttachment) -> StateFlow<DownloadState>)? = null,
    isWhisperActive: Boolean = false,
    whisperTargetName: String? = null,
) {
    val context = LocalContext.current
    val uploadScope = rememberCoroutineScope()
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadScope.launch {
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
            }
        }
    }
    // The chat is a floating sheet of glass over the channel tree, inset like the app's other
    // sheets. `contentColor` is derived from the wallpaper actually behind the glass, so the
    // children keep their contrast on any backdrop.
    LiquidGlassPanel(
        material = GlassMaterial.Content,
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
        wallpaper = wallpaper,
        shape = RoundedCornerShape(34.dp),
        elevation = 12.dp,
        contentPadding = PaddingValues(0.dp),
    ) { contentColor ->
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalGlassWallpaper provides wallpaper,
        ) {
            // No navigation-bar inset here: the panel already ends above the floating toolbar,
            // which carries that inset itself.
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: channel / private as a segmented control, then close
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        GlassSegmentedControl(
                            options = listOf(
                                stringResource(R.string.tab_channel),
                                stringResource(R.string.tab_private),
                            ),
                            selectedIndex = chatTab,
                            onSelect = onTabChange,
                        )
                        // Unread counts ride at the end of their segment. The overlay has no
                        // input handling of its own, so taps still reach the control under it.
                        Row(modifier = Modifier.matchParentSize()) {
                            listOf(unreadChannel, unreadPrivateTotal).forEach { unread ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(end = 10.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    if (unread > 0) UnreadBadge(count = unread)
                                }
                            }
                        }
                    }
                    GlassButton(
                        onClick = onClose,
                        icon = Solar.X,
                        contentDescription = stringResource(R.string.close),
                    )
                }

                // PM conversation selector
                if (chatTab == 1 && pmConversationUsers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // "All" conversations
                        ConversationChip(
                            label = stringResource(R.string.filter_all),
                            icon = Solar.ChatLine,
                            selected = pmTarget == null,
                            unread = 0,
                            onClick = { onClearPmTarget() },
                        )
                        // One chip per conversation peer (keyed by uid)
                        pmConversationUsers.forEach { (peerKey, nickname) ->
                            ConversationChip(
                                label = nickname,
                                icon = Solar.User,
                                selected = pmTarget?.uid == peerKey,
                                unread = unreadPrivatePerUser[peerKey] ?: 0,
                                onClick = { onSelectPmUser(peerKey) },
                            )
                        }
                    }
                }

                // Messages
                val messages = when (chatTab) {
                    0 -> channelMessages
                    1 -> privateMessages
                    else -> emptyList()
                }
                // Swipe sideways to switch between the channel and the private tabs. Only horizontal
                // drags are claimed, so the list still scrolls vertically. The list follows the
                // finger 1:1 (and resists towards a side with no tab), the release is judged by where
                // the flick would come to rest, and it springs home either way. Directions are
                // logical: in RTL the private tab sits on the left, so the swipe is mirrored.
                val swipeRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val reduceMotion = rememberReduceMotion()
                val swipeScope = rememberCoroutineScope()
                val switchDistance = with(LocalDensity.current) { 48.dp.toPx() }
                var swipeDrag by remember { mutableFloatStateOf(0f) }
                var swipeWidth by remember { mutableFloatStateOf(1f) }
                val towardsTab = { drag: Float -> (drag < 0f && chatTab == 0) || (drag > 0f && chatTab == 1) }
                ChatView(
                    messages = messages,
                    showLinkThumbnails = showLinkThumbnails,
                    autoLoadImages = autoLoadImages,
                    onDownload = onDownload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .onSizeChanged { swipeWidth = it.width.toFloat().coerceAtLeast(1f) }
                        .graphicsLayer {
                            if (!reduceMotion) {
                                val shown = if (towardsTab(swipeDrag)) swipeDrag
                                else kotlin.math.sign(swipeDrag) * GlisseMotion.rubberBand(kotlin.math.abs(swipeDrag), swipeWidth)
                                translationX = if (swipeRtl) -shown else shown
                            }
                        }
                        .draggable(
                            orientation = Orientation.Horizontal,
                            reverseDirection = swipeRtl,
                            state = rememberDraggableState { delta -> swipeDrag += delta },
                            onDragStopped = { velocity ->
                                val projected = swipeDrag + GlisseMotion.project(if (swipeRtl) -velocity else velocity)
                                if (towardsTab(swipeDrag) && kotlin.math.abs(projected) > switchDistance) {
                                    onTabChange(if (chatTab == 0) 1 else 0)
                                }
                                swipeScope.launch {
                                    animate(swipeDrag, 0f, animationSpec = GlisseMotion.reposition()) { v, _ -> swipeDrag = v }
                                }
                            },
                        ),
                )

                // 密聊 banner: the microphone is on a target set, not the channel,
                // so this has to be visible right above the input at all times.
                if (isWhisperActive && whisperTargetName != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Glisse.colors.whisper.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Solar.WhisperBold,
                            contentDescription = null,
                            modifier = Modifier.size(IconSize.Small),
                            tint = Glisse.colors.whisper,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.whisper_banner, whisperTargetName),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Message input: attach, a capsule field, and the one filled action — send.
                val canType = chatTab == 0 || pmTarget != null || isWhisperActive
                val canSend = messageText.isNotBlank() && canType
                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canUploadFiles) {
                        GlassButton(
                            onClick = { filePickerLauncher.launch("*/*") },
                            icon = Solar.File,
                            contentDescription = stringResource(R.string.attach_file),
                            enabled = chatTab == 0 || pmTarget != null,
                        )
                    }
                    GlassTextField(
                        value = messageText,
                        onValueChange = onMessageChange,
                        modifier = Modifier.weight(1f),
                        placeholder = when {
                            isWhisperActive && whisperTargetName != null ->
                                stringResource(R.string.whisper_placeholder, whisperTargetName)
                            chatTab == 0 -> stringResource(R.string.message_channel_placeholder)
                            else -> stringResource(R.string.message_private_placeholder, pmTarget?.nickname ?: "?")
                        },
                        singleLine = true,
                        enabled = canType,
                        imeAction = ImeAction.Default,
                        size = GlassControlSize.Medium,
                    )
                    GlassButton(
                        onClick = onSend,
                        icon = Solar.Send,
                        contentDescription = stringResource(R.string.send),
                        variant = GlassButtonVariant.Filled,
                        enabled = canSend,
                        // The arrow points along the reading direction.
                        modifier = if (rtl) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier,
                    )
                }
            }
        }
    }
}

/**
 * One conversation in the private-chat selector: a capsule at the control height. The selected one
 * takes an accent wash and accent label, the rest stay field glass, and an unread count rides at
 * the end.
 */
@Composable
private fun ConversationChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    unread: Int,
    onClick: () -> Unit,
) {
    val g = Glisse.colors
    val labelColor = if (selected) g.fill else LocalContentColor.current
    Row(
        modifier = Modifier
            .height(GlassControlSize.Medium.height)
            .clip(CircleShape)
            .background(if (selected) g.fill.copy(alpha = 0.16f) else g.field)
            .border(0.75.dp, if (selected) g.fill.copy(alpha = 0.4f) else g.fieldOutline, CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(icon, contentDescription = null, tint = labelColor, modifier = Modifier.size(IconSize.Small))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (unread > 0) {
            Spacer(Modifier.width(6.dp))
            UnreadBadge(count = unread)
        }
    }
}

/** iOS's unread count: a red capsule with a white number, at least as wide as it is tall. */
@Composable
private fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
            .clip(CircleShape)
            .background(Glisse.colors.destructiveSolid)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (count > 99) "99+" else "$count",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}

/**
 * The top bar's action group, after Glisse's Toolbar: one capsule of field glass holding plain
 * round buttons, instead of four loose circles.
 */
@Composable
private fun GlassToolbarGroup(content: @Composable RowScope.() -> Unit) {
    val g = Glisse.colors
    Row(
        modifier = Modifier
            // Tall enough for the buttons' 48dp touch areas, which then sit side by side without
            // overlapping (Apple: spacing between controls matters as much as their size).
            .height(GlassControlSize.Large.height)
            .clip(CircleShape)
            .background(g.field)
            .border(0.75.dp, g.fieldOutline, CircleShape),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Inline status strip used for reconnect / microphone health warnings: a small pane of glass. */
@Composable
private fun StatusBanner(
    text: String,
    accent: Color,
    wallpaper: ImageBitmap?,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        wallpaper = wallpaper,
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Solar.Warning,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(IconSize.Small),
            )
            Spacer(Modifier.width(10.dp))
            Text(text = text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * The toolbar's status button: the current state as a coloured dot in a ring, at the toolbar's
 * button size.
 */
@Composable
private fun StatusDotButton(status: AwayStatus, color: Color, onClick: () -> Unit) {
    val description = stringResource(R.string.away_status_title)
    val state = stringResource(
        when (status) {
            AwayStatus.ONLINE -> R.string.away_status_online
            AwayStatus.AWAY -> R.string.away_status_away
            AwayStatus.DND -> R.string.away_status_dnd
        }
    )
    Box(
        modifier = Modifier
            .size(GlassControlSize.Large.height)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics {
                contentDescription = description
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .border(width = 1.5.dp, color = color.copy(alpha = 0.65f), shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            // The state has a shape as well as a colour: a plain dot online, a moon when away, a
            // bar through the dot for do not disturb (Apple: never colour alone).
            when (status) {
                AwayStatus.ONLINE -> Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(color, CircleShape),
                )
                AwayStatus.AWAY -> Icon(
                    Solar.MoonBold,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp),
                )
                AwayStatus.DND -> Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(color, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 8.dp, height = 2.dp)
                            .background(Color.White, CircleShape),
                    )
                }
            }
        }
    }
}

/**
 * The toolbar's main microphone: one size larger than its neighbours. Idle it is field glass with
 * the outline microphone; [active] (held, or a live voice-activity mic) fills it with the accent and
 * makes the microphone bold and white. It grows a little while active, as Glisse's glass does.
 */
@Composable
private fun MainMicCircle(
    active: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val g = Glisse.colors
    val scale by animateFloatAsState(
        targetValue = if (active) 1.06f else 1f,
        animationSpec = GlisseMotion.standard(),
        label = "micScale",
    )
    Box(
        modifier = Modifier
            .scale(scale)
            .size(GlassControlSize.Large.height)
            .clip(CircleShape)
            .background(if (active) g.fill else g.field)
            .border(0.75.dp, if (active) Color.White.copy(alpha = 0.18f) else g.fieldOutline, CircleShape)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (active) Solar.MicBold else Solar.Mic,
            contentDescription = contentDescription,
            tint = if (active) Color.White else LocalContentColor.current,
            modifier = Modifier.size(IconSize.Medium),
        )
    }
}

/** Push-to-talk: the main microphone circle, held to talk. */
@Composable
private fun HoldToTalkButton(onPressChange: (Boolean) -> Unit) {
    var isPressed by remember { mutableStateOf(false) }
    // `pointerInput(Unit)` keeps the lambda it was created with, so the newest
    // callback has to be read through this reference on every press.
    val latest by rememberUpdatedState(onPressChange)
    val haptics = rememberHaptics()
    val onAir = stringResource(R.string.a11y_on_air)
    val offAir = stringResource(R.string.a11y_off_air)
    val toggleLabel = stringResource(R.string.a11y_toggle_talk)
    MainMicCircle(
        active = isPressed,
        contentDescription = stringResource(R.string.push_to_talk),
        modifier = Modifier
            // Holding is a gesture TalkBack, Switch Access and Voice Access cannot perform (Apple:
            // offer alternatives to gestures). For them the button latches: one activation opens
            // the microphone, the next closes it. Touch stays press-and-hold.
            .semantics(mergeDescendants = true) {
                role = Role.Button
                stateDescription = if (isPressed) onAir else offAir
                onClick(label = toggleLabel) {
                    val next = !isPressed
                    isPressed = next
                    haptics.perform(if (next) Haptic.GestureStart else Haptic.GestureEnd)
                    latest(next)
                    true
                }
            }
            .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    // The microphone opening and closing is the one moment here worth feeling:
                    // the buzz lands on the same frame as the fill, so you know you are live.
                    isPressed = true
                    haptics.perform(Haptic.GestureStart)
                    latest(true)
                    tryAwaitRelease()
                    latest(false)
                    haptics.perform(Haptic.GestureEnd)
                    isPressed = false
                },
            )
        },
    )
}

/**
 * Hold-to-whisper microphone for the bottom bar, sitting next to the main one.
 *
 * It is a second push-to-talk, not a mode switch: while held the microphone is
 * open and routed to the whisper list; on release both go back. The normal
 * microphone keeps talking to the channel, so the two never share a hidden
 * state — the whisper tint and glyph are the only difference,
 * and either button works without preparing anything first.
 */
@Composable
private fun WhisperHoldMic(
    enabled: Boolean,
    onHold: () -> Unit,
    onRelease: () -> Unit,
) {
    val g = Glisse.colors
    var pressed by remember { mutableStateOf(false) }
    val tint = if (enabled) g.whisper else LocalContentColor.current.copy(alpha = 0.35f)
    // `pointerInput(Unit)` keeps the lambda it was created with, so the newest
    // callbacks have to be read through these references on every press.
    val latestHold by rememberUpdatedState(onHold)
    val latestRelease by rememberUpdatedState(onRelease)
    val haptics = rememberHaptics()
    val onAir = stringResource(R.string.a11y_on_air)
    val offAir = stringResource(R.string.a11y_off_air)
    val toggleLabel = stringResource(R.string.a11y_toggle_whisper)

    Box(
        modifier = Modifier
            .size(GlassControlSize.Large.height)
            .clip(CircleShape)
            .background(if (pressed) g.whisper.copy(alpha = 0.2f) else Color.Transparent)
            // Same latch as push-to-talk for assistive technology: activate to start, again to stop.
            .semantics(mergeDescendants = true) {
                role = Role.Button
                stateDescription = if (pressed) onAir else offAir
                if (enabled) {
                    onClick(label = toggleLabel) {
                        if (pressed) {
                            latestRelease()
                            haptics.perform(Haptic.GestureEnd)
                        } else {
                            haptics.perform(Haptic.GestureStart)
                            latestHold()
                        }
                        pressed = !pressed
                        true
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        if (enabled) haptics.perform(Haptic.GestureStart)
                        latestHold()
                        tryAwaitRelease()
                        latestRelease()
                        if (enabled) haptics.perform(Haptic.GestureEnd)
                        pressed = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (pressed) Solar.WhisperBold else Solar.Whisper,
            contentDescription = stringResource(R.string.whisper_hold_mic),
            modifier = Modifier.size(IconSize.Medium),
            tint = tint,
        )
    }
}

/**
 * Display names for the current密聊 target set, or null while there is none.
 *
 * A client target is resolved through the same key private conversations use, so
 * it keeps its name across the target's reconnects; one that just went offline
 * falls back to a generic label instead of disappearing, because it is still on
 * the list and will be re-applied when it returns. Groups are named from the
 * server's group list and fall back to their id while that list has not arrived.
 */
@Composable
private fun whisperTargetLabel(
    targets: WhisperTargets,
    users: List<User>,
    channels: List<Channel>,
    groups: List<dev.tslib.ServerGroup>,
): String? {
    if (targets.isEmpty) return null
    val offline = stringResource(R.string.whisper_target_offline)
    val names = buildList {
        targets.clients.forEach { key ->
            val user = users.firstOrNull { PrivateConversations.keyFor(it.uid, it.id) == key }
            add(user?.nickname ?: offline)
        }
        targets.channels.forEach { id ->
            add(channels.firstOrNull { it.id == id }?.name ?: "#$id")
        }
        targets.groups.forEach { id ->
            val group = groups.firstOrNull { it.id == id }
            add(group?.name ?: stringResource(R.string.whisper_group_fallback, id))
        }
    }
    return names.joinToString(", ")
}
