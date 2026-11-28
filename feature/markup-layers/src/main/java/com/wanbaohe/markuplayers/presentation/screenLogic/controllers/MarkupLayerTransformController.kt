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

package com.wanbaohe.markuplayers.presentation.screenLogic.controllers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.IntSize
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.markuplayers.domain.model.LayerTransform
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 图层选择、编组、几何变换（含多选联动旋转/缩放/平移）与对齐吸附领域协作者。
 */
internal class MarkupLayerTransformController {

    private val _selectedLayerId = mutableStateOf<String?>(null)
    val selectedLayerId: String? by _selectedLayerId

    private val _selectedLayerIds = mutableStateOf<Set<String>>(emptySet())
    val selectedLayerIds: Set<String> by _selectedLayerIds

    var isTransformTransactionActive: Boolean = false
        private set

    fun beginTransformTransaction() {
        isTransformTransactionActive = true
    }

    fun endTransformTransaction() {
        isTransformTransactionActive = false
    }

    fun setSingleSelection(id: String?) {
        _selectedLayerId.value = id
        _selectedLayerIds.value = id?.let(::setOf).orEmpty()
    }

    fun setSelection(ids: Set<String>, primaryId: String?) {
        _selectedLayerIds.value = ids
        _selectedLayerId.value = primaryId
    }

    fun clearSelection() {
        _selectedLayerId.value = null
        _selectedLayerIds.value = emptySet()
    }

    fun onLayerRemoved(id: String) {
        if (_selectedLayerId.value == id) _selectedLayerId.value = null
        _selectedLayerIds.update { it - id }
    }

    fun selectLayer(id: String?, layers: List<MarkupLayer>) {
        val target = layers.firstOrNull { it.id == id }
        _selectedLayerId.value = target?.id
        _selectedLayerIds.value = when {
            target == null -> emptySet()
            target.groupId != null -> layers
                .filter { it.groupId == target.groupId && !it.transform.locked }
                .map { it.id }
                .toSet()

            else -> setOf(target.id)
        }
    }

    fun toggleLayerSelection(id: String, layers: List<MarkupLayer>): Boolean {
        val layer = layers.firstOrNull { it.id == id && !it.transform.locked } ?: return false
        endTransformTransaction()
        _selectedLayerIds.update { if (layer.id in it) it - layer.id else it + layer.id }
        _selectedLayerId.value = if (layer.id in selectedLayerIds) {
            layer.id
        } else {
            selectedLayerIds.lastOrNull()
        }
        return true
    }

    fun pruneSelection(layers: List<MarkupLayer>) {
        val validIds = layers.mapTo(HashSet()) { it.id }
        if (_selectedLayerId.value !in validIds) {
            _selectedLayerId.value = null
        }
        _selectedLayerIds.value = _selectedLayerIds.value.intersect(validIds)
    }

    /**
     * 计算单层或多选联动层的几何变换结果（以主选中层为枢轴同步旋转、缩放和平移）。
     */
    fun applyTransformTransient(
        id: String,
        transform: LayerTransform,
        layers: List<MarkupLayer>,
        sourceSize: IntSize?,
    ): List<MarkupLayer>? {
        val primary = layers.firstOrNull { it.id == id } ?: return null
        if (primary.transform.locked) return null
        val size = sourceSize ?: return null
        val old = primary.transform
        val deltaScale = transform.scale / old.scale
        val deltaRotation = transform.rotation - old.rotation
        val radians = Math.toRadians(deltaRotation.toDouble())
        val linked = if (id in selectedLayerIds) selectedLayerIds else setOf(id)

        return layers.map { layer ->
            when {
                layer.id == id -> layer.copy(transform = transform)
                layer.id in linked && !layer.transform.locked -> {
                    val dx = (layer.transform.centerX - old.centerX) * size.width
                    val dy = (layer.transform.centerY - old.centerY) * size.height
                    val x = (dx * cos(radians) - dy * sin(radians)) * deltaScale
                    val y = (dx * sin(radians) + dy * cos(radians)) * deltaScale
                    layer.copy(
                        transform = layer.transform.copy(
                            centerX = transform.centerX + x.toFloat() / size.width,
                            centerY = transform.centerY + y.toFloat() / size.height,
                            scale = layer.transform.scale * deltaScale,
                            rotation = layer.transform.rotation + deltaRotation,
                        )
                    )
                }

                else -> layer
            }
        }
    }

