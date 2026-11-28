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

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.shifenmiao.base.utils.aiImageProcessPointsCost
import com.shifenmiao.common.ai.report.AiContentReport
import com.shifenmiao.common.ai.report.AiContentReportReason
import com.shifenmiao.common.ai.report.AiContentReportRepository
import com.shifenmiao.common.ai.report.AiContentType
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.imagegeneration.loader.ImageGenerationLoader
import com.shifenmiao.imagegeneration.model.ImageGenerationRequest
import com.shifenmiao.imagegeneration.service.ImageGenerationManager
import com.shifenmiao.network.repository.BaiduImageProcessRepository
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.data.image.LocalSubjectCutoutEngine
import com.wanbaohe.markuplayers.data.project.MarkupProjectStore
import com.wanbaohe.markuplayers.domain.model.AiGenerationTarget
import com.wanbaohe.markuplayers.domain.model.AiImageOp
import com.wanbaohe.markuplayers.domain.model.AiImageResult
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import com.wanbaohe.markuplayers.domain.model.NormalizedRect
import com.wanbaohe.markuplayers.domain.model.toImageProcessRect
import com.wanbaohe.markuplayers.domain.render.ImageMemoryBudget
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * AI 智能处理与本地离线抠图协作者：
 * 统一承载端侧离线主体抠图（免费免登录）、百度云端 10 项 AI 处理、文生图/图生图与 AI 内容举报。
 */
