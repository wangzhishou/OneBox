/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.core.ui.widget.other

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.graphics.createBitmap
import coil3.compose.asPainter
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.core.graphics.withTranslation
import io.github.alexzhirkevich.qrose.options.QrCodeMatrix
import io.github.alexzhirkevich.qrose.options.QrCodeShape
import com.google.zxing.BarcodeFormat
import com.t8rin.imagetoolbox.core.domain.utils.runSuspendCatching
import com.t8rin.imagetoolbox.core.resources.shapes.ArrowShape
import com.t8rin.imagetoolbox.core.resources.shapes.BookmarkShape
import com.t8rin.imagetoolbox.core.resources.shapes.BurgerShape
import com.t8rin.imagetoolbox.core.resources.shapes.CloverShape
import com.t8rin.imagetoolbox.core.resources.shapes.DropletShape
import com.t8rin.imagetoolbox.core.resources.shapes.EggShape
import com.t8rin.imagetoolbox.core.resources.shapes.ExplosionShape
import com.t8rin.imagetoolbox.core.resources.shapes.MapShape
import com.t8rin.imagetoolbox.core.resources.shapes.MaterialStarShape
import com.t8rin.imagetoolbox.core.resources.shapes.OctagonShape
import com.t8rin.imagetoolbox.core.resources.shapes.OvalShape
import com.t8rin.imagetoolbox.core.resources.shapes.PentagonShape
import com.t8rin.imagetoolbox.core.resources.shapes.PillShape
import com.t8rin.imagetoolbox.core.resources.shapes.ShieldShape
import com.t8rin.imagetoolbox.core.resources.shapes.ShurikenShape
import com.t8rin.imagetoolbox.core.resources.shapes.SmallMaterialStarShape
import com.t8rin.imagetoolbox.core.resources.shapes.SquircleShape
import com.t8rin.imagetoolbox.core.settings.presentation.model.IconShape
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.utils.toShape
import com.wanbaohe.core.ui.utils.painter.centerCrop
import com.wanbaohe.core.ui.utils.painter.roundCorners
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.shimmer
import com.wanbaohe.core.ui.widget.other.QrCodeParams.BallShape.Shaped
import com.t8rin.imagetoolbox.core.utils.appContext
import com.t8rin.imagetoolbox.core.utils.generateQrBitmap
import io.github.alexzhirkevich.qrose.QrCodePainter
import io.github.alexzhirkevich.qrose.options.Neighbors
import io.github.alexzhirkevich.qrose.options.QrBallShape
import io.github.alexzhirkevich.qrose.options.QrBrush
import io.github.alexzhirkevich.qrose.options.QrColors
import io.github.alexzhirkevich.qrose.options.QrErrorCorrectionLevel
import io.github.alexzhirkevich.qrose.options.QrFrameShape
import io.github.alexzhirkevich.qrose.options.QrLogo
import io.github.alexzhirkevich.qrose.options.QrLogoPadding
import io.github.alexzhirkevich.qrose.options.QrLogoShape
import io.github.alexzhirkevich.qrose.options.QrOptions
import io.github.alexzhirkevich.qrose.options.QrPixelShape
import io.github.alexzhirkevich.qrose.options.QrShapes
import io.github.alexzhirkevich.qrose.options.circle
import io.github.alexzhirkevich.qrose.options.cutCorners
import io.github.alexzhirkevich.qrose.options.horizontalLines
import io.github.alexzhirkevich.qrose.options.roundCorners
import io.github.alexzhirkevich.qrose.options.solid
import io.github.alexzhirkevich.qrose.options.square
import io.github.alexzhirkevich.qrose.options.verticalLines
import io.github.alexzhirkevich.qrose.qrcode.MaskPattern
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Creates a [Painter] that draws a QR code for the given [content].
 * The [size] parameter defines the size of the QR code in dp.
 * The [padding] parameter defines the padding of the QR code in dp.
 */
