package dev.tsdroid.ui.screen

import androidx.compose.foundation.selection.selectable
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mikepenz.markdown.m3.Markdown
import dev.tsdroid.bridge.IdentityFileStore
import dev.tsdroid.bridge.MicMode
import dev.tsdroid.bridge.VadGate
import dev.tsdroid.data.SettingsStore
import dev.tsdroid.MainActivity
import dev.tsdroid.TsDroidApp
import dev.tsdroid.han.R
import dev.tsdroid.ui.component.BadgeColors
import dev.tsdroid.ui.component.GlassDialog
import dev.tsdroid.ui.component.GlassDialogButton
import dev.tsdroid.ui.component.GlassIconBadge
import dev.tsdroid.ui.component.GlassProgress
import dev.tsdroid.ui.component.GlassRow
import dev.tsdroid.ui.component.GlassSection
import dev.tsdroid.ui.component.GlassSectionBlock
import dev.tsdroid.ui.component.GlassSlider
import dev.tsdroid.ui.component.GlassSpinner
import dev.tsdroid.ui.component.GlassSwitchRow
import dev.tsdroid.ui.component.GlassValueLabel
import dev.tsdroid.ui.component.SettingsCacheSizeHelper
import dev.tsdroid.ui.component.WallpaperCacheManager
import dev.tsdroid.ui.component.WallpaperExporter
import dev.tsdroid.ui.component.rememberGlassBackdrop
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * The settings tab, laid out like iOS Settings: grouped glass sections with a tinted icon badge on
 * every row, a section title above and, where a setting needs explaining, a footer below — instead
 * of long subtitles squeezed into the rows.
 */