internal class MarkupAiController(
    private val scope: CoroutineScope,
    private val defaultDispatcher: CoroutineContext,
    private val imageGetter: ImageGetter<Bitmap>,
    private val imageProcessRepository: BaiduImageProcessRepository,
    private val localCutoutEngine: LocalSubjectCutoutEngine,
    private val imageGenerationLoader: ImageGenerationLoader,
    private val imageGenerationManager: ImageGenerationManager,
    private val aiContentReportRepository: AiContentReportRepository,
    private val projectStore: MarkupProjectStore,
    private val memoryBudget: ImageMemoryBudget,
    private val toSoftwareBitmap: (Bitmap) -> Bitmap,
) {
    private val _aiContentReport = mutableStateOf<AiContentReport?>(null)
    val aiContentReportPreview: String
        get() = _aiContentReport.value?.content?.takeIf(String::isNotBlank)
            ?: appContext.getString(com.shifenmiao.core.R.string.ai_content_report_image_preview)

    private val _aiGenerationTarget = mutableStateOf(AiGenerationTarget.NewLayer)
    val aiGenerationTarget: AiGenerationTarget by _aiGenerationTarget

    private val _canAiEdit = mutableStateOf(false)
    val canAiEdit: Boolean by _canAiEdit

    private val _pendingAiResult = mutableStateOf<AiImageResult?>(null)
    val pendingAiResult: AiImageResult? by _pendingAiResult

    val onnxCutoutModelState get() = localCutoutEngine.onnxModelState

    fun downloadOnnxCutoutModel() {
        scope.launch {
            localCutoutEngine.downloadOnnxModel()
                .onSuccess {
                    AppToastHost.showToast(R.string.markup_local_cutout_onnx_download_done)
                }
                .onFailure {
                    AppToastHost.showFailureToast(R.string.markup_local_cutout_onnx_download_failed)
                }
        }
    }

    fun observeActiveProvider() {
        scope.launch {
            imageGenerationManager.observeActiveConfig().collect { config ->
                _canAiEdit.value = imageGenerationManager.getProviderDescriptors()
                    .firstOrNull { it.providerId == config?.providerId }?.supportsEditing == true
            }
        }
    }

    suspend fun submitAiContentReport(
        projectName: String,
        reason: AiContentReportReason,
        details: String,
    ): Result<Unit> {
        val report = _aiContentReport.value ?: AiContentReport(
            source = "markup_ai_image",
            contentType = AiContentType.IMAGE,
            content = projectName,
            model = currentImageModel(),
        )
        return aiContentReportRepository.submit(report, reason, details)
    }

    fun recordAiContentReport(
        source: String,
        prompt: String,
        cacheKey: String = "",
        model: String = currentImageModel(),
    ) {
        _aiContentReport.value = AiContentReport(
            source = source,
            contentType = AiContentType.IMAGE,
            content = prompt,
            prompt = prompt,
            model = model,
            contentId = cacheKey,
        )
    }

    fun currentImageModel(): String {
        val config = imageGenerationManager.getActiveConfig() ?: return ""
        return listOf(config.displayName, config.model)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(" / ")
    }

    fun setAiGenerationTarget(target: AiGenerationTarget, selectedLayer: MarkupLayer?) {
        if (target != AiGenerationTarget.NewLayer && !canAiEdit) {
            AppToastHost.showFailureToast(R.string.studio_ai_edit_unsupported)
            return
        }
        if (target == AiGenerationTarget.SelectedLayer && selectedLayer?.type !is LayerType.Image) {
            AppToastHost.showFailureToast(R.string.studio_ai_image_target_required)
            return
        }
        _aiGenerationTarget.value = target
    }

    fun setPendingResult(result: AiImageResult?) {
        _pendingAiResult.value = result
    }

    fun discardResult() {
        _pendingAiResult.value = null
    }

    /**
     * 本地离线主体抠图：完全在端侧 OpenCV GrabCut 运行，0 积分、免登录、不上传图片。
     */
    suspend fun executeLocalCutout(
        sourcePath: String,
        targetLayerId: String?,
        roi: NormalizedRect? = null,
    ): AiImageResult {
        val source = imageGetter.getImage(data = sourcePath, size = IntegerSize(2048, 2048))
            ?.let(toSoftwareBitmap) ?: error("Could not load the cutout input")
        val result = localCutoutEngine.removeBackground(source = source, roi = roi)
        memoryBudget.requireCanRender(result.width, result.height)
        val resultPath = projectStore.storeBitmap(result)
        return AiImageResult(
            imagePath = resultPath,
            title = appContext.getString(R.string.markup_local_cutout_title),
            targetLayerId = targetLayerId,
            replaceBackground = targetLayerId == null,
            width = result.width,
            height = result.height,
            pointsCost = 0,
        )
    }

    suspend fun executeCloudAiOp(
        op: AiImageOp,
        sourcePath: String,
        targetLayerId: String?,
        rect: NormalizedRect?,
        pointsCost: Int,
    ): AiImageResult {
        val source = imageGetter.getImage(data = sourcePath, size = IntegerSize(3000, 3000))
            ?.let(toSoftwareBitmap) ?: error("Could not load the AI input")
        val result = imageProcessRepository.process(
            op = op.processOp,
            bitmap = source,
            rect = rect?.toImageProcessRect(),
            maxResultPixels = memoryBudget.maxWorkingPixels
        ).getOrThrow()
        memoryBudget.requireCanRender(result.width, result.height)
        val resultPath = projectStore.storeBitmap(result)
        return AiImageResult(
            imagePath = resultPath,
            title = appContext.getString(op.nameRes),
            targetLayerId = targetLayerId,
            replaceBackground = targetLayerId == null,
            width = result.width,
            height = result.height,
            pointsCost = pointsCost.coerceAtLeast(0),
        )
    }

    suspend fun loadGeneratedImage(
        prompt: String,
        inputUri: String?,
        outputSize: String,
    ) = imageGenerationLoader.load(
        ImageGenerationRequest(
            prompt = prompt,
            inputImages = inputUri?.let { listOf(encodeImageAsDataUri(it)) }.orEmpty(),
            outputSize = outputSize
        )
    ).getOrThrow()

    fun chargeAcceptedAiResult(result: AiImageResult) {
        if (result.pointsCost <= 0) return
        BaseUtils.consumePoints(
            degree = result.pointsCost,
            desc = result.title,
            source = AI_POINTS_SOURCE,
            showToast = true
        )
    }

    fun chargeAiGeneration(fromCache: Boolean) {
        if (fromCache) return
        BaseUtils.consumePoints(
            degree = aiImageProcessPointsCost(),
            desc = appContext.getString(R.string.markup_ai_generate_title),
            source = AI_POINTS_SOURCE,
            showToast = true
        )
    }

    suspend fun encodeImageAsDataUri(path: String): String = withContext(defaultDispatcher) {
        val image = imageGetter.getImage(data = path, size = IntegerSize(2048, 2048))
            ?.let(toSoftwareBitmap) ?: error("Could not load the AI input")
        val output = ByteArrayOutputStream()
        check(image.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Could not encode the AI input" }
        "data:image/png;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    fun qwenOutputSize(width: Int, height: Int): String {
        require(width > 0 && height > 0) { "Invalid generation dimensions" }
        require(maxOf(width, height).toDouble() / minOf(width, height) <= 8.0) {
            "AI generation supports aspect ratios up to 8:1"
        }
        val maxPixels = 2048.0 * 2048.0
        val pixels = width.toDouble() * height
        val scale = if (pixels > maxPixels) sqrt(maxPixels / pixels) else 1.0
        return "${(width * scale).roundToInt()}*${(height * scale).roundToInt()}"
    }

    fun reset() {
        _pendingAiResult.value = null
        _aiGenerationTarget.value = AiGenerationTarget.NewLayer
        _aiContentReport.value = null
    }

    companion object {
        const val AI_POINTS_SOURCE = "markup_ai"
        const val STICKER_PROMPT_STYLE_SUFFIX = "sticker style, clean simple solid background"
        const val STICKER_OUTPUT_SIZE = "1024*1024"
    }
}
