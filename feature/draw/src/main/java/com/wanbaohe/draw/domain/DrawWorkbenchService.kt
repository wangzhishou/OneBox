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

package com.wanbaohe.draw.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.core.filters.domain.model.Filter

/**
 * 加载用于画布底图的图片结果（原图元数据尺寸 + 受内存预算约束的预览位图）。
 */
data class LoadedDrawImage(
    val uri: Uri,
    val previewBitmap: Bitmap,
    val originalWidth: Int,
    val originalHeight: Int,
    val imageFormat: ImageFormat,
)

/**
 * Draw 工作台核心无 UI 业务服务契约（遵守 Service 化与依赖倒置）：
 * 负责受内存预算守护的图片加载、单笔插件渲染、滤镜预览和全尺寸导出合成。
 */
interface DrawWorkbenchService {
    val maxWorkingPixels: Long
    val maxRenderSide: Int

    fun canRender(width: Int, height: Int): Boolean

    fun clampToBudget(width: Int, height: Int): IntegerSize

    fun previewSize(width: Int, height: Int): IntegerSize

    suspend fun loadBaseImage(uri: Uri): Result<LoadedDrawImage>

    suspend fun renderElement(
        element: DrawElement,
        targetCanvas: Canvas,
        canvasSize: IntegerSize,
        compositeSnapshot: () -> Bitmap,
    )

    suspend fun applyFilters(
        bitmap: Bitmap,
        filters: List<Filter<*>>,
    ): Bitmap?

    suspend fun renderExportBitmap(
        source: DrawCanvasSource,
        elements: List<DrawElement>,
    ): Result<Bitmap>
}
