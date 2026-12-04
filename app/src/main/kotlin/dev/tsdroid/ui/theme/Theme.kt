package dev.tsdroid.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The Liquid Glass palette, taken from Glisse's `--lg-*` custom properties (glisse/src/styles.css):
 * one set for light and one for dark, nothing derived from the wallpaper.
 *
 * Glass, fields and selections are translucent on purpose — they are laid over the wallpaper and
 * read as material only because what is behind them shows through. Solid colours are for text,
 * accents and the few surfaces that must stay opaque.
 */
@Immutable
data class GlisseColors(
    val isDark: Boolean,
    /** `--lg-foreground`: text and icons on glass. */
    val foreground: Color,
    /** `--lg-muted`: secondary text, placeholders, unselected tabs. */
    val muted: Color,
    /** `--lg-glass`: the tint of a pane of glass. */
    val glass: Color,
    /** `--lg-field-glass`: buttons, fields, segmented controls and tab bars. */
    val field: Color,
    /** `--lg-field-glass-active`: a field or button while it is pressed. */
    val fieldActive: Color,
    /** `--lg-field-outline`: the hairline outside a field. */
    val fieldOutline: Color,
    /** `--lg-edge`: the hairline round a pane of glass. */
    val edge: Color,
    /** `--lg-selection`: the lens under a selected tab or row. */
    val selection: Color,
    /** `--lg-separator`: hairlines between rows. */
    val separator: Color,
    /** `--lg-segment-track` / `--lg-segment-thumb`. */
    val segmentTrack: Color,
    val segmentThumb: Color,
    /** `--lg-surface`: opaque-ish cards that open over the page (menus, alerts). */
    val surface: Color,
    /** `--lg-shadow`: the soft shadow under floating glass. */
    val shadow: Color,
    /** `--lg-hover`: a row under the finger. */
    val hover: Color,
    /** `--lg-rail`: a slider's or progress bar's empty track. */
    val rail: Color,
    /** `--lg-dialog-action`: a non-primary button inside an alert. */
    val dialogAction: Color,
    /** `--lg-fill`: the accent — filled buttons, sliders, links, selected tabs. */
    val fill: Color,
    /** `--lg-on`: a switch's track when on. */
    val on: Color,
    /** A switch's track when off. */
    val off: Color,
    /** `--lg-destructive`. */
    val destructive: Color,
    /** Status colours for the away / do-not-disturb indicators. */
    val warning: Color,
    /** The dim laid over the page behind an alert or a sheet. */
    val scrim: Color,
)

val GlisseLight = GlisseColors(
    isDark = false,
    foreground = Color(0f, 0f, 0f, 0.88f),
    muted = Color(60, 60, 67).copy(alpha = 0.6f),
    glass = Color(255, 255, 255).copy(alpha = 0.6f),
    field = Color(252, 252, 252).copy(alpha = 0.55f),
    fieldActive = Color(236, 236, 240).copy(alpha = 0.85f),
    fieldOutline = Color(0f, 0f, 0f, 0.08f),
    edge = Color(0f, 0f, 0f, 0.08f),
    selection = Color(0f, 0f, 0f, 0.08f),
    separator = Color(60, 60, 67).copy(alpha = 0.15f),
    segmentTrack = Color(118, 118, 128).copy(alpha = 0.12f),
    segmentThumb = Color.White,
    surface = Color(250, 250, 252).copy(alpha = 0.86f),
    shadow = Color(25, 25, 35).copy(alpha = 0.12f),
    hover = Color(0f, 0f, 0f, 0.05f),
    rail = Color(0f, 0f, 0f, 0.1f),
    dialogAction = Color(0f, 0f, 0f, 0.08f),
    fill = Color(0xFF0088FF),
    on = Color(0xFF34C759),
    off = Color(120, 120, 128).copy(alpha = 0.18f),
    destructive = Color(0xFFFF383C),
    warning = Color(0xFFFF9F0A),
    scrim = Color(0f, 0f, 0f, 0.22f),
)

val GlisseDark = GlisseColors(
    isDark = true,
    foreground = Color.White,
    muted = Color(235, 235, 245).copy(alpha = 0.6f),
    glass = Color(40, 40, 40).copy(alpha = 0.62f),
    field = Color(110, 110, 110).copy(alpha = 0.35f),
    fieldActive = Color(150, 150, 150).copy(alpha = 0.4f),
    fieldOutline = Color(0f, 0f, 0f, 0.2f),
    edge = Color(1f, 1f, 1f, 0.1f),
    selection = Color(1f, 1f, 1f, 0.145f),
    separator = Color(235, 235, 245).copy(alpha = 0.16f),
    segmentTrack = Color(118, 118, 128).copy(alpha = 0.24f),
    segmentThumb = Color(235, 235, 245).copy(alpha = 0.3f),
    surface = Color(28, 28, 31).copy(alpha = 0.86f),
    shadow = Color(0f, 0f, 0f, 0.38f),
    hover = Color(1f, 1f, 1f, 0.1f),
    rail = Color(1f, 1f, 1f, 0.14f),
    dialogAction = Color(1f, 1f, 1f, 0.15f),
    fill = Color(0xFF0091FF),
    on = Color(0xFF30D158),
    off = Color(120, 120, 128).copy(alpha = 0.36f),
    destructive = Color(0xFFFF4245),
    warning = Color(0xFFFFB340),
    scrim = Color(0f, 0f, 0f, 0.38f),
)

