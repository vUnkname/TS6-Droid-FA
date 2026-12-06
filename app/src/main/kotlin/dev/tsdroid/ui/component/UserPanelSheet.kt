package dev.tsdroid.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tsdroid.han.R
import dev.tsdroid.service.UserGroups
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tslib.ChannelGroup
import dev.tslib.ServerGroup
import dev.tslib.User
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
fun UserPanelSheet(
    user: User?,
    avatar: ImageBitmap?,
    volumeDb: Float,
    isMuted: Boolean,
    onVolumeChange: (Float) -> Unit,
    onVolumeCommit: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onPrivateMessage: () -> Unit,
    onDismiss: () -> Unit,
    /** True while this member is on the whisper target list. */
    isWhisperTarget: Boolean = false,
    onToggleWhisper: (() -> Unit)? = null,
    /**
     * True when the panel describes the local user. The own row can be opened to
     * read its groups, but volume, mute, private message and whisper are all
     * meaningless towards yourself, so they are left out.
     */
    isSelf: Boolean = false,
    /** Server groups the connection knows (id + name), for naming [user]'s groups. */
    knownServerGroups: List<ServerGroup> = emptyList(),
    /** Channel groups the connection knows (id + name), for [User.getChannelGroup]. */
    knownChannelGroups: List<ChannelGroup> = emptyList(),
    /** Self panel only: open the temporary-nickname dialog. */
    onChangeNickname: (() -> Unit)? = null,
    /** Self panel only: open the status sheet (在线 / 离开 / 勿扰). */
    onChangeStatus: (() -> Unit)? = null,
    /** Backdrop for the frosted panel, so the sheet matches the cards behind it. */
    wallpaper: ImageBitmap? = null,
) {
    if (user == null) return

    GlassBottomSheet(onDismissRequest = onDismiss, wallpaper = wallpaper) {
        // The sheet scrolls as a whole: a member with many groups used to push the controls off
        // the bottom of the screen, now the list simply continues under the grabber.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PanelAvatar(user.nickname, avatar)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = user.nickname,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isSelf) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.user_panel_self),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Glisse.colors.fill,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Glisse.colors.fill.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                GlassSheetCloseButton(onClick = onDismiss)
            }

            Spacer(Modifier.height(16.dp))

            SheetInsetGroup {
                SheetInfoRow(stringResource(R.string.user_uid), user.uid ?: "")
                SheetInfoRow(stringResource(R.string.user_platform), user.platform ?: "")
                SheetInfoRow(stringResource(R.string.user_version), user.version ?: "")
                SheetInfoRow(stringResource(R.string.user_country), user.country ?: "")
                SheetInfoRow(stringResource(R.string.user_talkpower), user.talkPower.toString())
                // 状态: the away flag is the only status the protocol carries, so the row
                // says online or away and the message (if any) gets its own line.
                SheetInfoRow(
                    stringResource(R.string.away_status_title),
                    stringResource(
                        if (user.isAway) R.string.away_status_away else R.string.away_status_online,
                    ),
                )
                user.awayMessage?.takeIf { it.isNotBlank() }?.let { away ->
                    SheetInfoRow(stringResource(R.string.away_message_label), away)
                }
            }

            // 服务器组: the groups this member holds. Long-pressing the own row shows
            // the same list for yourself, which is how a user checks their own rights.
            Spacer(Modifier.height(22.dp))
            GlassSectionHeader(
                stringResource(R.string.user_server_groups) +
                    if (user.serverGroups.isNotEmpty()) " (${user.serverGroups.size})" else "",
            )
            val groups = UserGroups.displayOrder(user.serverGroups.toList(), knownServerGroups)
            SheetInsetGroup {
                if (groups.isEmpty()) {
                    Text(
                        text = stringResource(R.string.user_server_groups_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                } else {
                    groups.forEach { (id, name) ->
                        GroupRow(
                            name = name ?: stringResource(R.string.user_server_group_unknown, id),
                            id = if (name != null) id else null,
                        )
                    }
                }
            }

            // 频道组: exactly one, and it is the one held in the channel the member is
            // in right now — which is how the server reports it.
            UserGroups.channelGroupOf(user.channelGroup, knownChannelGroups)?.let { (id, name) ->
                Spacer(Modifier.height(22.dp))
                GlassSectionHeader(stringResource(R.string.user_channel_group))
                SheetInsetGroup {
                    GroupRow(
                        name = name ?: stringResource(R.string.user_channel_group_unknown, id),
                        id = if (name != null) id else null,
                    )
                }
            }

            if (isSelf) {
                // Renaming and the status are self actions (clientupdate on our own client), so
                // they belong here rather than on someone else's panel.
                if (onChangeNickname != null || onChangeStatus != null) {
                    Spacer(Modifier.height(22.dp))
                    SheetInsetGroup(separatorInset = 58.dp) {
                        if (onChangeNickname != null) {
                            GlassRow(
                                title = stringResource(R.string.self_change_nickname),
                                icon = Solar.Rename,
                                iconColor = BadgeColors.Blue,
                                onClick = onChangeNickname,
                            )
                        }
                        if (onChangeStatus != null) {
                            GlassRow(
                                title = stringResource(R.string.away_status_change),
                                icon = Solar.Moon,
                                iconColor = BadgeColors.Orange,
                                onClick = onChangeStatus,
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(22.dp))
                SheetInsetGroup(separatorInset = 58.dp) {
                    VolumeBlock(
                        initialDb = volumeDb,
                        defaultLabel = stringResource(R.string.volume_default),
                        onVolumeChange = onVolumeChange,
                        onVolumeCommit = onVolumeCommit,
                    )
                    GlassSwitchRow(
                        title = stringResource(if (isMuted) R.string.unmute_user else R.string.mute_user),
                        checked = isMuted,
                        onCheckedChange = { onToggleMute() },
                        icon = if (isMuted) Solar.SpeakerOffBold else Solar.SpeakerOff,
                        iconColor = BadgeColors.Orange,
                    )
                    // 密聊 switch: the panel doorway next to the inline button on the row,
                    // with a label that spells out what whispering does to the microphone.
                    if (onToggleWhisper != null) {
                        GlassSwitchRow(
                            title = stringResource(R.string.whisper_switch_label),
                            checked = isWhisperTarget,
                            onCheckedChange = { onToggleWhisper() },
                            icon = if (isWhisperTarget) Solar.WhisperBold else Solar.Whisper,
                            iconColor = BadgeColors.Green,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                // The one primary action of the panel.
                GlassButton(
                    onClick = onPrivateMessage,
                    text = stringResource(R.string.private_message),
                    icon = Solar.Chat,
                    variant = GlassButtonVariant.Filled,
                    size = GlassControlSize.Large,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PanelAvatar(nickname: String, avatar: ImageBitmap?) {
    if (avatar != null) {
        Image(
            bitmap = avatar,
            contentDescription = null,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        // Same colour the member's row gives the letter, so the two read as one person.
        val bgColor = defaultAvatarColors[nickname.hashCode().absoluteValue % defaultAvatarColors.size]
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = nickname.firstOrNull()?.uppercase() ?: "?",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** One group of the member: its name, and its id as a muted footnote when the name is known. */
@Composable
private fun GroupRow(name: String, id: Long?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (id != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "#$id",
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun VolumeBlock(
    initialDb: Float,
    defaultLabel: String,
    onVolumeChange: (Float) -> Unit,
    onVolumeCommit: (Float) -> Unit,
) {
    var db by remember(initialDb) { mutableFloatStateOf(initialDb) }
    GlassSectionBlock {
        GlassValueLabel(
            label = stringResource(R.string.user_volume),
            value = formatDb(db, defaultLabel),
            icon = Solar.Speaker,
            iconColor = BadgeColors.Blue,
        )
        Spacer(Modifier.height(12.dp))
        GlassSlider(
            value = db,
            onValueChange = {
                db = it
                onVolumeChange(it)
            },
            onValueChangeFinished = { onVolumeCommit(db) },
            label = stringResource(R.string.user_volume),
            valueText = formatDb(db, defaultLabel),
            valueRange = -30f..15f,
            steps = 44,
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            GlassButton(
                onClick = {
                    db = 0f
                    onVolumeChange(0f)
                    onVolumeCommit(0f)
                },
                text = stringResource(R.string.volume_reset),
                variant = GlassButtonVariant.Plain,
                size = GlassControlSize.Small,
            )
        }
    }
}

private fun formatDb(db: Float, defaultLabel: String): String {
    val rounded = db.roundToInt()
    return if (rounded == 0) {
        "0 dB ($defaultLabel)"
    } else {
        (if (rounded > 0) "+$rounded" else "$rounded") + " dB"
    }
}

// ── Grouped rows inside a glass sheet ───────────────────────────────────────────────────────────
//
// A sheet or alert is already a pane of glass, so a GlassSection (another pane) inside it would be
// glass on glass. These are the iOS "inset grouped" list drawn inside the sheet instead: a faint
// wash of the content colour, rounded like a card, with the same inset hairlines between rows.

/**
 * A rounded group of rows inside a sheet or dialog. Hairlines are drawn between the visible
 * children by the layout, inset by [separatorInset] from the start edge, exactly like
 * [GlassSection] does — call sites never place dividers by hand.
 */
@Composable
internal fun SheetInsetGroup(
    modifier: Modifier = Modifier,
    separatorInset: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    val g = Glisse.colors
    val base = LocalContentColor.current
    val separator = base.copy(alpha = if (g.isDark) 0.14f else 0.12f)
    val fill = base.copy(alpha = if (g.isDark) 0.08f else 0.05f)
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val boundaries = remember { mutableListOf<Int>() }
    Layout(
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(fill)
            .drawWithContent {
                drawContent()
                val inset = with(density) { separatorInset.toPx() }
                val stroke = with(density) { 0.75.dp.toPx() }
                boundaries.forEach { y ->
                    val start = if (rtl) 0f else inset
                    val end = if (rtl) size.width - inset else size.width
                    drawLine(separator, Offset(start, y.toFloat()), Offset(end, y.toFloat()), strokeWidth = stroke)
                }
            },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val width = constraints.maxWidth
        val height = placeables.sumOf { it.height }
        layout(width, height) {
            boundaries.clear()
            var y = 0
            var visibleBefore = false
            placeables.forEach { placeable ->
                if (placeable.height > 0) {
                    if (visibleBefore) boundaries.add(y)
                    visibleBefore = true
                }
                placeable.place(0, y)
                y += placeable.height
            }
        }
    }
}

/** A label / value row of a [SheetInsetGroup]; renders nothing for a blank [value]. */
@Composable
internal fun SheetInfoRow(label: String, value: String, valueMaxLines: Int = 2) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalContentColor.current.copy(alpha = 0.72f),
            textAlign = TextAlign.End,
            maxLines = valueMaxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
