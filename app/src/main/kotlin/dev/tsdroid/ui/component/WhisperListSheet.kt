package dev.tsdroid.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tsdroid.han.R
import dev.tsdroid.service.WhisperTargets
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tslib.Channel
import dev.tslib.ServerGroup

/**
 * 密聊 list editor, the same idea as the desktop client's whisper list: pick the
 * clients, channels and server groups that should hear you, and see at a glance
 * what is currently selected.
 *
 * A group row shows how many members are online for orientation only — a group
 * is routed by the server as one target, so its size does not count against the
 * server's whisper-client limit.
 */
@Composable
fun WhisperListSheet(
    targets: WhisperTargets,
    groups: List<ServerGroup>,
    channels: List<Channel>,
    /** Whisper target key → nickname, for the selected members. */
    selectedMembers: List<Pair<String, String>>,
    membersOfGroup: (Long) -> Int,
    onToggleGroup: (Long) -> Unit,
    onToggleChannel: (Long) -> Unit,
    onRemoveMember: (String) -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
    wallpaper: ImageBitmap? = null,
) {
    GlassBottomSheet(onDismissRequest = onDismiss, wallpaper = wallpaper) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (targets.isEmpty) Solar.Whisper else Solar.WhisperBold,
                contentDescription = null,
                modifier = Modifier.size(IconSize.Medium),
                tint = if (targets.isEmpty) LocalContentColor.current.copy(alpha = 0.72f) else Glisse.colors.whisper,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.whisper_list_title),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!targets.isEmpty) {
                GlassButton(
                    onClick = onStop,
                    text = stringResource(R.string.whisper_clear_list),
                    variant = GlassButtonVariant.Plain,
                    size = GlassControlSize.Small,
                    destructive = true,
                )
            }
            GlassSheetCloseButton(onClick = onDismiss)
        }

        Text(
            text = stringResource(R.string.whisper_list_hint),
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.72f),
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
        )

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        ) {
            // ── 服务器组 ──────────────────────────────────────
            item(key = "hdr_groups") { SectionHeader(stringResource(R.string.whisper_section_groups)) }
            if (groups.isNotEmpty()) {
                itemsIndexed(groups, key = { _, it -> "grp_${it.id}" }) { index, group ->
                    val members = membersOfGroup(group.id)
                    GroupedCell(index, groups.size) {
                        CheckRow(
                            checked = targets.hasGroup(group.id),
                            title = group.name,
                            detail = stringResource(R.string.whisper_group_members, members),
                            enabled = targets.hasGroup(group.id) || members > 0,
                            onClick = { onToggleGroup(group.id) },
                        )
                    }
                }
            } else {
                item(key = "grp_empty") {
                    GroupedCell(0, 1) { NoteText(stringResource(R.string.whisper_groups_unavailable)) }
                }
            }

            // ── 频道 ──────────────────────────────────────────
            if (channels.isNotEmpty()) {
                item(key = "hdr_channels") { SectionHeader(stringResource(R.string.whisper_section_channels)) }
                itemsIndexed(channels, key = { _, it -> "ch_${it.id}" }) { index, channel ->
                    GroupedCell(index, channels.size) {
                        CheckRow(
                            checked = targets.hasChannel(channel.id),
                            title = channel.name,
                            detail = null,
                            enabled = true,
                            onClick = { onToggleChannel(channel.id) },
                        )
                    }
                }
            }

            // ── 已在列表里的成员 ──────────────────────────────
            item(key = "hdr_members") { SectionHeader(stringResource(R.string.whisper_section_members)) }
            if (selectedMembers.isEmpty()) {
                item(key = "mem_empty") {
                    GroupedCell(0, 1) { NoteText(stringResource(R.string.whisper_no_members)) }
                }
            } else {
                itemsIndexed(selectedMembers, key = { _, it -> "mem_${it.first}" }) { index, (key, nickname) ->
                    GroupedCell(index, selectedMembers.size) {
                        CheckRow(
                            checked = true,
                            title = nickname,
                            detail = null,
                            enabled = true,
                            onClick = { onRemoveMember(key) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    GlassSectionHeader(text = text, modifier = Modifier.padding(top = 16.dp))
}

@Composable
private fun NoteText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = LocalContentColor.current.copy(alpha = 0.72f),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
    )
}

/**
 * One row of an inset group laid out by a lazy list: the group's wash, rounded only at its ends,
 * with the inset hairline above every row but the first — the [SheetInsetGroup] look, item by item.
 */
@Composable
private fun GroupedCell(index: Int, count: Int, content: @Composable () -> Unit) {
    val g = Glisse.colors
    val base = LocalContentColor.current
    val top = if (index == 0) 22.dp else 0.dp
    val bottom = if (index == count - 1) 22.dp else 0.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
            .background(base.copy(alpha = if (g.isDark) 0.08f else 0.05f)),
    ) {
        content()
        if (index > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 50.dp)
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(base.copy(alpha = if (g.isDark) 0.14f else 0.12f)),
            )
        }
    }
}

@Composable
private fun CheckRow(
    checked: Boolean,
    title: String,
    detail: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckMark(checked)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
    }
}

/** iOS's multi-select mark: an accent disc with a check when on, an empty ring when off. */
@Composable
private fun CheckMark(checked: Boolean) {
    if (checked) {
        Box(
            modifier = Modifier
                .size(IconSize.Medium)
                .clip(CircleShape)
                .background(Glisse.colors.fill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Solar.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(IconSize.Small),
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(IconSize.Medium)
                .border(1.5.dp, LocalContentColor.current.copy(alpha = 0.3f), CircleShape),
        )
    }
}