val LocalGlisseColors = staticCompositionLocalOf { GlisseLight }

/** Shorthand for the current [GlisseColors]: `Glisse.colors.fill`. */
object Glisse {
    val colors: GlisseColors
        @Composable
        @ReadOnlyComposable
        get() = LocalGlisseColors.current
}

/**
 * Apple's type ramp, sized for a phone held at reading distance: a 34sp large title, 17sp headlines,
 * 15-16sp body and 13sp footnotes. Bold only where Apple is bold; tracking tightened on the big sizes
 * the way SF tightens itself. Persian and Chinese fall back to the system fonts at the same metrics.
 */
private val AppTypography = Typography(
    // Large title — the title of a tab.
    displaySmall = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp, letterSpacing = (-0.4).sp),
    displayMedium = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, lineHeight = 48.sp, letterSpacing = (-0.5).sp),
    displayLarge = TextStyle(fontSize = 52.sp, fontWeight = FontWeight.Bold, lineHeight = 60.sp, letterSpacing = (-0.6).sp),
    // Title 1-3.
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp, letterSpacing = (-0.1).sp),
    // Headline / subheadline.
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp, letterSpacing = (-0.1).sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    // Body / callout / footnote.
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    // Controls and captions.
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 14.sp, letterSpacing = 0.1.sp),
)

/** Material's colour roles, filled from the Glisse palette so the stock components agree with it. */
private fun materialScheme(g: GlisseColors) = if (g.isDark) {
    darkColorScheme(
        primary = g.fill,
        onPrimary = Color.White,
        primaryContainer = Color(0xFF0A3A66),
        onPrimaryContainer = Color(0xFFD6EBFF),
        secondary = Color(0xFF98989F),
        onSecondary = Color.Black,
        secondaryContainer = Color(0xFF2C2C2E),
        onSecondaryContainer = Color.White,
        tertiary = g.on,
        onTertiary = Color.Black,
        tertiaryContainer = Color(0xFF0E3B1C),
        onTertiaryContainer = Color(0xFFCFF5D9),
        error = g.destructive,
        onError = Color.White,
        errorContainer = Color(0xFF5C1517),
        onErrorContainer = Color(0xFFFFDAD8),
        background = Color.Black,
        onBackground = g.foreground,
        surface = Color(0xFF1C1C1F),
        onSurface = g.foreground,
        surfaceVariant = Color(0xFF2C2C2E),
        onSurfaceVariant = Color(0xFF9D9DA5),
        outline = Color(0xFF48484A),
        outlineVariant = Color(0xFF38383A),
        inverseSurface = Color(0xFFF2F2F7),
        inverseOnSurface = Color(0xFF1C1C1E),
        inversePrimary = Color(0xFF0071E3),
        scrim = Color.Black,
        surfaceDim = Color(0xFF000000),
        surfaceBright = Color(0xFF3A3A3C),
        surfaceContainerLowest = Color(0xFF0A0A0B),
        surfaceContainerLow = Color(0xFF161618),
        surfaceContainer = Color(0xFF1C1C1F),
        surfaceContainerHigh = Color(0xFF2C2C2E),
        surfaceContainerHighest = Color(0xFF3A3A3C),
    )
} else {
    lightColorScheme(
        primary = g.fill,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDDEEFF),
        onPrimaryContainer = Color(0xFF003866),
        secondary = Color(0xFF8A8A8E),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFEDEDF0),
        onSecondaryContainer = Color(0xFF1C1C1E),
        tertiary = g.on,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFDDF7E4),
        onTertiaryContainer = Color(0xFF0B3D1B),
        error = g.destructive,
        onError = Color.White,
        errorContainer = Color(0xFFFFE3E2),
        onErrorContainer = Color(0xFF5C0B0D),
        background = Color(0xFFF2F2F7),
        onBackground = g.foreground,
        surface = Color(0xFFFAFAFC),
        onSurface = g.foreground,
        surfaceVariant = Color(0xFFEDEDF0),
        onSurfaceVariant = Color(0xFF7C7C82),
        outline = Color(0xFFD1D1D6),
        outlineVariant = Color(0xFFE5E5EA),
        inverseSurface = Color(0xFF1C1C1E),
        inverseOnSurface = Color(0xFFF2F2F7),
        inversePrimary = Color(0xFF64B5FF),
        scrim = Color.Black,
        surfaceDim = Color(0xFFE5E5EA),
        surfaceBright = Color.White,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7F7FA),
        surfaceContainer = Color(0xFFF2F2F7),
        surfaceContainerHigh = Color(0xFFEBEBF0),
        surfaceContainerHighest = Color(0xFFE5E5EA),
    )
}

/**
 * The app theme: Glisse's Liquid Glass palette over Apple's type ramp.
 *
 * [seedColor] is accepted for the callers that still pass the wallpaper's dominant colour, and is
 * deliberately ignored: Liquid Glass keeps one system accent whatever is behind the glass, and a
 * palette re-derived from each wallpaper is what made the app's colours drift into muddy purples.
 */
@Composable
fun TsDroidTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") seedColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val glisse = if (darkTheme) GlisseDark else GlisseLight
    CompositionLocalProvider(LocalGlisseColors provides glisse) {
        MaterialTheme(
            colorScheme = materialScheme(glisse),
            typography = AppTypography,
            content = content,
        )
    }
}
