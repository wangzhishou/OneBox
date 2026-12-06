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

package com.wanbaohe.idphoto.presentation.screenLogic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toArgb
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.imageprocess.ImageProcessOp
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.network.repository.BaiduImageProcessRepository
import com.shifenmiao.network.utils.NetworkUtils
import com.wanbaohe.network.GatewayHttpException

import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageCompressor
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.wanbaohe.core.ui.utils.ImageBaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.BeautyParamSpec
import com.wanbaohe.idphoto.domain.IdPhotoBackground
import com.wanbaohe.idphoto.domain.IdPhotoBeautyParams
import com.wanbaohe.idphoto.domain.IdPhotoSize
import com.wanbaohe.idphoto.service.IdPhotoBeautyService
import com.wanbaohe.idphoto.service.toDomain
import com.wanbaohe.idphoto.service.toSpec
import com.wanbaohe.interfaces.idphoto.IdPhotoService
import com.wanbaohe.interfaces.image.LocalCutoutService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.IdentityHashMap
import kotlin.math.max
import kotlin.math.roundToInt

/** 工作位图最大边长（避免 12MP–48MP 原图多份常驻导致 OOM；同时远高于常见 300DPI 证件照输出像素） */
private const val MAX_WORKING_EDGE = 1600

/** AI 处理(美化/换底色)积分来源标识 */
private const val AI_POINTS_SOURCE = "id_photo_ai"

/**
 * 证件照制作 Component
 * 基于 Decompose 架构的导航组件，核心持久化和日志能力委托给无 UI 依赖的 [IdPhotoService]。
 */
class IdPhotoComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUris: List<Uri>?,
    @Assisted val initialPresetId: String?,
    private val idPhotoService: IdPhotoService,
    private val idPhotoBeautyService: IdPhotoBeautyService,
    private val localCutoutService: LocalCutoutService,
    private val fileController: FileController,
    private val imageCompressor: ImageCompressor<Bitmap>,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imageProcessRepository: BaiduImageProcessRepository,
    dispatchersHolder: DispatchersHolder
) : ImageBaseComponent(dispatchersHolder, componentContext) {

    init {
        debounce {
            initAndLoadSizes()
            initialUris?.takeIf { it.isNotEmpty() }?.let { setSelectedUris(it) }
        }

        // 在销毁时通过 Service 级作用域安全记录当前选中尺寸的使用时间（不再使用 GlobalScope）
        componentContext.lifecycle.doOnDestroy {
            if (currentSize.id > 0) {
                idPhotoService.recordSizeUsageAsync(currentSize.id)
            }
            resetAiPipeline()
        }
    }

    // ========== 证件照特有状态 ==========

    /** 当前选择的尺寸（初始为当前语言的默认预置尺寸，库加载完再对齐） */
    private val _currentSize: MutableState<IdPhotoSize> =
        mutableStateOf(idPhotoService.defaultSize().toDomain())
    val currentSize: IdPhotoSize by _currentSize

    /** 当前选择的背景色 */
    private val _currentBackground: MutableState<IdPhotoBackground> =
        mutableStateOf(IdPhotoBackground.DEFAULT)
    val currentBackground: IdPhotoBackground by _currentBackground

    /** 所有尺寸列表（全量从数据库获取，不再按 30 条截断） */
    private val _allSizes = MutableStateFlow<List<IdPhotoSize>>(emptyList())
    val allSizes: StateFlow<List<IdPhotoSize>> = _allSizes.asStateFlow()

    /** 导出配置 */
    private val _exportConfig: MutableState<ImageExportConfig> =
        mutableStateOf(ImageExportConfig(format = ImageFormat.Jpg, quality = 95))
    val exportConfig: ImageExportConfig by _exportConfig


    /** 裁剪后的 Bitmap */
    private val _croppedBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val croppedBitmap: Bitmap? by _croppedBitmap

    /** 原始图片尺寸（降采样前记录，用于准确的分辨率充足性检测） */
    private val _originalImageSize: MutableState<Pair<Int, Int>?> = mutableStateOf(null)
    val originalImageSize: Pair<Int, Int>? by _originalImageSize

    /** 是否实际做过编辑（修复自动初始化裁剪误报退出弹窗的问题） */
    private val _hasUserEdits: MutableState<Boolean> = mutableStateOf(false)

    /** 是否正在按住对比原图 */
    private val _isComparingOriginal: MutableState<Boolean> = mutableStateOf(false)
    val isComparingOriginal: Boolean by _isComparingOriginal

    /** 是否已存在可对比的 AI 美化/换底色效果 */
    val canCompareOriginal: Boolean
        get() = originBitmap != null && (!currentBackground.isOriginal || beautifiedBitmap != null)

    /** 供对比模式显示的原始工作图 */
    val originalPreviewBitmap: Bitmap?
        get() = originBitmap

    /**
     * 检测图片分辨率是否足够
     * @return null 表示未加载图片，true 表示分辨率足够，false 表示分辨率不足
     */
    val isResolutionSufficient: Boolean?
        get() {
            val imageSize = _originalImageSize.value ?: return null
            val targetSize = currentSize
            if (imageSize.first <= 0 || imageSize.second <= 0) return null
            val imageAspect = imageSize.first.toFloat() / imageSize.second
            val targetAspect = targetSize.aspectRatio

            val effectivePixels = if (imageAspect > targetAspect) {
                val cropWidth = (imageSize.second * targetAspect).toInt()
                cropWidth.toLong() * imageSize.second
            } else {
                val cropHeight = (imageSize.first / targetAspect).toInt()
                imageSize.first.toLong() * cropHeight
            }

            val targetPixels = targetSize.widthPx.toLong() * targetSize.heightPx
            return effectivePixels >= targetPixels
        }

    /** 仅当用户真正修改过尺寸、底色、美化或裁剪区域时才拦截退出 */
    override val haveChanges: Boolean
        get() = _hasUserEdits.value

    fun markCropAreaEdited() {
        if (!_hasUserEdits.value) {
            _hasUserEdits.update { true }
            registerChanges()
        }
    }

    fun setComparingOriginal(comparing: Boolean) {
        _isComparingOriginal.update { comparing && canCompareOriginal }
    }

    // ========== AI 美化与换底色管线 ==========

    /** 当前图片解码并限边后的工作原图(美化始终从它出发,避免叠加美化与 OOM) */
    private var originBitmap: Bitmap? = null

    /** AI 美化后的位图,null 表示未美化 */
    private var beautifiedBitmap: Bitmap? = null

    /** 抠图前景缓存:key 为源位图实例(原图/美化图),切换图片时清空 */
    private val segmentForegroundCache = IdentityHashMap<Bitmap, Bitmap>()

    /** 当前美化参数,空表示未美化 */
    private val _beautyParams: MutableState<IdPhotoBeautyParams> = mutableStateOf(IdPhotoBeautyParams.EMPTY)
    val beautyParams: IdPhotoBeautyParams by _beautyParams

    /** 编辑中的美化参数草稿:分组 tab 里的调节只改草稿,「应用」才发起生成式图片编辑调用 */
    private val _beautyDraft: MutableState<IdPhotoBeautyParams> = mutableStateOf(IdPhotoBeautyParams.EMPTY)
    val beautyDraft: IdPhotoBeautyParams by _beautyDraft

    /** AI 美化进行中 */
    private val _isBeautifying: MutableState<Boolean> = mutableStateOf(false)
    val isBeautifying: Boolean by _isBeautifying

    /** AI 抠图换底色进行中 */
    private val _isBgProcessing: MutableState<Boolean> = mutableStateOf(false)
    val isBgProcessing: Boolean by _isBgProcessing

    private var beautyJob: Job? = null
    private var bgJob: Job? = null
    private var appliedInitialPreset = false

    private fun currentBase(): Bitmap? = beautifiedBitmap ?: originBitmap

    /** 选择该背景色是否需要先走一次 AI 抠图(UI 层据此做登录+积分预检) */
    fun requiresSegment(background: IdPhotoBackground): Boolean {
        val base = currentBase() ?: return false
        return !background.isOriginal && !segmentForegroundCache.containsKey(base)
    }

    /**
     * 设置背景色。「原图」直接回退基底;真实颜色/透明若前景已缓存则本地合成,
     * 否则发起 AI 抠图(显式选择,成功扣积分)。
     */
    fun setBackground(background: IdPhotoBackground) {
        if (background == currentBackground && !requiresSegment(background)) return
        _currentBackground.update { background }
        _hasUserEdits.update { true }
        registerChanges()
        val base = currentBase()
        if (background.isOriginal || base == null || segmentForegroundCache.containsKey(base)) {
            recomposePreview()
        } else {
            launchSegment(base, chargePoints = true)
        }
    }

    /**
     * 使用端侧本地模型（LiteRT U²-Net / OpenCV GrabCut）免费离线一键抠图：
     * 抠图完成后缓存前景，后续切换白/蓝/红/渐变蓝/透明底色均瞬时本地合成，不消耗积分。
     */
    fun applyLocalCutout() {
        val base = currentBase() ?: return
        bgJob?.cancel()
        bgJob = componentScope.launch {
            _isBgProcessing.update { true }
            try {
                val foreground = localCutoutService.removeBackground(base)
                segmentForegroundCache[base] = foreground
                if (currentBackground.isOriginal) {
                    _currentBackground.update { IdPhotoBackground.TRANSPARENT }
                }
                _hasUserEdits.update { true }
                registerChanges()
                if (currentBase() === base) {
                    recomposePreview()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                AppToastHost.showFailureToast(
                    error.message?.takeIf { it.isNotBlank() }
                        ?: AppContext.getContext().getString(R.string.id_photo_ai_process_failed)
                )
            } finally {
                _isBgProcessing.update { false }
            }
        }
    }

    fun setBeautyDraftLevel(spec: BeautyParamSpec, level: Int) {
        _beautyDraft.update { it.withLevel(spec.key, level) }
    }

    fun setBeautyDraftSwitch(spec: BeautyParamSpec, enabled: Boolean) {
        _beautyDraft.update { it.withSwitch(spec.key, enabled) }
    }

    fun setBeautyDraftChoice(spec: BeautyParamSpec, choiceId: String?) {
        _beautyDraft.update { it.withChoice(spec.key, choiceId) }
    }

    fun setBeautyDraft(params: IdPhotoBeautyParams) {
        _beautyDraft.update { params }
    }

    fun discardBeautyDraft() {
        _beautyDraft.update { _beautyParams.value }
    }

    /** 当前美颜编辑路由是否需要走平台代理计费（用户自备 API Key 直连免登录与积分） */
    fun beautyRequiresProxyPoints(): Boolean = idPhotoBeautyService.requiresProxyPoints()

    fun applyBeauty(params: IdPhotoBeautyParams) {
        val origin = originBitmap ?: return
        beautyJob?.cancel()
        beautyJob = componentScope.launch {
            _isBeautifying.update { true }
            try {
                val result = idPhotoBeautyService.beautify(origin, params)
                val editResult = result.getOrNull()
                if (editResult == null) {
                    val failure = result.exceptionOrNull()
                    if (failure is CancellationException) throw failure
                    handleAiFailure(failure)
                    return@launch
                }
                beautifiedBitmap = editResult.bitmap
                _beautyParams.update { params }
                _beautyDraft.update { params }
                _hasUserEdits.update { true }
                registerChanges()
                if (editResult.isProxyRoute && !editResult.fromCache) {
                    consumeAiPoints(AppContext.getContext().getString(R.string.id_photo_beauty))
                }
                if (!currentBackground.isOriginal) {
                    recomposePreview()
                    launchSegment(editResult.bitmap, chargePoints = false)
                } else {
                    recomposePreview()
                }
            } finally {
                _isBeautifying.update { false }
            }
        }
    }

    fun restoreBeauty() {
        if (_isBeautifying.value) return
        beautifiedBitmap = null
        _beautyParams.update { IdPhotoBeautyParams.EMPTY }
        _beautyDraft.update { IdPhotoBeautyParams.EMPTY }
        _isComparingOriginal.update { false }
        _hasUserEdits.update { true }
        registerChanges()
        val base = originBitmap ?: return
        if (!currentBackground.isOriginal && !segmentForegroundCache.containsKey(base)) {
            recomposePreview()
            launchSegment(base, chargePoints = false)
        } else {
            recomposePreview()
        }
    }

    fun cancelAiProcessing() {
        beautyJob?.cancel()
        beautyJob = null
        bgJob?.cancel()
        bgJob = null
        _isBeautifying.update { false }
        _isBgProcessing.update { false }
    }

    private fun launchSegment(base: Bitmap, chargePoints: Boolean) {
        bgJob?.cancel()
        bgJob = componentScope.launch {
            _isBgProcessing.update { true }
            try {
                val result = imageProcessRepository.process(ImageProcessOp.Segment, base)
                val foreground = result.getOrNull()
                if (foreground == null) {
                    val failure = result.exceptionOrNull()
                    if (failure is CancellationException) throw failure
                    handleAiFailure(failure)
                    return@launch
                }
                segmentForegroundCache[base] = foreground
                if (chargePoints) {
                    consumeAiPoints(AppContext.getContext().getString(R.string.id_photo_bg_replace))
                }
                if (currentBase() === base && !currentBackground.isOriginal) {
                    recomposePreview()
                }
            } finally {
                _isBgProcessing.update { false }
            }
        }
    }

    private fun handleAiFailure(failure: Throwable?) {
        val gatewayError = (failure as? GatewayHttpException)?.error
        if (gatewayError != null) {
            when {
                gatewayError.isContactVerificationRequired -> {
                    AppEventBus.emit(VerifyContactEvent(source = AI_POINTS_SOURCE))
                }
                gatewayError.isPointsInsufficient -> {
                    AppEventBus.emit(
                        MainClickEvent(
                            from = MainClickEventFrom.ID_PHOTO,
                            type = MainShowType.BUY_COFFEE,
                        )
                    )
                }
            }
            val displayMessage = if (gatewayError.hasServerMessage) {
                gatewayError.message
            } else {
                "${AppContext.getContext().getString(R.string.id_photo_ai_process_failed)} (${gatewayError.message})"
            }
            AppToastHost.showFailureToast(displayMessage)
            return
        }
        val message = when (failure) {
            is java.io.IOException -> NetworkUtils.getFriendlyErrorMessage(failure)
            else -> failure?.message?.takeIf { it.isNotBlank() }
                ?: AppContext.getContext().getString(R.string.id_photo_ai_process_failed)
        }
        AppToastHost.showFailureToast(message)
    }

    private fun recomposePreview() {
        val base = currentBase() ?: return
        val background = currentBackground
        val foreground = if (background.isOriginal) null else segmentForegroundCache[base]
        updatePreviewBitmap(
            if (foreground != null) composeOnBackground(foreground, background) else base
        )
    }

    /** 透明底前景合成到纯色或线性渐变背景上(本地操作,尺寸与工作图一致) */
    private fun composeOnBackground(
        foreground: Bitmap,
        background: IdPhotoBackground
    ): Bitmap {
        val result = Bitmap.createBitmap(foreground.width, foreground.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        when {
            background.isTransparent -> Unit
            background.isGradient -> {
                val endColor = background.getGradientEndColor()?.toArgb() ?: background.getColor().toArgb()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        0f,
                        foreground.height.toFloat(),
                        background.getColor().toArgb(),
                        endColor,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, foreground.width.toFloat(), foreground.height.toFloat(), paint)
            }
            else -> canvas.drawColor(background.getColor().toArgb())
        }
        canvas.drawBitmap(foreground, 0f, 0f, null)
        return result
    }

    private fun consumeAiPoints(desc: String) {
        BaseUtils.consumePoints(
            degree = com.shifenmiao.base.utils.aiImageProcessPointsCost(),
            desc = desc,
            source = AI_POINTS_SOURCE,
            showToast = true
        )
    }

    // ========== ImageBaseComponent 抽象方法实现 ==========

    override fun onUriSelected(uri: Uri) {
        loadImage(uri)
    }

    override fun onAllUrisCleared() {
        super.onAllUrisCleared()
        _croppedBitmap.update { null }
        _originalImageSize.update { null }
        _hasUserEdits.update { false }
        _isComparingOriginal.update { false }
        resetAiPipeline()
    }

    private fun resetAiPipeline() {
        cancelAiProcessing()
        originBitmap = null
        beautifiedBitmap = null
        segmentForegroundCache.clear()
        _beautyParams.update { IdPhotoBeautyParams.EMPTY }
        _beautyDraft.update { IdPhotoBeautyParams.EMPTY }
        _isComparingOriginal.update { false }
    }

    // ========== 尺寸管理 ==========

    private fun initAndLoadSizes() {
        componentScope.launch {
            idPhotoService.ensurePresetsInitialized()
            if (!appliedInitialPreset && !initialPresetId.isNullOrBlank()) {
                appliedInitialPreset = true
                idPhotoService.findSize(initialPresetId)?.toDomain()?.let { matched ->
                    setSize(matched, markEdited = false)
                }
            }
            idPhotoService.observeAllSizes().collect { specs ->
                val sizes = specs.map { it.toDomain() }
                _allSizes.value = sizes
                if (sizes.isNotEmpty() && sizes.none { it.id == currentSize.id }) {
                    setSize(sizes.first(), markEdited = false)
                }
            }
        }
    }

    fun setSize(size: IdPhotoSize, markEdited: Boolean = true) {
        _currentSize.update { size }
        if (markEdited && _selectedUris.value.isNotEmpty()) {
            _hasUserEdits.update { true }
            registerChanges()
        }
    }

    /** 仅选择尺寸（首页直选时尚未选图，不标记未保存修改） */
    fun selectSize(size: IdPhotoSize) {
        setSize(size, markEdited = _selectedUris.value.isNotEmpty())
    }

    fun saveOrUpdateSize(size: IdPhotoSize) {
        componentScope.launch {
            val id = idPhotoService.saveOrUpdateSize(size.toSpec())
            if (size.id == 0L) {
                idPhotoService.findSize(id.toString())?.toDomain()?.let { saved ->
                    setSize(saved, markEdited = _selectedUris.value.isNotEmpty())
                }
            } else if (currentSize.id == size.id) {
                setSize(size, markEdited = _selectedUris.value.isNotEmpty())
            }
        }
    }

    fun deleteSize(id: Long) {
        componentScope.launch {
            idPhotoService.deleteSize(id)
            if (currentSize.id == id) {
                _allSizes.value.firstOrNull { it.id != id }?.let {
                    setSize(it, markEdited = false)
                }
            }
        }
    }

    fun batchDeleteSizes(ids: List<Long>) {
        componentScope.launch {
            idPhotoService.batchDeleteSizes(ids)
            if (ids.contains(currentSize.id)) {
                _allSizes.value.firstOrNull { !ids.contains(it.id) }?.let {
                    setSize(it, markEdited = false)
                }
            }
        }
    }

    fun resetPresetsToDefaults() {
        componentScope.launch {
            idPhotoService.resetPresetsToDefaults()
            _allSizes.value.firstOrNull()?.let {
                setSize(it, markEdited = false)
            }
        }
    }

    // ========== 图片加载（含内存降采样与切图防静默扣积分） ==========

    private fun loadImage(uri: Uri) {
        var workingBitmap: Bitmap? = null
        var rawSize: Pair<Int, Int>? = null
        debouncedImageCalculation(
            delay = 100L,
            action = {
                val imageData = imageGetter.getImage(uri.toString(), originalSize = true)
                val decoded = imageData?.image
                if (decoded != null) {
                    rawSize = Pair(decoded.width, decoded.height)
                    workingBitmap = downscaleIfNeeded(decoded, MAX_WORKING_EDGE)
                }
            },
            onFinish = {
                resetAiPipeline()
                // 切图时重置底色为原图，避免未经用户确认自动调用云端抠图扣积分
                _currentBackground.update { IdPhotoBackground.ORIGINAL }
                _originalImageSize.update { rawSize }
                originBitmap = workingBitmap
                updatePreviewBitmap(workingBitmap)
            }
        )
    }

    private fun downscaleIfNeeded(source: Bitmap, maxEdge: Int): Bitmap {
        val maxDim = max(source.width, source.height)
        if (maxDim <= maxEdge) return source
        val scale = maxEdge.toFloat() / maxDim.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    /** 设置裁剪后的图片（初始化自动裁剪不再自动置脏，避免误弹退出拦截） */
    fun setCroppedBitmap(bitmap: Bitmap?) {
        _croppedBitmap.update { bitmap }
    }

    // ========== 导出配置 ==========

    fun updateExportConfig(config: ImageExportConfig) {
        _exportConfig.update { config }
    }

    // ========== 保存实现（单张 + 批量，均接入 ActivityLog） ==========

    override fun saveBitmap(
        oneTimeSaveLocationUri: String?,
        onComplete: (SaveResult) -> Unit,
    ) {
        val bitmap = _croppedBitmap.value ?: previewBitmap?.let { centerCrop(it, currentSize.aspectRatio) } ?: return
        val uri = _selectedUris.value.getOrNull(currentIndex) ?: return

        savingJob = componentScope.launch {
            startSaving()

            val imageInfo = ImageInfo(
                imageFormat = exportConfig.format,
                width = currentSize.widthPx,
                height = currentSize.heightPx,
                quality = exportConfig.toQuality()
            )

            val result = fileController.save(
                saveTarget = ImageSaveTarget(
                    imageInfo = imageInfo,
                    originalUri = uri.toString(),
                    sequenceNumber = null,
                    metadata = null,
                    data = imageCompressor.compressAndTransform(
                        image = bitmap,
                        imageInfo = imageInfo
                    )
                ),
                keepOriginalMetadata = false,
                oneTimeSaveLocationUri = oneTimeSaveLocationUri
            )
            if (result is SaveResult.Success) {
                registerSave(result)
                _hasUserEdits.update { false }
                idPhotoService.recordExportLog(
                    fileName = result.fileName.orEmpty(),
                    fileUri = result.fileUri.orEmpty(),
                    savePath = result.savingPath.orEmpty(),
                    count = 1,
                    sizeName = currentSize.name,
                )
            }

            finishSaving()
            onComplete(result)
        }
    }

    fun saveAllBitmaps(
        oneTimeSaveLocationUri: String?,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
        onComplete: (List<SaveResult>) -> Unit,
    ) {
        val uris = _selectedUris.value
        if (uris.isEmpty()) {
            onComplete(emptyList())
            return
        }
        savingJob = componentScope.launch {
            startBatchSaving(uris.size)

            val imageInfo = ImageInfo(
                imageFormat = exportConfig.format,
                width = currentSize.widthPx,
                height = currentSize.heightPx,
                quality = exportConfig.toQuality()
            )

            val results = mutableListOf<SaveResult>()
            uris.forEachIndexed { index, uri ->
                val targetBitmap = if (index == currentIndex && _croppedBitmap.value != null) {
                    _croppedBitmap.value
                } else {
                    imageGetter.getImage(uri.toString(), originalSize = true)?.image?.let { decoded ->
                        val working = downscaleIfNeeded(decoded, MAX_WORKING_EDGE)
                        centerCrop(working, currentSize.aspectRatio)
                    }
                }
                val result = if (targetBitmap == null) {
                    SaveResult.Error.Exception(Exception("Image decode failed: $uri"))
                } else {
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = imageInfo,
                            originalUri = uri.toString(),
                            sequenceNumber = index + 1,
                            metadata = null,
                            data = imageCompressor.compressAndTransform(
                                image = targetBitmap,
                                imageInfo = imageInfo
                            )
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri
                    )
                }
                result.onSuccess { registerSave() }
                results.add(result)
                updateBatchProgress(index + 1, uris.size)
                onProgress(index, uris.size)
            }

            val successes = results.filterIsInstance<SaveResult.Success>()
            if (successes.isNotEmpty()) {
                _hasUserEdits.update { false }
                val first = successes.first()
                idPhotoService.recordExportLog(
                    fileName = first.fileName.orEmpty(),
                    fileUri = first.fileUri.orEmpty(),
                    savePath = first.savingPath.orEmpty(),
                    count = successes.size,
                    sizeName = currentSize.name,
                )
            }

            finishSaving()
            onComplete(results)
        }
    }

    override fun saveAllBitmaps(
        onProgress: (Int, Int) -> Unit,
        onComplete: (List<SaveResult>) -> Unit
    ) {
        saveAllBitmaps(
            oneTimeSaveLocationUri = null,
            onProgress = onProgress,
            onComplete = onComplete,
        )
    }

    private fun centerCrop(source: Bitmap, aspectRatio: Float): Bitmap {
        val sourceAspect = source.width.toFloat() / source.height
        if (kotlin.math.abs(sourceAspect - aspectRatio) < 0.01f) return source
        val cropWidth: Int
        val cropHeight: Int
        if (sourceAspect > aspectRatio) {
            cropHeight = source.height
            cropWidth = (cropHeight * aspectRatio).toInt().coerceIn(1, source.width)
        } else {
            cropWidth = source.width
            cropHeight = (cropWidth / aspectRatio).toInt().coerceIn(1, source.height)
        }
        val left = (source.width - cropWidth) / 2
        val top = (source.height - cropHeight) / 2
        return Bitmap.createBitmap(source, left, top, cropWidth, cropHeight)
    }


    override fun getFormatForFilenameSelection(): ImageFormat = exportConfig.format

    override fun resetState() {
        super.resetState()
        _currentSize.update { idPhotoService.defaultSize().toDomain() }
        _currentBackground.update { IdPhotoBackground.DEFAULT }
        _croppedBitmap.update { null }
        _originalImageSize.update { null }
        _hasUserEdits.update { false }
        _exportConfig.update { ImageExportConfig(format = ImageFormat.Jpg, quality = 95) }
        resetAiPipeline()
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUris: List<Uri>?,
            initialPresetId: String?,
        ): IdPhotoComponent
    }
}
