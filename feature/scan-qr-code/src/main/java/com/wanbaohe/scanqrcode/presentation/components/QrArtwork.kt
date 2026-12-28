/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.scanqrcode.presentation.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import coil3.compose.asPainter
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.domain.utils.runSuspendCatching
import com.wanbaohe.core.ui.theme.rememberTypography
import com.wanbaohe.core.ui.utils.painter.centerCrop
import com.wanbaohe.core.ui.utils.painter.roundCorners
import com.wanbaohe.core.ui.widget.other.BarcodeType
import com.wanbaohe.core.ui.widget.other.renderAsQr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val OUTPUT_WIDTH = 1536
private const val HEADER_SIZE = 288
private const val TEXT_INSET = 72
private val artworkDensity = Density(OUTPUT_WIDTH / 340f)

@Composable
internal fun studioQrColors(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val paper = scheme.surfaceContainerLowest
    val ink = scheme.onSurface
    return remember(paper, ink) {
        if (paper.luminance() > ink.luminance()) paper to ink else ink to paper
    }
}

internal data class QrArtwork(
    val preview: Bitmap? = null,
    val output: Bitmap? = null,
    val error: Int? = null,
)

/** A previous frame can stay on screen while typing, but may never be exported as the new value. */
@Composable
internal fun rememberQrArtwork(params: QrPreviewParams): QrArtwork {
    if (params.content.raw.isEmpty()) return QrArtwork()
    val (background, foreground) = studioQrColors()
    val colors = params.qrParams
    val symbol = remember(colors, background, foreground) {
        colors.copy(
            backgroundColor = colors.backgroundColor ?: background,
            foregroundColor = colors.foregroundColor ?: foreground,
        )
    }
    val context = LocalContext.current
    val direction = LocalLayoutDirection.current
    val textMeasurer = rememberTextMeasurer(cacheSize = 0)
    val textStyle = rememberTypography(params.descriptionFont).bodyLarge
    var lastFrame by remember { mutableStateOf<Bitmap?>(null) }
    // Plain QR codes need only one bitmap. Apply the outer radius when painting the paper.
    val plain = params.type == BarcodeType.QR_CODE && params.imageUri == null && params.description.isEmpty()
    val radius = if (plain) params.cornersSize * artworkDensity.density else 0f
    var code by remember(params.content.raw, params.type, params.heightRatio, symbol, radius) {
        mutableStateOf<Result<Bitmap>?>(null)
    }
    LaunchedEffect(params.content.raw, params.type, params.heightRatio, symbol, radius) {
        delay(90)
        code = runSuspendCatching {
            symbol.renderAsQr(params.content.raw, params.type, params.heightRatio, OUTPUT_WIDTH, radius)
        }
    }
    val bitmap = code?.getOrNull()
    var artwork by remember(bitmap, params, textStyle, direction) {
        mutableStateOf<Result<Bitmap>?>(null)
    }
    LaunchedEffect(bitmap, params, textStyle, direction) {
        if (bitmap == null) return@LaunchedEffect
        if (plain) {
            artwork = code
            lastFrame = bitmap
            return@LaunchedEffect
        }
        if (params.description.isNotEmpty() || lastFrame != null) delay(45)
        artwork = runSuspendCatching {
            withContext(Dispatchers.Default) {
                val header = params.imageUri?.let {
                    val result = context.imageLoader.execute(
                        ImageRequest.Builder(context).data(it).size(HEADER_SIZE)
                            .allowHardware(false).build()
                    )
                    requireNotNull(result.image).asPainter(context).centerCrop().roundCorners(0.2f)
                }
                composeArtwork(
                    bitmap, params, requireNotNull(symbol.backgroundColor),
                    textStyle.copy(
                        color = requireNotNull(symbol.foregroundColor),
                        textAlign = TextAlign.Center,
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Proportional,
                            trim = LineHeightStyle.Trim.None,
                            mode = LineHeightStyle.Mode.PerLine,
                        ),
                    ),
                    textMeasurer, direction, header,
                )
            }
        }
        lastFrame = artwork?.getOrNull()
    }
    val error = when (code?.exceptionOrNull() ?: artwork?.exceptionOrNull()) {
        null -> null
        is CaptionTooTall -> R.string.qr_studio_too_tall
        else -> R.string.qr_studio_invalid
    }
    val output = artwork?.getOrNull()
    return QrArtwork(if (error != null) null else output ?: lastFrame, output, error)
}

private class CaptionTooTall : Exception()

private fun composeArtwork(
    symbol: Bitmap,
    params: QrPreviewParams,
    background: Color,
    style: TextStyle,
    measurer: TextMeasurer,
    direction: LayoutDirection,
    header: Painter?,
): Bitmap {
    val width = symbol.width
    val headerHeight = if (header == null) 0 else HEADER_SIZE + TEXT_INSET
    val text = params.description.takeIf { it.isNotEmpty() }?.let {
        if (it.length > 8192) throw CaptionTooTall()
        measurer.measure(
            text = it,
            style = style,
            density = artworkDensity,
            layoutDirection = direction,
            constraints = Constraints.fixedWidth(width - 2 * TEXT_INSET),
        )
    }
    val height = headerHeight + symbol.height + (text?.let { it.size.height + TEXT_INSET } ?: 0)
    // Reject an unbounded paste instead of allocating an oversized texture or clipping the caption.
    if (height > 8192 || width.toLong() * height > 10_000_000) throw CaptionTooTall()
    if (height == symbol.height && params.cornersSize == 0) return symbol
    val result = createBitmap(width, height)
    val canvas = android.graphics.Canvas(result)
    val radius = params.cornersSize * artworkDensity.density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (header == null && text == null) {
        paint.shader = BitmapShader(symbol, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
        return result
    }
    paint.color = background.toArgb()
    canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, paint)
    val path = android.graphics.Path().apply {
        addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius, android.graphics.Path.Direction.CW)
    }
    canvas.clipPath(path)
    paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC)
    canvas.drawBitmap(symbol, 0f, headerHeight.toFloat(), paint)
    if (header != null) {
        canvas.save()
        canvas.translate((width - HEADER_SIZE) / 2f, TEXT_INSET.toFloat())
        CanvasDrawScope().draw(artworkDensity, direction, Canvas(canvas), Size(HEADER_SIZE.toFloat(), HEADER_SIZE.toFloat())) {
            with(header) { draw(size) }
        }
        canvas.restore()
    }
    if (text != null) {
        CanvasDrawScope().draw(artworkDensity, direction, Canvas(canvas), Size(width.toFloat(), height.toFloat())) {
            drawText(text, topLeft = Offset(TEXT_INSET.toFloat(), (headerHeight + symbol.height).toFloat()))
        }
    }
    return result
}