@Composable
private fun rememberBarcodePainter(
    content: String,
    params: BarcodeParams,
    onLoading: () -> Unit = {},
    onSuccess: () -> Unit = {},
    onFailure: (Throwable) -> Unit = {}
): Painter = when (params) {
    is BarcodeParams.Barcode -> {
        val width = params.width
        val height = params.height
        val foregroundColor = params.foregroundColor
        val backgroundColor = params.backgroundColor
        val type = params.type

        val density = LocalDensity.current
        val widthPx = with(density) { width.roundToPx() }
        val heightPx = with(density) { height.roundToPx() }
        val paddingPx = with(density) { 0.dp.roundToPx() }

        val bitmapState = remember(content) {
            mutableStateOf<Bitmap?>(null)
        }

        // Use dependency on 'content' to re-trigger the effect when content changes
        LaunchedEffect(
            content,
            type,
            widthPx,
            heightPx,
            foregroundColor,
            backgroundColor
        ) {
            onLoading()
            delay(50)

            if (content.isNotEmpty()) {
                bitmapState.value = runSuspendCatching {
                    generateQrBitmap(
                        content = content,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        paddingPx = paddingPx,
                        foregroundColor = foregroundColor,
                        backgroundColor = backgroundColor,
                        format = type.zxingFormat
                    )
                }.onFailure(onFailure).getOrNull()
            } else {
                bitmapState.value = null
            }

            if (bitmapState.value != null) onSuccess()
        }

        val bitmap = bitmapState.value ?: createDefaultBitmap(widthPx, heightPx)

        remember(bitmap) {
            bitmap?.asImageBitmap()?.let {
                BitmapPainter(it)
            } ?: EmptyPainter(widthPx, heightPx)
        }
    }

    is BarcodeParams.Qr -> {
        rememberQrCodePainter(
            data = content,
            options = params.options,
            onSuccess = onSuccess,
            onFailure = {
                onLoading()
                onFailure(it)
            }
        )
    }
}

private sealed interface BarcodeParams {
    data class Qr(
        val options: QrOptions
    ) : BarcodeParams

    data class Barcode(
        val width: Dp = 150.dp,
        val height: Dp = width,
        val type: BarcodeType,
        val foregroundColor: Color,
        val backgroundColor: Color,
    ) : BarcodeParams {
        init {
            check(width >= 0.dp && height >= 0.dp) { "Size must be non negative" }
        }
    }
}

private class EmptyPainter(
    private val widthPx: Int,
    private val heightPx: Int
) : Painter() {
    override val intrinsicSize: Size
        get() = Size(widthPx.toFloat(), heightPx.toFloat())

    override fun DrawScope.onDraw() = Unit
}

/**
 * Creates a default bitmap with the given [widthPx], [heightPx].
 * The bitmap is transparent.
 * This is used as a fallback if the QR code could not be generated.
 * The bitmap is created on the UI thread.
 */
private fun createDefaultBitmap(
    widthPx: Int,
    heightPx: Int
): Bitmap? {
    return if (widthPx > 0 && heightPx > 0) {
        createBitmap(widthPx, heightPx).apply {
            eraseColor(Color.Transparent.toArgb())
        }
    } else null
}

