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

package com.wanbaohe.mathvisualizer.component

import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.annotation.StringRes
import androidx.core.graphics.createBitmap
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import com.wanbaohe.mathvisualizer.data.MathPresets
import com.wanbaohe.mathvisualizer.model.AxisOverlayState
import com.wanbaohe.mathvisualizer.model.MathCategory
import com.wanbaohe.mathvisualizer.model.MathPreset
import com.wanbaohe.mathvisualizer.model.MathThemeColors
import com.wanbaohe.mathvisualizer.model.MathVisualizerPage
import com.wanbaohe.mathvisualizer.model.MathVisualizerUiState
import com.wanbaohe.mathvisualizer.model.PlaneCurveKind
import com.wanbaohe.mathvisualizer.model.PlaneFunctionItem
import com.wanbaohe.mathvisualizer.model.PresetFilter
import com.wanbaohe.mathvisualizer.model.SpaceCurveSpec
import com.wanbaohe.mathvisualizer.model.SpaceSurfaceSpec
import com.wanbaohe.mathvisualizer.model.SurfaceRenderStyle
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs

private const val CMD_ORBIT = 256
private const val CMD_PAN_ZOOM = 257
private const val CMD_SET_PARAMS = 258
private const val CMD_SET_OPTIONS = 259
private const val CMD_VIEWPORT = 260
private const val CMD_RESET_CAMERA = 261
private const val CMD_THEME = 262
private const val CMD_CURVE_COLORS = 263
private const val PAYLOAD_SCENE_SPEC = 300

private data class CategorySlot(
    val presetId: String,
    @param:StringRes val nameRes: Int,
    val customTitle: String?,
    val planeFunctions: List<PlaneFunctionItem>,
    val spaceCurve: SpaceCurveSpec?,
    val spaceSurface: SpaceSurfaceSpec?,
    val paramA: Float,
    val paramAMin: Float,
    val paramAMax: Float,
    val hasParamA: Boolean,
    val paramB: Float,
    val paramBMin: Float,
    val paramBMax: Float,
    val hasParamB: Boolean,
    val view2DExtent: Float,
)

private fun MathPreset.toSlot(): CategorySlot = CategorySlot(
    presetId = id,
    nameRes = nameRes,
    customTitle = null,
    planeFunctions = planeFunctions,
    spaceCurve = spaceCurve,
    spaceSurface = spaceSurface,
    paramA = paramA,
    paramAMin = paramAMin,
    paramAMax = paramAMax,
    hasParamA = hasParamA,
    paramB = paramB,
    paramBMin = paramBMin,
    paramBMax = paramBMax,
    hasParamB = hasParamB,
    view2DExtent = defaultView2DExtent,
)

/**
 * 函数可视化主业务组件（模块内双屏路由：瀑布流引导页 <-> 全屏 C++ GLES3 舞台）
 */
class MathVisualizerComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    private val fileController: FileController,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController = EngineController("mathplot")

    /** 三个维度各自独立维护当前活跃模型（含自定义公式），切换维度时 100% 精准对应显示 */
    private val categorySlots = mutableMapOf(
        MathCategory.PLANE_CURVE to MathPresets.defaultFor(MathCategory.PLANE_CURVE).toSlot(),
        MathCategory.SPACE_CURVE to MathPresets.defaultFor(MathCategory.SPACE_CURVE).toSlot(),
        MathCategory.SPACE_SURFACE to MathPresets.defaultFor(MathCategory.SPACE_SURFACE).toSlot(),
    )

    private val initialSlot = categorySlots.getValue(MathCategory.SPACE_SURFACE)

    private val _uiState = MutableStateFlow(
        MathVisualizerUiState(
            currentPage = MathVisualizerPage.GALLERY,
            galleryFilter = PresetFilter.ALL,
            category = MathCategory.SPACE_SURFACE,
            activePresetId = initialSlot.presetId,
            activeNameRes = initialSlot.nameRes,
            customTitle = initialSlot.customTitle,
            planeFunctions = categorySlots.getValue(MathCategory.PLANE_CURVE).planeFunctions,
            spaceCurve = categorySlots.getValue(MathCategory.SPACE_CURVE).spaceCurve,
            spaceSurface = initialSlot.spaceSurface,
            paramA = initialSlot.paramA,
            paramAMin = initialSlot.paramAMin,
            paramAMax = initialSlot.paramAMax,
            hasParamA = initialSlot.hasParamA,
            paramB = initialSlot.paramB,
            paramBMin = initialSlot.paramBMin,
            paramBMax = initialSlot.paramBMax,
            hasParamB = initialSlot.hasParamB,
            view2DExtent = initialSlot.view2DExtent,
        )
    )
    val uiState = _uiState.asStateFlow()

    init {
        dispatchScene(_uiState.value, resetView = true)
        dispatchOptions(_uiState.value)
        componentContext.lifecycle.doOnDestroy {
            engineController.close()
        }
    }

    // ─── 页面路由（瀑布流引导页 <-> 全屏舞台） ────────────────────────────────

    fun setGalleryFilter(filter: PresetFilter) {
        _uiState.update { it.copy(galleryFilter = filter) }
    }

    /** 从瀑布流引导页选中任意示例，立即切换到全屏 2D/3D 舞台并同步渲染该模型 */
    fun openPresetInStage(preset: MathPreset) {
        val slot = preset.toSlot()
        categorySlots[preset.category] = slot
        val next = _uiState.updateAndGet { state ->
            state.applySlot(preset.category, slot).copy(
                currentPage = MathVisualizerPage.STAGE,
                animateParam = false,
                panelExpanded = false,
                showFormulaSheet = false,
            )
        }
        dispatchOptions(next)
        dispatchScene(next, resetView = true)
    }

    /** 直接进入全屏舞台（使用当前活跃模型） */
    fun openStageDirect() {
        val next = _uiState.updateAndGet { state ->
            state.copy(
                currentPage = MathVisualizerPage.STAGE,
            )
        }
        dispatchOptions(next)
        dispatchScene(next, resetView = false)
    }

    /** 从全屏舞台退回瀑布流引导页 */
    fun backToGallery() {
        _uiState.update { state ->
            state.copy(
                currentPage = MathVisualizerPage.GALLERY,
                animateParam = false,
                panelExpanded = false,
                showFormulaSheet = false,
                editingPlaneId = null,
            )
        }
    }

    // ─── 生命周期与引擎同步 ───────────────────────────────────────────────────

    fun setPaused(paused: Boolean) {
        engineController.setPaused(paused)
    }

    fun updateViewport(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val aspect = width.toFloat() / height.toFloat()
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(aspect)
        }.array()
        engineController.dispatch(CMD_VIEWPORT, payload)
    }

    fun updateTheme(theme: MathThemeColors) {
        val themePayload = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(theme.bgColor)
            putInt(theme.surfaceColor)
            putInt(theme.primaryColor)
            putInt(theme.secondaryColor)
            putInt(theme.tertiaryColor)
            putInt(theme.gridColor)
            putInt(theme.axisColor)
            putFloat(if (theme.isDark) 1f else 0f)
        }.array()
        engineController.dispatch(CMD_THEME, themePayload)

        val curvePayload = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
            for (i in 0 until 4) {
                putInt(theme.curveColors.getOrElse(i) { theme.primaryColor })
            }
        }.array()
        engineController.dispatch(CMD_CURVE_COLORS, curvePayload)
    }

    fun updateSnapshot(snapshot: EngineSnapshot) {
        val is3D = snapshot.integers[0] != 0
        val errorMask = snapshot.integers[1]
        val animA = snapshot.floats[11]
        val nextOverlay = AxisOverlayState(
            is3D = is3D,
            minX = snapshot.floats[0],
            maxX = snapshot.floats[1],
            minY = snapshot.floats[2],
            maxY = snapshot.floats[3],
            gridStep2D = snapshot.floats[4].coerceAtLeast(0.001f),
            xEndNormX = snapshot.floats[5],
            xEndNormY = snapshot.floats[6],
            yEndNormX = snapshot.floats[7],
            yEndNormY = snapshot.floats[8],
            zEndNormX = snapshot.floats[9],
            zEndNormY = snapshot.floats[10],
        )

        _uiState.update { state ->
            val updatedParamA = if (state.animateParam && abs(animA - state.paramA) > 0.005f) {
                animA.coerceIn(state.paramAMin, state.paramAMax)
            } else {
                state.paramA
            }
            if (state.axisOverlay == nextOverlay && state.compileErrorMask == errorMask && state.paramA == updatedParamA) {
                state
            } else {
                state.copy(
                    axisOverlay = nextOverlay,
                    compileErrorMask = errorMask,
                    paramA = updatedParamA,
                )
            }
        }
    }

    // ─── 手势与相机控制 ───────────────────────────────────────────────────────

    fun orbit3D(dYaw: Float, dPitch: Float) {
        val payload = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(dYaw)
            putFloat(dPitch)
        }.array()
        engineController.dispatch(CMD_ORBIT, payload)
    }

    fun panZoom(dxNorm: Float, dyNorm: Float, scaleFactor: Float, pivotXNorm: Float, pivotYNorm: Float) {
        val payload = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(dxNorm)
            putFloat(dyNorm)
            putFloat(scaleFactor)
            putFloat(pivotXNorm)
            putFloat(pivotYNorm)
        }.array()
        engineController.dispatch(CMD_PAN_ZOOM, payload)
    }

    fun resetCamera() {
        engineController.dispatch(CMD_RESET_CAMERA)
    }

    // ─── 维度切换、示例切换与自定义公式编辑 ───────────────────────────────────

    /** 全屏顶部切换维度：严格恢复该维度对应模型并立即同步 C++ 渲染 */
    fun selectCategory(category: MathCategory) {
        val current = _uiState.value
        if (current.category == category) return
        // 先保存当前维度的参数状态
        saveCurrentStateToSlot(current)
        val targetSlot = categorySlots[category] ?: MathPresets.defaultFor(category).toSlot()
        val next = _uiState.updateAndGet { state ->
            state.applySlot(category, targetSlot).copy(
                animateParam = false,
                panelExpanded = false,
            )
        }
        dispatchOptions(next)
        dispatchScene(next, resetView = true)
    }

    fun setParamA(value: Float) {
        val next = _uiState.updateAndGet { it.copy(paramA = value, animateParam = false) }
        saveCurrentStateToSlot(next)
        dispatchOptions(next)
        dispatchParams(next)
    }

    fun setParamB(value: Float) {
        val next = _uiState.updateAndGet { it.copy(paramB = value) }
        saveCurrentStateToSlot(next)
        dispatchParams(next)
    }

    fun toggleAnimateParam() {
        val next = _uiState.updateAndGet { it.copy(animateParam = !it.animateParam) }
        dispatchOptions(next)
    }

    fun cycleSurfaceStyle() {
        val next = _uiState.updateAndGet { state ->
            val entries = SurfaceRenderStyle.entries
            val nextStyle = entries[(state.surfaceStyle.ordinal + 1) % entries.size]
            state.copy(surfaceStyle = nextStyle)
        }
        dispatchOptions(next)
    }

    fun toggleGrid() {
        val next = _uiState.updateAndGet { it.copy(showGrid = !it.showGrid) }
        dispatchOptions(next)
    }

    fun toggleAutoRotate() {
        val next = _uiState.updateAndGet { it.copy(autoRotate = !it.autoRotate) }
        dispatchOptions(next)
    }

    fun togglePanelExpanded() {
        _uiState.update { it.copy(panelExpanded = !it.panelExpanded) }
    }

    fun setPanelExpanded(expanded: Boolean) {
        _uiState.update { it.copy(panelExpanded = expanded) }
    }

    fun openFormulaEditor(editingPlaneId: String? = null) {
        _uiState.update {
            it.copy(showFormulaSheet = true, editingPlaneId = editingPlaneId)
        }
    }

    fun closeFormulaEditor() {
        _uiState.update {
            it.copy(showFormulaSheet = false, editingPlaneId = null)
        }
    }

    fun togglePlaneFunction(id: String) {
        val next = _uiState.updateAndGet { state ->
            state.copy(
                planeFunctions = state.planeFunctions.map { item ->
                    if (item.id == id) item.copy(enabled = !item.enabled) else item
                }
            )
        }
        saveCurrentStateToSlot(next)
        dispatchScene(next, resetView = false)
    }

    fun removePlaneFunction(id: String) {
        if (_uiState.value.planeFunctions.size <= 1) return
        val next = _uiState.updateAndGet { state ->
            state.copy(planeFunctions = state.planeFunctions.filterNot { it.id == id })
        }
        saveCurrentStateToSlot(next)
        dispatchScene(next, resetView = false)
    }

    fun savePlaneFunction(
        editingId: String?,
        kind: PlaneCurveKind,
        expr1: String,
        expr2: String,
        tMin: Float,
        tMax: Float,
    ) {
        val clean1 = expr1.trim()
        val clean2 = expr2.trim()
        if (clean1.isEmpty()) return
        val next = _uiState.updateAndGet { state ->
            val updated = if (editingId != null) {
                state.planeFunctions.map { item ->
                    if (item.id == editingId) {
                        item.copy(kind = kind, expr1 = clean1, expr2 = clean2, tMin = tMin, tMax = tMax, enabled = true)
                    } else item
                }
            } else {
                val nextColor = state.planeFunctions.size % 4
                state.planeFunctions + PlaneFunctionItem(
                    id = UUID.randomUUID().toString(),
                    kind = kind,
                    expr1 = clean1,
                    expr2 = clean2,
                    tMin = tMin,
                    tMax = tMax,
                    colorIndex = nextColor,
                    enabled = true,
                )
            }
            val usesA = updated.any { it.expr1.contains('a') || it.expr2.contains('a') }
            val usesB = updated.any { it.expr1.contains('b') || it.expr2.contains('b') }
            state.copy(
                category = MathCategory.PLANE_CURVE,
                planeFunctions = updated,
                hasParamA = usesA || state.hasParamA,
                hasParamB = usesB,
                showFormulaSheet = false,
                editingPlaneId = null,
            )
        }
        saveCurrentStateToSlot(next)
        dispatchScene(next, resetView = false)
    }

    fun saveSpaceCurve(exprX: String, exprY: String, exprZ: String, tMin: Float, tMax: Float) {
        val cx = exprX.trim()
        val cy = exprY.trim()
        val cz = exprZ.trim()
        if (cx.isEmpty() || cy.isEmpty() || cz.isEmpty()) return
        val spec = SpaceCurveSpec(exprX = cx, exprY = cy, exprZ = cz, tMin = tMin, tMax = tMax)
        val next = _uiState.updateAndGet { state ->
            state.copy(
                category = MathCategory.SPACE_CURVE,
                spaceCurve = spec,
                customTitle = null,
                showFormulaSheet = false,
                editingPlaneId = null,
            )
        }
        saveCurrentStateToSlot(next)
        dispatchScene(next, resetView = false)
    }

    fun saveSpaceSurface(
        isExplicit: Boolean,
        exprX: String,
        exprY: String,
        exprZ: String,
        uMin: Float,
        uMax: Float,
        vMin: Float,
        vMax: Float,
    ) {
        val cz = exprZ.trim()
        if (cz.isEmpty()) return
        if (!isExplicit && (exprX.trim().isEmpty() || exprY.trim().isEmpty())) return
        val spec = SpaceSurfaceSpec(
            isExplicit = isExplicit,
            exprX = exprX.trim(),
            exprY = exprY.trim(),
            exprZ = cz,
            uMin = uMin,
            uMax = uMax,
            vMin = vMin,
            vMax = vMax,
        )
        val next = _uiState.updateAndGet { state ->
            state.copy(
                category = MathCategory.SPACE_SURFACE,
                spaceSurface = spec,
                customTitle = null,
                showFormulaSheet = false,
                editingPlaneId = null,
            )
        }
        saveCurrentStateToSlot(next)
        dispatchScene(next, resetView = false)
    }

    /** 截取当前全屏 GL 渲染画布并经全局 FileController 保存，复用全局公共保存成功提示与日志 */
    fun exportSnapshot(renderView: View?) {
        if (renderView == null || renderView.width <= 0 || renderView.height <= 0) {
            parseSaveResult(SaveResult.Error.Exception(IllegalStateException("Render view not ready")))
            return
        }
        val saveBitmap: (Bitmap) -> Unit = { bmp ->
            componentScope.launch {
                val result = withContext(ioDispatcher) {
                    runCatching {
                        val pngBytes = ByteArrayOutputStream().use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            out.toByteArray()
                        }
                        val fileName = "OneBox_Math_${System.currentTimeMillis()}.png"
                        fileController.save(
                            saveTarget = ImageSaveTarget(
                                imageInfo = ImageInfo(
                                    width = bmp.width,
                                    height = bmp.height,
                                    imageFormat = ImageFormat.Png.Lossless,
                                ),
                                originalUri = "",
                                sequenceNumber = null,
                                filename = fileName,
                                data = pngBytes,
                            ),
                            keepOriginalMetadata = false,
                        )
                    }.getOrElse { SaveResult.Error.Exception(it) }
                }
                bmp.recycle()
                if (result is SaveResult.Success) {
                    registerSave(result)
                }
                parseSaveResult(result)
            }
        }
        when (renderView) {
            is TextureView -> {
                val bmp = renderView.bitmap
                if (bmp != null) {
                    saveBitmap(bmp)
                } else {
                    parseSaveResult(SaveResult.Error.Exception(IllegalStateException("Capture bitmap failed")))
                }
            }
            is SurfaceView -> {
                val bitmap = createBitmap(renderView.width, renderView.height)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    PixelCopy.request(
                        renderView,
                        bitmap,
                        { copyResult ->
                            if (copyResult == PixelCopy.SUCCESS) {
                                saveBitmap(bitmap)
                            } else {
                                bitmap.recycle()
                                parseSaveResult(SaveResult.Error.Exception(IllegalStateException("PixelCopy failed: $copyResult")))
                            }
                        },
                        Handler(Looper.getMainLooper())
                    )
                } else {
                    bitmap.recycle()
                    parseSaveResult(SaveResult.Error.Exception(UnsupportedOperationException("PixelCopy unsupported")))
                }
            }
            else -> {
                parseSaveResult(SaveResult.Error.Exception(IllegalStateException("Unsupported render view")))
            }
        }
    }

    // ─── 状态与 C++ 同步辅助 ─────────────────────────────────────────────────

    private fun MathVisualizerUiState.applySlot(
        category: MathCategory,
        slot: CategorySlot,
    ): MathVisualizerUiState = copy(
        category = category,
        activePresetId = slot.presetId,
        activeNameRes = slot.nameRes,
        customTitle = slot.customTitle,
        planeFunctions = if (category == MathCategory.PLANE_CURVE) slot.planeFunctions else planeFunctions,
        spaceCurve = if (category == MathCategory.SPACE_CURVE) slot.spaceCurve else spaceCurve,
        spaceSurface = if (category == MathCategory.SPACE_SURFACE) slot.spaceSurface else spaceSurface,
        paramA = slot.paramA,
        paramAMin = slot.paramAMin,
        paramAMax = slot.paramAMax,
        hasParamA = slot.hasParamA,
        paramB = slot.paramB,
        paramBMin = slot.paramBMin,
        paramBMax = slot.paramBMax,
        hasParamB = slot.hasParamB,
        view2DExtent = slot.view2DExtent,
    )

    private fun saveCurrentStateToSlot(state: MathVisualizerUiState) {
        categorySlots[state.category] = CategorySlot(
            presetId = state.activePresetId,
            nameRes = state.activeNameRes,
            customTitle = state.customTitle,
            planeFunctions = state.planeFunctions,
            spaceCurve = state.spaceCurve,
            spaceSurface = state.spaceSurface,
            paramA = state.paramA,
            paramAMin = state.paramAMin,
            paramAMax = state.paramAMax,
            hasParamA = state.hasParamA,
            paramB = state.paramB,
            paramBMin = state.paramBMin,
            paramBMax = state.paramBMax,
            hasParamB = state.hasParamB,
            view2DExtent = state.view2DExtent,
        )
    }

    private fun dispatchParams(state: MathVisualizerUiState) {
        val payload = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(state.paramA)
            putFloat(state.paramB)
            putFloat(1.0f)
        }.array()
        engineController.dispatch(CMD_SET_PARAMS, payload)
    }

    private fun dispatchOptions(state: MathVisualizerUiState) {
        var flags = 0
        if (state.showGrid) flags = flags or 1
        if (state.showAxes) flags = flags or 2
        if (state.autoRotate) flags = flags or 4
        if (state.animateParam) flags = flags or 8
        val payload = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(state.surfaceStyle.code)
            putInt(flags)
        }.array()
        engineController.dispatch(CMD_SET_OPTIONS, payload)
    }

    private fun dispatchScene(state: MathVisualizerUiState, resetView: Boolean) {
        val sb = StringBuilder(256)
        sb.append("RESET_VIEW=").append(if (resetView) "1" else "0").append('\n')
        sb.append("PARAM_A=").append(state.paramA).append(',').append(state.paramAMin).append(',').append(state.paramAMax).append('\n')
        sb.append("PARAM_B=").append(state.paramB).append('\n')

        when (state.category) {
            MathCategory.PLANE_CURVE -> {
                sb.append("MODE=CURVE2D\n")
                if (resetView) {
                    sb.append("VIEW2D=0,0,").append(state.view2DExtent).append('\n')
                }
                state.planeFunctions.forEach { fn ->
                    sb.append("C2D|")
                        .append(if (fn.enabled) "1" else "0").append('|')
                        .append(fn.kind.specCode).append('|')
                        .append(fn.colorIndex).append('|')
                        .append(fn.tMin).append('|')
                        .append(fn.tMax).append('|')
                        .append(fn.expr1.replace('|', ' ').replace('\n', ' ')).append('|')
                        .append(fn.expr2.replace('|', ' ').replace('\n', ' '))
                        .append('\n')
                }
            }

            MathCategory.SPACE_CURVE -> {
                val c = state.spaceCurve ?: MathPresets.defaultFor(MathCategory.SPACE_CURVE).spaceCurve!!
                sb.append("MODE=CURVE3D\n")
                sb.append("C3D|1|0|")
                    .append(c.tMin).append('|')
                    .append(c.tMax).append('|')
                    .append(c.samples).append('|')
                    .append(c.radius).append('|')
                    .append(c.exprX.replace('|', ' ').replace('\n', ' ')).append('|')
                    .append(c.exprY.replace('|', ' ').replace('\n', ' ')).append('|')
                    .append(c.exprZ.replace('|', ' ').replace('\n', ' '))
                    .append('\n')
            }

            MathCategory.SPACE_SURFACE -> {
                val sf = state.spaceSurface ?: MathPresets.defaultFor(MathCategory.SPACE_SURFACE).spaceSurface!!
                sb.append("MODE=").append(if (sf.isExplicit) "SURFACE_EXPLICIT" else "SURFACE_PARAM").append('\n')
                sb.append("RANGE_U=").append(sf.uMin).append(',').append(sf.uMax).append(',').append(sf.segU).append('\n')
                sb.append("RANGE_V=").append(sf.vMin).append(',').append(sf.vMax).append(',').append(sf.segV).append('\n')
                sb.append("GRID_DENSITY=").append(sf.gridDensityU).append(',').append(sf.gridDensityV).append('\n')
                if (!sf.isExplicit) {
                    sb.append("SURF_X=").append(sf.exprX.replace('\n', ' ')).append('\n')
                    sb.append("SURF_Y=").append(sf.exprY.replace('\n', ' ')).append('\n')
                }
                sb.append("SURF_Z=").append(sf.exprZ.replace('\n', ' ')).append('\n')
            }
        }

        engineController.dispatchPayload(PAYLOAD_SCENE_SPEC, sb.toString().toByteArray(Charsets.UTF_8))
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): MathVisualizerComponent
    }
}
