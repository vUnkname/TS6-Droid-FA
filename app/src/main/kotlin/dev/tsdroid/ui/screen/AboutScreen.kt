package dev.tsdroid.ui.screen

import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import dev.tsdroid.ui.component.scrollEdgeFade
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import dev.tsdroid.data.SettingsStore
import dev.tsdroid.han.R
import dev.tsdroid.ui.component.AnimeBackground
import dev.tsdroid.ui.component.BadgeColors
import dev.tsdroid.ui.component.CompactTopBar
import dev.tsdroid.ui.component.GlassBackButton
import dev.tsdroid.ui.component.GlassRow
import dev.tsdroid.ui.component.GlassSection
import dev.tsdroid.ui.component.GlassSectionBlock
import dev.tsdroid.ui.component.GlassSpinner
import dev.tsdroid.ui.component.rememberGlassBackdrop
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.Glisse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URL

private data class GitHubContributor(
    val login: String,
    val avatarUrl: String,
    val contributions: Int,
)

private val REPO = dev.tsdroid.update.UpdateChecker.REPO
private const val UPSTREAM_REPO = "amirgame197/TS6-Droid-FA"

/** Strips the emoji and arrows some translations lead their titles with; the rows carry icons now. */
private fun String.withoutLeadingSymbols(): String = replace(Regex("^[^\\p{L}\\p{N}]+"), "")

/**
 * About page: the app's identity at the top, then its credits, licence, source and contributors in
 * grouped glass sections over the same wallpaper as the rest of the app.
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settingsStore = remember { SettingsStore(context) }
    val animeBackground by settingsStore.animeBackground.collectAsStateWithLifecycle(initialValue = false)
    val backdrop = rememberGlassBackdrop(animeBackground)
    // This fork's own repository: its releases are signed with its key, so updates come from here.
    val repoUrl = "https://github.com/$REPO"
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }
    val appIcon = remember {
        runCatching { context.packageManager.getApplicationIcon(context.packageName).toBitmap(192, 192).asImageBitmap() }.getOrNull()
    }

    var contributors by remember { mutableStateOf<List<GitHubContributor>>(emptyList()) }
    var isLoadingContributors by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://api.github.com/repos/$REPO/contributors")
                val conn = url.openConnection()
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                val json = conn.getInputStream().bufferedReader().use { it.readText() }
                val arr = JSONArray(json)
                contributors = (0 until arr.length()).map { i ->
                    val obj = arr.getJSONObject(i)
                    GitHubContributor(
                        login = obj.getString("login"),
                        avatarUrl = obj.getString("avatar_url"),
                        contributions = obj.getInt("contributions"),
                    )
                }
            } catch (_: Exception) {
            } finally {
                isLoadingContributors = false
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimeBackground(enabled = animeBackground)
        CompositionLocalProvider(LocalContentColor provides Glisse.colors.foreground) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            ) {
                CompactTopBar(
                    title = stringResource(R.string.about_software),
                    navigationIcon = { GlassBackButton(onClick = onBack) },
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        // Scroll edge effect under the top bar: no hard cut where the page meets it.
                        .scrollEdgeFade(top = 18.dp)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    // Identity.
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(88.dp)
                                    .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = Glisse.colors.shadow, spotColor = Glisse.colors.shadow)
                                    .clip(RoundedCornerShape(24.dp)),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = stringResource(R.string.about_version_format, versionName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalContentColor.current.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                    }

                    GlassSection(
                        title = stringResource(R.string.about_updates_title),
                        footer = stringResource(R.string.about_updates_footer),
                        wallpaper = backdrop,
                    ) {
                        UpdateCheckRow(backdrop)
                        GlassRow(
                            title = stringResource(R.string.about_releases),
                            subtitle = "$REPO/releases",
                            icon = Solar.Layers,
                            iconColor = BadgeColors.Gray,
                            onClick = { open("$repoUrl/releases") },
                        )
                    }

                    AboutTextSection(stringResource(R.string.about_credits_title), stringResource(R.string.about_credits_desc), backdrop)
                    AboutTextSection(stringResource(R.string.about_enhancement_title), stringResource(R.string.about_enhancement_desc), backdrop)
                    AboutTextSection(stringResource(R.string.about_license_title), stringResource(R.string.about_license_desc), backdrop)

                    GlassSection(
                        title = stringResource(R.string.about_repo_title).withoutLeadingSymbols(),
                        footer = stringResource(R.string.about_repo_desc),
                        wallpaper = backdrop,
                    ) {
                        GlassRow(
                            title = "GitHub",
                            subtitle = REPO,
                            icon = Solar.Code,
                            iconColor = BadgeColors.Gray,
                            onClick = { open(repoUrl) },
                        )
                        GlassRow(
                            title = stringResource(R.string.about_upstream),
                            subtitle = UPSTREAM_REPO,
                            icon = Solar.Link,
                            iconColor = BadgeColors.Gray,
                            onClick = { open("https://github.com/$UPSTREAM_REPO") },
                        )
                    }

                    GlassSection(
                        title = stringResource(R.string.about_contributors_title),
                        wallpaper = backdrop,
                        separatorInset = 70.dp,
                    ) {
                        when {
                            isLoadingContributors -> Box(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) { GlassSpinner() }
                            contributors.isEmpty() -> GlassRow(
                                title = stringResource(R.string.contributors_load_error),
                                icon = Solar.Warning,
                                iconColor = BadgeColors.Orange,
                            )
                            else -> contributors.forEach { contributor ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AsyncImage(
                                        model = contributor.avatarUrl,
                                        contentDescription = contributor.login,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(Glisse.colors.field),
                                    )
                                    Spacer(Modifier.size(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(contributor.login, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            stringResource(R.string.about_contributions_count, contributor.contributions),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LocalContentColor.current.copy(alpha = 0.72f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GlassSection(wallpaper = backdrop) {
                        GlassSectionBlock {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                dev.tsdroid.ui.component.GlassIconBadge(Solar.Warning, Glisse.colors.destructive)
                                Spacer(Modifier.size(12.dp))
                                Text(
                                    stringResource(R.string.about_warning_title).withoutLeadingSymbols(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Glisse.colors.destructive,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.about_warning_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalContentColor.current.copy(alpha = 0.72f),
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun AboutTextSection(title: String, body: String, backdrop: androidx.compose.ui.graphics.ImageBitmap?) {
    GlassSection(title = title.withoutLeadingSymbols(), wallpaper = backdrop) {
        GlassSectionBlock {
            Text(body, style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current.copy(alpha = 0.85f))
        }
    }
}