data class QrCodeParams(
    val foregroundColor: Color? = null,
    val backgroundColor: Color? = null,
    val logo: Any? = null,
    val logoPadding: Float = 0.25f,
    val logoSize: Float = 0.2f,
    val logoCorners: Float = 0f,
    val pixelShape: PixelShape = PixelShape.Square,
    val frameShape: FrameShape = FrameShape.Square,
    val ballShape: BallShape = BallShape.Square,
    val errorCorrectionLevel: ErrorCorrectionLevel = ErrorCorrectionLevel.Auto,
    val maskPattern: MaskPattern = MaskPattern.Auto
) {
    sealed interface PixelShape {
        sealed interface Predefined : PixelShape

        data object Square : Predefined
        data object RoundSquare : Predefined
        data object Circle : Predefined
        data object Vertical : Predefined
        data object Horizontal : Predefined

        data object Random : PixelShape
        data class Shaped(val shape: Shape) : PixelShape

        companion object {
            val entries by lazy {
                listOf(
                    Random,
                    Square,
                    RoundSquare,
                    Circle,
                    Vertical,
                    Horizontal,
                ) + IconShape.entriesNoRandom.map { Shaped(it.shape) }
            }
        }
    }

    sealed interface FrameShape {
        data class Corners(
            val percent: Float,
            val sides: List<CornerSide> = CornerSide.entries,
            val isCut: Boolean = false
        ) : FrameShape {
            enum class CornerSide {
                TopLeft, TopRight, BottomRight, BottomLeft
            }

            val topLeft = CornerSide.TopLeft in sides
            val topRight = CornerSide.TopRight in sides
            val bottomLeft = CornerSide.BottomLeft in sides
            val bottomRight = CornerSide.BottomRight in sides
        }

        companion object {
            val Square = Corners(0.00f)
            val Circle = Corners(0.50f)

            val entries: List<FrameShape> by lazy {
                listOf(
                    Square,
                    Corners(0.25f),
                    Circle,
                    Corners(0.05f),
                    Corners(0.10f),
                    Corners(0.15f),
                    Corners(0.20f),
                    Corners(0.30f),
                    Corners(0.35f),
                    Corners(0.40f),
                    Corners(0.45f),
                    Corners(
                        percent = 0.05f,
                        isCut = true
                    ),
                    Corners(
                        percent = 0.10f,
                        isCut = true
                    ),
                    Corners(
                        percent = 0.15f,
                        isCut = true
                    ),
                    Corners(
                        percent = 0.20f,
                        isCut = true
                    ),
                    Corners(
                        percent = 0.25f,
                        isCut = true
                    ),
                    Corners(
                        percent = 0.30f,
                        isCut = true
                    ),
                    Corners(
                        percent = 0.35f,
                        isCut = true
                    ),
                )
            }
        }
    }

    sealed interface BallShape {
        sealed interface Predefined : BallShape

        data object Square : Predefined
        data object Circle : Predefined

        data class Shaped(val shape: Shape) : BallShape

        companion object {
            val entries by lazy {
                listOf(
                    Square,
                    Circle,
                ) + listOf(
                    Shaped(SquircleShape),
                    Shaped(CutCornerShape(25)),
                    Shaped(CutCornerShape(35)),
                    Shaped(CutCornerShape(50)),
                    Shaped(RoundedCornerShape(15)),
                    Shaped(RoundedCornerShape(25)),
                    Shaped(RoundedCornerShape(35)),
                    Shaped(RoundedCornerShape(45)),
                    Shaped(CloverShape),
                    Shaped(MaterialStarShape),
                    Shaped(SmallMaterialStarShape),
                    Shaped(BookmarkShape),
                    Shaped(PillShape),
                    Shaped(BurgerShape),
                    Shaped(OvalShape),
                    Shaped(ShieldShape),
                    Shaped(EggShape),
                    Shaped(DropletShape),
                    Shaped(ArrowShape),
                    Shaped(PentagonShape),
                    Shaped(OctagonShape),
                    Shaped(ShurikenShape),
                    Shaped(ExplosionShape),
                    Shaped(MapShape),
                ) + listOf(
                    MaterialShapes.Slanted,
                    MaterialShapes.Arch,
                    MaterialShapes.Oval,
                    MaterialShapes.Diamond,
                    MaterialShapes.Gem,
                    MaterialShapes.Sunny,
                    MaterialShapes.VerySunny,
                    MaterialShapes.Cookie4Sided,
                    MaterialShapes.Cookie6Sided,
                    MaterialShapes.Cookie9Sided,
                    MaterialShapes.Cookie12Sided,
                    MaterialShapes.Ghostish,
                    MaterialShapes.Clover4Leaf,
                    MaterialShapes.Clover8Leaf,
                    MaterialShapes.Burst,
                    MaterialShapes.SoftBurst,
                    MaterialShapes.SoftBoom,
                    MaterialShapes.Flower,
                    MaterialShapes.Puffy,
                    MaterialShapes.PuffyDiamond,
                    MaterialShapes.PixelCircle
                ).map {
                    Shaped(it.toShape())
                }
            }
        }
    }

    enum class ErrorCorrectionLevel {
        Auto, L, M, Q, H
    }

    enum class MaskPattern {
        Auto,
        P_000,
        P_001,
        P_010,
        P_011,
        P_100,
        P_101,
        P_110,
        P_111
    }
}

