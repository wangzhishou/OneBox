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
 */

package com.wanbaohe.textcard.data.render

import android.graphics.Bitmap
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.shifenmiao.common.editor.EditorMediaStore
import com.t8rin.imagetoolbox.core.settings.domain.model.SettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.helper.ContextUtils
import com.wanbaohe.markdown.OneBoxMarkdown
import com.wanbaohe.markdown.OneBoxMarkdownComponents
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.isDarkSurface
import com.wanbaohe.textcard.presentation.editor.cardTextStyle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * 推导卡片背景在 Markdown 渲染下的深浅属性，用于联动公式、流程图和代码块底色。
 */
internal fun BackgroundSpec.isDarkForMarkdown(textColorArgb: Long): Boolean = when (this) {
    is BackgroundSpec.Stationery -> isDark
    is BackgroundSpec.Paper, is BackgroundSpec.Gradient -> isDarkSurface()
    else -> Color(textColorArgb).luminance() > 0.55f
}

/**
 * 卡片内共用的原生 Markdown 正文渲染组件（预览与离屏高清导出共用同一套渲染逻辑）。
 */
@Composable
internal fun CardMarkdownBody(
    block: TextBlock,
    baseSizePx: Float,
    canvasWidthPx: Float,
    isDarkBackground: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val displayMarkdown = remember(context, block.content) {
        EditorMediaStore.resolveForDisplay(context = context, markdown = block.content)
    }
    val textStyle = cardTextStyle(block, baseSizePx)
    val blockSpacing = with(density) { (canvasWidthPx * 0.022f).toDp() }
    val components = remember { OneBoxMarkdownComponents(showCodeBlockHeader = false) }
    OneBoxMarkdown(
        markdown = displayMarkdown,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = block.alpha.coerceIn(0f, 1f) },
        enableScroll = false,
        enableSelection = false,
        textStyle = textStyle,
        contentColor = Color(block.color),
        blockSpacing = blockSpacing,
        isDarkSurface = isDarkBackground,
        useGlassSurface = false,
        components = components,
    )
}

/**
 * Markdown 离屏光栅化失败异常（如无前台 Activity 或渲染超时），
 * 避免静默降级为原始 Markdown 纯文本源码输出到导出图片。
 */
internal class MarkdownRasterizationException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

/**
 * 离屏 Compose Markdown 块光栅化器：
 * 利用当前宿主 Activity 挂载不可见 ComposeView，通过 GraphicsLayer 捕获高清透明底 Bitmap，
 * 使导出的公式、流程图、代码高亮与表格和预览 100% 像素一致。
 */
internal object ComposeMarkdownBlockRasterizer {

    suspend fun rasterize(
        block: TextBlock,
        canvasWidth: Int,
        contentWidth: Int,
        isDarkBackground: Boolean,
        settings: SettingsState,
    ): Bitmap? = withContext(Dispatchers.Main.immediate) {
        if (block.content.isBlank() || contentWidth <= 0 || canvasWidth <= 0) return@withContext null
        val activity = ContextUtils.currentActivity() as? ComponentActivity
            ?: throw MarkdownRasterizationException(
                "Markdown card export requires an active foreground window (Activity unavailable)"
            )
        if (activity.isDestroyed || activity.isFinishing) {
            throw MarkdownRasterizationException(
                "Markdown card export requires an active foreground window (Activity finishing)"
            )
        }
        val decorView = activity.window?.decorView as? ViewGroup
            ?: throw MarkdownRasterizationException(
                "Markdown card export failed: host window decorView is unavailable"
            )

        val isComplex = block.content.contains("```") ||
            block.content.contains("$$") ||
            block.content.contains("![")
        val maxSettleFrames = if (isComplex) MAX_COMPLEX_SETTLE_FRAMES else MAX_SETTLE_FRAMES
        val timeoutMs = if (isComplex) COMPLEX_CAPTURE_TIMEOUT_MS else CAPTURE_TIMEOUT_MS

        val result = CompletableDeferred<Bitmap?>()
        val composeView = ComposeView(activity).apply {
            alpha = 0f
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        }
        decorView.addView(
            composeView,
            FrameLayout.LayoutParams(contentWidth, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        try {
            composeView.setContent {
                CompositionLocalProvider(LocalSettingsState provides settings.toUiState()) {
                    MaterialTheme {
                        val density = LocalDensity.current
                        val widthDp = with(density) { contentWidth.toDp() }
                        val graphicsLayer = rememberGraphicsLayer()
                        var measuredHeight by remember { mutableIntStateOf(0) }
                        var captured by remember { mutableIntStateOf(0) }

                        Box(
                            modifier = Modifier
                                .width(widthDp)
                                .onSizeChanged { size ->
                                    if (size.height > 0) measuredHeight = size.height
                                }
                                .drawWithContent {
                                    graphicsLayer.record {
                                        this@drawWithContent.drawContent()
                                    }
                                    drawLayer(graphicsLayer)
                                },
                        ) {
                            CardMarkdownBody(
                                block = block,
                                baseSizePx = canvasWidth * block.baseSizeRatio,
                                canvasWidthPx = canvasWidth.toFloat(),
                                isDarkBackground = isDarkBackground,
                            )
                        }

                        LaunchedEffect(block.content, contentWidth) {
                            var lastHeight = -1
                            var stableFrames = 0
                            for (frame in 0 until maxSettleFrames) {
                                withFrameNanos { }
                                val current = measuredHeight
                                if (current > 0 && current == lastHeight) {
                                    stableFrames++
                                    if (stableFrames >= REQUIRED_STABLE_FRAMES) break
                                } else {
                                    lastHeight = current
                                    stableFrames = 0
                                }
                            }
                            if (captured == 0 && measuredHeight > 0) {
                                captured = 1
                                val bitmap = runCatching {
                                    graphicsLayer.toImageBitmap()
                                        .asAndroidBitmap()
                                        .copy(Bitmap.Config.ARGB_8888, false)
                                }.getOrNull()
                                result.complete(bitmap)
                            } else if (!result.isCompleted) {
                                result.complete(null)
                            }
                        }
                    }
                }
            }
            val captured = withTimeoutOrNull(timeoutMs) { result.await() }
            captured ?: throw MarkdownRasterizationException(
                "Markdown card offscreen capture failed or timed out after ${timeoutMs}ms"
            )
        } finally {
            (composeView.parent as? ViewGroup)?.removeView(composeView)
        }
    }

    private const val MAX_SETTLE_FRAMES = 45
    private const val MAX_COMPLEX_SETTLE_FRAMES = 90
    private const val REQUIRED_STABLE_FRAMES = 3
    private const val CAPTURE_TIMEOUT_MS = 5_000L
    private const val COMPLEX_CAPTURE_TIMEOUT_MS = 8_000L
}
