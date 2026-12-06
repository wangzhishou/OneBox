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

package com.wanbaohe.markuplayers.presentation.screenLogic

import android.content.ContentResolver
import android.graphics.Bitmap
import android.os.Build
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.IntSize
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.childContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStop
import com.shifenmiao.common.creation.BackgroundHandoffBus
import com.shifenmiao.common.recent.RecentAccessRepository
import com.shifenmiao.common.ai.report.AiContentReport
import com.shifenmiao.common.ai.report.AiContentReportReason
import com.shifenmiao.common.ai.report.AiContentReportRepository
import com.shifenmiao.common.ai.report.AiContentType
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.database.recent_access.entity.RecentAccessEntity
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.network.repository.BaiduImageProcessRepository
import com.shifenmiao.network.utils.NetworkUtils
import com.wanbaohe.network.GatewayHttpException
import com.shifenmiao.imagegeneration.loader.ImageGenerationLoader
import com.shifenmiao.imagegeneration.model.ImageGenerationRequest
import com.shifenmiao.imagegeneration.service.ImageGenerationManager
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageScaler
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.domain.transformation.Transformation
import com.t8rin.imagetoolbox.core.domain.utils.smartJob
import com.t8rin.imagetoolbox.core.filters.domain.FilterProvider
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterTemplateCreationSheetComponent
import com.t8rin.imagetoolbox.core.filters.presentation.widget.addFilters.AddFiltersSheetComponent
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.core.ui.widget.editor.StickerSource
import com.t8rin.imagetoolbox.core.utils.appContext
import com.t8rin.imagetoolbox.core.utils.fileProviderAuthority
import com.t8rin.imagetoolbox.core.utils.filename
import com.t8rin.logger.makeLog
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.data.render.DrawLayerExportRenderer
import com.wanbaohe.markuplayers.data.render.STICKER_EXPORT_BASE_RATIO
import com.wanbaohe.markuplayers.data.render.StickerLayerExportRenderer
import com.wanbaohe.markuplayers.data.render.LayerBitmapLoader
import com.wanbaohe.markuplayers.data.render.LayerEffectsProcessor
import com.wanbaohe.markuplayers.data.image.LocalSubjectCutoutEngine
import com.wanbaohe.markuplayers.data.image.StudioImageReader
import com.wanbaohe.markuplayers.data.image.BaseImageTransformer
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.MarkupAiController
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.MarkupExportController
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.MarkupLayerTransformController
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.MarkupProjectController
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.MarkupRecipeController
import com.wanbaohe.markuplayers.presentation.screenLogic.controllers.partitionVisibleLayersAroundBase
import com.wanbaohe.markuplayers.data.recipe.MarkupExportEncoder
import com.wanbaohe.markuplayers.data.recipe.MarkupBatchProcessor
import com.wanbaohe.markuplayers.data.project.MarkupProjectStore
import com.wanbaohe.markuplayers.domain.MarkupLayersApplier
import com.wanbaohe.markuplayers.domain.history.LayerHistory
import com.wanbaohe.markuplayers.domain.project.MarkupDocument
import com.wanbaohe.markuplayers.domain.project.MarkupProjectSummary
import com.wanbaohe.markuplayers.domain.recipe.RecipeStore
import com.wanbaohe.markuplayers.domain.recipe.MarkupRecipe
import com.wanbaohe.markuplayers.domain.recipe.BatchProgress
import com.wanbaohe.markuplayers.domain.recipe.BatchReport
import com.wanbaohe.markuplayers.domain.recipe.MarkupBatchCancelledException
import com.wanbaohe.core.domain.image.ImageMemoryBudget
import com.wanbaohe.core.domain.image.ImageRenderLimitException
import com.shifenmiao.base.utils.aiImageProcessPointsCost
import com.wanbaohe.markuplayers.domain.model.AiImageOp
import com.wanbaohe.markuplayers.domain.model.AiGenerationTarget
import com.wanbaohe.markuplayers.domain.model.AiImageResult
import com.wanbaohe.markuplayers.domain.model.BaseTransformSpec
import com.wanbaohe.markuplayers.domain.model.LayerBaseRemap
import com.wanbaohe.markuplayers.domain.model.LayerBlendMode
import com.wanbaohe.markuplayers.domain.model.LayerTransform
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.LayerEffect
import com.wanbaohe.markuplayers.domain.model.LayerMask
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import com.wanbaohe.markuplayers.domain.model.NormalizedRect
import com.wanbaohe.markuplayers.domain.model.ShapeSpec
import com.wanbaohe.markuplayers.domain.model.isBitmapFilterable
import com.wanbaohe.markuplayers.domain.model.toImageProcessRect
import com.wanbaohe.markuplayers.presentation.export.ExportSettings
import com.wanbaohe.markuplayers.presentation.export.ExportResolution
import com.wanbaohe.markuplayers.presentation.export.toExportFormat
import com.wanbaohe.markuplayers.presentation.editor.CanvasBackground
import com.wanbaohe.markuplayers.presentation.home.StudioTemplate
import com.wanbaohe.markuplayers.presentation.render.IMAGE_LAYER_BASE_WIDTH_RATIO
import com.wanbaohe.markuplayers.presentation.tools.adjust.BaseAdjustments
import com.wanbaohe.markuplayers.presentation.tools.adjust.toColorMatrixValues
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 图层创作页面组件。
 *
 * 图层列表即唯一事实来源,所有修改操作(增/删/改/排序)都先向 [history]
 * 记录快照再变更,undo/redo 走 [LayerHistory] 的整体快照恢复。
 * 保存/分享不再走 Compose 截图,而是取全分辨率原图交由
 * [markupLayersApplier] 按原图尺寸重绘。
 */
class MarkupLayersComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialUri: Uri?,
    @Assisted("handoffId") handoffId: String?,
    @Assisted("initialTab") val initialTab: String?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val backgroundHandoffBus: BackgroundHandoffBus,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imageScaler: ImageScaler<Bitmap>,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val markupLayersApplier: MarkupLayersApplier<Bitmap>,
    private val drawLayerExportRenderer: DrawLayerExportRenderer,
    private val stickerLayerExportRenderer: StickerLayerExportRenderer,
    private val imageProcessRepository: BaiduImageProcessRepository,
    private val imageGenerationLoader: ImageGenerationLoader,
    private val imageGenerationManager: ImageGenerationManager,
    private val aiContentReportRepository: AiContentReportRepository,
    private val filterProvider: FilterProvider<Bitmap>,
    private val recentAccessRepository: RecentAccessRepository,
    private val projectStore: MarkupProjectStore,
    private val studioImageReader: StudioImageReader,
    private val memoryBudget: ImageMemoryBudget,
    private val effectsProcessor: LayerEffectsProcessor,
    private val layerBitmapLoader: LayerBitmapLoader,
    private val baseImageTransformer: BaseImageTransformer,
    private val exportEncoder: MarkupExportEncoder,
    private val recipeStore: RecipeStore,
    private val batchProcessor: MarkupBatchProcessor,
    private val localCutoutEngine: LocalSubjectCutoutEngine,
    addFiltersSheetComponentFactory: AddFiltersSheetComponent.Factory,
    filterTemplateCreationSheetComponentFactory: FilterTemplateCreationSheetComponent.Factory
) : BaseComponent(dispatchersHolder, componentContext) {

    // P2 领域协作者：配方/批处理、AI/离线抠图、导出/分享、项目持久化、图层几何变换
    private val recipeController = MarkupRecipeController(
        scope = componentScope,
        recipeStore = recipeStore,
        batchProcessor = batchProcessor,
    )
    private val aiController = MarkupAiController(
        scope = componentScope,
        defaultDispatcher = defaultDispatcher,
        imageGetter = imageGetter,
        imageProcessRepository = imageProcessRepository,
        localCutoutEngine = localCutoutEngine,
        imageGenerationLoader = imageGenerationLoader,
        imageGenerationManager = imageGenerationManager,
        aiContentReportRepository = aiContentReportRepository,
        projectStore = projectStore,
        memoryBudget = memoryBudget,
        toSoftwareBitmap = ::softwareBitmap,
    )
    private val projectController = MarkupProjectController(
        scope = componentScope,
        ioDispatcher = ioDispatcher,
        projectStore = projectStore,
        recentAccessRepository = recentAccessRepository,
        onRegisterChangesCleared = ::registerChangesCleared,
    )
    private val transformController = MarkupLayerTransformController()

    val aiContentReportPreview: String get() = aiController.aiContentReportPreview
    val onnxCutoutModelState get() = aiController.onnxCutoutModelState

    fun downloadOnnxCutoutModel() = aiController.downloadOnnxCutoutModel()

    suspend fun submitAiContentReport(
        reason: AiContentReportReason,
        details: String,
    ): Result<Unit> = aiController.submitAiContentReport(projectName, reason, details)

    // AddFiltersSheet 子组件:随本组件创建,生命周期一致
    val addFiltersSheetComponent: AddFiltersSheetComponent = addFiltersSheetComponentFactory(
        componentContext = componentContext.childContext(key = "markupAddFiltersSheet")
    )

    val filterTemplateCreationSheetComponent: FilterTemplateCreationSheetComponent =
        filterTemplateCreationSheetComponentFactory(
            componentContext = componentContext.childContext(
                key = "markupFilterTemplateCreationSheet"
            )
        )

    val backgroundHandoffRequest: BackgroundHandoffBus.Request? = handoffId?.let { id ->
        backgroundHandoffBus.request.value?.takeIf { it.id == id }
    }
    val isBackgroundHandoff: Boolean get() = backgroundHandoffRequest != null
    private var isBackgroundHandoffCompleted = false

    init {
        lifecycle.doOnDestroy {
            if (!isBackgroundHandoffCompleted) handoffId?.let(backgroundHandoffBus::cancel)
        }
        debounce {
            projectController.observeRecentProjects()
            projectController.observeProjects()
            recipeController.refreshRecipes()
            aiController.observeActiveProvider()
            lifecycle.doOnStop {
                if (hasImage && haveChanges) saveProject()
            }
            if (initialUri == null) {
                backgroundHandoffRequest?.let { request ->
                    startWithBlankCanvas(
                        width = request.width,
                        height = request.height,
                        backgroundColor = null
                    )
                }
            }
            initialUri?.let {
                setUri(
                    uri = it,
                    onFailure = AppToastHost::showFailureToast
                )
            }
        }
    }

    private val documentHistory = LayerHistory()
    private val history = object {
        val canUndo get() = documentHistory.canUndo
        val canRedo get() = documentHistory.canRedo
        fun snapshot(layers: List<MarkupLayer>) {
            if (isCompoundEdit) return
            endEffectsChange()
            endLayerTransformChange()
            documentHistory.snapshot(captureDocument().copy(layers = layers))
            refreshHistoryFlags()
        }
        fun clear() = documentHistory.clear()
    }

    val projectName: String get() = projectController.projectName
    val projects: List<MarkupProjectSummary> get() = projectController.projects
    val isProjectSaving: Boolean get() = projectController.isProjectSaving
    val projectSaveError: String? get() = projectController.projectSaveError
    val recentProjects: List<RecentAccessEntity> get() = projectController.recentProjects
    private val _originalUri = mutableStateOf<String?>(null)
    private val _sourceUri = mutableStateOf<String?>(null)
    private val _baseTransforms = mutableStateOf<List<BaseTransformSpec>>(emptyList())
    private val _baseImageHistory = mutableStateOf<List<String>>(emptyList())
    // 背景(底图)可见性与 z 序位置,随文档快照进 undo 历史
    private val _baseVisible = mutableStateOf(true)
    val baseVisible: Boolean by _baseVisible
    private val _baseOrder = mutableStateOf(0)
    val baseOrder: Int by _baseOrder
    val aiGenerationTarget: AiGenerationTarget get() = aiController.aiGenerationTarget
    val canAiEdit: Boolean get() = aiController.canAiEdit
    val pendingAiResult: AiImageResult? get() = aiController.pendingAiResult
    val aiEditImageUri: String?
        get() = when (aiGenerationTarget) {
            AiGenerationTarget.NewLayer -> null
            AiGenerationTarget.SelectedLayer -> (selectedLayer?.type as? LayerType.Image)
                ?.imageData?.toString()
            AiGenerationTarget.Background -> _uri.value?.toString()
        }
    val originalSourceUri: Uri? get() = _sourceUri.value?.toUri()
    val canOverwriteOriginal: Boolean
        get() = _sourceUri.value?.let { source ->
            !source.startsWith(appContext.filesDir.absolutePath) &&
                !source.startsWith(appContext.cacheDir.absolutePath) &&
                !source.contains(appContext.fileProviderAuthority)
        } == true
    private var imageLoadingJob: Job? = null
    private var taskGeneration = 0L
    private val _taskLabel = mutableStateOf<String?>(null)
    val taskLabel: String? by _taskLabel
    val selectedLayerIds: Set<String> get() = transformController.selectedLayerIds
    val selectedLayerId: String? get() = transformController.selectedLayerId
    private var isCompoundEdit = false
    private val _maskTargetBitmap = mutableStateOf<Bitmap?>(null)
    val maskTargetBitmap: Bitmap? by _maskTargetBitmap
    private val _isComparing = mutableStateOf(false)
    val isComparing: Boolean by _isComparing
    private val _originalPreviewBitmap = mutableStateOf<Bitmap?>(null)
    val originalPreviewBitmap: Bitmap? by _originalPreviewBitmap
    private val _compositePreview = mutableStateOf<Bitmap?>(null)
    val compositePreviewBitmap: Bitmap? by _compositePreview
    private var compositePreviewJob: Job? = null
    private var compositePreviewRevision = -1L
    val recipes: List<MarkupRecipe> get() = recipeController.recipes
    val recipeError: String? get() = recipeController.recipeError
    val batchProgress: BatchProgress? get() = recipeController.batchProgress
    val batchReport: BatchReport? get() = recipeController.batchReport
    val batchImageCount: Int get() = recipeController.batchImageCount

    private val _bitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val bitmap: Bitmap? by _bitmap

    private val _uri: MutableState<Uri?> = mutableStateOf(null)
    val uri: Uri? by _uri

    // 空白画布底图:无 uri 场景下的全分辨率底图,随 setUri/resetState/applyBaseTransform 清理
    private val _blankBaseBitmap: MutableState<Bitmap?> = mutableStateOf(null)

    val hasImage: Boolean get() = _bitmap.value != null

    private val _layers: MutableState<List<MarkupLayer>> = mutableStateOf(emptyList())
    val layers: List<MarkupLayer> by _layers

    /** 首页快捷任务:图片打开后要直接执行的云端 AI 操作,UI 消费一次即清除 */
    private val _pendingAiOp = mutableStateOf<AiImageOp?>(null)
    val pendingAiOp: AiImageOp? by _pendingAiOp

    /** 首页快捷任务:图片打开后直接执行免费离线主体抠图 */
    private val _pendingLocalCutout = mutableStateOf(false)
    val pendingLocalCutout: Boolean by _pendingLocalCutout

    fun requestAiOpOnOpen(op: AiImageOp?) {
        _pendingLocalCutout.value = false
        _pendingAiOp.value = op
    }

    fun requestLocalCutoutOnOpen(enabled: Boolean) {
        _pendingAiOp.value = null
        _pendingLocalCutout.value = enabled
    }

    fun consumePendingAiOp() {
        _pendingAiOp.value = null
    }

    fun consumePendingLocalCutout() {
        _pendingLocalCutout.value = false
    }

    private fun clearPendingQuickTasks() {
        _pendingAiOp.value = null
        _pendingLocalCutout.value = false
    }

    private val _activeToolId: MutableState<String?> = mutableStateOf(null)
    val activeToolId: String? by _activeToolId

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private val exportController = MarkupExportController(
        scope = componentScope,
        fileController = fileController,
        shareProvider = shareProvider,
        exportEncoder = exportEncoder,
        isSavingState = _isSaving,
        renderResultBitmap = ::renderResultBitmap,
        onReportFailure = ::reportProcessingFailure,
        onRegisterSave = ::registerSave,
        onRecordRecentAccess = projectController::recordRecentAccess,
        onDocumentChanged = ::registerDocumentChange,
        onRegisterChanges = ::registerChanges,
    )
    val imageFormat: ImageFormat get() = exportController.imageFormat
    val saveExif: Boolean get() = exportController.saveExif
    val exportSettings: ExportSettings get() = exportController.exportSettings

    // 原图全分辨率尺寸(供导出面板展示各档位实际像素)
    private val _sourceSize: MutableState<IntSize?> = mutableStateOf(null)
    val sourceSize: IntSize? by _sourceSize

    private val _canUndo: MutableState<Boolean> = mutableStateOf(false)
    val canUndo: Boolean by _canUndo

    private val _canRedo: MutableState<Boolean> = mutableStateOf(false)
    val canRedo: Boolean by _canRedo
    private var mergeJob: Job? = null
    private var baseTransformJob: Job? = null

    // ---------------- 基础调节(亮度/对比度/饱和度) ----------------

    /**
     * 调节/滤镜的作用目标:当前选中图层;未选中任何图层时 = 背景图。
     * 调节(亮度/对比度/饱和度)所有图层类型与背景图都支持,实时生效;
     * 滤镜仅位图类图层([isBitmapFilterable])与背景图支持,文字/形状需先光栅化。
     */
    val selectedLayer: MarkupLayer?
        get() = _layers.value.firstOrNull { it.id == selectedLayerId }

    /** 当前目标的调节参数(选中图层 → 图层自身;否则背景图) */
    val targetAdjustments: BaseAdjustments
        get() = selectedLayer?.adjustments ?: _baseAdjustments.value

    /** 当前目标的滤镜(选中图层 → 图层自身;否则背景图) */
    val targetFilter: UiFilter<*>?
        get() = targetEffects.lastOrNull()?.filter

    val targetEffects: List<LayerEffect>
        get() = selectedLayer?.effectiveEffects ?: _baseEffects.value

    val targetMask: LayerMask?
        get() {
            val target = selectedLayer
            return if (target == null) _baseMask.value else target.mask
        }

    val canMaskTarget: Boolean
        get() = selectedLayer?.let { it.type.isBitmapFilterable && !it.transform.locked } ?: hasImage

    private val _baseEffects = mutableStateOf<List<LayerEffect>>(emptyList())
    private val _baseMask = mutableStateOf<LayerMask?>(null)

    /** 当前选中且需先光栅化才能用滤镜的图层(文字/形状);无或其他类型为 null */
    val rasterizeRequiredLayer: MarkupLayer?
        get() = selectedLayer?.takeIf { !it.type.isBitmapFilterable }

    /**
     * 背景图的调节参数;预览经底图 Picture 的 colorFilter
     * 实时生效(仅底图),导出时烘焙进全分辨率底图。选中图层时调节走图层字段
     * (见 [updateBaseAdjustments] 分流),本状态保持不变。
     */
    private val _baseAdjustments: MutableState<BaseAdjustments> = mutableStateOf(BaseAdjustments())
    val baseAdjustments: BaseAdjustments
        get() = if (isComparing) BaseAdjustments() else _baseAdjustments.value

    /**
     * 更新调节参数,按目标分流:选中图层 → 写入图层 adjustments(transient,
     * 拖动开始的快照由 [beginAdjustmentsChange] 记录,整段拖动 = 一步 undo);
     * 无选中 → 写背景图状态(拖动起点的整文档快照同样覆盖它,一步 undo 回退)。
     */
    fun updateBaseAdjustments(adjustments: BaseAdjustments) {
        val target = selectedLayer
        if (target != null) {
            updateLayerAdjustmentsTransient(target.id, adjustments)
            return
        }
        if (adjustments == _baseAdjustments.value) return
        _baseAdjustments.value = adjustments
        registerDocumentChange()
    }

    /**
     * 调节拖动开始:记一次整文档历史快照(配合 [updateBaseAdjustments]
     * 的 transient 写入,整段滑杆拖动 = 一步 undo;目标为背景图时同样覆盖)。
     */
    fun beginAdjustmentsChange() {
        history.snapshot(_layers.value)
        refreshHistoryFlags()
    }

    /** 图层调节拖动中:直接改值不入历史(快照已在 [beginAdjustmentsChange] 记录) */
    private fun updateLayerAdjustmentsTransient(
        id: String,
        adjustments: BaseAdjustments
    ) {
        if (_layers.value.none { it.id == id }) return
        _layers.update { list ->
            list.map { if (it.id == id) it.copy(adjustments = adjustments) else it }
        }
        registerDocumentChange()
    }

    /** 重置当前目标的调节:图层走正常 updateLayer(入历史),背景图直接清零 */
    fun resetBaseAdjustments() {
        val target = selectedLayer
        if (target != null) {
            if (target.adjustments.isNeutral) return
            updateLayer(target.id) { it.copy(adjustments = BaseAdjustments()) }
        } else {
            if (_baseAdjustments.value.isNeutral) return
            history.snapshot(_layers.value)
            updateBaseAdjustments(BaseAdjustments())
        }
    }

    // ---------------- 滤镜(目标分流:选中位图类图层 → 图层;无选中 → 背景图) ----------------

    private val _selectedFilter: MutableState<UiFilter<*>?> = mutableStateOf(null)
    val selectedFilter: UiFilter<*>? get() = _baseEffects.value.lastOrNull()?.filter

    // 背景滤镜预览缓存(仅底图):对展示底图应用滤镜后的结果,随底图/滤镜变化异步重算
    private val _filterPreviewBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val filterPreviewBitmap: Bitmap? by _filterPreviewBitmap

    private var filterPreviewJob: Job? by smartJob()

    /**
     * 图层滤镜位图缓存:layerId → 过滤后的图层内容位图(按底图全分辨率预算,
     * 预览缩放显示、导出直接复用,保证所见即所得且不重复过滤大图)。
     * 有效性按「内容(type)+ 滤镜」判定,任一变化即失效重算(见 [syncLayerFilterCache])。
     */
    private class LayerFilterCacheEntry(
        val type: LayerType,
        val effects: List<LayerEffect>,
        val mask: LayerMask?,
        val size: IntegerSize,
        val bitmap: Bitmap,
    )

    private val layerFilterCache = mutableStateMapOf<String, LayerFilterCacheEntry>()

    private var layerFilterJob: Job? by smartJob()
    private var effectsChangeJob: Job? = null
    private var effectsTransactionActive = false

    /** 画布展示用底图(仅底图,不含图层):背景滤镜预览优先,背景调节经底图 colorFilter 叠加 */
    val displayBitmap: Bitmap?
        get() = if (_isComparing.value) _originalPreviewBitmap.value
        else _filterPreviewBitmap.value ?: _bitmap.value

    /**
     * 选择滤镜,按目标分流:选中位图类图层 → 写入图层 filter(经 [updateLayer] 入 undo
     * 历史);选中文字/形状图层时不直接赋值(应由 UI 先走光栅化确认,见
     * [rasterizeRequiredLayer]/[rasterizeLayer]),但清除滤镜(filter = null)仍然允许;
     * 无选中 → 写背景图滤镜状态(随整文档快照进 undo)。
     */
    fun selectFilter(filter: UiFilter<*>?) {
        setTargetEffects(filter?.let { listOf(LayerEffect(it)) }.orEmpty())
    }

    fun addEffect(filter: UiFilter<*>) {
        setTargetEffects(targetEffects + LayerEffect(filter))
    }

    fun addEffects(filters: List<UiFilter<*>>) {
        if (filters.isEmpty()) return
        setTargetEffects(targetEffects + filters.map { LayerEffect(it) })
    }

    fun removeEffect(index: Int) {
        require(index in targetEffects.indices) { "Effect index is out of bounds" }
        setTargetEffects(targetEffects.filterIndexed { position, _ -> position != index })
    }

    fun moveEffect(index: Int, delta: Int) {
        val effects = targetEffects
        val destination = index + delta
        require(index in effects.indices && destination in effects.indices) {
            "Effect position is out of bounds"
        }
        setTargetEffects(effects.toMutableList().apply {
            add(destination, removeAt(index))
        })
    }

    fun replaceEffect(index: Int, filter: UiFilter<*>) {
        require(index in targetEffects.indices) { "Effect index is out of bounds" }
        beginEffectsChange()
        writeTargetEffects(targetEffects.mapIndexed { position, effect ->
            if (position == index) effect.copy(filter = filter) else effect
        })
        finishEffectsChangeAfterIdle()
    }

    fun updateEffectMask(index: Int, mask: LayerMask?) {
        require(index in targetEffects.indices) { "Effect index is out of bounds" }
        if (targetEffects[index].mask == mask) return
        setTargetEffects(targetEffects.mapIndexed { position, effect ->
            if (position == index) effect.copy(mask = mask) else effect
        })
    }

    fun beginEffectsChange() {
        if (effectsTransactionActive) return
        history.snapshot(_layers.value)
        effectsTransactionActive = true
        refreshHistoryFlags()
    }

    fun endEffectsChange() {
        effectsChangeJob?.cancel()
        effectsChangeJob = null
        effectsTransactionActive = false
    }

    fun updateEffectStrengthTransient(index: Int, strength: Float) {
        require(index in targetEffects.indices && strength.isFinite() && strength in 0f..1f) {
            "Invalid effect strength"
        }
        beginEffectsChange()
        writeTargetEffects(targetEffects.mapIndexed { position, effect ->
            if (position == index) effect.copy(strength = strength) else effect
        })
        finishEffectsChangeAfterIdle()
    }

    private fun finishEffectsChangeAfterIdle() {
        effectsChangeJob?.cancel()
        effectsChangeJob = componentScope.launch {
            delay(500)
            effectsTransactionActive = false
        }
    }

    private fun setTargetEffects(effects: List<LayerEffect>) {
        if (effects == targetEffects) return
        if (selectedLayer?.type?.isBitmapFilterable == false && effects.isNotEmpty()) {
            AppToastHost.showFailureToast(R.string.markup_rasterize_message)
            return
        }
        endEffectsChange()
        history.snapshot(_layers.value)
        writeTargetEffects(effects)
    }

    private fun writeTargetEffects(effects: List<LayerEffect>) {
        val target = selectedLayer
        if (target != null) {
            _layers.update { layers ->
                layers.map {
                    if (it.id == target.id) it.copy(filter = null, effects = effects) else it
                }
            }
        } else {
            _baseEffects.value = effects
            _selectedFilter.value = effects.lastOrNull()?.filter
            updateFilterPreview()
        }
        onLayersChanged()
    }

    fun updateTargetMask(mask: LayerMask?) {
        if (!canMaskTarget) {
            AppToastHost.showFailureToast(R.string.studio_mask_target_required)
            return
        }
        if (mask == targetMask) return
        history.snapshot(_layers.value)
        val target = selectedLayer
        if (target == null) {
            _baseMask.value = mask
            updateFilterPreview()
        } else {
            _layers.update { list ->
                list.map { if (it.id == target.id) it.copy(mask = mask) else it }
            }
        }
        onLayersChanged()
    }

    fun prepareMaskTarget() {
        if (!canMaskTarget) {
            AppToastHost.showFailureToast(R.string.studio_mask_target_required)
            return
        }
        imageLoadingJob = launchImageTask(R.string.studio_task_mask, ImageTask.Loading) {
            val target = selectedLayer
            val size = _bitmap.value?.let { IntegerSize(it.width, it.height) }
                ?: error("No image is open")
            _maskTargetBitmap.value = when (val type = target?.type) {
                null -> studioImageReader.load(captureDocument().baseUri, size)
                is LayerType.Image -> imageGetter.getImage(data = type.imageData, size = size)
                is LayerType.Sticker -> stickerLayerExportRenderer.decodeBitmap(
                    type, size.width * STICKER_EXPORT_BASE_RATIO
                )
                is LayerType.Draw -> drawLayerExportRenderer.renderStrokesBitmap(
                    type.strokes, size.width, size.height
                )
                else -> error("This layer does not support a bitmap mask")
            }?.let(::softwareBitmap) ?: error("Could not load the mask target")
        }
    }

    fun setComparing(comparing: Boolean) {
        _isComparing.value = comparing
    }

    /** 蒙版选区预览位图(透明白色,alpha=选区),供蒙版工具 sheet 叠加显示 */
    suspend fun previewTargetMask(mask: LayerMask, width: Int, height: Int): Bitmap =
        effectsProcessor.maskAlphaPreview(mask, width, height)

    /** 滤镜 → 变换(供缩略图 coil transformation 与导出烘焙复用同一入口) */
    fun filterTransformation(filter: UiFilter<*>): Transformation<Bitmap> =
        filterProvider.filterToTransformation(filter)

    private fun updateFilterPreview() {
        val effects = _baseEffects.value
        val mask = _baseMask.value
        val base = _bitmap.value
        filterPreviewJob = null
        if ((effects.isEmpty() && mask == null) || base == null) {
            _filterPreviewBitmap.value = null
            return
        }
        filterPreviewJob = componentScope.launch {
            try {
                val filtered = effectsProcessor.apply(base, effects, mask)
                ensureActive()
                if (_bitmap.value === base && _baseEffects.value == effects && _baseMask.value == mask) {
                    _filterPreviewBitmap.value = filtered
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                reportProcessingFailure(failure)
            }
        }
    }

    private suspend fun Bitmap.withSelectedFilter(): Bitmap {
        return effectsProcessor.apply(this, _baseEffects.value, _baseMask.value)
    }

    /**
     * 取图层过滤后的内容位图(命中缓存且「内容+滤镜」均未变时返回),供预览渲染器使用;
     * 未命中返回 null,由 [syncLayerFilterCache] 异步补齐后触发重组。
     */
    fun layerFilteredBitmap(layer: MarkupLayer): Bitmap? {
        val entry = layerFilterCache[layer.id] ?: return null
        return entry
            .takeIf {
                it.effects == layer.effectiveEffects && it.mask == layer.mask && it.type == layer.type
            }
            ?.bitmap
    }

    /**
     * 同步图层滤镜缓存:剔除失效条目(图层删除/内容变更/滤镜变更),
     * 串行(smartJob)补齐缺失条目。图层提交级变更([onLayersChanged])统一走这里,
     * 按条目有效性精确失效,undo/redo 后旧值不匹配同样会按需重算。
     */
    private fun syncLayerFilterCache() {
        val layers = _layers.value
        val base = _bitmap.value ?: return
        val processedLayers = layers.count { it.effectiveEffects.isNotEmpty() || it.mask != null }
        val scale = sqrt(
            (LAYER_PREVIEW_CACHE_BYTES.toDouble() /
                (maxOf(1, processedLayers) * 4L * base.width * base.height)).coerceAtMost(1.0)
        )
        val previewSize = IntegerSize(
            (base.width * scale).roundToInt().coerceAtLeast(1),
            (base.height * scale).roundToInt().coerceAtLeast(1)
        )
        val byId = layers.associateBy { it.id }
        layerFilterCache.keys.toList().forEach { id ->
            val layer = byId[id]
            val entry = layerFilterCache[id]
            val valid = layer != null && entry != null &&
                entry.effects == layer.effectiveEffects && entry.mask == layer.mask &&
                entry.type == layer.type && entry.size == previewSize
            if (!valid) layerFilterCache.remove(id)
        }
        val pending = layers.filter { layer ->
            (layer.effectiveEffects.isNotEmpty() || layer.mask != null) &&
                layer.type.isBitmapFilterable &&
                layerFilteredBitmap(layer) == null
        }
        layerFilterJob = null
        if (pending.isEmpty()) return
        layerFilterJob = componentScope.launch {
            pending.forEach { layer ->
                try {
                    val bitmap = layerBitmapLoader.load(
                        layer, previewSize.width, previewSize.height
                    ) ?: error("Could not process the image layer")
                    ensureActive()
                    val current = _layers.value.firstOrNull { it.id == layer.id }
                    if (current?.type == layer.type &&
                        current.effectiveEffects == layer.effectiveEffects &&
                        current.mask == layer.mask
                    ) {
                        layerFilterCache[layer.id] = LayerFilterCacheEntry(
                            type = layer.type,
                            effects = layer.effectiveEffects,
                            mask = layer.mask,
                            size = previewSize,
                            bitmap = bitmap
                        )
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (failure: Exception) {
                    reportProcessingFailure(failure)
                }
            }
        }
    }

    // ---------------- 画布背景(操作台显示,会话级不持久化) ----------------

    /** 编辑器画布背景:默认(主题 surface 色)或纯色;仅影响画布显示,不参与导出,故不记 changes */
    private val _canvasBackground: MutableState<CanvasBackground> =
        mutableStateOf(CanvasBackground.Default)
    val canvasBackground: CanvasBackground by _canvasBackground

    fun setCanvasBackground(background: CanvasBackground) {
        if (_canvasBackground.value == background) return
        _canvasBackground.value = background
        registerDocumentChange()
    }

    // ---------------- 空白画布(无 uri 的内存底图) ----------------

    /**
     * 以纯色/透明底图开始创作:不产生 uri,预览/导出/分享全链路走内存底图
     * (见 [loadBaseBitmap])。[backgroundColor] 为 null 时透明,默认 PNG;
     * 否则以该颜色填充,默认 JPG。
     */
    fun startWithBlankCanvas(
        width: Int,
        height: Int,
        backgroundColor: Int?
    ) {
        if (isBusy) return
        clearPendingQuickTasks()
        imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
            memoryBudget.requireCanRender(width, height)
            val transparent = backgroundColor == null
            val base = withContext(defaultDispatcher) {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                    if (!transparent) eraseColor(backgroundColor)
                }
            }
            val path = projectStore.storeBitmap(base)
            val preview = studioImageReader.load(path, memoryBudget.previewSize(width, height))
            ensureActive()
            val format = if (transparent) ImageFormat.Png.Lossless else ImageFormat.Jpg
            beginProject(
                MarkupDocument(
                    baseUri = path,
                    width = width,
                    height = height,
                    layers = emptyList(),
                    originalUri = path,
                    exportSettings = ExportSettings(format = format)
                ),
                preview
            )
        }
    }

    /** 从内置场景模板启动创作：生成模板底图并预置全量可编辑图层 */
    fun startWithTemplate(template: StudioTemplate) {
        if (isBusy) return
        clearPendingQuickTasks()
        imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
            memoryBudget.requireCanRender(template.width, template.height)
            val base = withContext(defaultDispatcher) {
                Bitmap.createBitmap(template.width, template.height, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(template.backgroundColor)
                }
            }
            val path = projectStore.storeBitmap(base)
            val preview = studioImageReader.load(
                path, memoryBudget.previewSize(template.width, template.height)
            )
            ensureActive()
            val name = appContext.getString(template.titleRes)
            beginProject(
                MarkupDocument(
                    baseUri = path,
                    width = template.width,
                    height = template.height,
                    layers = template.buildLayers(appContext::getString),
                    originalUri = path,
                    exportSettings = ExportSettings(format = ImageFormat.Jpg)
                ),
                preview,
                name = name
            )
        }
    }

    private suspend fun loadBaseBitmap(): Bitmap? {
        val document = captureDocument()
        memoryBudget.requireCanRender(document.width, document.height)
        return studioImageReader.load(
            document.baseUri, IntegerSize(document.width, document.height)
        )
    }

    // ---------------- 裁剪 / 旋转 / 翻转(作用于底图) ----------------

    /**
     * 确认裁剪旋转变换:把 90° 步进 + 自由旋转 + 翻转 + 裁剪框合成一次变换,
     * 作用于全分辨率原图,缓存后替换底图(保留图层与历史,不走 [setUri])。
     *
     * 图层和蒙版按同一仿射变换重映射,底图资产与参数均记录到文档历史。
     */
    fun applyBaseTransform(
        rotationSteps: Int,
        freeRotation: Float,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        cropRect: NormalizedRect,
    ) {
        if (isBusy) return
        val oldSize = _sourceSize.value ?: return
        val steps = ((rotationSteps % 4) + 4) % 4
        val isIdentity = steps == 0 && freeRotation == 0f &&
            !flipHorizontal && !flipVertical && cropRect == NormalizedRect.Full
        if (isIdentity) return

        baseTransformJob = launchImageTask(
            R.string.studio_task_transforming, ImageTask.Saving
        ) {
            require(freeRotation.isFinite()) { "Invalid rotation" }
            val source = loadBaseBitmap() ?: error("No image is open")
            val result = baseImageTransformer.apply(
                source,
                BaseTransformSpec(
                    rotationSteps = steps,
                    freeRotation = freeRotation,
                    flipHorizontal = flipHorizontal,
                    flipVertical = flipVertical,
                    cropRect = cropRect
                )
            )
            val path = projectStore.storeBitmap(result)
            val preview = studioImageReader.load(
                path, memoryBudget.previewSize(result.width, result.height)
            )
            val transformedLayers = LayerBaseRemap.remap(
                layers = _layers.value,
                oldWidth = oldSize.width,
                oldHeight = oldSize.height,
                rotationSteps = steps,
                flipHorizontal = flipHorizontal,
                flipVertical = flipVertical,
                cropRect = cropRect,
                freeRotation = freeRotation,
                outputWidth = result.width,
                outputHeight = result.height
            )
            val transformedMask = _baseMask.value?.let {
                LayerBaseRemap.remapMask(
                    mask = it,
                    oldWidth = oldSize.width,
                    oldHeight = oldSize.height,
                    rotationSteps = steps,
                    freeRotation = freeRotation,
                    flipHorizontal = flipHorizontal,
                    flipVertical = flipVertical,
                    cropRect = cropRect,
                    outputWidth = result.width,
                    outputHeight = result.height
                )
            }
            val transformedBaseEffects = _baseEffects.value.map { effect ->
                effect.mask?.let { m ->
                    effect.copy(
                        mask = LayerBaseRemap.remapMask(
                            mask = m,
                            oldWidth = oldSize.width,
                            oldHeight = oldSize.height,
                            rotationSteps = steps,
                            freeRotation = freeRotation,
                            flipHorizontal = flipHorizontal,
                            flipVertical = flipVertical,
                            cropRect = cropRect,
                            outputWidth = result.width,
                            outputHeight = result.height
                        )
                    )
                } ?: effect
            }
            ensureActive()
            history.snapshot(_layers.value)
            _uri.value = path.toUri()
            _blankBaseBitmap.value = null
            _sourceSize.value = IntSize(result.width, result.height)
            exportController.applyFormat(ImageFormat.Png.Lossless.toExportFormat())
            _layers.value = transformedLayers
            _baseMask.value = transformedMask
            _baseEffects.value = transformedBaseEffects
            _baseTransforms.update {
                it + BaseTransformSpec(
                    rotationSteps = steps,
                    freeRotation = freeRotation,
                    flipHorizontal = flipHorizontal,
                    flipVertical = flipVertical,
                    cropRect = cropRect
                )
            }
            transformController.clearSelection()
            updateBitmap(preview)
            onLayersChanged()
        }
    }

    /** 把基础调节烘焙进位图;全 0 时返回原位图 */
    private fun Bitmap.withBaseAdjustments(adjustments: BaseAdjustments): Bitmap {
        if (adjustments.isNeutral) return this
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(adjustments.toColorMatrixValues()))
        }
        Canvas(output).drawBitmap(this, 0f, 0f, paint)
        return output
    }

    // ---------------- AI 图像处理(作用于底图,图层全部保留) ----------------

    private val _isAiProcessing: MutableState<Boolean> = mutableStateOf(false)
    val isAiProcessing: Boolean by _isAiProcessing

    private var aiProcessJob: Job? = null

    /**
     * AI 图像处理:取全分辨率底图([loadBaseBitmap])调 [BaiduImageProcessRepository],
     * 成功后结果图缓存并替换底图(与 [applyBaseTransform] 同路径直改 _uri/_sourceSize/
     * _bitmap,图层列表不动,归一化坐标天然适配;抠图结果为透明底 PNG)。
     * 处理中重复调用直接忽略;[cancelAiProcessing] 取消进行中的请求。
     * 成功结果先预览,采用后再记录文档历史。
     *
     * 登录与积分预检由调用方(UI 层 ActionUtils.ensureLoginAndCheckPoints)完成。
     * [pointsCost] 记在预览结果上,用户采用后才扣;取消预览或处理失败不扣。
     */
    /**
     * 本地离线主体抠图：完全在端侧 OpenCV 运行，免登录、0 积分、不上传图片，
     * 结果同样走预览确认（可替换底图或作为透明图层插入，可撤销）。
     */
    fun processLocalCutout(roi: NormalizedRect? = null) {
        if (isBusy) return
        val target = selectedLayer
        if (target != null && target.type !is LayerType.Image) {
            AppToastHost.showFailureToast(R.string.studio_ai_image_target_required)
            return
        }
        aiProcessJob = launchImageTask(R.string.studio_task_ai, ImageTask.Ai) {
            val path = (target?.type as? LayerType.Image)?.imageData?.let(::assetReference)
                ?: captureDocument().baseUri
            val result = aiController.executeLocalCutout(
                sourcePath = path,
                targetLayerId = target?.id,
                roi = roi,
            )
            ensureActive()
            aiController.setPendingResult(result)
        }
    }

    fun processAiImage(
        op: AiImageOp,
        rect: NormalizedRect? = null,
        pointsCost: Int = 0,
    ) {
        if (isBusy) return
        val target = selectedLayer
        if (target != null && target.type !is LayerType.Image) {
            AppToastHost.showFailureToast(R.string.studio_ai_image_target_required)
            return
        }
        aiProcessJob = launchImageTask(R.string.studio_task_ai, ImageTask.Ai) {
            val path = (target?.type as? LayerType.Image)?.imageData?.let(::assetReference)
                ?: captureDocument().baseUri
            val result = aiController.executeCloudAiOp(
                op = op,
                sourcePath = path,
                targetLayerId = target?.id,
                rect = rect,
                pointsCost = pointsCost,
            )
            ensureActive()
            aiController.setPendingResult(result)
        }
    }

    fun cancelAiProcessing() {
        cancelImageTasks()
    }

    fun setAiGenerationTarget(target: AiGenerationTarget) {
        aiController.setAiGenerationTarget(target, selectedLayer)
    }

    fun discardAiResult() {
        aiController.discardResult()
    }

    fun acceptAiResult(asNewLayer: Boolean = false) {
        val result = aiController.pendingAiResult ?: return
        if (asNewLayer || (!result.replaceBackground && result.targetLayerId == null)) {
            commitAddedLayer(MarkupLayer(type = LayerType.Image(result.imagePath)))
            aiController.discardResult()
            aiController.chargeAcceptedAiResult(result)
            return
        }
        if (result.targetLayerId != null) {
            if (!replaceImageLayer(result.targetLayerId, result.imagePath)) return
            aiController.discardResult()
            aiController.chargeAcceptedAiResult(result)
            return
        }
        if (isBusy) return
        imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
            val preview = studioImageReader.load(
                result.imagePath, memoryBudget.previewSize(result.width, result.height)
            )
            ensureActive()
            history.snapshot(_layers.value)
            _baseImageHistory.update { (it + captureDocument().baseUri).distinct().takeLast(50) }
            _uri.value = result.imagePath.toUri()
            _sourceSize.value = IntSize(result.width, result.height)
            exportController.applyFormat(ImageFormat.Png.Lossless)
            _baseMask.value = null
            updateBitmap(preview)
            onLayersChanged()
            aiController.discardResult()
            aiController.chargeAcceptedAiResult(result)
        }
    }

    private fun replaceImageLayer(id: String, path: String): Boolean {
        val target = _layers.value.firstOrNull { it.id == id }
        val image = target?.type as? LayerType.Image
        if (target == null || image == null) {
            AppToastHost.showFailureToast(R.string.studio_ai_image_target_required)
            return false
        }
        updateLayer(id) {
            it.copy(
                type = LayerType.Image(path),
                imageHistory = ((it.imageHistory - path) + assetReference(image.imageData))
                    .distinct().takeLast(50)
            )
        }
        return true
    }

    /** 替换图片图层素材(相册/文件),保留位置、变换、效果与蒙版;原图进图层历史可回退 */
    fun replaceImageLayerAsset(id: String, source: Uri) {
        if (!hasImage || isBusy) return
        val layer = _layers.value.firstOrNull { it.id == id }
        if (layer?.type !is LayerType.Image || layer.transform.locked) return
        imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
            val path = projectStore.importAsset(source.toString())
            ensureActive()
            replaceImageLayer(id, path)
        }
    }

    // ---------------- AI 生成图片(文生图;选中图片图层时图生图编辑) ----------------

    /**
     * AI 生成图片:登录与积分预检由调用方(UI 层)完成;复用 [isAiProcessing]
     * 防二次并驱动 LoadingDialog(不做占位图层)。
     * 成功直接落图,不走预览确认(对齐 AI 贴纸):新建 = addLayer(Image 图层,
     * 自动选中并进 undo 历史);编辑 = 选中 Image 图层的 imageData 转 base64
     * data URI 作输入图,成功 updateLayer 换图(undo 即回退)。
     * 落图成功即扣积分(仅非缓存结果),失败/取消不扣;不满意撤销即可。
     */
    fun generateImageLayer(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            AppToastHost.showFailureToast(R.string.markup_ai_generate_empty)
            return
        }
        if (isBusy) return
        val target = aiGenerationTarget
        val editLayer = selectedLayer?.takeIf { target == AiGenerationTarget.SelectedLayer }
        val inputUri = aiEditImageUri
        aiProcessJob = launchImageTask(R.string.studio_task_ai, ImageTask.Ai) {
            if (target != AiGenerationTarget.NewLayer) {
                check(canAiEdit) { appContext.getString(R.string.studio_ai_edit_unsupported) }
                check(inputUri != null) { "No AI editing target is selected" }
            }
            val size = _sourceSize.value ?: error("No image is open")
            val image = aiController.loadGeneratedImage(
                prompt = trimmed,
                inputUri = inputUri,
                outputSize = aiController.qwenOutputSize(size.width, size.height),
            )
            _taskLabel.value = appContext.getString(R.string.studio_task_ai_download)
            val path = projectStore.importAsset(image.file.absolutePath)
            ensureActive()
            aiController.recordAiContentReport(
                source = "markup_ai_image_generation",
                prompt = trimmed,
                cacheKey = image.cacheKey,
            )
            when (target) {
                AiGenerationTarget.NewLayer -> {
                    commitAddedLayer(MarkupLayer(type = LayerType.Image(path)))
                    aiController.chargeAiGeneration(image.fromCache)
                }

                AiGenerationTarget.SelectedLayer -> {
                    val layerId = editLayer?.id ?: error("No AI editing target is selected")
                    if (replaceImageLayer(layerId, path)) aiController.chargeAiGeneration(image.fromCache)
                }

                AiGenerationTarget.Background -> {
                    val (dimensions, _) = studioImageReader.preview(path)
                    aiController.setPendingResult(
                        AiImageResult(
                            imagePath = path,
                            title = appContext.getString(R.string.markup_ai_generate_title),
                            targetLayerId = null,
                            replaceBackground = true,
                            width = dimensions.width,
                            height = dimensions.height,
                            pointsCost = if (image.fromCache) 0 else aiImageProcessPointsCost()
                        )
                    )
                }
            }
        }
    }

    // ---------------- AI 生成贴纸(共享贴纸弹层 AI tab) ----------------

    private val _isGeneratingSticker: MutableState<Boolean> = mutableStateOf(false)
    val isGeneratingSticker: Boolean by _isGeneratingSticker
    private var generateStickerJob: Job? = null

    fun generateSticker(prompt: String, onSuccess: () -> Unit = {}) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            AppToastHost.showFailureToast(R.string.markup_ai_generate_empty)
            return
        }
        if (_isGeneratingSticker.value || isBusy) return
        val currentProject = projectController.projectId
        generateStickerJob = componentScope.launch {
            _isGeneratingSticker.value = true
            try {
                val image = aiController.loadGeneratedImage(
                    prompt = "$trimmed, ${MarkupAiController.STICKER_PROMPT_STYLE_SUFFIX}",
                    inputUri = null,
                    outputSize = MarkupAiController.STICKER_OUTPUT_SIZE,
                )
                val path = projectStore.importAsset(image.file.absolutePath)
                ensureActive()
                check(projectController.projectId == currentProject) { "The image project was closed" }
                aiController.recordAiContentReport(
                    source = "markup_ai_sticker_generation",
                    prompt = trimmed,
                    cacheKey = image.cacheKey,
                )
                commitAddedLayer(
                    MarkupLayer(
                        type = LayerType.Sticker(StickerSource.Generated(path))
                    )
                )
                if (!image.fromCache) {
                    BaseUtils.consumePoints(
                        degree = aiImageProcessPointsCost(),
                        desc = appContext.getString(
                            com.t8rin.imagetoolbox.core.resources.R.string.sticker_category_ai
                        ),
                        source = MarkupAiController.AI_POINTS_SOURCE,
                        showToast = true
                    )
                }
                onSuccess()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                reportProcessingFailure(failure)
            } finally {
                _isGeneratingSticker.value = false
            }
        }
    }

    // ---------------- 图层操作(修改前一律先记快照) ----------------

    fun addLayer(layer: MarkupLayer) {
        if (!hasImage || isBusy) return
        val needsImport = layer.type is LayerType.Image ||
            (layer.type as? LayerType.Sticker)?.source is StickerSource.Generated
        if (needsImport) {
            imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
                commitAddedLayer(importLayerAssets(layer))
            }
        } else {
            commitAddedLayer(layer)
        }
    }

    private suspend fun importLayerAssets(layer: MarkupLayer): MarkupLayer {
        val imported = when (val type = layer.type) {
            is LayerType.Image -> LayerType.Image(
                projectStore.importAsset(assetReference(type.imageData))
            )
            is LayerType.Sticker -> when (val source = type.source) {
                is StickerSource.Generated -> LayerType.Sticker(
                    StickerSource.Generated(projectStore.importAsset(source.path))
                )
                else -> type
            }
            else -> type
        }
        return layer.copy(
            type = imported,
            imageHistory = layer.imageHistory.map { projectStore.importAsset(it) }
        )
    }

    private fun assetReference(data: Any): String = when (data) {
        is String -> data
        is Uri -> data.toString()
        is File -> data.absolutePath
        else -> throw IllegalArgumentException("Unsupported image reference")
    }

    private fun commitAddedLayer(layer: MarkupLayer) {
        history.snapshot(_layers.value)
        _layers.update { it + layer }
        transformController.setSingleSelection(layer.id)
        onLayersChanged()
    }

    fun updateLayer(
        id: String,
        transform: (MarkupLayer) -> MarkupLayer
    ) {
        val existing = _layers.value.firstOrNull { it.id == id } ?: return
        val updated = transform(existing)
        if (updated == existing) return
        history.snapshot(_layers.value)
        _layers.update { list -> list.map { if (it.id == id) updated else it } }
        onLayersChanged()
    }

    fun updateLayerTransform(
        id: String,
        transform: LayerTransform
    ) {
        if (!transformController.isTransformTransactionActive) history.snapshot(_layers.value)
        updateLayerTransformTransient(id, transform)
        endLayerTransformChange()
        refreshHistoryFlags()
    }

    /** 画布手势拖动开始:整段手势只记一次历史快照,配合 [updateLayerTransformTransient] 使用 */
    fun beginLayerTransformChange() {
        history.snapshot(_layers.value)
        transformController.beginTransformTransaction()
        refreshHistoryFlags()
    }

    fun endLayerTransformChange() = transformController.endTransformTransaction()

    /** 画布手势拖动中:直接改值不入历史(快照已在 [beginLayerTransformChange] 记录) */
    fun updateLayerTransformTransient(
        id: String,
        transform: LayerTransform
    ) {
        val updated = transformController.applyTransformTransient(
            id = id,
            transform = transform,
            layers = _layers.value,
            sourceSize = _sourceSize.value,
        ) ?: return
        _layers.value = updated
        registerDocumentChange()
    }

    fun snapLayerTransform(transform: LayerTransform): LayerTransform =
        transformController.snapTransform(transform)

    fun renameLayer(id: String, name: String) {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "Layer name must not be empty" }
        updateLayer(id) { it.copy(name = normalized) }
    }

    fun alignLayer(id: String, horizontal: Boolean, position: Float) {
        val layer = _layers.value.firstOrNull { it.id == id && !it.transform.locked } ?: return
        updateLayerTransform(id, transformController.computeAlignedTransform(layer, horizontal, position))
    }

    fun nudgeLayer(id: String, dx: Int, dy: Int) {
        val layer = _layers.value.firstOrNull { it.id == id && !it.transform.locked } ?: return
        val size = _sourceSize.value ?: return
        updateLayerTransform(id, transformController.computeNudgedTransform(layer, dx, dy, size))
    }

    fun flipLayer(id: String, horizontal: Boolean) {
        updateLayer(id) { layer ->
            if (horizontal) layer.copy(transform = layer.transform.copy(
                flipHorizontal = !layer.transform.flipHorizontal
            )) else layer.copy(transform = layer.transform.copy(
                flipVertical = !layer.transform.flipVertical
            ))
        }
    }

    fun toggleLayerSelection(id: String) {
        if (transformController.toggleLayerSelection(id, _layers.value)) {
            _maskTargetBitmap.value = null
        }
    }

    fun groupSelectedLayers() {
        val updated = transformController.groupSelected(_layers.value) ?: return
        history.snapshot(_layers.value)
        _layers.value = updated
        onLayersChanged()
    }

    fun ungroupSelectedLayers() {
        val updated = transformController.ungroupSelected(_layers.value) ?: return
        history.snapshot(_layers.value)
        _layers.value = updated
        onLayersChanged()
    }

    fun removeSelectedLayers() {
        val ids = selectedLayerIds
        if (ids.isEmpty()) return
        history.snapshot(_layers.value)
        _layers.update { list -> list.filterNot { it.id in ids && !it.transform.locked } }
        pruneSelection()
        onLayersChanged()
    }

    fun duplicateSelectedLayers() {
        val (updated, newIds) = transformController.duplicateSelected(_layers.value) ?: return
        history.snapshot(_layers.value)
        _layers.value = updated
        transformController.setSelection(newIds, newIds.firstOrNull())
        onLayersChanged()
    }

    fun removeLayer(id: String) {
        if (_layers.value.none { it.id == id }) return
        if (id == _editSessionLayerId.value) endLayerEditSession()
        history.snapshot(_layers.value)
        _layers.update { list -> list.filterNot { it.id == id } }
        transformController.onLayerRemoved(id)
        onLayersChanged()
    }

    fun duplicateLayer(id: String) {
        val source = _layers.value.find { it.id == id } ?: return
        history.snapshot(_layers.value)
        val copy = source.copy(id = UUID.randomUUID().toString(), groupId = null)
        _layers.update { list ->
            list.toMutableList().apply { add(list.indexOf(source) + 1, copy) }
        }
        transformController.setSingleSelection(copy.id)
        onLayersChanged()
    }

    fun toggleLayerVisible(id: String) = updateLayer(id) {
        it.copy(transform = it.transform.copy(visible = !it.transform.visible))
    }

    fun toggleLayerLocked(id: String) = updateLayer(id) {
        it.copy(transform = it.transform.copy(locked = !it.transform.locked))
    }

    fun setLayerAlpha(
        id: String,
        alpha: Float
    ) = updateLayer(id) {
        it.copy(transform = it.transform.copy(alpha = alpha.coerceIn(0f, 1f)))
    }

    /** 透明度拖动开始:整段拖动只记一次历史快照,配合 [updateLayerAlphaTransient] 使用 */
    fun beginLayerAlphaChange() {
        history.snapshot(_layers.value)
        onLayersChanged()
    }

    /** 透明度拖动中:直接改值不入历史(快照已在 [beginLayerAlphaChange] 记录) */
    fun updateLayerAlphaTransient(
        id: String,
        alpha: Float
    ) {
        if (_layers.value.none { it.id == id }) return
        _layers.update { list ->
            list.map {
                if (it.id == id) {
                    it.copy(transform = it.transform.copy(alpha = alpha.coerceIn(0f, 1f)))
                } else it
            }
        }
        registerDocumentChange()
    }

    /** 文字层框尺寸拖动手势中间帧:直接改 widthRatio 不入历史(快照已在 [beginLayerTransformChange] 记录);拖动即落固定框宽态 */
    fun updateTextWidthRatioTransient(
        id: String,
        widthRatio: Float
    ) {
        if (_layers.value.none { it.id == id }) return
        _layers.update { list ->
            list.map { layer ->
                if (layer.id == id && layer.type is LayerType.Text) {
                    layer.copy(
                        type = layer.type.copy(
                            widthRatio = widthRatio.coerceIn(0.05f, 1f),
                            widthManuallySet = true
                        )
                    )
                } else layer
            }
        }
        registerDocumentChange()
    }

    /**
     * 就地编辑时文字框宽度变了:按对齐方式钉住锚点边,防止"中心锚点"让文字边输入边左右飘。
     * 左对齐 = 框往右长(中心右移半个增量);右对齐 = 往左长;居中/两端对齐 = 对称长,不动。
     */
    fun shiftTextLayerAnchor(
        id: String,
        deltaWidthPx: Float,
        canvasWidthPx: Float
    ) {
        val layer = _layers.value.find { it.id == id } ?: return
        val shifted = transformController.computeTextAnchorShift(layer, deltaWidthPx, canvasWidthPx) ?: return
        updateLayerInEditSession(id) { current -> current.copy(transform = shifted) }
    }

    /** 形状图层参数更新(形状种类/样式/颜色等离散修改),正常入历史 */
    fun updateShapeSpec(
        id: String,
        spec: ShapeSpec
    ) = updateLayer(id) { layer ->
        (layer.type as? LayerType.Shape)
            ?.let { layer.copy(type = it.copy(spec = spec)) }
            ?: layer
    }

    /** 形状参数拖动开始:整段拖动只记一次历史快照,配合 [updateShapeSpecTransient] 使用 */
    fun beginShapeSpecChange() {
        history.snapshot(_layers.value)
        onLayersChanged()
    }

    /** 形状参数拖动中:直接改值不入历史(快照已在 [beginShapeSpecChange] 记录) */
    fun updateShapeSpecTransient(
        id: String,
        spec: ShapeSpec
    ) {
        if (_layers.value.none { it.id == id }) return
        _layers.update { list ->
            list.map { layer ->
                if (layer.id == id && layer.type is LayerType.Shape) {
                    layer.copy(type = LayerType.Shape(spec))
                } else layer
            }
        }
        registerDocumentChange()
    }

    fun setLayerBlendMode(
        id: String,
        blendMode: LayerBlendMode
    ) = updateLayer(id) {
        it.copy(transform = it.transform.copy(blendMode = blendMode))
    }

    /** z 序上移一位(列表尾部是最顶层) */
    fun moveLayerUp(id: String) = moveLayer(id, delta = 1)

    /** z 序下移一位 */
    fun moveLayerDown(id: String) = moveLayer(id, delta = -1)

    private fun moveLayer(
        id: String,
        delta: Int
    ) {
        val list = _layers.value
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        val target = index + delta
        if (target !in list.indices) return
        history.snapshot(list)
        _layers.update { current ->
            current.toMutableList().apply { add(target, removeAt(index)) }
        }
        onLayersChanged()
    }

    /**
     * 向下合并:把该图层与其下方最近一个可见图层按原图尺寸烘焙成一张透明底
     * PNG,缓存后以图片图层替换原两个图层。烘焙图像素已含位置信息,故新图层
     * transform 保持居中;scale 取 1/[IMAGE_LAYER_BASE_WIDTH_RATIO] 抵消图片图层
     * 的基础宽度比例,使烘焙图恰好铺满画布。下方没有可合并图层时 toast 提示。
     * 各图层自身的滤镜/调节随合并烘焙进结果位图,合并后图层不再携带。
     */
    fun mergeLayerDown(id: String) {
        if (isBusy) return
        val list = _layers.value
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return
        val layer = list[index]
        if (layer.transform.locked) return
        val lowerLayer = (index - 1 downTo 0)
            .map { list[it] }
            .firstOrNull { it.transform.visible }
        if (lowerLayer == null) {
            AppToastHost.showToast(R.string.markup_merge_no_layer_below)
            return
        }
        if (lowerLayer.transform.locked) {
            AppToastHost.showFailureToast(R.string.studio_merge_locked)
            return
        }
        if (layer.transform.blendMode != LayerBlendMode.Normal ||
            lowerLayer.transform.blendMode != LayerBlendMode.Normal
        ) {
            AppToastHost.showFailureToast(R.string.studio_merge_blended)
            return
        }
        val size = _sourceSize.value
            ?: _bitmap.value?.let { IntSize(it.width, it.height) }
        if (size == null || size.width <= 0 || size.height <= 0) return

        mergeJob = launchImageTask(R.string.studio_task_rendering, ImageTask.Saving) {
            memoryBudget.requireCanRender(size.width, size.height)
            val base = withContext(defaultDispatcher) {
                Bitmap.createBitmap(
                    size.width,
                    size.height,
                    Bitmap.Config.ARGB_8888
                )
            }
            val baked = markupLayersApplier.applyToImage(
                image = base,
                layers = listOf(lowerLayer, layer),
                filteredLayers = emptyMap()
            )
            val path = projectStore.storeBitmap(baked)
            ensureActive()
            history.snapshot(_layers.value)
            val mergedLayer = MarkupLayer(
                type = LayerType.Image(imageData = path),
                transform = LayerTransform(scale = 1f / IMAGE_LAYER_BASE_WIDTH_RATIO)
            )
            _layers.update { current ->
                val upperIndex = current.indexOfFirst { it.id == id }
                val lowerIndex = current.indexOfFirst { it.id == lowerLayer.id }
                if (upperIndex <= lowerIndex) {
                    current
                } else {
                    current.toMutableList().apply {
                        removeAt(upperIndex)
                        removeAt(lowerIndex)
                        add(lowerIndex, mergedLayer)
                    }
                }
            }
            transformController.setSingleSelection(mergedLayer.id)
            onLayersChanged()
        }
    }

    private var rasterizeJob: Job? = null

    /**
     * 光栅化图层:把该图层(文字/形状等矢量图层)按底图全分辨率画到等底图尺寸的
     * 透明位图(带其位置/缩放/旋转;alpha 不烘焙、由新图层 transform 沿用,避免双重
     * 生效;调节保留在图层字段上不烘焙),缓存后以图片图层原位替换,替换前记一次
     * 历史快照(可撤销)。与 [mergeLayerDown] 同理,scale 取
     * 1/[IMAGE_LAYER_BASE_WIDTH_RATIO] 抵消图片图层基础宽度比例,使烘焙图铺满画布。
     * 图层 id 保持不变,选中态/编辑会话引用不受影响。
     * 完成后回调 [onRasterized](如滤镜流程:光栅化后再应用滤镜);失败 toast 提示。
     */
    fun rasterizeLayer(
        layerId: String,
        onRasterized: () -> Unit = {}
    ) {
        if (isBusy) return
        val layer = _layers.value.find { it.id == layerId } ?: return
        // 位图类图层无需光栅化(该入口面向文字/形状),涂鸦虽可光栅化但无必要
        if (layer.type.isBitmapFilterable) return
        if (layer.transform.locked) return
        val size = _sourceSize.value
            ?: _bitmap.value?.let { IntSize(it.width, it.height) }
        if (size == null || size.width <= 0 || size.height <= 0) return

        rasterizeJob = launchImageTask(R.string.studio_task_rendering, ImageTask.Saving) {
            memoryBudget.requireCanRender(size.width, size.height)
            val path = run {
                val base = withContext(defaultDispatcher) {
                    Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
                }
                // alpha 不烘焙(新图层 transform 沿用);调节不烘焙(保留在图层字段,
                // 光栅化后仍可实时调节),避免双重生效
                val bakeLayer = layer.copy(
                    transform = layer.transform.copy(alpha = 1f, blendMode = LayerBlendMode.Normal),
                    adjustments = BaseAdjustments()
                )
                val baked = markupLayersApplier.applyToImage(
                    image = base,
                    layers = listOf(bakeLayer)
                )
                projectStore.storeBitmap(baked)
            }
            ensureActive()
            history.snapshot(_layers.value)
            val imageLayer = layer.copy(
                type = LayerType.Image(imageData = path),
                transform = layer.transform.copy(
                    centerX = 0.5f,
                    centerY = 0.5f,
                    scale = 1f / IMAGE_LAYER_BASE_WIDTH_RATIO,
                    rotation = 0f,
                    flipHorizontal = false,
                    flipVertical = false
                )
            )
            _layers.update { list ->
                list.map { if (it.id == layerId) imageLayer else it }
            }
            onLayersChanged()
            isCompoundEdit = true
            try {
                onRasterized()
            } finally {
                isCompoundEdit = false
            }
        }
    }

    fun reorderLayers(layers: List<MarkupLayer>) {
        reorderLayersAndBase(layers, _baseOrder.value)
    }

    /** 图层 z 序 + 背景位置一次性提交(背景在面板里与图层一起拖拽排序),只记一次历史快照 */
    fun reorderLayersAndBase(layers: List<MarkupLayer>, baseOrder: Int) {
        val coercedOrder = baseOrder.coerceIn(0, layers.size)
        if (layers == _layers.value && coercedOrder == _baseOrder.value) return
        history.snapshot(_layers.value)
        _layers.value = layers
        _baseOrder.value = coercedOrder
        onLayersChanged()
    }

    /** 背景(底图)显隐:隐藏后画布/导出均为透明底,图层照常渲染,可撤销 */
    fun toggleBaseVisible() {
        history.snapshot(_layers.value)
        _baseVisible.value = !_baseVisible.value
        onLayersChanged()
    }

    /**
     * 删除背景:底图替换为同尺寸透明底(画布尺寸与图层保留),原底图进资产历史,
     * 整体走一次文档快照可撤销。参考 [startWithBlankCanvas] 的透明底图链路。
     */
    fun removeBaseBackground() {
        if (!hasImage || isBusy) return
        imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
            val size = _sourceSize.value ?: error("No image dimensions are available")
            memoryBudget.requireCanRender(size.width, size.height)
            val blank = withContext(defaultDispatcher) {
                Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            }
            val path = try {
                projectStore.storeBitmap(blank)
            } finally {
                blank.recycle()
            }
            val preview = studioImageReader.load(path, memoryBudget.previewSize(size.width, size.height))
            ensureActive()
            history.snapshot(_layers.value)
            _baseImageHistory.update { (it + captureDocument().baseUri).distinct().takeLast(50) }
            _uri.value = path.toUri()
            _blankBaseBitmap.value = null
            _baseMask.value = null
            _baseEffects.value = emptyList()
            _baseAdjustments.value = BaseAdjustments()
            _selectedFilter.value = null
            _baseVisible.value = true
            exportController.applyFormat(ImageFormat.Png.Lossless)
            updateBitmap(preview)
            onLayersChanged()
        }
    }

    fun clearLayers() {
        if (_layers.value.isEmpty()) return
        history.snapshot(_layers.value)
        _layers.value = emptyList()
        transformController.clearSelection()
        onLayersChanged()
    }

    fun selectLayer(id: String?) {
        endEffectsChange()
        endLayerTransformChange()
        if (id != _editSessionLayerId.value && editSession != null) {
            commitLayerEditSession()
        }
        transformController.selectLayer(id, _layers.value)
        _maskTargetBitmap.value = null
        // 选中只负责选中,不自动弹文字样式面板:
        // 面板/选区工具条要等用户真正框选文字或主动点底部「文字设置」Tab 才出现。
        // 就地编辑仍走「再点已选中文字」(EditBox onEditRequest)。
    }

    fun setActiveTool(id: String?) {
        _activeToolId.value = id
    }

    // ---------------- 图层编辑会话(文字工具页:整个会话 = 一次历史粒度) ----------------

    /**
     * 编辑会话快照。[preEditLayers] 为进入会话时的完整图层列表;
     * [createdLayerId] 非空表示「新建图层再编辑」流程(快照中已含该新图层);
     * [inPlaceEdit] = 就地编辑模式(true:画布内输入框+弹键盘+手势关闭;
     * false:纯面板会话,只出样式面板,图层保持可选中可拖动——
     * 选中文字图层/底部「文字设置」Tab 自动调起的就是纯面板会话,对齐图文卡片)
     */
    private class LayerEditSession(
        val preEditDocument: MarkupDocument,
        val createdLayerId: String?,
        var inPlaceEdit: Boolean,
    ) {
        val preEditLayers get() = preEditDocument.layers
    }

    private var editSession: LayerEditSession? = null

    private val _editSessionLayerId: MutableState<String?> = mutableStateOf(null)

    /** 正在编辑会话中编辑的图层 id,会话外为 null */
    val editSessionLayerId: String? by _editSessionLayerId

    /** 当前会话是否为「新建文字图层」流程 */
    val isEditSessionNewLayer: Boolean get() = editSession?.createdLayerId != null

    private val _editSessionInPlace: MutableState<Boolean> = mutableStateOf(true)

    /** 当前会话是否为就地编辑模式(false = 纯面板会话:只出样式面板不动画布编辑器) */
    val editSessionInPlace: Boolean by _editSessionInPlace

    /**
     * 开始文字图层编辑会话。[layerId] 为空时先经 [addLayer] 新建默认空文字图层
     * (自带一次历史快照)再记会话;非空时直接编辑该已有文字图层。
     * 会话期间的一切修改都应走 [updateLayerInEditSession] 等 transient 接口。
     * 重复进入同一图层的会话 = 幂等,仅在 [inPlaceEdit]=true 时升级为就地编辑;
     * 换图层/新建时先结算(commit)当前会话。新建图层强制就地编辑(要等用户输入)。
     */
    fun beginTextEditSession(layerId: String? = null, inPlaceEdit: Boolean = true) {
        editSession?.let { current ->
            val currentId = _editSessionLayerId.value
            if (currentId != null) {
                if (layerId == currentId) {
                    if (inPlaceEdit && !current.inPlaceEdit) {
                        current.inPlaceEdit = true
                        _editSessionInPlace.value = true
                    }
                    return
                }
                commitLayerEditSession()
            }
        }
        val effectiveInPlace = inPlaceEdit || layerId == null
        val beforeEdit = captureDocument()
        val targetId: String
        if (layerId == null) {
            val layer = MarkupLayer(type = LayerType.Text.Default.copy(text = ""))
            _layers.update { it + layer }
            targetId = layer.id
        } else {
            val layer = _layers.value.find { it.id == layerId }
            if (layer == null || layer.type !is LayerType.Text) return
            targetId = layerId
        }
        editSession = LayerEditSession(
            preEditDocument = beforeEdit,
            createdLayerId = targetId.takeIf { layerId == null },
            inPlaceEdit = effectiveInPlace
        )
        _editSessionInPlace.value = effectiveInPlace
        _editSessionLayerId.value = targetId
        transformController.setSingleSelection(targetId)
    }

    /** 会话内图层修改:直接改值不入历史,确认/取消时统一结算 */
    fun updateLayerInEditSession(
        id: String,
        transform: (MarkupLayer) -> MarkupLayer
    ) {
        if (_layers.value.none { it.id == id }) return
        _layers.update { list -> list.map { if (it.id == id) transform(it) else it } }
        registerDocumentChange()
    }

    /** 会话内删除图层(不入历史):随后接 [commitLayerEditSession],undo 一次即可恢复 */
    fun removeLayerInEditSession(id: String) {
        if (_layers.value.none { it.id == id }) return
        _layers.update { list -> list.filterNot { it.id == id } }
        registerDocumentChange()
    }

    /** 会话内复制图层(不入历史):副本插入原图层之上,编辑对象切换到副本 */
    fun duplicateLayerInEditSession(id: String) {
        val source = _layers.value.find { it.id == id } ?: return
        val copy = source.copy(id = java.util.UUID.randomUUID().toString())
        _layers.update { list ->
            list.toMutableList().apply { add(list.indexOf(source) + 1, copy) }
        }
        _editSessionLayerId.value = copy.id
        transformController.setSingleSelection(copy.id)
        registerDocumentChange()
    }

    /**
     * 确认会话:整个会话的变更压成一次历史记录。
     * 新建图层文本为空(或已在会话内删除)时等同放弃:恢复会话前状态并
     * 移除该新图层,不产生新历史。
     */
    fun commitLayerEditSession() {
        val session = editSession ?: return
        val createdId = session.createdLayerId
        if (createdId != null) {
            val createdText = (_layers.value.find { it.id == createdId }
                ?.type as? LayerType.Text)?.text
            if (createdText.isNullOrBlank()) {
                _layers.value = session.preEditLayers.filterNot { it.id == createdId }
                endLayerEditSession()
                pruneSelection()
                onLayersChanged()
                return
            }
        }
        if (_layers.value != session.preEditLayers) {
            documentHistory.snapshot(session.preEditDocument)
        }
        endLayerEditSession()
        onLayersChanged()
    }

    /** 取消会话:恢复会话前状态(新建流程连新图层一并移除),不入历史 */
    fun cancelLayerEditSession() {
        val session = editSession ?: return
        _layers.value = session.preEditLayers.filterNot { it.id == session.createdLayerId }
        endLayerEditSession()
        pruneSelection()
        onLayersChanged()
    }

    private fun endLayerEditSession() {
        editSession = null
        _editSessionLayerId.value = null
        _editSessionInPlace.value = true
    }

    /**
     * 项目级写盘(openProject/setUri 切换)前结算进行中的文字编辑会话:
     * commit 路径会丢弃空内容的新建层、保留有效编辑,避免会话临时图层随写盘落库
     */
    private fun settleTextEditSession() {
        if (editSession != null) commitLayerEditSession()
    }

    // ---------------- undo / redo ----------------

    fun undo() {
        traverseHistory(undo = true)
    }

    fun redo() {
        traverseHistory(undo = false)
    }

    private fun traverseHistory(undo: Boolean) {
        if (!hasImage || isBusy) return
        endEffectsChange()
        val current = captureDocument()
        val next = if (undo) documentHistory.undo(current) else documentHistory.redo(current)
        if (next == null) return
        val existingPreview = _bitmap.value
        // 底图未变更（绝大多数图层/文字/调色撤销场景）：直接复用内存底图与未失效图层缓存，实现零闪烁瞬切
        if (existingPreview != null && !existingPreview.isRecycled &&
            next.baseUri == current.baseUri &&
            next.width == current.width &&
            next.height == current.height
        ) {
            applyDocument(next, existingPreview, reuseBaseAndCache = true)
            pruneSelection()
            onLayersChanged()
            return
        }
        imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
            var restored = false
            try {
                val preview = studioImageReader.load(
                    next.baseUri, memoryBudget.previewSize(next.width, next.height)
                )
                ensureActive()
                applyDocument(next, preview, reuseBaseAndCache = false)
                restored = true
                pruneSelection()
                onLayersChanged()
            } finally {
                if (!restored) {
                    if (undo) documentHistory.redo(next) else documentHistory.undo(next)
                }
                refreshHistoryFlags()
            }
        }
    }

    private fun pruneSelection() = transformController.pruneSelection(_layers.value)

    private fun onLayersChanged() {
        refreshHistoryFlags()
        registerDocumentChange()
        syncLayerFilterCache()
    }

    private fun refreshHistoryFlags() {
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    private fun captureDocument(): MarkupDocument {
        val size = _sourceSize.value ?: error("No image dimensions are available")
        return MarkupDocument(
            baseUri = _uri.value?.toString() ?: error("No image asset is open"),
            width = size.width,
            height = size.height,
            layers = _layers.value,
            baseAdjustments = _baseAdjustments.value,
            baseEffects = _baseEffects.value,
            baseMask = _baseMask.value,
            baseTransforms = _baseTransforms.value,
            baseImageHistory = _baseImageHistory.value,
            exportSettings = exportController.exportSettings,
            originalUri = _originalUri.value,
            sourceUri = _sourceUri.value,
            saveExif = exportController.saveExif,
            workspaceBackground = _canvasBackground.value,
            baseVisible = _baseVisible.value,
            baseOrder = _baseOrder.value
        )
    }

    private fun applyDocument(
        document: MarkupDocument,
        preview: Bitmap,
        reuseBaseAndCache: Boolean = false,
    ) {
        projectController.incrementRevision()
        compositePreviewJob?.cancel()
        val baseEffectsUnchanged = reuseBaseAndCache &&
            document.baseEffects == _baseEffects.value &&
            document.baseMask == _baseMask.value
        if (!baseEffectsUnchanged) {
            filterPreviewJob = null
            _filterPreviewBitmap.value = null
        }
        if (!reuseBaseAndCache) {
            layerFilterJob = null
            layerFilterCache.clear()
        }
        _compositePreview.value = null
        _maskTargetBitmap.value = null
        _uri.value = document.baseUri.toUri()
        _blankBaseBitmap.value = null
        _sourceSize.value = IntSize(document.width, document.height)
        _layers.value = document.layers
        _baseAdjustments.value = document.baseAdjustments
        _baseEffects.value = document.baseEffects
        _selectedFilter.value = document.baseEffects.lastOrNull()?.filter
        _baseMask.value = document.baseMask
        _baseTransforms.value = document.baseTransforms
        _baseImageHistory.value = document.baseImageHistory
        exportController.applyFromDocument(document.exportSettings, document.saveExif)
        _originalUri.value = document.originalUri
        _sourceUri.value = document.sourceUri
        _canvasBackground.value = document.workspaceBackground
        _baseVisible.value = document.baseVisible
        _baseOrder.value = document.baseOrder.coerceIn(0, document.layers.size)
        if (!reuseBaseAndCache) {
            _bitmap.value = softwareBitmap(preview)
        }
        _isComparing.value = false
        if (!baseEffectsUnchanged) updateFilterPreview()
        syncLayerFilterCache()
    }

    private fun registerDocumentChange() {
        registerChanges()
        projectController.incrementRevision()
        _compositePreview.value = null
        if (hasImage && editSession == null) {
            projectController.scheduleAutosave(
                document = captureDocument(),
                cachedThumbnail = { _compositePreview.value to compositePreviewRevision },
                renderThumbnail = { doc -> renderDocument(doc, preview = true) },
            )
        }
    }

    private suspend fun persistCurrentProject(interactive: Boolean): Boolean {
        val id = projectController.projectId ?: error("No project ID")
        return projectController.persistProject(
            id = id,
            name = projectName,
            document = captureDocument(),
            revision = projectController.documentRevision,
            interactive = interactive,
            cachedThumbnail = { _compositePreview.value to compositePreviewRevision },
            renderThumbnail = { doc -> renderDocument(doc, preview = true) },
        )
    }

    fun saveProject(onComplete: () -> Unit = {}) {
        if (!hasImage || editSession != null) return
        projectController.saveProject(
            document = captureDocument(),
            cachedThumbnail = { _compositePreview.value to compositePreviewRevision },
            renderThumbnail = { doc -> renderDocument(doc, preview = true) },
            onComplete = onComplete,
        )
    }

    // ---------------- 配方与批处理（委托给 MarkupRecipeController） ----------------

    fun saveRecipeFromCurrent(name: String) {
        if (!hasImage || editSession != null) return
        recipeController.saveRecipeFromDocument(name, captureDocument())
    }

    fun deleteRecipe(recipe: MarkupRecipe) = recipeController.deleteRecipe(recipe)

    /** 把配方应用到当前项目:一步 undo 可整体撤回 */
    fun applyRecipe(recipe: MarkupRecipe) {
        if (!hasImage || isBusy || editSession != null) return
        history.snapshot(_layers.value)
        val added = recipe.instantiateLayers()
        if (added.isNotEmpty()) {
            _layers.update { it + added }
        }
        _baseAdjustments.value = recipe.adjustments
        _baseEffects.value = recipe.effects
        _baseMask.value = recipe.mask
        exportController.applyFromDocument(recipe.exportSettings, exportController.saveExif)
        updateFilterPreview()
        onLayersChanged()
    }

    fun setBatchImages(uris: List<Uri>) = recipeController.setBatchImages(uris)

    fun runBatch(recipe: MarkupRecipe) = recipeController.runBatch(recipe)

    fun cancelBatch() = recipeController.cancelBatch()

    fun renameProject(name: String) {
        if (projectController.renameProject(name)) registerDocumentChange()
    }

    fun openProject(id: String) {
        if (isBusy) return
        clearPendingQuickTasks()
        imageLoadingJob = launchImageTask(R.string.studio_task_loading, ImageTask.Loading) {
            settleTextEditSession()
            if (hasImage && haveChanges && !persistCurrentProject(interactive = false)) {
                return@launchImageTask
            }
            val document = projectStore.load(id)
            val preview = studioImageReader.load(
                document.baseUri, memoryBudget.previewSize(document.width, document.height)
            )
            val original = document.originalUri?.let { studioImageReader.preview(it).second } ?: preview
            ensureActive()
            history.clear()
            endLayerEditSession()
            transformController.clearSelection()
            projectController.onProjectOpened(id)
            applyDocument(document, preview)
            _originalPreviewBitmap.value = original
            registerChangesCleared()
            refreshHistoryFlags()
        }
    }

    fun deleteProject(id: String) = projectController.deleteProject(id)

    fun closeProject() {
        if (isBusy) return
        saveProject(onComplete = ::clearEditorState)
    }

    private enum class ImageTask { Loading, Saving, Ai }

    private val isBusy: Boolean
        get() = _isSaving.value || _isImageLoading.value || _isAiProcessing.value

    private fun launchImageTask(
        label: Int,
        task: ImageTask,
        onFailure: ((Throwable) -> Unit)? = null,
        block: suspend CoroutineScope.() -> Unit,
    ): Job {
        cancelImageTasks()
        val generation = ++taskGeneration
        _taskLabel.value = appContext.getString(label)
        _isSaving.value = task == ImageTask.Saving
        _isImageLoading.value = task == ImageTask.Loading
        _isAiProcessing.value = task == ImageTask.Ai
        return componentScope.launch(start = CoroutineStart.DEFAULT) {
            try {
                block()
                ensureActive()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                if (onFailure != null) onFailure(failure) else reportProcessingFailure(failure)
            } finally {
                if (generation == taskGeneration) {
                    _isSaving.value = false
                    _isImageLoading.value = false
                    _isAiProcessing.value = false
                    _taskLabel.value = null
                }
            }
        }
    }

    private fun reportProcessingFailure(failure: Throwable) {
        failure.makeLog(LOG_TAG)
        val gatewayError = (failure as? GatewayHttpException)?.error
        if (gatewayError != null) {
            when {
                gatewayError.isContactVerificationRequired -> {
                    AppEventBus.emit(VerifyContactEvent(source = "markup_layers_ai"))
                }
                gatewayError.isPointsInsufficient -> {
                    AppEventBus.emit(
                        MainClickEvent(
                            from = MainClickEventFrom.MARKUP_AI,
                            type = MainShowType.BUY_COFFEE,
                        )
                    )
                }
            }
            AppToastHost.showFailureToast(
                appContext.getString(R.string.studio_processing_failed, gatewayError.message)
            )
            return
        }
        val message = when (failure) {
            is ImageRenderLimitException ->
                appContext.getString(R.string.studio_processing_limit, failure.width, failure.height)
            is java.io.IOException ->
                appContext.getString(R.string.studio_processing_failed, NetworkUtils.getFriendlyErrorMessage(failure))
            else ->
                appContext.getString(R.string.studio_processing_failed, failure.message.orEmpty())
        }
        AppToastHost.showFailureToast(message)
    }

    private fun cancelImageTasks() {
        taskGeneration++
        exportController.cancelSaving()
        listOf(mergeJob, baseTransformJob, aiProcessJob, rasterizeJob,
            imageLoadingJob, generateStickerJob)
            .forEach { it?.cancel() }
        mergeJob = null
        baseTransformJob = null
        aiProcessJob = null
        rasterizeJob = null
        imageLoadingJob = null
        generateStickerJob = null
        _isGeneratingSticker.value = false
        _isSaving.value = false
        _isImageLoading.value = false
        _isAiProcessing.value = false
        _taskLabel.value = null
    }

    fun cancelAllImageTasks() {
        cancelImageTasks()
    }

    private fun softwareBitmap(bitmap: Bitmap): Bitmap =
        if (Build.VERSION.SDK_INT >= 26 && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
                ?: error("Could not create a software image")
        } else bitmap

    // ---------------- 图片加载 ----------------

    fun setUri(
        uri: Uri,
        onFailure: (Throwable) -> Unit,
    ) {
        if (isBusy) {
            clearPendingQuickTasks()
            return
        }
        imageLoadingJob = launchImageTask(
            R.string.studio_task_loading,
            ImageTask.Loading,
            onFailure = { failure ->
                clearPendingQuickTasks()
                onFailure(failure)
            }
        ) {
            settleTextEditSession()
            if (hasImage && haveChanges && !persistCurrentProject(interactive = false)) {
                clearPendingQuickTasks()
                return@launchImageTask
            }
            val path = projectStore.importAsset(uri.toString())
            val (size, preview) = studioImageReader.preview(path)
            val format = ImageFormat[imageGetter.getExtension(uri.toString())].toExportFormat()
            ensureActive()
            beginProject(
                MarkupDocument(
                    baseUri = path,
                    width = size.width,
                    height = size.height,
                    layers = emptyList(),
                    originalUri = path,
                    sourceUri = uri.toString(),
                    exportSettings = ExportSettings(format = format)
                ),
                preview,
                uri.filename()?.substringBeforeLast('.')
            )
            projectController.recordRecentAccess(uri)
        }
    }

    private fun updateBitmap(bitmap: Bitmap?) {
        _bitmap.value = bitmap?.let(::softwareBitmap)
        filterPreviewJob = null
        _filterPreviewBitmap.value = null
        layerFilterJob = null
        layerFilterCache.clear()
        updateFilterPreview()
        syncLayerFilterCache()
    }

    private fun beginProject(document: MarkupDocument, preview: Bitmap, name: String? = null) {
        history.clear()
        endLayerEditSession()
        transformController.clearSelection()
        _activeToolId.value = null
        projectController.beginNewProject(name)
        _originalPreviewBitmap.value = preview
        applyDocument(document, preview)
        refreshHistoryFlags()
        registerDocumentChange()
    }

    override fun resetState() {
        if (hasImage && haveChanges) {
            closeProject()
        } else {
            clearEditorState()
        }
    }

    private fun clearEditorState() {
        clearPendingQuickTasks()
        cancelImageTasks()
        projectController.reset()
        endEffectsChange()
        transformController.reset()
        isCompoundEdit = false
        compositePreviewJob?.cancel()
        compositePreviewJob = null
        compositePreviewRevision = -1L
        _originalUri.value = null
        _sourceUri.value = null
        _originalPreviewBitmap.value = null
        _compositePreview.value = null
        _maskTargetBitmap.value = null
        _isComparing.value = false
        _bitmap.value = null
        _uri.value = null
        _blankBaseBitmap.value = null
        _sourceSize.value = null
        aiProcessJob = null
        _layers.value = emptyList()
        _activeToolId.value = null
        _baseAdjustments.value = BaseAdjustments()
        _selectedFilter.value = null
        _baseEffects.value = emptyList()
        _baseMask.value = null
        _baseTransforms.value = emptyList()
        _baseImageHistory.value = emptyList()
        _baseVisible.value = true
        _baseOrder.value = 0
        aiController.reset()
        _filterPreviewBitmap.value = null
        layerFilterJob = null
        layerFilterCache.clear()
        rasterizeJob = null
        _canvasBackground.value = CanvasBackground.Default
        endLayerEditSession()
        history.clear()
        _canUndo.value = false
        _canRedo.value = false
        registerChangesCleared()
    }

    // ---------------- 导出(原图重绘,不再截图) ----------------

    private suspend fun renderDocument(document: MarkupDocument, preview: Boolean): Bitmap {
        val target = if (preview) {
            memoryBudget.previewSize(document.width, document.height)
        } else {
            document.exportSettings.toImageInfo(document.width, document.height).let {
                IntegerSize(it.width, it.height)
            }
        }
        memoryBudget.requireCanRender(target.width, target.height)
        val (belowBase, aboveBase) = partitionVisibleLayersAroundBase(
            layers = document.layers,
            baseOrder = document.baseOrder,
        )
        // 背景隐藏时用透明底,不再解码底图;调节/效果/蒙版只作用于真实底图
        val preparedBase = if (document.baseVisible) {
            val source = studioImageReader.load(document.baseUri, target)
            effectsProcessor.apply(source, document.baseEffects, document.baseMask)
                .withBaseAdjustments(document.baseAdjustments)
        } else {
            Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888)
        }
        // baseOrder > 0 时背景不再垫底:下层图层先绘到透明画布,盖上底图,再绘上层图层
        val composed = if (belowBase.isEmpty()) {
            preparedBase
        } else {
            val under = markupLayersApplier.applyToImage(
                image = Bitmap.createBitmap(target.width, target.height, Bitmap.Config.ARGB_8888),
                layers = belowBase,
                filteredLayers = emptyMap()
            )
            Canvas(under).drawBitmap(preparedBase, 0f, 0f, null)
            under
        }
        return markupLayersApplier.applyToImage(
            image = composed,
            layers = aboveBase,
            filteredLayers = emptyMap()
        )
    }

    private suspend fun renderResultBitmap(): Bitmap = renderDocument(captureDocument(), preview = false)

    fun prepareExportPreview() {
        scheduleCompositePreview(immediate = true)
    }

    private fun scheduleCompositePreview(immediate: Boolean = false) {
        if (!hasImage) return
        val document = captureDocument()
        val revision = projectController.documentRevision
        compositePreviewJob?.cancel()
        compositePreviewJob = componentScope.launch {
            try {
                if (!immediate) delay(400)
                val preview = renderDocument(document, preview = true)
                if (revision == projectController.documentRevision) {
                    _compositePreview.value = preview
                    compositePreviewRevision = revision
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                reportProcessingFailure(failure)
            }
        }
    }

    fun updateExportSettings(settings: ExportSettings) = exportController.updateExportSettings(settings)

    fun saveBitmap(
        oneTimeSaveLocationUri: String?,
        onComplete: (saveResult: SaveResult) -> Unit,
    ) = exportController.saveBitmap(
        sourceUri = _sourceUri.value,
        currentUri = _uri.value,
        canOverwriteOriginal = canOverwriteOriginal,
        oneTimeSaveLocationUri = oneTimeSaveLocationUri,
        onComplete = onComplete,
    )

    fun shareBitmap(onComplete: () -> Unit) = exportController.shareBitmap(onComplete)

    fun cacheCurrentImage(onComplete: (Uri) -> Unit) = exportController.cacheCurrentImage(onComplete)

    fun completeBackgroundHandoff() {
        val request = backgroundHandoffRequest ?: return
        if (isBackgroundHandoffCompleted) return
        cacheCurrentImage { uri ->
            if (backgroundHandoffBus.complete(request.id, uri.toString())) {
                isBackgroundHandoffCompleted = true
                onGoBack()
            }
        }
    }

    fun cancelSaving() = exportController.cancelSaving()

    fun setImageFormat(imageFormat: ImageFormat) = exportController.setImageFormat(imageFormat)

    fun setSaveExif(bool: Boolean) = exportController.setSaveExif(bool)

    fun getFormatForFilenameSelection(): ImageFormat = imageFormat

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            @Assisted("handoffId") handoffId: String?,
            @Assisted("initialTab") initialTab: String?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): MarkupLayersComponent
    }

}

/** 空白画布单边像素上限,防止自定义尺寸输入过大导致 OOM */
private const val MAX_CANVAS_SIDE = 8192

/**
 * 图层滤镜/蒙版预览位图缓存的总字节预算(所有处理中图层合计):
 * 超出时按 [syncLayerFilterCache] 的面积公式整体缩小缓存分辨率。
 * 以 2048 边预览底图(约 16 MiB/层)为参照,预算约 3 层满尺寸缓存。
 */
private const val LAYER_PREVIEW_CACHE_BYTES = 48L * 1024 * 1024

/** 底图变换(裁剪/旋转/翻转)链路日志 tag */
private const val LOG_TAG = "MarkupBaseTransform"
