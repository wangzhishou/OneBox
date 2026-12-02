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

package com.wanbaohe.idphoto.service

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.shifenmiao.imagegeneration.loader.ImageGenerationLoader
import com.shifenmiao.imagegeneration.model.ImageGenerationRequest
import com.shifenmiao.imagegeneration.model.ImageProviderConfig
import com.shifenmiao.imagegeneration.provider.qwen.QwenImageProvider
import com.shifenmiao.imagegeneration.service.ImageGenerationManager
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.idphoto.domain.IdPhotoBeautyParams
import com.wanbaohe.idphoto.domain.IdPhotoBeautyPromptBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 生成式证件照美化结果 */
data class BeautyEditResult(
    val bitmap: Bitmap,
    val fromCache: Boolean,
    /** 是否走我方代理路由（false 表示用户自备 API Key 直连，免积分与登录校验） */
    val isProxyRoute: Boolean,
)

/**
 * 证件照 AI 美化服务：将语义化 [IdPhotoBeautyParams] 编译为跨模型通用编辑提示词，
 * 复用 `core/image-generation` 任一支持图片编辑（`supportsEditing`）的 Provider、代理、
 * 本地缓存与单航班去重管线。
 */
@Singleton
class IdPhotoBeautyService @Inject constructor(
    private val imageGenerationLoader: ImageGenerationLoader,
    private val imageGenerationManager: ImageGenerationManager,
    dispatchersHolder: DispatchersHolder,
) : DispatchersHolder by dispatchersHolder {

    /**
     * 解析实际用于证件照编辑的 Provider 配置：
     * 1. 优先使用用户当前激活且支持图片编辑的配置（千问 / 混元 / 自定义兼容模型）；
     * 2. 若激活配置不支持编辑（如纯文生图模型），回退到已启用的编辑型配置（优先千问）或默认千问配置。
     */
    fun resolveEditingConfig(): ImageProviderConfig {
        val editingProviderIds = imageGenerationManager.getProviderDescriptors()
            .filter { it.supportsEditing }
            .mapTo(mutableSetOf()) { it.providerId }

        imageGenerationManager.getActiveConfig()
            ?.takeIf { it.providerId in editingProviderIds }
            ?.let { return it }

        val enabledConfigs = imageGenerationManager.getConfigs()
            .filter { it.enabled && it.providerId in editingProviderIds }
        enabledConfigs.firstOrNull { it.providerId == QwenImageProvider.PROVIDER_ID }?.let { return it }
        enabledConfigs.firstOrNull()?.let { return it }

        val fallbackProviderId = if (QwenImageProvider.PROVIDER_ID in editingProviderIds) {
            QwenImageProvider.PROVIDER_ID
        } else {
            editingProviderIds.firstOrNull() ?: QwenImageProvider.PROVIDER_ID
        }
        // 固定稳定 ID，避免 createDefaultConfig 每次生成随机 UUID 导致缓存键失配与重复扣费
        return imageGenerationManager.createDefaultConfig(fallbackProviderId)
            .copy(id = "$FALLBACK_CONFIG_ID_PREFIX$fallbackProviderId")
    }

    /** 当前实际生效的编辑配置是否走平台代理（直连自备 Key 免费、免登录） */
    fun requiresProxyPoints(): Boolean = !resolveEditingConfig().hasDirectConfig

    suspend fun beautify(
        origin: Bitmap,
        params: IdPhotoBeautyParams,
    ): Result<BeautyEditResult> = try {
        require(!params.isEmpty()) { "Beauty params must not be empty" }
        val config = resolveEditingConfig()
        val built = IdPhotoBeautyPromptBuilder.build(params)
        val inputDataUri = withContext(encodingDispatcher) { encodeToDataUri(origin) }
        val request = ImageGenerationRequest(
            prompt = built.prompt,
            inputImages = listOf(inputDataUri),
            negativePrompt = built.negativePrompt,
            outputSize = computeOutputSize(origin.width, origin.height),
            outputCount = 1,
            watermark = false,
            promptExtend = false,
            promptExtendMode = "direct",
            enableThinking = false,
        )

        // 统一走 ImageGenerationLoader.loadWithConfig，无论主路径还是回退配置均享受缓存与单航班互斥
        val cached = imageGenerationLoader.loadWithConfig(config, request).getOrThrow()
        val decoded = withContext(decodingDispatcher) {
            BitmapFactory.decodeFile(cached.file.absolutePath)
        } ?: error("美化结果图解码失败")
        Result.success(
            BeautyEditResult(
                bitmap = decoded,
                fromCache = cached.fromCache,
                isProxyRoute = !config.hasDirectConfig,
            )
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (throwable: Throwable) {
        Result.failure(throwable)
    }

    private fun encodeToDataUri(source: Bitmap): String {
        val prepared = downscaleIfNeeded(source, MAX_INPUT_EDGE)
        val output = ByteArrayOutputStream()
        prepared.compress(Bitmap.CompressFormat.JPEG, INPUT_JPEG_QUALITY, output)
        val base64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$base64"
    }

    private fun downscaleIfNeeded(source: Bitmap, maxEdge: Int): Bitmap {
        val longEdge = max(source.width, source.height)
        if (longEdge <= maxEdge) return source
        val scale = maxEdge.toFloat() / longEdge.toFloat()
        val w = (source.width * scale).roundToInt().coerceAtLeast(1)
        val h = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    /**
     * 按原图宽高比对齐到通用图像编辑合法尺寸区间（兼顾千问 512²..2048² 与混元 256..8192）：
     * 16 像素对齐，长边目标 1024px。
     */
    private fun computeOutputSize(srcWidth: Int, srcHeight: Int): String? {
        if (srcWidth <= 0 || srcHeight <= 0) return null
        val ratio = srcWidth.toDouble() / srcHeight.toDouble()
        if (ratio > MAX_ASPECT_RATIO || ratio < 1.0 / MAX_ASPECT_RATIO) return null

        val longEdge = max(srcWidth, srcHeight).toDouble()
        val scale = TARGET_OUTPUT_LONG_EDGE / longEdge
        var w = (srcWidth * scale).roundToInt()
        var h = (srcHeight * scale).roundToInt()

        val pixels = w.toLong() * h.toLong()
        if (pixels < MIN_OUTPUT_PIXELS) {
            val boost = sqrt(MIN_OUTPUT_PIXELS.toDouble() / max(pixels, 1L))
            w = (w * boost).roundToInt()
            h = (h * boost).roundToInt()
        } else if (pixels > MAX_OUTPUT_PIXELS) {
            val shrink = sqrt(MAX_OUTPUT_PIXELS.toDouble() / pixels)
            w = (w * shrink).roundToInt()
            h = (h * shrink).roundToInt()
        }

        w = alignTo16(w).coerceIn(MIN_EDGE, MAX_EDGE)
        h = alignTo16(h).coerceIn(MIN_EDGE, MAX_EDGE)
        if (w.toLong() * h.toLong() !in MIN_OUTPUT_PIXELS..MAX_OUTPUT_PIXELS) return null
        if (max(w, h) > min(w, h) * MAX_ASPECT_RATIO) return null
        return "${w}*${h}"
    }

    private fun alignTo16(value: Int): Int = ((value + 8) / 16).coerceAtLeast(1) * 16

    private companion object {
        const val FALLBACK_CONFIG_ID_PREFIX = "id-photo-fallback-"
        const val MAX_INPUT_EDGE = 1280
        const val INPUT_JPEG_QUALITY = 90
        const val TARGET_OUTPUT_LONG_EDGE = 1024.0
        const val MIN_OUTPUT_PIXELS = 512L * 512L
        const val MAX_OUTPUT_PIXELS = 2048L * 2048L
        const val MIN_EDGE = 256
        const val MAX_EDGE = 2048
        const val MAX_ASPECT_RATIO = 8.0
    }
}