@Composable
fun defaultQrColors(): Pair<Color, Color> {
    val settingsState = LocalSettingsState.current

    val backgroundColor = if (settingsState.isNightMode) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    val foregroundColor = if (settingsState.isNightMode) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    return remember(backgroundColor, foregroundColor) {
        backgroundColor to foregroundColor
    }
}

@Composable
fun QrCode(
    content: String,
    modifier: Modifier,
    cornerRadius: Dp = 4.dp,
    heightRatio: Float = 2f,
    qrParams: QrCodeParams,
    type: BarcodeType = BarcodeType.QR_CODE,
    onFailure: (Throwable) -> Unit = {},
    onSuccess: () -> Unit = {},
) {
    val context = LocalContext.current

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val width = min(this.maxWidth, maxHeight)
        val height = animateDpAsState(
            if (type.isSquare && type != BarcodeType.DATA_MATRIX) width else width / heightRatio
        ).value

        val (bg, fg) = defaultQrColors()

        val backgroundColor = qrParams.backgroundColor ?: bg

        val foregroundColor = qrParams.foregroundColor ?: fg

        var isLoading by remember {
            mutableStateOf(true)
        }

        var logoPainterRaw by remember(qrParams.logo) {
            mutableStateOf<Painter?>(null)
        }

        val logoPainter = remember(logoPainterRaw, qrParams.logoCorners) {
            logoPainterRaw?.roundCorners(qrParams.logoCorners)
        }

        LaunchedEffect(qrParams.logo) {
            val logo = qrParams.logo ?: return@LaunchedEffect
            logoPainterRaw = context.imageLoader.execute(
                ImageRequest.Builder(context)
                    .data(logo)
                    .size(1024)
                    .build()
            ).image?.asPainter(context)?.centerCrop()
        }

        val density = LocalDensity.current

        val params by remember(
            width,
            height,
            type,
            foregroundColor,
            backgroundColor,
            qrParams,
            logoPainter,
            density
        ) {
            derivedStateOf {
                when (type) {
                    BarcodeType.QR_CODE -> {
                        BarcodeParams.Qr(
                            qrParams.options(foregroundColor, backgroundColor, logoPainter, density)
                        )
                    }

                    else -> {
                        BarcodeParams.Barcode(
                            width = width,
                            height = height,
                            foregroundColor = foregroundColor,
                            backgroundColor = backgroundColor,
                            type = type,
                        )
                    }
                }
            }
        }

        val painter = rememberBarcodePainter(
            content = content,
            params = params,
            onLoading = {
                isLoading = true
            },
            onSuccess = {
                isLoading = false
                onSuccess()
            },
            onFailure = onFailure
        )

        val padding = 16.dp

        Picture(
            model = painter,
            modifier = Modifier
                .size(
                    width = width,
                    height = height
                )
                .clip(RoundedCornerShape(cornerRadius))
                .background(backgroundColor)
                .padding(padding)
                .alpha(
                    animateFloatAsState(
                        targetValue = if (isLoading) 0f else 1f,
                        animationSpec = tween(500)
                    ).value
                ),
            contentDescription = null
        )

        Box(
            modifier = Modifier
                .size(
                    width = width,
                    height = height
                )
                .clip(RoundedCornerShape((cornerRadius - 1.dp).coerceAtLeast(0.dp)))
                .shimmer(isLoading)
        )
    }
}

private fun QrCodeParams.options(
    foreground: Color,
    background: Color,
    logoPainter: Painter?,
    density: Density,
    code: QrCodeShape = QrCodeShape.Default,
) = QrOptions(
    colors = QrColors(
        dark = QrBrush.solid(foreground),
        light = QrBrush.solid(background),
        ball = QrBrush.solid(foreground),
        frame = QrBrush.solid(foreground),
        background = QrBrush.solid(background),
    ),
    logo = logoPainter?.let {
        QrLogo(
            painter = it,
            shape = QrLogoShape.roundCorners(logoCorners),
            padding = QrLogoPadding.Natural(logoPadding),
            size = logoSize,
        )
    } ?: QrLogo(),
    shapes = QrShapes(
        code = code,
        darkPixel = pixelShape.toLib(density),
        frame = frameShape.toLib(),
        ball = ballShape.toLib(density),
    ),
    errorCorrectionLevel = errorCorrectionLevel.toLib(),
    maskPattern = maskPattern.toLib(),
)

