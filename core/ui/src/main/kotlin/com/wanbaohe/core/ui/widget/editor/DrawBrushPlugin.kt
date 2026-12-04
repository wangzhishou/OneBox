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

package com.wanbaohe.core.ui.widget.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Immutable
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize

/**
 * 画笔插件分类（跨编辑器统一分组：画笔绘制 / 图片创作共用）。
 */
enum class DrawBrushCategory {
    /** 原生 androidx.ink 低延迟笔刷（铅笔 / 钢笔 / 毛笔 / 荧光笔） */
    INK,
    /** 依赖底图/当前画布像素的特效笔刷（隐私模糊 / 马赛克 / 自定义滤镜 / 斑点修复） */
    EFFECT,
    /** 创意与路径笔刷（霓虹 / 路径文字 / 贴图印章 / 几何路径） */
    CREATIVE,
    /** 区域填充（泛洪填充） */
    FILL,
}

/**
 * 笔刷能力声明：UI 层据此动态显隐颜色、线宽、不透明度、柔和度、形状、线型等控件。
 */
@Immutable
data class DrawBrushCapabilities(
    val supportsColor: Boolean = true,
    val supportsAlpha: Boolean = true,
    val supportsStrokeWidth: Boolean = true,
    val supportsSoftness: Boolean = false,
    val supportsPathModes: Boolean = false,
    val supportsLineStyle: Boolean = false,
    val isAsyncEffect: Boolean = false,
    val strokeWidthRange: ClosedFloatingPointRange<Float> = 2f..100f,
)

/**
 * 单笔渲染上下文：预览增量层与全尺寸导出管线共用。
 */
class DrawBrushRenderContext(
    val targetCanvas: Canvas,
    val canvasSize: IntegerSize,
    val compositeSnapshot: () -> Bitmap,
)

/**
 * 可插拔笔刷策略契约（跨模块通用：Draw 与图片创作均可挂载扩展笔刷）。
 */
interface DrawBrushStrategy<Payload : Any> {
    val id: String
    val category: DrawBrushCategory
    val capabilities: DrawBrushCapabilities
    val usesNativeInk: Boolean get() = false

    fun supports(payload: Any): Boolean

    suspend fun render(
        context: DrawBrushRenderContext,
        payload: Payload,
    )
}

/**
 * 笔刷策略注册表：按 strategyId 路由到对应插件实现。
 */
class DrawBrushRegistry(
    strategies: List<DrawBrushStrategy<*>>,
) {
    private val byId: Map<String, DrawBrushStrategy<*>> = strategies.associateBy { it.id }

    val all: List<DrawBrushStrategy<*>> = strategies

    fun findById(id: String): DrawBrushStrategy<*>? = byId[id]

    @Suppress("UNCHECKED_CAST")
    suspend fun render(
        strategyId: String,
        context: DrawBrushRenderContext,
        payload: Any,
    ): Boolean {
        val strategy = byId[strategyId] as? DrawBrushStrategy<Any> ?: return false
        if (!strategy.supports(payload)) return false
        strategy.render(context, payload)
        return true
    }
}