@Composable
fun SettingsPage(
    onNavigateToAbout: () -> Unit,
    autoReconnect: Boolean,
    onAutoReconnectChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { SettingsStore(context) }
    val showLinkThumbnails by settingsStore.showLinkThumbnails.collectAsStateWithLifecycle(initialValue = false)
    val autoLoadImages by settingsStore.autoLoadImages.collectAsStateWithLifecycle(initialValue = false)
    // Default matches the store default (enabled) so the switch does not
    // flash off→on on first composition.
    val enableFloatingWindow by settingsStore.enableFloatingWindow.collectAsStateWithLifecycle(initialValue = true)
    // Stays false: v2.1.5 turned the anime background off by default.
    val animeBackground by settingsStore.animeBackground.collectAsStateWithLifecycle(initialValue = false)
    val reduceTransparency by settingsStore.reduceTransparency.collectAsStateWithLifecycle(initialValue = false)
    val noiseSuppression by settingsStore.noiseSuppression.collectAsStateWithLifecycle(initialValue = true)
    val audioGain by settingsStore.audioGain.collectAsStateWithLifecycle(initialValue = 1.0f)
    val micGain by settingsStore.micGain.collectAsStateWithLifecycle(initialValue = 1.0f)
    val micMode by settingsStore.micMode.collectAsStateWithLifecycle(initialValue = MicMode.PTT)
    val vadThreshold by settingsStore.vadThresholdDb.collectAsStateWithLifecycle(initialValue = VadGate.DEFAULT_THRESHOLD_DB)
    val backdrop = rememberGlassBackdrop(animeBackground)

    val languageOptions = listOf(
        "zh" to stringResource(R.string.language_simplified_chinese),
        "en" to stringResource(R.string.language_english),
        "fa" to stringResource(R.string.language_persian),
        "fr" to stringResource(R.string.language_french),
    )
    val selectedLanguageTag by settingsStore.language.collectAsStateWithLifecycle(initialValue = "en")
    val selectedLanguageLabel = languageOptions.firstOrNull { it.first == selectedLanguageTag }?.second
        ?: stringResource(R.string.language_english)
    var languageMenuExpanded by remember { mutableStateOf(false) }
    var pendingLanguageTag by remember { mutableStateOf<String?>(null) }
    var showLogViewer by remember { mutableStateOf(false) }
    val activity = context as? Activity

    pendingLanguageTag?.let { languageTag ->
        val label = languageOptions.firstOrNull { it.first == languageTag }?.second ?: languageTag
        GlassDialog(
            onDismissRequest = { pendingLanguageTag = null },
            title = stringResource(R.string.language_change_title),
            wallpaper = backdrop,
            body = { DialogMessage(stringResource(R.string.language_change_message, label)) },
            dismissButton = {
                GlassDialogButton(text = stringResource(R.string.cancel), onClick = { pendingLanguageTag = null })
            },
            confirmButton = {
                GlassDialogButton(
                    text = stringResource(R.string.restart),
                    primary = true,
                    onClick = {
                        scope.launch {
                            settingsStore.setLanguage(languageTag)
                            TsDroidApp.rememberLanguage(languageTag)
                            // A fresh activity rather than recreate(): a recreated activity came
                            // back without its edge-to-edge window, with black bands behind the
                            // status and navigation bars. A plain launch intent also keeps a
                            // ts3server:// link the app was opened with from connecting again.
                            activity?.let {
                                it.startActivity(
                                    Intent(it, MainActivity::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                                )
                                it.overridePendingTransition(0, 0)
                            }
                        }
                        pendingLanguageTag = null
                    },
                )
            },
        )
    }

    if (showLogViewer) {
        LogViewerDialog(onDismiss = { showLogViewer = false })
    }

    // ── Identity export / import ──
    val identityStore = remember { IdentityFileStore(context) }
    var identityUid by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        identityUid = withContext(Dispatchers.IO) { identityStore.readUniqueId() }
    }
    val exportIdentityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            identityStore.exportTo(out)
                        } ?: false
                    } catch (_: Exception) {
                        false
                    }
                }
                Toast.makeText(
                    context,
                    if (ok) R.string.identity_export_success else R.string.identity_export_failed,
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }
    val importIdentityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            identityStore.importFrom(input)
                        } ?: false
                    } catch (_: Exception) {
                        false
                    }
                }
                if (ok) {
                    identityUid = withContext(Dispatchers.IO) { identityStore.readUniqueId() }
                    Toast.makeText(context, R.string.identity_import_success, Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, R.string.identity_import_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // The floating tab bar covers the bottom of the page: the last section has to be able to scroll
    // clear of it, which the old page could not (its version line stayed hidden under the bar).
    val bottomClearance = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 104.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // ── Appearance ──
        GlassSection(title = stringResource(R.string.section_appearance), wallpaper = backdrop) {
            GlassSwitchRow(
                title = stringResource(R.string.enable_floating_window),
                icon = Solar.Window,
                iconColor = BadgeColors.Indigo,
                checked = enableFloatingWindow,
                onCheckedChange = { enabled ->
                    scope.launch { settingsStore.setEnableFloatingWindow(enabled) }
                    if (enabled && !canDrawOverlays(context)) {
                        // The window cannot appear without this, and only the system settings can
                        // grant it — so say why, and open that page.
                        Toast.makeText(
                            context,
                            context.getString(R.string.overlay_permission_needed),
                            Toast.LENGTH_LONG,
                        ).show()
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }
                },
            )
            GlassSwitchRow(
                title = stringResource(R.string.anime_background),
                icon = Solar.Palette,
                iconColor = BadgeColors.Pink,
                checked = animeBackground,
                onCheckedChange = { scope.launch { settingsStore.setAnimeBackground(it) } },
            )
            GlassSwitchRow(
                title = stringResource(R.string.reduce_transparency),
                subtitle = stringResource(R.string.reduce_transparency_desc),
                icon = Solar.Layers,
                iconColor = BadgeColors.Blue,
                checked = reduceTransparency,
                onCheckedChange = { scope.launch { settingsStore.setReduceTransparency(it) } },
            )
        }

        // Wallpaper options only mean something while the wallpaper is on: their own group.
        if (animeBackground) {
            GlassSection(wallpaper = backdrop) {
                CustomBackgroundRows(context, backdrop)
                WallpaperCacheRows(context, backdrop)
            }
        }

        // ── Audio ──
        GlassSection(title = stringResource(R.string.section_audio), wallpaper = backdrop) {
            // Speaker gain (0% = muted).
            GlassSectionBlock {
                var gainValue by remember(audioGain) { mutableFloatStateOf(audioGain) }
                GlassValueLabel(
                    label = stringResource(R.string.audio_gain),
                    value = stringResource(R.string.gain_percent, (gainValue * 100).roundToInt()),
                    icon = Solar.Speaker,
                    iconColor = BadgeColors.Blue,
                )
                Spacer(Modifier.height(12.dp))
                GlassSlider(
                    value = gainValue,
                    onValueChange = { gainValue = it },
                    onValueChangeFinished = { scope.launch { settingsStore.setAudioGain(gainValue) } },
                    valueRange = 0.0f..8.0f,
                    steps = 31,
                    label = stringResource(R.string.audio_gain),
                    valueText = stringResource(R.string.gain_percent, (gainValue * 100).roundToInt()),
                )
            }
            // Microphone gain (0% = mic off; above 100% a soft limiter prevents clipping).
            GlassSectionBlock {
                var micGainValue by remember(micGain) { mutableFloatStateOf(micGain) }
                GlassValueLabel(
                    label = stringResource(R.string.mic_gain),
                    value = stringResource(R.string.gain_percent, (micGainValue * 100).roundToInt()),
                    icon = Solar.Mic,
                    iconColor = BadgeColors.Orange,
                )
                Spacer(Modifier.height(12.dp))
                GlassSlider(
                    value = micGainValue,
                    onValueChange = { micGainValue = it },
                    onValueChangeFinished = { scope.launch { settingsStore.setMicGain(micGainValue) } },
                    valueRange = 0.0f..4.0f,
                    steps = 15,
                    label = stringResource(R.string.mic_gain),
                    valueText = stringResource(R.string.gain_percent, (micGainValue * 100).roundToInt()),
                )
            }
            GlassSwitchRow(
                title = stringResource(R.string.noise_suppression),
                icon = Solar.Soundwave,
                iconColor = BadgeColors.Teal,
                checked = noiseSuppression,
                onCheckedChange = { scope.launch { settingsStore.setNoiseSuppression(it) } },
            )
        }

        // ── Microphone mode ──
        // Three check rows instead of the old chip strip: the labels are long in French and Persian,
        // and the chips ran off the edge of the card.
        GlassSection(
            title = stringResource(R.string.mic_mode),
            footer = if (micMode == MicMode.VAD) stringResource(R.string.vad_threshold_hint) else null,
            wallpaper = backdrop,
        ) {
            OptionRow(
                label = stringResource(R.string.push_to_talk),
                icon = Solar.HandShake,
                iconColor = BadgeColors.Green,
                selected = micMode == MicMode.PTT,
                onClick = { scope.launch { settingsStore.setMicMode(MicMode.PTT) } },
            )
            OptionRow(
                label = stringResource(R.string.mic_mode_vad),
                icon = Solar.Soundwave,
                iconColor = BadgeColors.Purple,
                selected = micMode == MicMode.VAD,
                onClick = { scope.launch { settingsStore.setMicMode(MicMode.VAD) } },
            )
            OptionRow(
                label = stringResource(R.string.mic_mode_open),
                icon = Solar.MicBold,
                iconColor = BadgeColors.Orange,
                selected = micMode == MicMode.OPEN,
                onClick = { scope.launch { settingsStore.setMicMode(MicMode.OPEN) } },
            )
            if (micMode == MicMode.VAD) {
                GlassSectionBlock {
                    var thresholdValue by remember(vadThreshold) { mutableFloatStateOf(vadThreshold) }
                    Text(
                        text = stringResource(R.string.vad_threshold, thresholdValue.roundToInt()),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassSlider(
                        value = thresholdValue,
                        onValueChange = { thresholdValue = it },
                        onValueChangeFinished = {
                            scope.launch { settingsStore.setVadThresholdDb(thresholdValue) }
                        },
                        valueRange = -70f..-15f,
                        steps = 54,
                        label = stringResource(R.string.vad_threshold, thresholdValue.roundToInt()),
                        valueText = "${thresholdValue.roundToInt()} dB",
                    )
                }
            }
        }

        // ── Identity ──
        GlassSection(
            title = stringResource(R.string.identity_section),
            footer = stringResource(R.string.identity_warning),
            wallpaper = backdrop,
        ) {
            GlassRow(
                title = identityUid?.let { stringResource(R.string.identity_uid, it) }
                    ?: stringResource(R.string.identity_uid_none),
                icon = Solar.Key,
                iconColor = BadgeColors.Yellow,
            )
            GlassRow(
                title = stringResource(R.string.identity_export),
                icon = Solar.Export,
                iconColor = BadgeColors.Blue,
                // Nothing to export before the first connection has generated an identity.
                modifier = Modifier.alpha(if (identityUid != null) 1f else 0.4f),
                onClick = if (identityUid != null) {
                    { exportIdentityLauncher.launch("ts6droid_identity.ini") }
                } else {
                    null
                },
            )
            GlassRow(
                title = stringResource(R.string.identity_import),
                icon = Solar.Import,
                iconColor = BadgeColors.Green,
                onClick = { importIdentityLauncher.launch(arrayOf("*/*")) },
            )
        }

        // ── Chat ──
        GlassSection(title = stringResource(R.string.section_chat), wallpaper = backdrop) {
            GlassSwitchRow(
                title = stringResource(R.string.auto_reconnect),
                icon = Solar.Refresh,
                iconColor = BadgeColors.Green,
                checked = autoReconnect,
                onCheckedChange = onAutoReconnectChange,
            )
            GlassSwitchRow(
                title = stringResource(R.string.show_link_thumbnails),
                icon = Solar.Link,
                iconColor = BadgeColors.Blue,
                checked = showLinkThumbnails,
                onCheckedChange = { scope.launch { settingsStore.setShowLinkThumbnails(it) } },
            )
            GlassSwitchRow(
                title = stringResource(R.string.auto_load_images),
                icon = Solar.Gallery,
                iconColor = BadgeColors.Purple,
                checked = autoLoadImages,
                onCheckedChange = { scope.launch { settingsStore.setAutoLoadImages(it) } },
            )
        }

        // ── More ──
        GlassSection(title = stringResource(R.string.section_more), wallpaper = backdrop) {
            // Language: the choices unfold in place instead of a DropdownMenu — a dropdown is a window
            // of its own, with no wallpaper behind it to frost.
            val chevronTurn by animateFloatAsState(if (languageMenuExpanded) 180f else 0f, label = "languageChevron")
            GlassRow(
                title = stringResource(R.string.language_change_title),
                icon = Solar.Global,
                iconColor = BadgeColors.Blue,
                value = selectedLanguageLabel,
                onClick = { languageMenuExpanded = !languageMenuExpanded },
                trailing = {
                    Icon(
                        imageVector = Solar.ChevronDown,
                        contentDescription = null,
                        tint = LocalContentColor.current.copy(alpha = 0.55f),
                        modifier = Modifier
                            .size(IconSize.Small)
                            .rotate(chevronTurn),
                    )
                },
            )
            if (languageMenuExpanded) {
                languageOptions.forEach { (tag, label) ->
                    OptionRow(
                        label = label,
                        selected = tag == selectedLanguageTag,
                        onClick = {
                            languageMenuExpanded = false
                            if (tag != selectedLanguageTag) pendingLanguageTag = tag
                        },
                    )
                }
            }
            UpdateCheckRow(context, backdrop)
            GlassRow(
                title = stringResource(R.string.about_software),
                icon = Solar.Info,
                iconColor = BadgeColors.Gray,
                onClick = onNavigateToAbout,
            )
        }

        // Background running: battery-optimisation exemption, so recording and networking survive.
        GlassSection(footer = stringResource(R.string.battery_optimization_desc), wallpaper = backdrop) {
            BatteryOptimizationRow(context)
        }

        // App details (auto-start / background running switches on vendor ROMs).
        GlassSection(footer = stringResource(R.string.app_details_settings_desc), wallpaper = backdrop) {
            GlassRow(
                title = stringResource(R.string.app_details_settings),
                icon = Solar.Smartphone,
                iconColor = BadgeColors.Gray,
                onClick = { openAppDetailsSettings(context) },
            )
        }

        // Diagnostic log — reads this process's own logcat, so it also covers the native tslib output.
        GlassSection(footer = stringResource(R.string.diag_log_hint), wallpaper = backdrop) {
            GlassRow(
                title = stringResource(R.string.diag_log_title),
                icon = Solar.Bug,
                iconColor = BadgeColors.Red,
                onClick = { showLogViewer = true },
            )
        }

        val versionName = remember {
            try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
            } catch (_: Exception) {
                ""
            }
        }
        Text(
            text = "TS6 Droid v$versionName",
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ── Building blocks ──

/** The message line of a confirmation dialog. */
@Composable
private fun DialogMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalContentColor.current.copy(alpha = 0.72f),
        modifier = Modifier.padding(top = 8.dp),
    )
}

/**
 * One choice of a single-choice list (a language, a microphone mode): its label, and a check mark
 * in the accent colour on the chosen one. Without an [icon] the label is indented to line up with
 * the titles of the badge rows around it.
 */
@Composable
private fun OptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconColor: Color = Glisse.colors.fill,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // selectable, not clickable: TalkBack then says "selected" / "not selected" too.
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .defaultMinSize(minHeight = if (icon != null) 54.dp else 48.dp)
            .padding(start = if (icon != null) 14.dp else 58.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            GlassIconBadge(icon, iconColor)
            Spacer(Modifier.width(14.dp))
        }
        Text(
            text = label,
            style = if (icon != null) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            color = LocalContentColor.current.copy(alpha = if (selected || icon != null) 1f else 0.85f),
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Solar.Check,
                contentDescription = null,
                tint = Glisse.colors.fill,
                modifier = Modifier.size(IconSize.Small),
            )
        }
    }
}

