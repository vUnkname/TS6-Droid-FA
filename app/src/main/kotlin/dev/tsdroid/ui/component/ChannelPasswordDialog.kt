package dev.tsdroid.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.tsdroid.han.R
import dev.tsdroid.ui.icon.Solar

/**
 * Asks for the password of a protected channel.
 *
 * TS3 refuses a move into a password-protected channel without one, and the
 * desktop client prompts for it; without this the tap on such a channel only
 * produced a server error. The password is never stored: it is handed to the one
 * move it belongs to, exactly like the desktop client does unless the user asked
 * it to be remembered.
 */
@Composable
fun ChannelPasswordDialog(
    channelName: String,
    wallpaper: ImageBitmap? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.channel_password_title, channelName),
        wallpaper = wallpaper,
        body = {
            // A channel password is a shared secret typed once: the field masks it, and the
            // reveal toggle the glass field carries is there only for a mistyped attempt.
            GlassTextField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(R.string.channel_password_label),
                leadingIcon = Solar.Lock,
                password = true,
                imeAction = ImeAction.Done,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        },
        dismissButton = {
            GlassDialogButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
            )
        },
        confirmButton = {
            GlassDialogButton(
                text = stringResource(R.string.channel_join),
                onClick = { onConfirm(password) },
                primary = true,
                enabled = password.isNotEmpty(),
            )
        },
    )
}
