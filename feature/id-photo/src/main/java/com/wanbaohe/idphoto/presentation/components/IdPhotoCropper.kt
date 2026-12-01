/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.wanbaohe.idphoto.presentation.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.cropper.ImageCropper
import com.smarttoolfactory.cropper.settings.CropDefaults
import com.smarttoolfactory.cropper.settings.CropProperties
import com.smarttoolfactory.cropper.util.drawWithLayer
import com.wanbaohe.idphoto.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * 证件照裁剪组件：
 * - 舞台背景恒为中性容器色，外围遮罩恒为半透明暗色 scrim，证件照底色严格限定在照片框内；
 * - 透明底色时在照片框内绘制灰白棋盘格，便于清晰识别抠图边缘；
 * - 仅在用户主动缩放/平移后回调 [onUserTransform]，避免初始化自动裁剪误触退出拦截。
 */
@Composable
fun IdPhotoCropper(
    bitmap: ImageBitmap?,
    cropProperties: CropProperties,
    isTransparentBackground: Boolean = false,
    onCropped: (Bitmap?, Long) -> Unit,
    cropTrigger: Long = 0L,
    showFaceGuide: Boolean = true,
    onUserTransform: () -> Unit = {},
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val scope = rememberCoroutineScope()
    var crop by remember { mutableStateOf(false) }
    var isCropping by remember { mutableStateOf(false) }
    var cropToken by remember { mutableStateOf(0L) }
    var hasInitialZoomEvent by remember(bitmap) { mutableStateOf(false) }

    val stageBackground = MaterialTheme.colorScheme.surfaceContainerLow
    val outerScrimColor = Color.Black.copy(alpha = 0.48f)
    val frameBorderColor = Color.White.copy(alpha = 0.82f)
    val checkerLight = MaterialTheme.colorScheme.surfaceContainerLowest
    val checkerDark = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(stageBackground)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTap() })
            },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            // 透明底时，在底层照片框范围内绘制棋盘格
            if (isTransparentBackground) {
                Canvas(
                    modifier = Modifier
                        .padding(contentPadding)
                        .fillMaxSize()
                ) {
                    val frame = computeOverlayRect(
                        canvasWidth = size.width,
                        canvasHeight = size.height,
                        aspect = cropProperties.aspectRatio.value,
                        coefficient = cropProperties.overlayRatio,
                    )
                    clipRect(
                        left = frame.left,
                        top = frame.top,
                        right = frame.left + frame.width,
                        bottom = frame.top + frame.height,
                    ) {
                        val cell = 10.dp.toPx()
                        val cols = (frame.width / cell).toInt() + 2
                        val rows = (frame.height / cell).toInt() + 2
                        for (row in 0 until rows) {
                            for (col in 0 until cols) {
                                drawRect(
                                    color = if ((row + col) % 2 == 0) checkerLight else checkerDark,
                                    topLeft = Offset(frame.left + col * cell, frame.top + row * cell),
                                    size = Size(cell, cell),
                                )
                            }
                        }
                    }
                }
            }

            ImageCropper(
                modifier = Modifier
                    .padding(contentPadding)
                    .fillMaxSize(),
                imageBitmap = bitmap,
                contentDescription = stringResource(R.string.id_photo_crop),
                cropProperties = cropProperties,
                cropStyle = CropDefaults.style(
                    drawGrid = false,
                    drawOverlay = false,
                    backgroundColor = Color.Transparent,
                ),
                onCropStart = { isCropping = true },
                onZoomChange = { _ ->
                    if (hasInitialZoomEvent) {
                        onUserTransform()
                    } else {
                        hasInitialZoomEvent = true
                    }
                },
                crop = crop,
                onCropSuccess = { croppedBitmap: ImageBitmap ->
                    scope.launch {
                        onCropped(croppedBitmap.asAndroidBitmap(), cropToken)
                        crop = false
                        isCropping = false
                    }
                }
            )

            Canvas(
                modifier = Modifier
                    .padding(contentPadding)
                    .fillMaxSize()
            ) {
                val frame = computeOverlayRect(
                    canvasWidth = size.width,
                    canvasHeight = size.height,
                    aspect = cropProperties.aspectRatio.value,
                    coefficient = cropProperties.overlayRatio,
                )

                // 外围半透明暗色遮罩，中间镂空只露出照片框
                drawWithLayer {
                    drawRect(outerScrimColor)
                    drawRect(
                        color = Color.Transparent,
                        topLeft = Offset(frame.left, frame.top),
                        size = Size(frame.width, frame.height),
                        blendMode = BlendMode.Clear,
                    )
                }

                // 轻巧清晰的照片框边线
                drawRect(
                    color = frameBorderColor,
                    topLeft = Offset(frame.left, frame.top),
                    size = Size(frame.width, frame.height),
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                if (showFaceGuide) {
                    clipRect(
                        left = frame.left,
                        top = frame.top,
                        right = frame.left + frame.width,
                        bottom = frame.top + frame.height,
                    ) {
                        val guideColor = Color.White.copy(alpha = 0.24f)
                        val guideStroke = Stroke(width = 1.25.dp.toPx())
                        val guideWidth = frame.width * 0.62f
                        val guideCenterX = frame.left + frame.width / 2f

                        val headRadius = frame.width.coerceAtMost(frame.height) * 0.16f
                        val headCenter = Offset(
                            x = guideCenterX,
                            y = frame.top + frame.height * 0.30f,
                        )
                        drawCircle(
                            color = guideColor,
                            radius = headRadius,
                            center = headCenter,
                            style = guideStroke,
                        )

                        val shouldersTop = frame.top + frame.height * 0.50f
                        val shouldersHeight = frame.height * 0.42f
                        val shouldersLeft = guideCenterX - guideWidth / 2f
                        drawRoundRect(
                            color = guideColor,
                            topLeft = Offset(shouldersLeft, shouldersTop),
                            size = Size(guideWidth, shouldersHeight),
                            cornerRadius = CornerRadius(
                                x = guideWidth * 0.28f,
                                y = guideWidth * 0.28f,
                            ),
                            style = guideStroke,
                        )
                    }
                }
            }
        } else {
            Text(
                text = stringResource(R.string.id_photo_select_image_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    LaunchedEffect(bitmap, cropProperties.aspectRatio, cropTrigger) {
        if (bitmap != null) {
            while (isCropping) {
                delay(16)
            }
            cropToken = if (cropTrigger != 0L) cropTrigger else System.nanoTime()
            crop = false
            yield()
            crop = true
        }
    }
}

private data class OverlayFrame(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

private fun computeOverlayRect(
    canvasWidth: Float,
    canvasHeight: Float,
    aspect: Float,
    coefficient: Float,
): OverlayFrame {
    val safeAspect = aspect.coerceIn(0.2f, 5f)
    val overlayWidthMax = canvasWidth * coefficient
    val overlayHeightMax = canvasHeight * coefficient

    var overlayWidth = overlayWidthMax
    var overlayHeight = overlayWidthMax / safeAspect
    if (overlayHeight > overlayHeightMax) {
        overlayHeight = overlayHeightMax
        overlayWidth = overlayHeight * safeAspect
    }
    return OverlayFrame(
        left = (canvasWidth - overlayWidth) / 2f,
        top = (canvasHeight - overlayHeight) / 2f,
        width = overlayWidth,
        height = overlayHeight,
    )
}
