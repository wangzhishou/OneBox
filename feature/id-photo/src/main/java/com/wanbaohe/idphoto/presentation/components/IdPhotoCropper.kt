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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wanbaohe.idphoto.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 证件照裁剪组件（纯 Compose 实现，零第三方裁剪库依赖）：
 * - 固定居中证件照比例框，支持双指缩放与单指平移底图，边界自动贴合照片框防露白；
 * - 舞台背景恒为中性容器色，外围遮罩恒为半透明暗色 scrim，证件照底色严格限定在照片框内；
 * - 透明底色时在照片框内绘制灰白棋盘格，便于清晰识别抠图边缘；
 * - 仅在用户主动缩放/平移后回调 [onUserTransform]，避免初始化自动裁剪误触退出拦截。
 */
@Composable
fun IdPhotoCropper(
    bitmap: ImageBitmap?,
    aspectRatio: Float,
    overlayRatio: Float = 0.9f,
    isTransparentBackground: Boolean = false,
    onCropped: (Bitmap?, Long) -> Unit,
    cropTrigger: Long = 0L,
    showFaceGuide: Boolean = true,
    onUserTransform: () -> Unit = {},
    onTap: () -> Unit = {},
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val stageBackground = MaterialTheme.colorScheme.surfaceContainerLow
    val outerScrimColor = Color.Black.copy(alpha = 0.48f)
    val frameBorderColor = Color.White.copy(alpha = 0.82f)
    val checkerLight = MaterialTheme.colorScheme.surfaceContainerLowest
    val checkerDark = MaterialTheme.colorScheme.surfaceContainerHigh

    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnUserTransform by rememberUpdatedState(onUserTransform)
    val currentOnCropped by rememberUpdatedState(onCropped)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(stageBackground),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            BoxWithConstraints(
                modifier = Modifier
                    .padding(contentPadding)
                    .fillMaxSize()
                    .clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                val density = LocalDensity.current
                val canvasWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val canvasHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val frame = remember(canvasWidth, canvasHeight, aspectRatio, overlayRatio) {
                    computeOverlayRect(
                        canvasWidth = canvasWidth,
                        canvasHeight = canvasHeight,
                        aspect = aspectRatio,
                        coefficient = overlayRatio,
                    )
                }
                val baseScale = remember(bitmap.width, bitmap.height, frame) {
                    max(
                        frame.width / bitmap.width.coerceAtLeast(1),
                        frame.height / bitmap.height.coerceAtLeast(1),
                    )
                }

                var zoom by remember(bitmap, aspectRatio) { mutableFloatStateOf(1f) }
                var pan by remember(bitmap, aspectRatio) { mutableStateOf(Offset.Zero) }
                val currentFrame by rememberUpdatedState(frame)
                val currentBaseScale by rememberUpdatedState(baseScale)
                val tapSlopPx = with(density) { 8.dp.toPx() }

                // 透明底时，在底层照片框范围内绘制棋盘格
                if (isTransparentBackground) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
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

                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.id_photo_crop),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(
                            width = with(density) { (bitmap.width * baseScale).toDp() },
                            height = with(density) { (bitmap.height * baseScale).toDp() },
                        )
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        },
                )

                // 外围暗色遮罩 + 照片框边线 + 人像参考线 + 缩放平移手势
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(bitmap, aspectRatio) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                var moved = false
                                var totalDrag = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val gestureZoom = event.calculateZoom()
                                    val gesturePan = event.calculatePan()
                                    if (gestureZoom != 1f || gesturePan != Offset.Zero) {
                                        totalDrag += gesturePan.getDistance()
                                        if (gestureZoom != 1f || totalDrag > tapSlopPx) {
                                            moved = true
                                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                                            val nextPan = constrainIdPhotoPan(
                                                pan = pan + gesturePan,
                                                bitmapWidth = bitmap.width,
                                                bitmapHeight = bitmap.height,
                                                frame = currentFrame,
                                                totalScale = currentBaseScale * nextZoom,
                                            )
                                            if (nextZoom != zoom || nextPan != pan) {
                                                zoom = nextZoom
                                                pan = nextPan
                                                currentOnUserTransform()
                                            }
                                            event.changes.forEach { change ->
                                                if (change.positionChange() != Offset.Zero) change.consume()
                                            }
                                        }
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                                if (!moved) {
                                    currentOnTap()
                                }
                            }
                        },
                ) {
                    val right = frame.left + frame.width
                    val bottom = frame.top + frame.height

                    // 四条外围暗色遮罩，避免离屏 Layer 开销
                    drawRect(outerScrimColor, topLeft = Offset.Zero, size = Size(size.width, frame.top))
                    drawRect(
                        outerScrimColor,
                        topLeft = Offset(0f, bottom),
                        size = Size(size.width, (size.height - bottom).coerceAtLeast(0f)),
                    )
                    drawRect(
                        outerScrimColor,
                        topLeft = Offset(0f, frame.top),
                        size = Size(frame.left, frame.height),
                    )
                    drawRect(
                        outerScrimColor,
                        topLeft = Offset(right, frame.top),
                        size = Size((size.width - right).coerceAtLeast(0f), frame.height),
                    )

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
                            right = right,
                            bottom = bottom,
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

                // 窗口尺寸或旋转变化时重新收敛 pan，防止贴边露白
                LaunchedEffect(frame, baseScale, zoom, bitmap) {
                    val constrained = constrainIdPhotoPan(
                        pan = pan,
                        bitmapWidth = bitmap.width,
                        bitmapHeight = bitmap.height,
                        frame = frame,
                        totalScale = baseScale * zoom,
                    )
                    if (constrained != pan) pan = constrained
                }

                LaunchedEffect(bitmap, aspectRatio, cropTrigger, frame, baseScale) {
                    val token = if (cropTrigger != 0L) cropTrigger else System.nanoTime()
                    val effectivePan = constrainIdPhotoPan(
                        pan = pan,
                        bitmapWidth = bitmap.width,
                        bitmapHeight = bitmap.height,
                        frame = frame,
                        totalScale = baseScale * zoom,
                    )
                    val cropped = withContext(Dispatchers.Default) {
                        cropVisibleRegion(
                            source = bitmap.asAndroidBitmap(),
                            frame = frame,
                            totalScale = baseScale * zoom,
                            pan = effectivePan,
                        )
                    }
                    currentOnCropped(cropped, token)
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
}

private fun constrainIdPhotoPan(
    pan: Offset,
    bitmapWidth: Int,
    bitmapHeight: Int,
    frame: OverlayFrame,
    totalScale: Float,
): Offset {
    val maxPanX = ((bitmapWidth * totalScale - frame.width) / 2f).coerceAtLeast(0f)
    val maxPanY = ((bitmapHeight * totalScale - frame.height) / 2f).coerceAtLeast(0f)
    return Offset(
        x = pan.x.coerceIn(-maxPanX, maxPanX),
        y = pan.y.coerceIn(-maxPanY, maxPanY),
    )
}

private fun cropVisibleRegion(
    source: Bitmap,
    frame: OverlayFrame,
    totalScale: Float,
    pan: Offset,
): Bitmap {
    if (totalScale <= 0f || source.isRecycled) return source
    val srcCenterX = source.width / 2f - pan.x / totalScale
    val srcCenterY = source.height / 2f - pan.y / totalScale
    val srcWidth = (frame.width / totalScale).coerceIn(1f, source.width.toFloat())
    val srcHeight = (frame.height / totalScale).coerceIn(1f, source.height.toFloat())
    val left = (srcCenterX - srcWidth / 2f).roundToInt().coerceIn(0, source.width - 1)
    val top = (srcCenterY - srcHeight / 2f).roundToInt().coerceIn(0, source.height - 1)
    val width = srcWidth.roundToInt().coerceIn(1, source.width - left)
    val height = srcHeight.roundToInt().coerceIn(1, source.height - top)
    return Bitmap.createBitmap(source, left, top, width, height)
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
