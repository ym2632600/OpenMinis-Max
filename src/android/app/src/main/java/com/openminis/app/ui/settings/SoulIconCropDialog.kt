package com.openminis.app.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.openminis.app.R
import kotlin.math.max
import kotlin.math.min

/** A square region of the source bitmap, in source pixels. */
internal data class SquareCrop(val left: Int, val top: Int, val side: Int)

internal const val CROP_MAX_ZOOM = 5f

/**
 * The square of the source that shows through a [viewport] x [viewport] window when the
 * image is scaled to cover the window times [zoom] and shifted by ([offsetX], [offsetY])
 * window pixels. Always inside the bitmap, always square. Pure, so it is unit tested.
 */
internal fun cropSquare(
    bitmapW: Int,
    bitmapH: Int,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    viewport: Float,
): SquareCrop {
    val cover = max(viewport / bitmapW, viewport / bitmapH)
    val scale = cover * zoom.coerceIn(1f, CROP_MAX_ZOOM)
    val side = min(min(bitmapW, bitmapH).toFloat(), viewport / scale)
    val cx = bitmapW / 2f - offsetX / scale
    val cy = bitmapH / 2f - offsetY / scale
    val sideInt = kotlin.math.round(side).toInt().coerceIn(1, min(bitmapW, bitmapH))
    val left = (cx - side / 2f).toInt().coerceIn(0, bitmapW - sideInt)
    val top = (cy - side / 2f).toInt().coerceIn(0, bitmapH - sideInt)
    return SquareCrop(left, top, sideInt)
}

/**
 * D8: the crop step after picking an assistant avatar. The user pans and pinches inside a
 * circular window, so the framing is theirs instead of a silent centre crop. The result is
 * handed to the unchanged SoulIcon.encode, so the stored form is identical.
 */
@Composable
internal fun SoulIconCropDialog(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onConfirm: (Bitmap) -> Unit,
) {
    val viewportDp = 260.dp
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val viewportPx = with(androidx.compose.ui.platform.LocalDensity.current) { viewportDp.toPx() }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Dialog(onDismissRequest = onCancel) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.soul_icon_crop_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.soul_icon_crop_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Canvas(
                    modifier = Modifier
                        .size(viewportDp)
                        .clip(CircleShape)
                        .pointerInput(bitmap) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val v = size.width.toFloat()
                                val z = (zoom * gestureZoom).coerceIn(1f, CROP_MAX_ZOOM)
                                val s = max(v / bitmap.width, v / bitmap.height) * z
                                val maxX = max(0f, (bitmap.width * s - v) / 2f)
                                val maxY = max(0f, (bitmap.height * s - v) / 2f)
                                zoom = z
                                offset = Offset(
                                    (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            }
                        },
                ) {
                    val c = cropSquare(bitmap.width, bitmap.height, zoom, offset.x, offset.y, size.width)
                    drawImage(
                        image = image,
                        srcOffset = IntOffset(c.left, c.top),
                        srcSize = IntSize(c.side, c.side),
                        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.soul_icon_crop_cancel)) }
                    TextButton(onClick = {
                        val c = cropSquare(bitmap.width, bitmap.height, zoom, offset.x, offset.y, viewportPx)
                        onConfirm(Bitmap.createBitmap(bitmap, c.left, c.top, c.side, c.side))
                    }) { Text(stringResource(R.string.soul_icon_crop_confirm)) }
                }
            }
        }
    }
}
