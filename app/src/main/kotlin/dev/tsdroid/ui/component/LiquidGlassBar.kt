package dev.tsdroid.ui.component

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.tsdroid.ui.icon.IconSize
import dev.tsdroid.ui.theme.Glisse
import dev.tsdroid.ui.theme.GlisseMotion
import dev.tsdroid.ui.theme.LocalGlassAccessibility

/**
 * One entry of [LiquidGlassNavBar].
 */
data class LiquidGlassNavItem(
    val icon: ImageVector,
    val label: String,
    /** Drawn instead of [icon] while the tab is selected: the solid twin of the outline icon. */
    val selectedIcon: ImageVector? = null,
)

/**
 * Which of Apple's two layers a surface belongs to.
 *
 * Apple keeps Liquid Glass for the functional layer that floats over the app (tab bars, toolbars,
 * sheets, dialogs, menus) and gives content (lists, chat, settings groups, cards) a standard
 * material instead: glass in the content layer "creates unnecessary complexity and a confusing
 * hierarchy", and glass stacked on glass blurs the hierarchy the material exists to create.
 */
enum class GlassMaterial {
    /** Liquid Glass: lighter veil, specular rim, inset shading. Floating controls only. */
    Glass,
    /**
     * A thick standard material for content: a heavier veil that keeps text legible over any
     * wallpaper, a plain hairline, no specular rim. The wallpaper still shows through, quietly.
     */
    Content,
}

/**
 * The frosted surface every panel and card is built from: the wallpaper actually behind the pane,
 * blurred, with the reference's inset bottom shadow, a specular rim and a soft drop shadow on top.
 *
 * When [wallpaper] is null — the anime background is switched off, or nothing has been decoded yet
 * — the pane paints its own `backgroundColor` instead, so a card still reads as a surface.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    wallpaper: ImageBitmap? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 10.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    material: GlassMaterial = GlassMaterial.Glass,
    content: @Composable BoxScope.(contentColor: Color) -> Unit,
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Glisse.colors.shadow,
                spotColor = Glisse.colors.shadow,
            )
            .clip(shape),
    ) {
        LiquidGlassSurface(
            wallpaper = wallpaper,
            shape = shape,
            material = material,
            // Deliberately not matchParentSize(): the content must be able to size this panel.
            // The backdrop is painted in the draw phase, which never takes part in measurement, so
            // a pane can no longer be inflated by its own backdrop.
            modifier = Modifier,
        ) { contentColor ->
            Box(modifier = Modifier.padding(contentPadding)) {
                content(contentColor)
            }
        }
    }
}

/**
 * A compact surface for list rows and grouped settings, with a lighter shadow than
 * [LiquidGlassPanel] so a long list does not read as a pile of slabs. Content material by default;
 * pass [GlassMaterial.Glass] only for something that floats over the content (a menu, a toast, a
 * floating button).
 *
 * The backdrop-derived colour is published as `LocalContentColor`, so any inner [Text] or [Icon]
 * that does not set an explicit colour adapts to whatever is actually behind the glass instead of
 * assuming a light background.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    wallpaper: ImageBitmap? = null,
    shape: Shape = RoundedCornerShape(22.dp),
    elevation: Dp = 1.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    material: GlassMaterial = GlassMaterial.Content,
    content: @Composable () -> Unit,
) {
    LiquidGlassPanel(
        modifier = modifier,
        wallpaper = wallpaper,
        shape = shape,
        elevation = elevation,
        contentPadding = contentPadding,
        material = material,
    ) { contentColor ->
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Glisse's TabBar: a capsule of field glass holding icon-over-label tabs, with a lens of selection
 * glass that glides to the selected tab on a spring. The selected tab takes the accent colour and its
 * solid icon, the others stay in the foreground colour — as on iOS 26.
 *
 * [accessory] is a separate round glass button set beside the bar at the same height, the way iOS 26
 * places a tab's main action next to its tab bar rather than floating over the content.
 */