// Observe the encoded matrix once, including the actual error correction chosen for the logo.
private class MatrixDimensions : QrCodeShape by QrCodeShape.Default {
    var modules = 0
        private set

    override fun QrCodeMatrix.transform(): QrCodeMatrix {
        modules = size
        return this
    }
}

/** Render the editor symbol at output resolution, independent of screen density and insets. */
suspend fun QrCodeParams.renderAsQr(
    content: String,
    type: BarcodeType,
    heightRatio: Float,
    widthPx: Int,
    qrCornerRadiusPx: Float,
): Bitmap = withContext(Dispatchers.Default) {
    val fg = requireNotNull(foregroundColor)
    val bg = requireNotNull(backgroundColor)
    val height = if (type.isSquare && type != BarcodeType.DATA_MATRIX) widthPx
        else (widthPx / heightRatio).roundToInt()

    if (type != BarcodeType.QR_CODE) {
        val margin = height / 20
        val bars = generateQrBitmap(
            content = content,
            widthPx = widthPx - margin * 2,
            heightPx = height - margin * 2,
            paddingPx = if (type.isSquare || type == BarcodeType.PDF_417) 0 else 20,
            foregroundColor = fg,
            backgroundColor = bg,
            format = type.zxingFormat,
        )
        // Some writers return a smaller (PDF417) or wider matrix. Never crop or stretch it.
        return@withContext createBitmap(maxOf(widthPx, bars.width + margin * 2),
            maxOf(height, bars.height + margin * 2)).apply {
            eraseColor(bg.toArgb())
            android.graphics.Canvas(this).drawBitmap(
                bars, ((width - bars.width) / 2).toFloat(), ((this.height - bars.height) / 2).toFloat(), null
            )
        }
    }

    val logoPainter = logo?.let {
        val image = appContext.imageLoader.execute(
            ImageRequest.Builder(appContext)
                .data(it)
                .size(1024)
                .allowHardware(false)
                .build()
        )
        requireNotNull(image.image).asPainter(appContext).centerCrop().roundCorners(logoCorners)
    }
    val matrix = MatrixDimensions()
    val painter = QrCodePainter(
        data = content,
        options = options(fg, Color.Transparent, logoPainter, Density(1f), matrix),
        onSuccess = {},
        onFailure = { throw it },
    )
    // Integer module pitch keeps edges sharp and guarantees four clear modules on each side.
    val pitch = widthPx / (matrix.modules + 8)
    require(pitch > 0 && matrix.modules > 0)
    val side = matrix.modules * pitch
    val inset = ((widthPx - side) / 2).toFloat()
    createBitmap(widthPx, widthPx).apply {
        val canvas = android.graphics.Canvas(this)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = bg.toArgb() }
        canvas.drawRoundRect(0f, 0f, widthPx.toFloat(), widthPx.toFloat(), qrCornerRadiusPx, qrCornerRadiusPx, paint)
        canvas.withTranslation(inset, inset) {
            CanvasDrawScope().draw(
                density = Density(1f),
                layoutDirection = LayoutDirection.Ltr,
                canvas = androidx.compose.ui.graphics.Canvas(canvas),
                size = Size(side.toFloat(), side.toFloat()),
            ) {
                with(painter) { draw(size) }
            }
        }
    }
}

private fun pixelShape(
    density: Density,
    shape: () -> Shape
) = QrPixelShape { size, _ ->
    apply {
        addOutline(
            shape().createOutline(
                size = Size(size, size),
                layoutDirection = LayoutDirection.Ltr,
                density = density
            )
        )
    }
}

private fun Shape.toBallShape(density: Density) = object : QrBallShape {
    override fun Path.path(
        size: Float,
        neighbors: Neighbors
    ): Path = apply {
        addOutline(
            createOutline(
                size = Size(size, size),
                layoutDirection = LayoutDirection.Ltr,
                density = density
            )
        )
    }
}

