package dev.tsdroid.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.tsdroid.ui.component.AnimeBackground
import dev.tsdroid.ui.component.BadgeColors
import dev.tsdroid.ui.component.CompactTopBar
import dev.tsdroid.ui.component.GlassButton
import dev.tsdroid.ui.component.GlassButtonVariant
import dev.tsdroid.ui.component.GlassControlSize
import dev.tsdroid.ui.component.GlassRow
import dev.tsdroid.ui.component.GlassSection
import dev.tsdroid.ui.component.GlassSectionBlock
import dev.tsdroid.ui.component.GlassSegmentedControl
import dev.tsdroid.ui.component.GlassSlider
import dev.tsdroid.ui.component.GlassSwitchRow
import dev.tsdroid.ui.component.GlassTextField
import dev.tsdroid.ui.component.GlassValueLabel
import dev.tsdroid.ui.component.LiquidGlassNavBar
import dev.tsdroid.ui.component.LiquidGlassNavItem
import dev.tsdroid.ui.component.rememberGlassBackdrop
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.ui.theme.TsDroidTheme

/** Every preview sits on the built-in wallpaper, as the app does: glass needs something behind it. */
@Composable
private fun PreviewStage(content: @Composable BoxScope.() -> Unit) {
    TsDroidTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimeBackground(enabled = false)
            content()
        }
    }
}

@Preview(name = "Chat Panel", showBackground = true, widthDp = 360, heightDp = 600)
@Composable
private fun PreviewChatPanel() {
    PreviewStage {
        val g = Glisse.colors
        Column(modifier = Modifier.fillMaxSize()) {
            CompactTopBar(
                title = "Channel",
                actions = { GlassButton(onClick = {}, icon = Solar.Close, contentDescription = "Close") },
            )

            GlassSegmentedControl(
                options = listOf("Channel", "Private Message"),
                selectedIndex = 0,
                onSelect = {},
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(12.dp))

            val messages = listOf(
                "Hello! Welcome to the channel." to true,
                "Hello everyone, this is a test message." to false,
                "The frosted glass effect looks good." to true,
                "The background image is also visible." to false,
            )
            messages.forEach { (text, isMe) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isMe) Color.White else g.foreground,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isMe) g.fill else g.field)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            GlassTextField(
                value = "",
                onValueChange = {},
                placeholder = "Channel messages...",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        }
    }
}

@Preview(name = "Settings Dialog", showBackground = true, widthDp = 360, heightDp = 520)
@Composable
private fun PreviewSettingsDialog() {
    PreviewStage {
        val backdrop = rememberGlassBackdrop(false)
        Column(modifier = Modifier.fillMaxSize()) {
            CompactTopBar(title = "Set up", large = true)
            Spacer(Modifier.height(8.dp))
            GlassSection(title = "Audio", wallpaper = backdrop, modifier = Modifier.padding(horizontal = 16.dp)) {
                GlassSectionBlock {
                    GlassValueLabel(label = "Audio Gain", value = "×1.5", icon = Solar.Speaker)
                    Spacer(Modifier.height(10.dp))
                    GlassSlider(value = 1.5f, onValueChange = {}, valueRange = 1.0f..8.0f, steps = 13)
                }
            }
            Spacer(Modifier.height(20.dp))
            GlassSection(title = "General", wallpaper = backdrop, modifier = Modifier.padding(horizontal = 16.dp)) {
                listOf(
                    Triple("Video link thumbnails", false, Solar.GalleryWide),
                    Triple("Auto-load images", true, Solar.Gallery),
                    Triple("Enable floating window", false, Solar.Window),
                    Triple("Change background image", true, Solar.Palette),
                    Triple("Microphone noise suppression", true, Solar.Mic),
                ).forEach { (label, checked, icon) ->
                    GlassSwitchRow(title = label, checked = checked, onCheckedChange = {}, icon = icon)
                }
            }
        }
    }
}

@Preview(name = "Bottom Navigation", showBackground = true, widthDp = 360, heightDp = 100)
@Composable
private fun PreviewBottomNav() {
    PreviewStage {
        LiquidGlassNavBar(
            items = listOf(
                LiquidGlassNavItem(icon = Solar.Home, label = "Home", selectedIcon = Solar.HomeBold),
                LiquidGlassNavItem(icon = Solar.Settings, label = "Settings", selectedIcon = Solar.SettingsBold),
            ),
            selectedIndex = 0,
            onSelect = {},
            wallpaper = rememberGlassBackdrop(false),
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Preview(name = "Bookmark Card", showBackground = true, widthDp = 360, heightDp = 120)
@Composable
private fun PreviewBookmarkCard() {
    PreviewStage {
        GlassSection(
            modifier = Modifier.padding(16.dp),
            wallpaper = rememberGlassBackdrop(false),
        ) {
            GlassRow(
                title = "yuaxi.cn",
                subtitle = "yuaxi.cn:9987",
                icon = Solar.Star,
                iconColor = BadgeColors.Orange,
                trailing = {
                    GlassButton(
                        onClick = {},
                        text = "Connect",
                        variant = GlassButtonVariant.Filled,
                        size = GlassControlSize.Small,
                    )
                },
            )
        }
    }
}