@Composable
fun LiquidGlassNavBar(
    items: List<LiquidGlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    wallpaper: ImageBitmap? = null,
    barHeight: Dp = 62.dp,
    /** Width given to each item. The capsule hugs the items instead of filling the window. */
    itemWidth: Dp = 96.dp,
    horizontalMargin: Dp = 16.dp,
    topMargin: Dp = 8.dp,
    bottomMargin: Dp = 10.dp,
    accessory: (@Composable () -> Unit)? = null,
) {
    if (items.isEmpty()) return
    val glisse = Glisse.colors
    val capsule = CircleShape

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = horizontalMargin,
                end = horizontalMargin,
                top = topMargin,
                bottom = bottomMargin,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val slotWidth = itemWidth
        val capsuleWidth = itemWidth * items.size
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val lens = rememberSelectionLens()
        val fallbackContent = MaterialTheme.colorScheme.onSurface
        // The label colour the glass picks for what is behind it, read back out of the surface so
        // the lens and items can be drawn above it, unclipped, where the lens may grow past the bar.
        var barContent by remember { mutableStateOf(Color.Unspecified) }
        val contentColor = if (barContent == Color.Unspecified) fallbackContent else barContent
        Box(
            modifier = Modifier
                .width(capsuleWidth)
                .height(barHeight),
        ) {
            val pillInset = 4.dp
            LiquidGlassSurface(
                wallpaper = wallpaper,
                shape = capsule,
                modifier = Modifier
                    .matchParentSize()
                    .shadow(elevation = 12.dp, shape = capsule, ambientColor = glisse.shadow, spotColor = glisse.shadow),
            ) { picked ->
                SideEffect { barContent = picked }
            }

            val slotPx = with(LocalDensity.current) { slotWidth.toPx() }
            Row(
                modifier = Modifier
                    .matchParentSize()
                    // Glisse's tab bar lens (segments.tsx): press any tab and the selection lifts
                    // into glass under the finger, drag it across the tabs, let go to choose.
                    .selectionLensGestures(
                        state = lens,
                        count = items.size,
                        selectedIndex = selectedIndex,
                        slotPx = slotPx,
                        startPx = 0f,
                        rtl = rtl,
                        onSelect = onSelect,
                    )
                    .drawBehind {
                        val insetPx = pillInset.toPx()
                        val x = lens.x.value
                        val left = if (rtl) size.width - x - slotPx + insetPx else x + insetPx
                        drawSelectionLens(
                            topLeft = Offset(left, insetPx),
                            size = Size(slotPx - insetPx * 2, size.height - insetPx * 2),
                            lift = lens.lift.value,
                            // iOS's selection: darker than the bar in either theme.
                            restFill = if (contentColor.luminance() > 0.5f) Color.White.copy(alpha = 0.14f)
                            else Color.Black.copy(alpha = 0.07f),
                            restShadow = Color.Transparent,
                            dark = contentColor.luminance() > 0.5f,
                            growX = 24.dp,
                            growY = 16.dp,
                        )
                    },
            ) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val tint by animateColorAsState(
                        targetValue = if (selected) glisse.fill else contentColor,
                        animationSpec = GlisseMotion.standard(),
                        label = "liquidGlassTint$index",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                this.selected = selected
                                onClick { onSelect(index); true }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon ?: item.icon else item.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(IconSize.Medium),
                        )
                        Spacer(Modifier.height(2.dp))
                        // A tab bar is fixed chrome: like iOS, its labels grow only a little with
                        // the system text size (capped at TAB_LABEL_MAX_FONT_SCALE) so the bar keeps
                        // its height and both labels stay whole. The screens themselves scale fully.
                        val density = LocalDensity.current
                        CompositionLocalProvider(
                            LocalDensity provides Density(
                                density.density,
                                density.fontScale.coerceAtMost(TAB_LABEL_MAX_FONT_SCALE),
                            ),
                        ) {
                            Text(
                                text = item.label,
                                color = tint,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        if (accessory != null) {
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.size(barHeight), contentAlignment = Alignment.Center) {
                accessory()
            }
        }
    }
}

/**
 * Size of the composition root: the layout the full-screen wallpaper fills, and therefore the
 * space a pane's backdrop position is measured in.
 */
private fun LayoutCoordinates.rootLayoutSize(): IntSize {
    var current: LayoutCoordinates = this
    while (true) {
        current = current.parentLayoutCoordinates ?: return current.size
    }
}

/**
 * The frosted material itself: the wallpaper behind the pane, blurred, with a legibility veil, the
 * reference's inset bottom shadow and a specular rim on top.
 */
@Composable
private fun LiquidGlassSurface(
    wallpaper: ImageBitmap?,
    shape: Shape,
    modifier: Modifier = Modifier,
    material: GlassMaterial = GlassMaterial.Glass,
    /**
     * Painted behind the content when there is no wallpaper to blur — and only then.
     *
     * Opaque on purpose, and a container token rather than `surface`: the page behind a pane *is*
     * `surface`, so a translucent `surface` fill composites to exactly the background colour and the
     * pane stops reading as a surface at all. With the anime background switched off, that left the
     * cards and the floating bar as hollow outlines with their own shadow showing through the middle.
     * `Color.Transparent` leaves only the rim, for a pane that must stay fully see-through.
     */
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable BoxScope.(contentColor: Color) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    // Reduce transparency / increased contrast: the pane is drawn solid, whatever is behind it.
    val accessibility = LocalGlassAccessibility.current
    val opaque = accessibility.opaque && backgroundColor != Color.Transparent
    val solidColor = when {
        material == GlassMaterial.Content -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    // Where this pane sits inside the root: the offset the backdrop is positioned from. Only ever
    // read in the draw phase below, so scrolling — which changes it every frame — redraws the pane
    // instead of recomposing it.
    var paneLeft by remember { mutableStateOf(0f) }
    var paneTop by remember { mutableStateOf(0f) }
    var paneSize by remember { mutableStateOf(IntSize.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    // One blurred copy of the wallpaper, shared by every pane and rebuilt only when the wallpaper or
    // the root changes — never once per pane, and never per frame.
    val frosted = rememberFrostedWallpaper(wallpaper, rootSize)
    // Whether anything is painted behind this pane at all. The blurred copy may still be building;
    // until it arrives the pane simply stays transparent over the wallpaper the background paints.
    val hasBackdrop = wallpaper != null && !opaque

    // The glass tint over the blurred backdrop (Glisse's `--lg-glass`): white in light, a dark smoke
    // in dark — a white veil in dark mode is what turned every pane milky grey. Skipped for a pane
    // that owns no background at all and must stay see-through.
    // Content material is thicker: text-heavy surfaces need the contrast, and the difference is
    // what tells content from the floating controls.
    val isContent = material == GlassMaterial.Content
    val veil = when {
        backgroundColor == Color.Transparent -> Color.Transparent
        !hasBackdrop -> Color.Transparent
        dark && isContent -> Color(30, 30, 33).copy(alpha = CONTENT_VEIL_ALPHA)
        isContent -> Color.White.copy(alpha = CONTENT_VEIL_ALPHA)
        dark -> Color(40, 40, 44).copy(alpha = 0.52f)
        else -> Color.White.copy(alpha = 0.52f)
    }
    // Vibrancy: choose the label colour from what the pane actually shows: the luminance of the part
    // of the wallpaper under this pane, measured once while the blurred copy is built, with the veil
    // folded in. Derived, so a pane that scrolls only recomposes when its labels must flip.
    val veilLuma = if (dark) 0.02f else 1f
    val veilAlpha = veil.alpha
    val lightBackdrop by remember(frosted, veilAlpha, dark) {
        derivedStateOf {
            val wallpaperLuma = frosted?.lumaIn(
                left = paneLeft,
                top = paneTop,
                right = paneLeft + paneSize.width,
                bottom = paneTop + paneSize.height,
                rootWidth = rootSize.width,
                rootHeight = rootSize.height,
            )
            wallpaperLuma?.let { it * (1f - veilAlpha) + veilLuma * veilAlpha >= 0.5f } ?: !dark
        }
    }
    val contentColor = when {
        !hasBackdrop -> MaterialTheme.colorScheme.onSurface
        lightBackdrop -> Color.Black.copy(alpha = 0.88f)
        else -> Color.White.copy(alpha = 0.96f)
    }
    // The sheen and the inset shading only read as material over a backdrop; on the flat fallback
    // they would be a gradient artefact on a solid card.
    // Glisse's rim shine: 0.3 in light, 0.13 in dark, and only along the top edge.
    val topHighlight = when {
        !hasBackdrop || isContent -> 0f
        lightBackdrop -> 0.30f
        else -> 0.13f
    }
    val insetShadow = when {
        !hasBackdrop || isContent -> 0f
        lightBackdrop -> 0.04f
        else -> 0.10f
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInRoot()
                paneLeft = position.x
                paneTop = position.y
                paneSize = coordinates.size
                rootSize = coordinates.rootLayoutSize()
            }
            .clip(shape)
            // The backdrop is painted here, in the draw phase, clipped to the pane's own size. Its
            // position comes from the pane's draw space instead of from a sized-and-offset child, so
            // it never takes part in measurement: a pane can neither be inflated by its own backdrop
            // nor end up with a strip of bare wallpaper inside it.
            .drawWithContent {
                val image = frosted?.image
                val root = rootSize
                if (opaque) {
                    drawRect(color = solidColor)
                } else if (image != null && root.width > 0 && root.height > 0) {
                    // The blurred copy is the whole wallpaper as the background lays it out, at half
                    // size, so drawing it over the root puts it exactly behind the pane.
                    clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                        // Move the origin from this pane's top-left corner to the root's, which is
                        // where the wallpaper itself is painted from.
                        translate(left = -paneLeft, top = -paneTop) {
                            drawImage(
                                image = image,
                                dstSize = root,
                                filterQuality = FilterQuality.Low,
                            )
                        }
                    }
                } else if (wallpaper == null) {
                    // Nothing behind the pane at all (the wallpaper switch is off). A see-through
                    // pane would be an invisible ghost on the plain theme surface, so the pane falls
                    // back to a material of its own and still reads as a surface. Neutral near-white
                    // / near-black rather than surfaceContainer: the latter is a fixed
                    // lavender-tinted M3 baseline (#F3EDF7) and reads as a muddy purple block.
                    drawRect(color = backgroundColor)
                }
                // With a wallpaper but no blurred copy yet, nothing is painted: the wallpaper the
                // background is already drawing *is* the backdrop, so the pane is merely not frosted
                // for the frame or two the blur takes to build.
                drawContent()
            },
    ) {

        // Legibility veil over the frosted backdrop — light enough that the wallpaper still reads as
        // texture instead of as a flat tint.
        if (veil != Color.Transparent) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(veil),
            )
        }

        // Reference inset shadow: `0 -10px 25px inset rgba(0, 0, 0, 0.15)`.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.62f to Color.Transparent,
                        1f to Color.Black.copy(alpha = insetShadow),
                    )
                ),
        )

        // Specular rim: light caught along the top edge, the way Glisse lights its rims.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = topHighlight),
                        0.10f to Color.Transparent,
                    )
                ),
        )
        // Hairline edge (`--lg-edge`): a lit white rim over dark glass, a faint dark one over light.
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = if (accessibility.increaseContrast) 1.dp else 0.75.dp,
                    brush = if (accessibility.increaseContrast) {
                        // A defined, contrasting edge instead of a hint of one.
                        SolidColor(Glisse.colors.edge)
                    } else if (opaque) {
                        SolidColor(Glisse.colors.edge)
                    } else if (isContent) {
                        // A plain hairline: content does not catch the light the way glass does.
                        SolidColor(if (lightBackdrop) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.09f))
                    } else if (lightBackdrop) {
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.70f),
                            0.5f to Color.Black.copy(alpha = 0.06f),
                            1f to Color.Black.copy(alpha = 0.10f),
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.26f),
                            0.5f to Color.White.copy(alpha = 0.08f),
                            1f to Color.White.copy(alpha = 0.14f),
                        )
                    },
                    shape = shape,
                ),
        )

        content(contentColor)
    }
}

/** How opaque the content material's veil is: Apple's thick material, over the blurred wallpaper. */
private const val CONTENT_VEIL_ALPHA = 0.74f

/** How far tab labels follow the system text size before they stop growing. */
private const val TAB_LABEL_MAX_FONT_SCALE = 1.3f
