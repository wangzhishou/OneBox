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

package com.shifenmiao.demo.iconaudit

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath

/**
 * 图标在 24×24 基准坐标系下的审查结果。
 *
 * 边距/占用尺寸全部归一化到 24 单位，方便和关键线规范直接比较：
 * - 正方形 18×18（边距 3）
 * - 圆形 20×20（边距 2）
 * - 竖矩形 16×20（左右 4 / 上下 2）
 * - 横矩形 20×16（左右 2 / 上下 4）
 * - 斜线/尖角 22×22（边距 ≥1）
 */
data class VectorAuditResult(
    val width24: Float,
    val height24: Float,
    val marginLeft24: Float,
    val marginTop24: Float,
    val marginRight24: Float,
    val marginBottom24: Float,
    val viewportWidth: Float,
    val viewportHeight: Float,
    val strokeWidths: Set<Float>,
) {
    val minMargin24: Float =
        minOf(marginLeft24, marginTop24, marginRight24, marginBottom24)

    /** 视口非 24×24（M3 图标常见 960 视口） */
    val isNonStandardViewport: Boolean =
        viewportWidth != 24f || viewportHeight != 24f

    /** 触边/偏大：任意边离画布 <0.8 单位 */
    val isTooCloseToEdge: Boolean = minMargin24 < 0.8f

    /** 偏小：最大边长 <15.5 单位 */
    val isTooSmall: Boolean = maxOf(width24, height24) < 15.5f

    val hasWarning: Boolean =
        isNonStandardViewport || isTooCloseToEdge || isTooSmall
}

/**
 * 解析 ImageVector 根节点，累加 group 变换后求 path 包围盒。
 *
 * group 变换按 Compose 的语义应用：
 *   translation 先于 scale，pivot 作为缩放中心。
 * 这里用 [VectorGroup] 公开 API（Compose 1.13 可用），不依赖反射。
 */
fun auditImageVector(vector: ImageVector): VectorAuditResult {
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    val strokes = mutableSetOf<Float>()

    fun walk(
        node: VectorNode,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        transX: Float = 0f,
        transY: Float = 0f,
    ) {
        when (node) {
            is VectorGroup -> {
                val curScaleX = scaleX * node.scaleX
                val curScaleY = scaleY * node.scaleY
                val curTransX =
                    transX + (node.translationX + node.pivotX) * scaleX - node.pivotX * curScaleX
                val curTransY =
                    transY + (node.translationY + node.pivotY) * scaleY - node.pivotY * curScaleY
                node.forEach { walk(it, curScaleX, curScaleY, curTransX, curTransY) }
            }

            is VectorPath -> {
                val bounds = PathParser().addPathNodes(node.pathData).toPath().getBounds()
                if (!bounds.isEmpty) {
                    val halfStroke =
                        if (node.stroke != null && node.strokeLineWidth > 0f) {
                            strokes.add(node.strokeLineWidth)
                            node.strokeLineWidth / 2f
                        } else {
                            0f
                        }

                    val l = (bounds.left - halfStroke) * scaleX + transX
                    val t = (bounds.top - halfStroke) * scaleY + transY
                    val r = (bounds.right + halfStroke) * scaleX + transX
                    val b = (bounds.bottom + halfStroke) * scaleY + transY

                    minX = minOf(minX, minOf(l, r))
                    minY = minOf(minY, minOf(t, b))
                    maxX = maxOf(maxX, maxOf(l, r))
                    maxY = maxOf(maxY, maxOf(t, b))
                }
            }
        }
    }

    walk(vector.root)

    val sx = 24f / vector.viewportWidth
    val sy = 24f / vector.viewportHeight
    val left = (if (minX.isFinite()) minX else 0f) * sx
    val top = (if (minY.isFinite()) minY else 0f) * sy
    val right = (if (maxX.isFinite()) maxX else 0f) * sx
    val bottom = (if (maxY.isFinite()) maxY else 0f) * sy

    return VectorAuditResult(
        width24 = (right - left).coerceAtLeast(0f),
        height24 = (bottom - top).coerceAtLeast(0f),
        marginLeft24 = left,
        marginTop24 = top,
        marginRight24 = 24f - right,
        marginBottom24 = 24f - bottom,
        viewportWidth = vector.viewportWidth,
        viewportHeight = vector.viewportHeight,
        strokeWidths = strokes,
    )
}
