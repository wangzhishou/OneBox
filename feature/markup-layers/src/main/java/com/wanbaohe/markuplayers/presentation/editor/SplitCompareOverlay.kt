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

package com.wanbaohe.markuplayers.presentation.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons as MaterialIcons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.R
import kotlin.math.roundToInt

/**
 * 分屏拉杆原图对比覆盖层：左侧裁剪显示原图，右侧透出下方实时编辑画布（含图层/滤镜/调色）。
 * 支持水平拖动分界线实时对比。
 */
@Composable
internal fun SplitCompareOverlay(
    originalBitmap: Bitmap,
    splitFraction: Float,
    onSplitChange: (Float) -> Unit,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    modifier: Modifier = Modifier,
) {
    val imageBitmap = remember(originalBitmap) { originalBitmap.asImageBitmap() }
    val density = LocalDensity.current
    val handleSizePx = with(density) { 32.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(canvasWidthPx) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    if (canvasWidthPx > 0f) {
                        onSplitChange((splitFraction + dragAmount / canvasWidthPx).coerceIn(0.05f, 0.95f))
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val splitX = size.width * splitFraction
            // 左侧绘制原图
            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                )
            }
            // 分界竖线
            drawLine(
                color = Color.White,
                start = Offset(splitX, 0f),
                end = Offset(splitX, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
        // 中央拖拽圆柄
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (canvasWidthPx * splitFraction - handleSizePx / 2f).roundToInt(),
                        y = (canvasHeightPx / 2f - handleSizePx / 2f).roundToInt()
                    )
                }
                .size(32.dp)
                .background(Color(0xDDFFFFFF), CircleShape)
        ) {
            Icon(
                imageVector = MaterialIcons.Outlined.Code,
                contentDescription = null,
                tint = Color(0xFF1F1F1F),
                modifier = Modifier.size(18.dp)
            )
        }
        // 左上原图 / 右上效果标签
        Text(
            text = stringResource(R.string.markup_compare_original_label),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .background(Color(0x99000000), ShapeDefaults.small)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
        Text(
            text = stringResource(R.string.markup_compare_edited_label),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .background(Color(0x99000000), ShapeDefaults.small)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