private fun QrCodeParams.BallShape.toLib(density: Density): QrBallShape = when (this) {
    QrCodeParams.BallShape.Square -> QrBallShape.square()
    QrCodeParams.BallShape.Circle -> QrBallShape.circle()
    is Shaped -> shape.toBallShape(density)
}

private fun QrCodeParams.FrameShape.toLib(): QrFrameShape = when (this) {
    is QrCodeParams.FrameShape.Corners -> {
        if (isCut) {
            QrFrameShape.cutCorners(
                corner = percent,
                topLeft = topLeft,
                topRight = topRight,
                bottomLeft = bottomLeft,
                bottomRight = bottomRight
            )
        } else {
            QrFrameShape.roundCorners(
                corner = percent,
                topLeft = topLeft,
                topRight = topRight,
                bottomLeft = bottomLeft,
                bottomRight = bottomRight
            )
        }
    }
}

private fun QrCodeParams.PixelShape.toLib(density: Density): QrPixelShape = when (this) {
    QrCodeParams.PixelShape.Square -> QrPixelShape.square()
    QrCodeParams.PixelShape.RoundSquare -> QrPixelShape.roundCorners()
    QrCodeParams.PixelShape.Circle -> QrPixelShape.circle()
    QrCodeParams.PixelShape.Vertical -> QrPixelShape.verticalLines()
    QrCodeParams.PixelShape.Horizontal -> QrPixelShape.horizontalLines()
    QrCodeParams.PixelShape.Random -> pixelShape(density) { IconShape.entriesNoRandom.random().shape }
    is QrCodeParams.PixelShape.Shaped -> pixelShape(density) { shape }
}

private fun QrCodeParams.ErrorCorrectionLevel.toLib(): QrErrorCorrectionLevel = when (this) {
    QrCodeParams.ErrorCorrectionLevel.Auto -> QrErrorCorrectionLevel.Auto
    QrCodeParams.ErrorCorrectionLevel.L -> QrErrorCorrectionLevel.Low
    QrCodeParams.ErrorCorrectionLevel.M -> QrErrorCorrectionLevel.Medium
    QrCodeParams.ErrorCorrectionLevel.Q -> QrErrorCorrectionLevel.MediumHigh
    QrCodeParams.ErrorCorrectionLevel.H -> QrErrorCorrectionLevel.High
}

private fun QrCodeParams.MaskPattern.toLib(): MaskPattern? = when (this) {
    QrCodeParams.MaskPattern.Auto -> null
    QrCodeParams.MaskPattern.P_000 -> MaskPattern.PATTERN000
    QrCodeParams.MaskPattern.P_001 -> MaskPattern.PATTERN001
    QrCodeParams.MaskPattern.P_010 -> MaskPattern.PATTERN010
    QrCodeParams.MaskPattern.P_011 -> MaskPattern.PATTERN011
    QrCodeParams.MaskPattern.P_100 -> MaskPattern.PATTERN100
    QrCodeParams.MaskPattern.P_101 -> MaskPattern.PATTERN101
    QrCodeParams.MaskPattern.P_110 -> MaskPattern.PATTERN110
    QrCodeParams.MaskPattern.P_111 -> MaskPattern.PATTERN111
}


enum class BarcodeType(
    internal val zxingFormat: BarcodeFormat,
    val isSquare: Boolean
) {
    QR_CODE(BarcodeFormat.QR_CODE, true),
    AZTEC(BarcodeFormat.AZTEC, true),
    CODABAR(BarcodeFormat.CODABAR, false),
    CODE_39(BarcodeFormat.CODE_39, false),
    CODE_93(BarcodeFormat.CODE_93, false),
    CODE_128(BarcodeFormat.CODE_128, false),
    DATA_MATRIX(BarcodeFormat.DATA_MATRIX, true),
    EAN_8(BarcodeFormat.EAN_8, false),
    EAN_13(BarcodeFormat.EAN_13, false),
    ITF(BarcodeFormat.ITF, false),
    PDF_417(BarcodeFormat.PDF_417, false),
    UPC_A(BarcodeFormat.UPC_A, false),
    UPC_E(BarcodeFormat.UPC_E, false)
}