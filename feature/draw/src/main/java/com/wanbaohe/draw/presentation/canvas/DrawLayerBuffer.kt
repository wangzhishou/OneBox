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

package com.wanbaohe.draw.presentation.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import com.t8rin.imagetoolbox.feature.draw.domain.DrawMode
import com.wanbaohe.draw.domain.DrawCanvasSource
import com.wanbaohe.draw.domain.DrawElement
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * 增量离屏画布缓冲状态：
 * - 全会话复用单张 [committedBitmap]，杜绝每次落笔/移动重复分配整屏 Bitmap；
 * - 新增笔迹走 O(1) 追加路径，仅渲染最新 1 笔；撤销/重做/清空时原地 eraseColor 后重放；
 * - 对异步特效笔迹（模糊/马赛克/斑点修复）缓存渲染片段，撤销/重做无需重算滤镜。
 */
internal class DrawLayerBuffer {
    private val mutex = Mutex()
    private var committedBitmap: Bitmap? = null
    private var committedCanvas: Canvas? = null
    private var currentSize: IntegerSize = IntegerSize(0, 0)
    private var renderedIds: List<Long> = emptyList()
    private var lastBaseSignature: Long = -1L

    /** 缓存重特效单笔（PathEffect / SpotHeal）的透明叠加层，避免撤销重放重复跑滤波 */
    private val effectLayerCache = object : LinkedHashMap<Long, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Bitmap>?): Boolean {
            if (size > MAX_EFFECT_CACHE_ENTRIES) {
                eldest?.value?.recycle()
                return true
            }
            return false
        }
    }

    var displayImageBitmap: ImageBitmap? = null
        private set

    var revision by mutableIntStateOf(0)
        private set

    var committedInkBatchId by mutableLongStateOf(0L)
        private set

    private var pendingInkBatchTarget: Long = 0L

    fun markPendingInkBatch(batchId: Long) {
        if (batchId > pendingInkBatchTarget) {
            pendingInkBatchTarget = batchId
        }
    }

    suspend fun sync(
        component: DrawComponent,
        targetSize: IntegerSize,
        source: DrawCanvasSource,
        baseImage: Bitmap?,
        sourceVersion: Long,
        elements: List<DrawElement>,
    ) = mutex.withLock {
        if (targetSize.width <= 0 || targetSize.height <= 0) return@withLock

        val sizeChanged = currentSize != targetSize || committedBitmap == null
        val baseChanged = lastBaseSignature != sourceVersion

        val previousBitmap = if (sizeChanged) committedBitmap else null
        val workingBitmap: Bitmap
        val workingCanvas: Canvas

        if (sizeChanged) {
            clearEffectCache()
            workingBitmap = createBitmap(
                width = targetSize.width,
                height = targetSize.height,
                config = Bitmap.Config.ARGB_8888,
            ).apply { setHasAlpha(true) }
            workingCanvas = Canvas(workingBitmap)
        } else {
            if (baseChanged) {
                clearEffectCache()
            }
            workingBitmap = committedBitmap ?: return@withLock
            workingCanvas = committedCanvas ?: return@withLock
        }

        val batchTargetAtStart = pendingInkBatchTarget

        val canIncrementalAppend = !sizeChanged &&
            !baseChanged &&
            elements.size >= renderedIds.size &&
            renderedIds.indices.all { i -> elements[i].elementId == renderedIds[i] }

        val elementsToRender = if (canIncrementalAppend) {
            elements.subList(renderedIds.size, elements.size)
        } else {
            if (!sizeChanged) {
                workingBitmap.eraseColor(Color.TRANSPARENT)
                renderedIds = emptyList()
            }
            elements
        }

        val hasAsyncEffect = elementsToRender.any { it.isHeavyEffectElement() }
        if (hasAsyncEffect) {
            component.setProcessingEffect(true)
        }

        val updatedRenderedIds = if (canIncrementalAppend) {
            renderedIds.toMutableList()
        } else {
            ArrayList(elements.size)
        }

        var completed = false
        try {
            for (element in elementsToRender) {
                coroutineContext.ensureActive()
                renderElementWithCache(
                    component = component,
                    element = element,
                    targetCanvas = workingCanvas,
                    targetBitmap = workingBitmap,
                    canvasSize = targetSize,
                    source = source,
                    baseImage = baseImage,
                )
                updatedRenderedIds.add(element.elementId)
                if (!sizeChanged) {
                    renderedIds = updatedRenderedIds.toList()
                }
            }
            // 全部绘制完成后再原子切换并释放旧位图，避免面板展开/收起动画中途闪烁或空白
            if (sizeChanged) {
                committedBitmap = workingBitmap
                committedCanvas = workingCanvas
                displayImageBitmap = workingBitmap.asImageBitmap()
                currentSize = targetSize
                previousBitmap?.let { if (!it.isRecycled) it.recycle() }
            }
            renderedIds = updatedRenderedIds
            lastBaseSignature = sourceVersion
            displayImageBitmap?.prepareToDraw()
            revision++
            if (batchTargetAtStart > committedInkBatchId) {
                committedInkBatchId = batchTargetAtStart
            }
            completed = true
        } finally {
            if (!completed && sizeChanged && !workingBitmap.isRecycled) {
                workingBitmap.recycle()
            }
            if (hasAsyncEffect) {
                component.setProcessingEffect(false)
            }
        }
    }

    /**
     * 瞬时抓取当前预览态合成图（底图 + 已提交笔迹），供吸管、泛洪填充与特效笔刷实时预览使用，
     * 无需重读原图全尺寸。
     */
    fun captureCompositeSnapshot(
        source: DrawCanvasSource,
        baseImage: Bitmap?,
    ): Bitmap? {
        val committed = committedBitmap ?: return null
        val w = committed.width
        val h = committed.height
        if (w <= 0 || h <= 0) return null
        return buildCompositeBitmap(w, h, source, baseImage, committed)
    }

    fun release() {
        clearEffectCache()
        committedBitmap?.recycle()
        committedBitmap = null
        committedCanvas = null
        displayImageBitmap = null
        renderedIds = emptyList()
        currentSize = IntegerSize(0, 0)
    }

    private suspend fun renderElementWithCache(
        component: DrawComponent,
        element: DrawElement,
        targetCanvas: Canvas,
        targetBitmap: Bitmap,
        canvasSize: IntegerSize,
        source: DrawCanvasSource,
        baseImage: Bitmap?,
    ) {
        if (element.isHeavyEffectElement()) {
            val cached = effectLayerCache[element.elementId]
            if (cached != null && !cached.isRecycled &&
                cached.width == canvasSize.width && cached.height == canvasSize.height
            ) {
                targetCanvas.drawBitmap(cached, 0f, 0f, null)
                return
            }
            val snapshot = buildCompositeBitmap(
                width = canvasSize.width,
                height = canvasSize.height,
                source = source,
                baseImage = baseImage,
                overlay = targetBitmap,
            )
            val isolated = withContext(Dispatchers.Default) {
                createBitmap(
                    width = canvasSize.width,
                    height = canvasSize.height,
                    config = Bitmap.Config.ARGB_8888,
                ).apply { setHasAlpha(true) }.also { layer ->
                    val isolatedCanvas = Canvas(layer)
                    component.renderElementToCanvas(
                        element = element,
                        targetCanvas = isolatedCanvas,
                        canvasSize = canvasSize,
                        compositeSnapshot = { snapshot },
                    )
                }
            }
            snapshot.recycle()
            effectLayerCache[element.elementId] = isolated
            targetCanvas.drawBitmap(isolated, 0f, 0f, null)
        } else {
            component.renderElementToCanvas(
                element = element,
                targetCanvas = targetCanvas,
                canvasSize = canvasSize,
                compositeSnapshot = {
                    buildCompositeBitmap(
                        width = canvasSize.width,
                        height = canvasSize.height,
                        source = source,
                        baseImage = baseImage,
                        overlay = targetBitmap,
                    )
                },
            )
        }
    }

    private fun buildCompositeBitmap(
        width: Int,
        height: Int,
        source: DrawCanvasSource,
        baseImage: Bitmap?,
        overlay: Bitmap,
    ): Bitmap {
        val result = createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setHasAlpha(true)
        }
        val c = Canvas(result)
        when (source) {
            is DrawCanvasSource.Blank -> {
                source.backgroundColorArgb?.let { c.drawColor(it) }
            }

            is DrawCanvasSource.Image -> {
                if (baseImage != null && !baseImage.isRecycled) {
                    c.drawBitmap(baseImage, null, Rect(0, 0, width, height), null)
                }
            }
        }
        if (!overlay.isRecycled) {
            c.drawBitmap(overlay, 0f, 0f, null)
        }
        return result
    }

    private fun clearEffectCache() {
        effectLayerCache.values.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        effectLayerCache.clear()
    }

    private fun DrawElement.isHeavyEffectElement(): Boolean =
        this is DrawElement.Plugin &&
            !pathPaint.isErasing &&
            (pathPaint.drawMode is DrawMode.PathEffect || pathPaint.drawMode is DrawMode.SpotHeal)

    companion object {
        private const val MAX_EFFECT_CACHE_ENTRIES = 12
    }
}