    fun snapTransform(transform: LayerTransform): LayerTransform {
        val snappedRotation = (transform.rotation / 15f).roundToInt() * 15f
        return transform.copy(
            centerX = if (abs(transform.centerX - 0.5f) < 0.015f) 0.5f else transform.centerX,
            centerY = if (abs(transform.centerY - 0.5f) < 0.015f) 0.5f else transform.centerY,
            rotation = if (abs(transform.rotation - snappedRotation) < 2f) {
                snappedRotation
            } else {
                transform.rotation
            }
        )
    }

    fun computeAlignedTransform(
        layer: MarkupLayer,
        horizontal: Boolean,
        position: Float,
    ): LayerTransform {
        require(position.isFinite() && position in 0f..1f) { "Invalid alignment position" }
        return if (horizontal) {
            layer.transform.copy(centerX = position)
        } else {
            layer.transform.copy(centerY = position)
        }
    }

    fun computeNudgedTransform(
        layer: MarkupLayer,
        dx: Int,
        dy: Int,
        sourceSize: IntSize,
    ): LayerTransform = layer.transform.copy(
        centerX = layer.transform.centerX + dx.toFloat() / sourceSize.width,
        centerY = layer.transform.centerY + dy.toFloat() / sourceSize.height,
    )

    fun groupSelected(layers: List<MarkupLayer>): List<MarkupLayer>? {
        if (selectedLayerIds.size < 2) return null
        val group = UUID.randomUUID().toString()
        return layers.map { if (it.id in selectedLayerIds) it.copy(groupId = group) else it }
    }

    fun ungroupSelected(layers: List<MarkupLayer>): List<MarkupLayer>? {
        if (selectedLayerIds.isEmpty()) return null
        return layers.map { if (it.id in selectedLayerIds) it.copy(groupId = null) else it }
    }

    fun duplicateSelected(layers: List<MarkupLayer>): Pair<List<MarkupLayer>, Set<String>>? {
        val groups = selectedLayerIds.mapNotNull { id ->
            layers.firstOrNull { it.id == id }?.groupId
        }.distinct().associateWith { UUID.randomUUID().toString() }
        val copies = layers
            .filter { it.id in selectedLayerIds && !it.transform.locked }
            .associate { layer ->
                layer.id to layer.copy(
                    id = UUID.randomUUID().toString(),
                    groupId = layer.groupId?.let(groups::get)
                )
            }
        if (copies.isEmpty()) return null
        val updated = layers.flatMap { layer ->
            copies[layer.id]?.let { listOf(layer, it) } ?: listOf(layer)
        }
        val newIds = copies.values.mapTo(LinkedHashSet()) { it.id }
        return updated to newIds
    }

    /**
     * 就地编辑文字框宽变化时，按对齐方向钉住锚点边，避免输入过程中文字左右漂移。
     */
    fun computeTextAnchorShift(
        layer: MarkupLayer,
        deltaWidthPx: Float,
        canvasWidthPx: Float,
    ): LayerTransform? {
        if (deltaWidthPx == 0f || canvasWidthPx <= 0f) return null
        val text = layer.type as? LayerType.Text ?: return null
        val direction = when (text.alignment) {
            LayerType.Text.TextAlignment.Left -> 1f
            LayerType.Text.TextAlignment.Right -> -1f
            else -> 0f
        }
        if (direction == 0f) return null
        val shift = direction * deltaWidthPx / 2f / canvasWidthPx
        return layer.transform.copy(
            centerX = (layer.transform.centerX + shift).coerceIn(0f, 1f)
        )
    }

    fun reset() {
        endTransformTransaction()
        clearSelection()
    }
}

/**
 * 按原始图层列表中的 [baseOrder] 切分底图上下两段，再各自过滤掉隐藏图层。
 * 这样隐藏底层图层时不会导致底图上方的可见图层被错误下移到底图下方。
 */
internal fun partitionVisibleLayersAroundBase(
    layers: List<MarkupLayer>,
    baseOrder: Int,
): Pair<List<MarkupLayer>, List<MarkupLayer>> {
    val rawSplit = baseOrder.coerceIn(0, layers.size)
    val belowBase = layers.take(rawSplit).filter { it.transform.visible }
    val aboveBase = layers.drop(rawSplit).filter { it.transform.visible }
    return belowBase to aboveBase
}
