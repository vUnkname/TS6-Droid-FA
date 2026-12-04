package dev.tsdroid.background

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tsdroid.han.R
import dev.tsdroid.ui.component.GlassButton
import dev.tsdroid.ui.component.GlassButtonVariant
import dev.tsdroid.ui.component.GlassControlSize
import dev.tsdroid.ui.icon.Solar
import dev.tsdroid.ui.theme.GlisseDark
import dev.tsdroid.ui.theme.LocalGlisseColors
import kotlin.math.roundToInt

@Composable
fun CropScreen(
    bitmap: Bitmap,
    onConfirm: (left: Int, top: Int, right: Int, bottom: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    var imageWidth by remember { mutableFloatStateOf(0f) }
    var imageHeight by remember { mutableFloatStateOf(0f) }
    var cropOffset by remember { mutableStateOf(Offset.Zero) }
    var cropW by remember { mutableFloatStateOf(0f) }
    var cropH by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(imageWidth, imageHeight) {
        if (imageWidth > 0 && imageHeight > 0 && cropW == 0f) {
            // Square, 80% of the picture's shorter side: with the canvas now shaped like the picture,
            // a landscape image is shorter than it is wide and a width-based frame would overflow it.
            val side = minOf(imageWidth, imageHeight) * 0.8f
            cropW = side
            cropH = side
            cropOffset = Offset((imageWidth - cropW) / 2f, (imageHeight - cropH) / 2f)
        }
    }

    // The photo is the subject: a black, full-bleed stage in the dark palette whatever the app's
    // theme, so the glass controls read the same over any picture.
    CompositionLocalProvider(LocalGlisseColors provides GlisseDark, LocalContentColor provides Color.White) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.crop_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )

            // The canvas takes the picture's own aspect ratio, fitted into the space between the
            // title and the controls: drawn into the whole area, a landscape or a square picture
            // used to be stretched to the screen's shape. The crop maths still works in canvas
            // pixels, which now are the picture's displayed pixels.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat())
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                if (zoom == 1f) {
                                    val maxX = (imageWidth - cropW).coerceAtLeast(0f)
                                    val maxY = (imageHeight - cropH).coerceAtLeast(0f)
                                    cropOffset = Offset(
                                        (cropOffset.x + pan.x).coerceIn(0f, maxX),
                                        (cropOffset.y + pan.y).coerceIn(0f, maxY)
                                    )
                                } else {
                                    val newW = (cropW * zoom).coerceIn(60f, imageWidth)
                                    val newH = (cropH * zoom).coerceIn(60f, imageHeight)
                                    val cx = cropOffset.x + cropW / 2f
                                    val cy = cropOffset.y + cropH / 2f
                                    cropW = newW
                                    cropH = newH
                                    cropOffset = Offset(
                                        (cx - newW / 2f).coerceIn(0f, (imageWidth - newW).coerceAtLeast(0f)),
                                        (cy - newH / 2f).coerceIn(0f, (imageHeight - newH).coerceAtLeast(0f))
                                    )
                                }
                            }
                        }
                ) {
                    imageWidth = size.width
                    imageHeight = size.height
                    if (cropW <= 0f) return@Canvas

                    drawImage(imageBitmap, dstSize = androidx.compose.ui.unit.IntSize(size.width.roundToInt(), size.height.roundToInt()))
                    drawRect(color = Color.Black.copy(alpha = 0.4f))

                    val sx = bitmap.width.toFloat() / size.width
                    val sy = bitmap.height.toFloat() / size.height
                    drawImage(
                        imageBitmap,
                        srcOffset = androidx.compose.ui.unit.IntOffset((cropOffset.x * sx).roundToInt().coerceAtLeast(0), (cropOffset.y * sy).roundToInt().coerceAtLeast(0)),
                        srcSize = androidx.compose.ui.unit.IntSize((cropW * sx).roundToInt().coerceAtLeast(1), (cropH * sy).roundToInt().coerceAtLeast(1)),
                        dstOffset = androidx.compose.ui.unit.IntOffset(cropOffset.x.roundToInt(), cropOffset.y.roundToInt()),
                        dstSize = androidx.compose.ui.unit.IntSize(cropW.roundToInt(), cropH.roundToInt())
                    )

                    drawRect(color = Color.White, topLeft = cropOffset, size = Size(cropW, cropH), style = Stroke(width = 2.dp.toPx()))

                    for (i in 1..2) {
                        val lx = cropOffset.x + cropW * i / 3f
                        drawLine(Color.White.copy(alpha = 0.35f), Offset(lx, cropOffset.y), Offset(lx, cropOffset.y + cropH), strokeWidth = 1.dp.toPx())
                        val ly = cropOffset.y + cropH * i / 3f
                        drawLine(Color.White.copy(alpha = 0.35f), Offset(cropOffset.x, ly), Offset(cropOffset.x + cropW, ly), strokeWidth = 1.dp.toPx())
                    }

                    val hs = 16.dp.toPx()
                    listOf(
                        cropOffset,
                        Offset(cropOffset.x + cropW, cropOffset.y),
                        Offset(cropOffset.x, cropOffset.y + cropH),
                        Offset(cropOffset.x + cropW, cropOffset.y + cropH)
                    ).forEach { drawCircle(Color.White, radius = hs / 2, center = it) }
                }
        }

            Text(
                text = stringResource(R.string.crop_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
            )

            // Glass capsules at the thumb: cancel on the leading side, the one filled action last.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassButton(
                    onClick = onDismiss,
                    text = stringResource(R.string.cancel),
                    icon = Solar.Close,
                    size = GlassControlSize.Large,
                    modifier = Modifier.weight(1f),
                )
                GlassButton(
                    onClick = {
                        val sx = bitmap.width.toFloat() / imageWidth
                        val sy = bitmap.height.toFloat() / imageHeight
                        onConfirm(
                            (cropOffset.x * sx).roundToInt().coerceAtLeast(0),
                            (cropOffset.y * sy).roundToInt().coerceAtLeast(0),
                            ((cropOffset.x + cropW) * sx).roundToInt().coerceAtMost(bitmap.width),
                            ((cropOffset.y + cropH) * sy).roundToInt().coerceAtMost(bitmap.height)
                        )
                    },
                    text = stringResource(R.string.confirm),
                    icon = Solar.Check,
                    variant = GlassButtonVariant.Filled,
                    size = GlassControlSize.Large,
                    enabled = imageWidth > 0f && imageHeight > 0f,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
