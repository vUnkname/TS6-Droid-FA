package dev.tsdroid.ui.component

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tsdroid.data.PrivateConversations
import dev.tsdroid.han.R
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tslib.Channel
import dev.tslib.ChannelTree as JChannelTree
import dev.tslib.User

// Row geometry of the tree: a 12dp gutter, 20dp per level, and the channel glyph's column (icon
// plus gap). A member row is indented so its avatar starts where its channel's name starts.
private val TreeGutter = 12.dp
private val TreeIndent = 20.dp
private val ChannelGlyphColumn = IconSize.Medium + 10.dp

/** How long after the user's row first appears the list keeps following it while channels load. */
private const val SELF_SCROLL_SETTLE_MS = 5_000L

private fun channelStart(depth: Int): Dp = TreeGutter + TreeIndent * depth
private fun userStart(depth: Int): Dp = channelStart((depth - 1).coerceAtLeast(0)) + ChannelGlyphColumn

sealed class TreeItem {
    data class ChannelNode(val channel: Channel, val depth: Int) : TreeItem()
    data class UserNode(val user: User, val depth: Int) : TreeItem()
}

@Composable
fun ChannelTree(
    channels: List<Channel>,
    users: List<User>,
    onChannelClick: (Long) -> Unit,
    onUserClick: ((User) -> Unit)? = null,
    onUserLongClick: ((User) -> Unit)? = null,
    onUserLongPress: ((User) -> Unit)? = null,
    onChannelLongPress: ((Channel) -> Unit)? = null,
    onWhisperClick: ((User) -> Unit)? = null,
    mutedUserIds: Set<Int> = emptySet(),
    whisperChannelIds: Set<Long> = emptySet(),
    whisperTargetKeys: Set<String> = emptySet(),
    whisperTalkingUserIds: Set<Int> = emptySet(),
    whisperModeActive: Boolean = false,
    channelIcons: Map<Long, ImageBitmap> = emptyMap(),
    userAvatars: Map<String, ImageBitmap> = emptyMap(),
    selfId: Int? = null,
    modifier: Modifier = Modifier,
    /** Padding around the rows, so a host can let the list run under its own chrome. */
    contentPadding: PaddingValues = PaddingValues(vertical = 6.dp),
) {
    // Filter nulls early — JNI arrays can contain null elements
    @Suppress("USELESS_CAST")
    val safeUsers = remember(users) { users.filterNotNull() }
    val treeItems = remember(channels, safeUsers) {
        val items = buildTreeItems(channels, safeUsers)
        Log.d("ChannelTree", "Built ${items.size} tree items (${items.count { it is TreeItem.ChannelNode }} channels, ${items.count { it is TreeItem.UserNode }} users) from ${channels.size} channels, ${safeUsers.size} users")
        items
    }
    val userCountByChannel = remember(safeUsers) {
        safeUsers.groupingBy { it.channelId }.eachCount()
    }

    // Open on the user's own channel instead of the top of a long tree. The server sends the
    // channel list in batches, so the row's index keeps moving while the list fills in: for a
    // short settling window after the row is first found, the list follows it on every change.
    // The size is part of the key too: while the row sits near the end of a half-loaded list the
    // list cannot scroll that far, so the jump falls short and has to be repeated once more rows
    // arrive. The effect is not keyed on the items themselves, because the tree is rebuilt on
    // every poll and a key on the items would cancel each jump before it lands. Once the window
    // is over, or as soon as the user drags the list, the scroll position is theirs.
    val listState = rememberLazyListState()
    val selfChannelIndex = remember(treeItems, selfId) {
        val selfChannelId = safeUsers.firstOrNull { it.id == selfId }?.channelId
        if (selfChannelId == null) -1
        else treeItems.indexOfFirst { it is TreeItem.ChannelNode && it.channel.id == selfChannelId }
    }
    var selfFirstFoundAt by remember { mutableStateOf(0L) }
    var userScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) userScrolled = true
        }
    }
    LaunchedEffect(selfChannelIndex, treeItems.size) {
        if (selfChannelIndex < 0 || userScrolled) return@LaunchedEffect
        val now = SystemClock.uptimeMillis()
        if (selfFirstFoundAt == 0L) selfFirstFoundAt = now
        if (now - selfFirstFoundAt > SELF_SCROLL_SETTLE_MS) return@LaunchedEffect
        listState.scrollToItem(selfChannelIndex)
    }

    LazyColumn(state = listState, modifier = modifier, contentPadding = contentPadding) {
        items(treeItems, key = { item ->
            when (item) {
                is TreeItem.ChannelNode -> "ch_${item.channel.id}"
                is TreeItem.UserNode -> "usr_${item.user.id}"
            }
        }) { item ->
            when (item) {
                is TreeItem.ChannelNode -> ChannelRow(
                    channel = item.channel,
                    depth = item.depth,
                    userCount = userCountByChannel[item.channel.id] ?: 0,
                    onClick = { onChannelClick(item.channel.id) },
                    onLongClick = onChannelLongPress?.let { { it(item.channel) } },
                    isWhisperTarget = item.channel.id in whisperChannelIds,
                    icon = channelIcons[item.channel.iconId],
                )
                is TreeItem.UserNode -> UserItem(
                    user = item.user,
                    avatar = item.user.uid?.let { userAvatars[it] },
                    modifier = Modifier.fillMaxWidth().padding(start = userStart(item.depth)),
                    onClick = onUserClick?.let { { it(item.user) } },
                    onLongClick = onUserLongPress?.let { { it(item.user) } },
                    onToggleMute = onUserLongClick?.let { { it(item.user) } },
                    onToggleWhisper = onWhisperClick?.let { { it(item.user) } },
                    isLocallyMuted = item.user.id in mutedUserIds,
                    isWhisperTarget = PrivateConversations.keyFor(item.user.uid, item.user.id) in whisperTargetKeys,
                    isWhisperTalking = item.user.id in whisperTalkingUserIds,
                    isWhisperModeActive = whisperModeActive,
                    isSelf = item.user.id == selfId,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(
    channel: Channel,
    depth: Int,
    userCount: Int,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isWhisperTarget: Boolean = false,
    icon: ImageBitmap? = null,
) {
    val spacer = remember(channel.name) { parseSpacer(channel.name) }
    val content = LocalContentColor.current
    val g = Glisse.colors

    if (spacer != null) {
        when (spacer.type) {
            SpacerType.REPEAT -> {
                // A drawn rule ("---"): the same hairline the glass lists use between rows.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = channelStart(depth), end = 14.dp, top = 10.dp, bottom = 10.dp)
                        .height(0.75.dp)
                        .background(content.copy(alpha = if (g.isDark) 0.14f else 0.12f)),
                )
            }
            else -> {
                val align = when (spacer.type) {
                    SpacerType.CENTER -> TextAlign.Center
                    SpacerType.RIGHT -> TextAlign.End
                    else -> TextAlign.Start
                }
                val hasText = spacer.displayText.isNotEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = channelStart(depth),
                            top = if (hasText) 8.dp else 2.dp,
                            bottom = if (hasText) 4.dp else 2.dp,
                            end = 14.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = spacer.displayText.ifEmpty { " " },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = align,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.fillMaxWidth(),
                        color = content.copy(alpha = 0.72f),
                    )
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Named actions, so TalkBack offers "Join channel" and the long-press whisper toggle
                // instead of an anonymous double-tap-and-hold (Apple: alternatives to gestures).
                .combinedClickable(
                    onClickLabel = stringResource(R.string.a11y_join_channel),
                    onLongClickLabel = stringResource(R.string.a11y_whisper_channel),
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .heightIn(min = 44.dp)
                .padding(
                    start = channelStart(depth),
                    top = 8.dp,
                    bottom = 8.dp,
                    end = 14.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(IconSize.Medium),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Icon(
                    Solar.Channel,
                    contentDescription = null,
                    tint = g.fill,
                    modifier = Modifier.size(IconSize.Medium),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Whole-channel whisper target: the same whisper colour the member rows use.
            if (isWhisperTarget) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    Solar.WhisperBold,
                    contentDescription = stringResource(R.string.whisper_channel_target),
                    modifier = Modifier.size(IconSize.Small),
                    tint = g.whisper,
                )
            }
            // A protected channel needs its password before the server accepts a
            // move, so the row says so before the tap.
            if (channel.hasPassword) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    Solar.Lock,
                    contentDescription = stringResource(R.string.channel_password_required),
                    modifier = Modifier.size(IconSize.Small),
                    tint = content.copy(alpha = 0.72f),
                )
            }
            if (userCount > 0) {
                Spacer(Modifier.width(8.dp))
                // Occupancy as a small count capsule rather than a bracketed number.
                Text(
                    text = userCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = content.copy(alpha = 0.7f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(content.copy(alpha = 0.08f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private fun buildTreeItems(channels: List<Channel>, users: List<User>): List<TreeItem> {
    if (channels.isEmpty()) return emptyList()

    // Filter out any null elements that may come from JNI
    @Suppress("USELESS_CAST")
    val safeChannels = channels.filterNotNull()
    @Suppress("USELESS_CAST")
    val safeUsers = users.filterNotNull()

    if (safeChannels.isEmpty()) return emptyList()

    val tree = JChannelTree.fromChannels(safeChannels.toTypedArray())
    val usersByChannel = safeUsers.groupBy { it.channelId }

    Log.d("ChannelTree", "usersByChannel keys: ${usersByChannel.keys}, channel ids: ${safeChannels.map { it.id }}")

    val items = mutableListOf<TreeItem>()

    fun addChannel(channel: Channel, depth: Int) {
        items.add(TreeItem.ChannelNode(channel, depth))
        // Add users in this channel
        usersByChannel[channel.id]?.forEach { user ->
            items.add(TreeItem.UserNode(user, depth + 1))
        }
        // Add sub-channels (filter nulls from JNI array)
        tree.getChildren(channel.id)?.filterNotNull()?.forEach { child ->
            addChannel(child, depth + 1)
        }
    }

    tree.roots?.filterNotNull()?.forEach { root -> addChannel(root, 0) }
    tree.close()
    return items
}