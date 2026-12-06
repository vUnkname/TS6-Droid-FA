package dev.tsdroid.ui.component

import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.tsdroid.data.AwayStatus
import dev.tsdroid.han.R
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse

/** Longest away message the sheet accepts; nobody reads a novel next to a name. */
const val AWAY_MESSAGE_MAX_LENGTH = 100

/** Colour of one status: green online, amber away, red do-not-disturb — the palette's own. */
@Composable
fun awayStatusColor(status: AwayStatus): Color = when (status) {
    AwayStatus.ONLINE -> Glisse.colors.positive
    AwayStatus.AWAY -> Glisse.colors.warning
    AwayStatus.DND -> Glisse.colors.destructive
}

/**
 * 状态 sheet — the desktop client's status menu.
 *
 * Online / away / do-not-disturb are the three states TeamSpeak can actually
 * express (`client_away` plus an away message); the hint and the do-not-disturb
 * row spell out the one local extra, namely that DND closes the microphone.
 */
@Composable
fun AwayStatusSheet(
    status: AwayStatus,
    message: String,
    onSelect: (AwayStatus) -> Unit,
    onMessageChange: (String) -> Unit,
    onDismiss: () -> Unit,
    wallpaper: ImageBitmap? = null,
) {
    GlassBottomSheet(onDismissRequest = onDismiss, wallpaper = wallpaper) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (status == AwayStatus.DND) Solar.MinusCircleBold else Solar.MoonBold,
                contentDescription = null,
                modifier = Modifier.size(IconSize.Medium),
                tint = awayStatusColor(status),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.away_status_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            GlassSheetCloseButton(onClick = onDismiss)
        }

        Text(
            text = stringResource(R.string.away_status_hint),
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.72f),
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp),
        )

        Spacer(Modifier.height(16.dp))

        // Separators start at the text, past the colour dot.
        SheetInsetGroup(separatorInset = 38.dp) {
            AwayStatus.values().forEach { entry ->
                StatusRow(entry = entry, selected = entry == status, onClick = { onSelect(entry) })
            }
        }

        if (status != AwayStatus.ONLINE) {
            Spacer(Modifier.height(16.dp))
            // Draft state: `clientupdate` goes out once per edit, not per key.
            var draft by remember(status, message) { mutableStateOf(message) }
            GlassTextField(
                value = draft,
                onValueChange = { draft = it.take(AWAY_MESSAGE_MAX_LENGTH) },
                label = stringResource(R.string.away_message_label),
                placeholder = status.defaultMessage.orEmpty(),
                imeAction = ImeAction.Done,
                modifier = Modifier.fillMaxWidth(),
                trailing = {
                    GlassButton(
                        onClick = {
                            onMessageChange(draft)
                            onDismiss()
                        },
                        text = stringResource(R.string.away_message_save),
                        variant = GlassButtonVariant.Plain,
                        size = GlassControlSize.Small,
                    )
                },
            )
        }
    }
}

@Composable
private fun StatusRow(entry: AwayStatus, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(awayStatusColor(entry), CircleShape),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(entry.titleRes()),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            Text(
                text = stringResource(entry.descriptionRes()),
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        // iOS marks the chosen option of a list with a check, not a radio button.
        Box(modifier = Modifier.padding(start = 10.dp).size(IconSize.Medium)) {
            if (selected) {
                Icon(
                    imageVector = Solar.Check,
                    contentDescription = null,
                    tint = Glisse.colors.fill,
                    modifier = Modifier.size(IconSize.Medium),
                )
            }
        }
    }
}

private fun AwayStatus.titleRes(): Int = when (this) {
    AwayStatus.ONLINE -> R.string.away_status_online
    AwayStatus.AWAY -> R.string.away_status_away
    AwayStatus.DND -> R.string.away_status_dnd
}

private fun AwayStatus.descriptionRes(): Int = when (this) {
    AwayStatus.ONLINE -> R.string.away_status_online_desc
    AwayStatus.AWAY -> R.string.away_status_away_desc
    AwayStatus.DND -> R.string.away_status_dnd_desc
}
