package dev.tsdroid.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import dev.tsdroid.data.NicknameRules
import dev.tsdroid.han.R
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse

/**
 * Renames the local client for the current session.
 *
 * This is the desktop client's "Self > Change nickname": the server keeps the new
 * name until the connection ends, and the identity file is not touched, so a
 * reconnect comes back with the nickname the session started with. The input is
 * checked against the same rules as the connect form rather than sending a name
 * the server would only reject.
 */
@Composable
fun NicknameDialog(
    currentNickname: String,
    wallpaper: ImageBitmap? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(currentNickname) }
    val normalized = NicknameRules.normalize(text)
    val tooShort = normalized.isNotEmpty() && normalized.length < NicknameRules.MIN_LENGTH
    val valid = NicknameRules.isValid(normalized)

    GlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.self_change_nickname),
        wallpaper = wallpaper,
        body = {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                GlassTextField(
                    value = text,
                    // Cap the length here instead of letting the server truncate a
                    // name the user cannot see past the edge of the field.
                    onValueChange = { text = it.take(NicknameRules.MAX_LENGTH) },
                    label = stringResource(R.string.nickname),
                    leadingIcon = Solar.User,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.fillMaxWidth(),
                )
                // The footnote under the field doubles as the error line: the glass field has no
                // error state of its own, so a too-short name turns this text red instead.
                Text(
                    text = if (tooShort) {
                        stringResource(R.string.error_nickname_too_short)
                    } else {
                        stringResource(R.string.nickname_temporary_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (tooShort) Glisse.colors.destructive
                    else LocalContentColor.current.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
                )
            }
        },
        dismissButton = {
            GlassDialogButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
            )
        },
        confirmButton = {
            GlassDialogButton(
                text = stringResource(R.string.save),
                onClick = {
                    onConfirm(normalized)
                    onDismiss()
                },
                primary = true,
                enabled = valid,
            )
        },
    )
}
