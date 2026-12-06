package dev.tsdroid.ui.component

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse

/** Height of [CompactTopBar] below the status bar. */
private val DefaultTopBarHeight = 52.dp

/**
 * The app's top bar, Liquid Glass style: no bar at all, just the title over the content, with round
 * glass buttons at the ends.
 *
 * [large] gives the tab title Apple's large-title treatment (bold, left-aligned, 32sp); otherwise the
 * title is a 17sp headline beside the navigation button. The status-bar inset is kept — the app is
 * edge-to-edge — but nothing is painted behind it, so the wallpaper runs to the top edge.
 */
@Composable
fun CompactTopBar(
    title: String,
    modifier: Modifier = Modifier,
    height: Dp = DefaultTopBarHeight,
    large: Boolean = false,
    /** Overridable for bars that sit on glass and take their colour from what is behind them. */
    titleColor: Color = Glisse.colors.foreground,
    iconColor: Color = Glisse.colors.foreground,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    CompositionLocalProvider(LocalContentColor provides iconColor) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                // A minimum, not a fixed height: at large system text sizes (and with Persian's taller
                // lines) the title and subtitle push the bar taller instead of being cut off.
                .heightIn(min = if (large) height + 8.dp else height)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            navigationIcon?.invoke()
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (navigationIcon == null) 8.dp else 2.dp),
            ) {
                val titleStyle = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium
                Text(
                    text = title,
                    // The large title's tight tracking is for Latin letters. Arabic-script letters are
                    // joined, so the text is drawn wider than it was measured and a short Persian
                    // title such as the settings tab's lost its last letter to the ellipsis.
                    style = if (title.any { it in '\u0600'..'\u06FF' }) titleStyle.copy(letterSpacing = 0.sp) else titleStyle,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = titleColor.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
    }
}

/** The round glass back button every pushed screen starts its top bar with. */
@Composable
fun GlassBackButton(onClick: () -> Unit, contentDescription: String? = null) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    GlassButton(
        onClick = onClick,
        icon = if (rtl) Solar.Forward else Solar.Back,
        contentDescription = contentDescription,
        size = GlassControlSize.Medium,
    )
}
