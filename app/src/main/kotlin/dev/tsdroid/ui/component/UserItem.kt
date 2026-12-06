package dev.tsdroid.ui.component

import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tsdroid.han.R
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tslib.User
import kotlin.math.absoluteValue

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UserItem(
    user: User,
    avatar: ImageBitmap? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null,
    onToggleWhisper: (() -> Unit)? = null,
    isLocallyMuted: Boolean = false,
    /** This member is on the whisper (密聊) target list. */
    isWhisperTarget: Boolean = false,
    /** This member's current talk burst arrived as a whisper packet. */
    isWhisperTalking: Boolean = false,
    /** The local microphone is on a whisper target set right now. */
    isWhisperModeActive: Boolean = false,
    isSelf: Boolean = false,
) {
    val g = Glisse.colors
    val content = LocalContentColor.current
    // Everything the ring and the avatar badges say by colour, spoken too (Apple: convey information
    // with more than colour alone).
    val whispering = isWhisperTalking || (isSelf && isWhisperModeActive)
    val stateParts = buildList {
        if (user.isTalking) add(stringResource(if (whispering) R.string.status_whispering else R.string.status_talking))
        if (user.isRecording) add(stringResource(R.string.status_recording))
        if (user.isInputMuted || !user.hasInputHardware) add(stringResource(R.string.status_mic_muted))
        if (user.isOutputMuted) add(stringResource(R.string.status_output_muted))
    }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    // Named, so TalkBack lists both actions by what they do.
                    onClickLabel = if (onClick != null) stringResource(R.string.a11y_private_message) else null,
                    onLongClickLabel = if (onLongClick != null) stringResource(R.string.a11y_member_options) else null,
                    onClick = { onClick?.invoke() },
                    onLongClick = { onLongClick?.invoke() },
                )
                .semantics { if (stateParts.isNotEmpty()) stateDescription = stateParts.joinToString(", ") }
                .heightIn(min = 44.dp)
                .padding(start = 0.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarWithRing(
                avatar = avatar,
                nickname = user.nickname,
                isTalking = user.isTalking,
                // Own row: the server never echoes our talk status back, so the
                // ring runs on local VAD — mark it in the whisper colour while密聊 is on, which
                // is exactly when the microphone is going somewhere else.
                isWhisperTalking = isWhisperTalking || (isSelf && isWhisperModeActive),
                isRecording = user.isRecording,
                isInputMuted = user.isInputMuted || !user.hasInputHardware,
                isOutputMuted = user.isOutputMuted,
            )

            Spacer(Modifier.width(10.dp))

            Text(
                text = user.nickname,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (user.isTalking) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                color = if (user.isAway) content.copy(alpha = 0.72f) else content,
            )

            // Detail status icons at the end of the row, all in the small icon size.
            if (user.isRecording) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Solar.Record,
                    contentDescription = stringResource(R.string.status_recording),
                    modifier = Modifier.size(IconSize.Small),
                    tint = g.destructive,
                )
            }
            if (user.isAway) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Solar.MoonBold,
                    contentDescription = stringResource(R.string.status_away),
                    modifier = Modifier.size(IconSize.Small),
                    tint = g.warning,
                )
            }

            // Inline whisper toggle. Whispering to yourself is meaningless, so
            // the own row never shows it.
            if (onToggleWhisper != null && !isSelf) {
                GlassButton(
                    onClick = onToggleWhisper,
                    icon = if (isWhisperTarget) Solar.WhisperBold else Solar.Whisper,
                    contentDescription = stringResource(
                        if (isWhisperTarget) R.string.whisper_remove_target else R.string.whisper_add_target,
                    ),
                    variant = GlassButtonVariant.Plain,
                    tint = if (isWhisperTarget) g.whisper else content.copy(alpha = 0.6f),
                )
            }

            // Inline mute toggle button instead of long press menu
            if (onToggleMute != null && !isSelf) {
                GlassButton(
                    onClick = onToggleMute,
                    icon = if (isLocallyMuted) Solar.SpeakerOffBold else Solar.SpeakerOff,
                    contentDescription = stringResource(if (isLocallyMuted) R.string.unmute_user else R.string.mute_user),
                    variant = GlassButtonVariant.Plain,
                    tint = if (isLocallyMuted) g.warning else content.copy(alpha = 0.6f),
                )
            } else if (isLocallyMuted) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Solar.SpeakerOffBold,
                    contentDescription = stringResource(R.string.user_muted),
                    modifier = Modifier.size(IconSize.Small),
                    tint = g.warning,
                )
                Spacer(Modifier.width(10.dp))
            }
        }
    }
}

/**
 * Letter-avatar backgrounds: Apple's system hues, one picked per nickname, so a member keeps the
 * same colour on the row and in the member panel.
 */
internal val defaultAvatarColors = listOf(
    BadgeColors.Indigo,
    BadgeColors.Teal,
    BadgeColors.Red,
    BadgeColors.Purple,
    BadgeColors.Blue,
    BadgeColors.Orange,
    BadgeColors.Green,
    BadgeColors.Pink,
)

@Composable
private fun AvatarWithRing(
    avatar: ImageBitmap?,
    nickname: String,
    isTalking: Boolean,
    isRecording: Boolean,
    isInputMuted: Boolean = false,
    isOutputMuted: Boolean = false,
    isWhisperTalking: Boolean = false,
) {
    val g = Glisse.colors
    val ringActive = isTalking || isRecording
    // The whisper colour marks a whisper talker, matching the floating bubble's ring, so a
    // private voice is never read as plain channel talk.
    val ringColor = when {
        isRecording -> g.destructive
        isTalking && isWhisperTalking -> g.whisper
        isTalking -> g.positive
        else -> Color.Transparent
    }
    // A whisper ring is dashed as well as purple, so it still reads as different without colour.
    val dashedRing = isTalking && isWhisperTalking && !isRecording

    // The ring sits just outside the picture with a hairline gap, the way iOS rings an avatar,
    // instead of being painted over the face.
    Box(
        modifier = Modifier
            .size(36.dp)
            .then(
                when {
                    !ringActive -> Modifier
                    dashedRing -> Modifier.drawBehind {
                        val stroke = 2.dp.toPx()
                        drawCircle(
                            color = ringColor,
                            radius = size.minDimension / 2f - stroke / 2f,
                            style = Stroke(
                                width = stroke,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                            ),
                        )
                    }
                    else -> Modifier.border(2.dp, ringColor, CircleShape)
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (avatar != null) {
            Image(
                bitmap = avatar,
                contentDescription = null,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            val bgColor = defaultAvatarColors[
                nickname.hashCode().absoluteValue % defaultAvatarColors.size
            ]
            val letter = nickname.firstOrNull()?.uppercase() ?: "?"
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(bgColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter,
                    color = BadgeColors.glyphOn(bgColor),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        // Hardware state badges: a solid disc with a white glyph at the avatar's lower corners.
        if (isInputMuted) {
            AvatarBadge(
                icon = Solar.MicOffBold,
                color = g.destructive,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 5.dp, y = 4.dp),
            )
        }
        if (isOutputMuted) {
            AvatarBadge(
                icon = Solar.SpeakerOffBold,
                color = g.warning,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-5).dp, y = 4.dp),
            )
        }
    }
}

/** An 18dp status disc on an avatar; the glyph is inset inside the small icon size. */
@Composable
private fun AvatarBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, modifier: Modifier = Modifier) {
    Icon(
        icon,
        contentDescription = null,
        tint = BadgeColors.glyphOn(color),
        modifier = modifier
            .size(IconSize.Small)
            .background(color, CircleShape)
            .padding(3.dp),
    )
}