// ── Background running (battery optimisation / app details) ──

/** Whether the app may draw over other apps, i.e. whether the floating window can appear at all. */
private fun canDrawOverlays(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val manager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return try {
        manager.isIgnoringBatteryOptimizations(context.packageName)
    } catch (_: Throwable) {
        false
    }
}

private fun requestIgnoreBatteryOptimizations(context: Context) {
    val direct = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = try {
        context.startActivity(direct)
        true
    } catch (_: Throwable) {
        false
    }
    if (!opened) {
        // Some ROMs refuse the direct dialog; fall back to the exemption list.
        try {
            context.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {
        }
    }
}

private fun openAppDetailsSettings(context: Context) {
    try {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Throwable) {
    }
}

@Composable
private fun BatteryOptimizationRow(context: Context) {
    var ignoring by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // Re-read the exemption state when the user comes back from the system page.
            if (event == Lifecycle.Event.ON_RESUME) {
                ignoring = isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The explanation is the section footer; the row shows only the current state, as a value.
    GlassRow(
        title = stringResource(R.string.battery_optimization),
        icon = Solar.Battery,
        iconColor = BadgeColors.Green,
        value = if (ignoring) stringResource(R.string.battery_optimization_allowed) else null,
        onClick = { requestIgnoreBatteryOptimizations(context) },
    )
}

// ── Custom background ──

@Composable
private fun CustomBackgroundRows(context: Context, wallpaper: ImageBitmap?) {
    val scope = rememberCoroutineScope()
    var showCropScreen by remember { mutableStateOf(false) }
    var cropBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var hasCustom by remember { mutableStateOf(dev.tsdroid.background.CustomBackgroundManager.hasCustomBackground(context)) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()
                if (bitmap != null) {
                    cropBitmap = bitmap
                    showCropScreen = true
                }
            } catch (_: Exception) {
                Toast.makeText(context, context.getString(R.string.custom_bg_load_error), Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showCropScreen && cropBitmap != null) {
        Dialog(
            onDismissRequest = {
                cropBitmap?.recycle()
                cropBitmap = null
                showCropScreen = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            dev.tsdroid.background.CropScreen(
                bitmap = cropBitmap!!,
                onConfirm = { left, top, right, bottom ->
                    val success = dev.tsdroid.background.CustomBackgroundManager.cropAndSave(context, cropBitmap!!, left, top, right, bottom)
                    if (success) {
                        hasCustom = true
                        // Decoding the freshly written file happens off the main thread, so the new
                        // background appears a frame later instead of stalling this one.
                        scope.launch {
                            dev.tsdroid.ui.component.AnimeWallpaperState.refreshCustomBackground(context)
                        }
                        Toast.makeText(context, context.getString(R.string.custom_bg_saved), Toast.LENGTH_SHORT).show()
                    }
                    cropBitmap?.recycle()
                    cropBitmap = null
                    showCropScreen = false
                },
                onDismiss = {
                    cropBitmap?.recycle()
                    cropBitmap = null
                    showCropScreen = false
                },
            )
        }
    }

    if (showDeleteConfirm) {
        GlassDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = stringResource(R.string.custom_bg_delete),
            wallpaper = wallpaper,
            body = { DialogMessage(stringResource(R.string.custom_bg_delete_confirm)) },
            dismissButton = {
                GlassDialogButton(text = stringResource(R.string.cancel), onClick = { showDeleteConfirm = false })
            },
            confirmButton = {
                GlassDialogButton(
                    text = stringResource(R.string.confirm),
                    primary = true,
                    destructive = true,
                    onClick = {
                        dev.tsdroid.background.CustomBackgroundManager.deleteBackground(context)
                        hasCustom = false
                        showDeleteConfirm = false
                        // Drops the deleted image from memory too: it is no longer on disk, so the
                        // state falls back to the online wallpaper instead of painting it until restart.
                        scope.launch {
                            dev.tsdroid.ui.component.AnimeWallpaperState.refreshCustomBackground(context)
                        }
                    },
                )
            },
        )
    }

    GlassRow(
        title = stringResource(R.string.custom_bg_upload),
        subtitle = stringResource(if (hasCustom) R.string.custom_bg_active else R.string.custom_bg_inactive),
        icon = Solar.Crop,
        iconColor = BadgeColors.Purple,
        onClick = { galleryLauncher.launch("image/*") },
    )
    if (hasCustom) {
        GlassRow(
            title = stringResource(R.string.custom_bg_delete),
            icon = Solar.Trash,
            destructive = true,
            showChevron = false,
            onClick = { showDeleteConfirm = true },
        )
    }
}

// ── Wallpaper cache ──

@Composable
private fun WallpaperCacheRows(context: Context, wallpaper: ImageBitmap?) {
    val cacheSizeMB = remember { mutableFloatStateOf(WallpaperCacheManager.getCacheSizeMB()) }
    val cacheCount = remember { mutableIntStateOf(WallpaperCacheManager.getCachedFilesCount()) }
    val maxSize = remember { mutableLongStateOf(SettingsCacheSizeHelper.getMaxCacheSize(context)) }
    var showCacheViewer by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        GlassDialog(
            onDismissRequest = { showClearConfirm = false },
            title = stringResource(R.string.wallpaper_clear_cache),
            wallpaper = wallpaper,
            body = { DialogMessage(stringResource(R.string.wallpaper_clear_cache_confirm)) },
            dismissButton = {
                GlassDialogButton(text = stringResource(R.string.cancel), onClick = { showClearConfirm = false })
            },
            confirmButton = {
                GlassDialogButton(
                    text = stringResource(R.string.confirm),
                    primary = true,
                    destructive = true,
                    onClick = {
                        WallpaperCacheManager.clearCache()
                        cacheSizeMB.floatValue = 0f
                        cacheCount.intValue = 0
                        showClearConfirm = false
                    },
                )
            },
        )
    }

    if (showCacheViewer) {
        val cachedFiles = remember { mutableStateListOf(*WallpaperCacheManager.getCachedFiles().toTypedArray()) }
        val scope = rememberCoroutineScope()

        // Exports report through a toast: the copy itself is silent, and a failure (no space left)
        // would otherwise look exactly like a tap that did nothing.
        fun export(files: List<File>) {
            if (files.isEmpty()) return
            scope.launch {
                val saved = WallpaperExporter.export(context, files)
                val message = if (saved > 0) {
                    context.getString(R.string.wallpaper_export_done, saved)
                } else {
                    context.getString(R.string.wallpaper_export_failed)
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }

        GlassDialog(
            onDismissRequest = { showCacheViewer = false },
            title = "${stringResource(R.string.wallpaper_view_cache)} (${cachedFiles.size})",
            wallpaper = wallpaper,
            body = {
                if (cachedFiles.isEmpty()) {
                    DialogMessage(stringResource(R.string.wallpaper_cache_empty))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        // A grid needs a bounded height inside the dialog's column.
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .heightIn(max = 360.dp),
                    ) {
                        items(cachedFiles.size, key = { cachedFiles[it].name }) { index ->
                            val file = cachedFiles[index]
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    // Tapping an image saves it to the gallery; deleting is the
                                    // explicit ✕, so a stray tap can no longer throw one away.
                                    .clickable { export(listOf(file)) },
                            ) {
                                AsyncImage(model = file, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                ThumbnailBadge(
                                    icon = Solar.Download,
                                    contentDescription = stringResource(R.string.wallpaper_export),
                                    tint = Glisse.colors.fill,
                                    modifier = Modifier.align(Alignment.BottomStart),
                                )
                                ThumbnailBadge(
                                    icon = Solar.X,
                                    contentDescription = stringResource(R.string.remove),
                                    tint = Glisse.colors.destructive,
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    onClick = {
                                        WallpaperCacheManager.deleteFile(file)
                                        cachedFiles.removeAt(index)
                                        cacheSizeMB.floatValue = WallpaperCacheManager.getCacheSizeMB()
                                        cacheCount.intValue = WallpaperCacheManager.getCachedFilesCount()
                                    },
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = if (cachedFiles.isNotEmpty()) {
                {
                    GlassDialogButton(
                        text = stringResource(R.string.wallpaper_export_all),
                        onClick = { export(cachedFiles.toList()) },
                    )
                }
            } else {
                null
            },
            confirmButton = {
                GlassDialogButton(text = stringResource(R.string.close), primary = true, onClick = { showCacheViewer = false })
            },
        )
    }

    GlassSectionBlock {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconBadge(Solar.Database, BadgeColors.Teal)
            Spacer(Modifier.width(14.dp))
            Text(
                text = stringResource(R.string.wallpaper_max_cache, maxSize.longValue),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Spacer(Modifier.height(12.dp))
        GlassSlider(
            value = maxSize.longValue.toFloat(),
            onValueChange = { maxSize.longValue = it.toLong() },
            onValueChangeFinished = { SettingsCacheSizeHelper.setMaxCacheSize(context, maxSize.longValue) },
            valueRange = 10f..500f,
            steps = 48,
            label = stringResource(R.string.wallpaper_max_cache, maxSize.longValue),
            valueText = "${maxSize.longValue} MB",
        )
    }
    GlassRow(
        title = stringResource(R.string.wallpaper_view_cache),
        subtitle = stringResource(R.string.wallpaper_cache_size, String.format("%.1f", cacheSizeMB.floatValue), cacheCount.intValue),
        icon = Solar.GalleryWide,
        iconColor = BadgeColors.Cyan,
        onClick = { showCacheViewer = true },
    )
    GlassRow(
        title = stringResource(R.string.wallpaper_clear_cache),
        icon = Solar.Trash,
        destructive = true,
        showChevron = false,
        onClick = { showClearConfirm = true },
    )
}

/** A small round glass chip on a wallpaper thumbnail, holding one action icon. */
@Composable
private fun ThumbnailBadge(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .padding(4.dp)
            .size(30.dp)
            .clip(CircleShape)
            .background(Glisse.colors.field.copy(alpha = 0.85f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(IconSize.Small))
    }
}

// ── Update check ──

@Composable
private fun UpdateCheckRow(context: Context, wallpaper: ImageBitmap?) {
    val scope = rememberCoroutineScope()
    val versionName = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (_: Exception) { "" }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<dev.tsdroid.update.UpdateInfo?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var isLatestVersion by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    val shownUpdate = updateInfo
    if (showUpdateDialog && shownUpdate != null) {
        GlassDialog(
            onDismissRequest = { if (!isDownloading) { showUpdateDialog = false } },
            title = stringResource(R.string.update_available, shownUpdate.versionName),
            wallpaper = wallpaper,
            body = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (isDownloading) {
                        if (downloadProgress >= 0f) {
                            Text("${stringResource(R.string.update_downloading)} ${(downloadProgress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(10.dp))
                            GlassProgress(progress = downloadProgress, modifier = Modifier.fillMaxWidth())
                        } else {
                            // Total size unknown (chunked transfer) — indeterminate progress.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassSpinner(size = 18.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(stringResource(R.string.update_downloading), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        downloadError?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = Glisse.colors.destructive)
                        }
                    } else {
                        val changelog = shownUpdate.changelog
                        if (changelog.isBlank()) {
                            Text(
                                text = stringResource(R.string.update_no_changelog),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            Markdown(
                                content = changelog.take(4000),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            dismissButton = {
                GlassDialogButton(text = stringResource(R.string.update_later), onClick = { showUpdateDialog = false })
            },
            confirmButton = if (!isDownloading) {
                {
                    GlassDialogButton(
                        text = stringResource(R.string.update_download),
                        primary = true,
                        onClick = {
                            isDownloading = true
                            downloadError = null
                            downloadProgress = 0f
                            scope.launch {
                                dev.tsdroid.update.InAppUpdater.downloadAndInstall(
                                    context = context,
                                    downloadUrl = shownUpdate.downloadUrl,
                                    onProgress = { progress ->
                                        downloadProgress = progress.progress
                                        if (progress.state == dev.tsdroid.update.InAppUpdater.DownloadState.FAILED) {
                                            downloadError = progress.error
                                            isDownloading = false
                                        } else if (progress.state == dev.tsdroid.update.InAppUpdater.DownloadState.DONE) {
                                            showUpdateDialog = false
                                        }
                                    }
                                )
                                isDownloading = false
                            }
                        },
                    )
                }
            } else {
                null
            },
        )
    }

    val g = Glisse.colors
    GlassRow(
        title = stringResource(R.string.update_check),
        icon = Solar.CloudDownload,
        iconColor = BadgeColors.Teal,
        onClick = {
            if (!isCheckingUpdate) {
                isCheckingUpdate = true; isLatestVersion = false; updateInfo = null; updateError = null
                scope.launch {
                    val result = dev.tsdroid.update.UpdateChecker.checkForUpdate(versionName)
                    updateInfo = result.update
                    updateError = result.error
                    if (result.update != null) showUpdateDialog = true
                    else if (result.error == null) isLatestVersion = true
                    isCheckingUpdate = false
                }
            }
        },
        trailing = when {
            isCheckingUpdate -> {
                { GlassSpinner(size = 18.dp) }
            }
            updateInfo != null -> {
                { StatusText(stringResource(R.string.update_found), g.fill) }
            }
            updateError != null -> {
                { StatusText(updateError!!, g.destructive) }
            }
            isLatestVersion -> {
                { StatusText(stringResource(R.string.update_already_latest), LocalContentColor.current.copy(alpha = 0.72f)) }
            }
            else -> null
        },
    )
}

/** The short state shown at the end of the update row. */
@Composable
private fun StatusText(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        maxLines = 2,
        modifier = Modifier.widthIn(max = 160.dp),
    )
}

