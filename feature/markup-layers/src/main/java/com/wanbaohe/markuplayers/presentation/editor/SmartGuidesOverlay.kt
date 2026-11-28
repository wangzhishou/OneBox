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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.domain.model.LayerTransform
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 实时吸附计算结果：包含吸附后的变换、当前命中的垂直/水平参考线（归一化坐标）及角度吸附提示。
 */
internal data class SmartSnapResult(
    val transform: LayerTransform,
    val verticalGuides: List<Float> = emptyList(),
    val horizontalGuides: List<Float> = emptyList(),
    val snappedAngleDeg: Int? = null,
) {
    val hasActiveGuides: Boolean
        get() = verticalGuides.isNotEmpty() || horizontalGuides.isNotEmpty() || snappedAngleDeg != null

    val guideSignature: String
        get() = "${verticalGuides.joinToString(",")}|${horizontalGuides.joinToString(",")}|$snappedAngleDeg"
}

/**
 * 实时智能吸附计算：
 * - 画布中线 (0.5f) 与安全边距 (0.08f, 0.92f)
 * - 同画布其他可见图层的中心线 (centerX / centerY)
 * - 旋转角度 15° 步进吸附
 */
internal fun computeSmartSnap(
    layerId: String,
    transform: LayerTransform,
    allLayers: List<MarkupLayer>,
    positionThreshold: Float = 0.015f,
    rotationThresholdDeg: Float = 2f,
): SmartSnapResult {
    val siblingLayers = allLayers.filter { it.id != layerId && it.transform.visible }

    val xTargets = buildList {
        add(0.5f)
        add(SAFE_MARGIN)
        add(1f - SAFE_MARGIN)
        siblingLayers.forEach { add(it.transform.centerX) }
    }
    val yTargets = buildList {
        add(0.5f)
        add(SAFE_MARGIN)
        add(1f - SAFE_MARGIN)
        siblingLayers.forEach { add(it.transform.centerY) }
    }

    var snappedX = transform.centerX
    val vGuides = mutableListOf<Float>()
    xTargets.minByOrNull { abs(it - transform.centerX) }?.let { closest ->
        if (abs(closest - transform.centerX) < positionThreshold) {
            snappedX = closest
            vGuides.add(closest)
        }
    }

    var snappedY = transform.centerY
    val hGuides = mutableListOf<Float>()
    yTargets.minByOrNull { abs(it - transform.centerY) }?.let { closest ->
        if (abs(closest - transform.centerY) < positionThreshold) {
            snappedY = closest
            hGuides.add(closest)
        }
    }

    val nearestAngle = (transform.rotation / 15f).roundToInt() * 15f
    val angleSnapped = abs(transform.rotation - nearestAngle) < rotationThresholdDeg &&
        transform.rotation != 0f
    val finalRotation = if (abs(transform.rotation - nearestAngle) < rotationThresholdDeg) {
        nearestAngle
    } else {
        transform.rotation
    }

    return SmartSnapResult(
        transform = transform.copy(
            centerX = snappedX,
            centerY = snappedY,
            rotation = finalRotation,
        ),
        verticalGuides = vGuides,
        horizontalGuides = hGuides,
        snappedAngleDeg = if (angleSnapped) (((nearestAngle.roundToInt() % 360) + 360) % 360) else null,
    )
}

/** 画布顶层绘制的智能对齐辅助线与角度徽标 */
@Composable
internal fun SmartGuidesOverlay(
    snap: SmartSnapResult?,
    modifier: Modifier = Modifier,
) {
    if (snap == null || !snap.hasActiveGuides) return
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 1.dp.toPx()
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            snap.verticalGuides.forEach { nx ->
                val x = nx * size.width
                val isCenter = abs(nx - 0.5f) < 0.001f
                drawLine(
                    color = if (isCenter) GUIDE_CENTER_COLOR else GUIDE_ALIGN_COLOR,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isCenter) strokePx * 1.4f else strokePx,
                    pathEffect = if (isCenter) null else dashEffect,
                )
            }
            snap.horizontalGuides.forEach { ny ->
                val y = ny * size.height
                val isCenter = abs(ny - 0.5f) < 0.001f
                drawLine(
                    color = if (isCenter) GUIDE_CENTER_COLOR else GUIDE_ALIGN_COLOR,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isCenter) strokePx * 1.4f else strokePx,
                    pathEffect = if (isCenter) null else dashEffect,
                )
            }
        }
        snap.snappedAngleDeg?.let { angle ->
            Text(
                text = "${angle}°",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .background(Color(0xB3000000), ShapeDefaults.small)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

private const val SAFE_MARGIN = 0.08f
private val GUIDE_CENTER_COLOR = Color(0xE600D2FF)
private val GUIDE_ALIGN_COLOR = Color(0xCCFF4081)
