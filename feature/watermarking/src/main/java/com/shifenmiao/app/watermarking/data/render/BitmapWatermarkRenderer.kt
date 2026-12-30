/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.shifenmiao.app.watermarking.data.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.shifenmiao.app.watermarking.domain.model.HiddenWatermarkParams
import com.shifenmiao.app.watermarking.domain.model.PhotoMountStyle
import com.shifenmiao.app.watermarking.domain.model.WatermarkAnchor
import com.shifenmiao.app.watermarking.domain.model.WatermarkFrame
import com.shifenmiao.app.watermarking.domain.model.WatermarkResolution
import com.shifenmiao.app.watermarking.domain.model.watermarkCanvasLayout
import com.shifenmiao.app.watermarking.domain.render.HiddenWatermarkEmbedder
import com.shifenmiao.app.watermarking.domain.render.WatermarkRenderer
import com.shifenmiao.app.watermarking.domain.render.WatermarkVisualFactory
import com.wanbaohe.watermark.template.render.WatermarkPaperGrain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import javax.inject.Inject

class BitmapWatermarkRenderer @Inject constructor(
    private val visualFactory: WatermarkVisualFactory<Bitmap>,
    private val hiddenWatermarkEmbedder: HiddenWatermarkEmbedder<Bitmap>,
    dispatchersHolder: DispatchersHolder,
) : WatermarkRenderer<Bitmap>, DispatchersHolder by dispatchersHolder {
    override suspend fun render(
        image: Bitmap,
        resolution: WatermarkResolution,
        hiddenWatermark: HiddenWatermarkParams,
    ): Bitmap? = withContext(defaultDispatcher) {
        val frame = resolution.frame
        val mount = resolution.mount
        val layout = watermarkCanvasLayout(image.width, image.height, frame, mount)
        val bandHeight = layout.bandHeight
        val output = Bitmap.createBitmap(
            layout.width,
            layout.height,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)
        if (mount != null) {
            val isDarkMount = mount.style == PhotoMountStyle.DARKROOM
            canvas.drawColor(mount.style.color)
            WatermarkPaperGrain.draw(
                canvas = canvas,
                left = 0f,
                top = 0f,
                right = layout.width.toFloat(),
                bottom = layout.height.toFloat(),
                isDarkSurface = isDarkMount,
            )
            mount.style.keylineColor?.let { color ->
                val edge = layout.keylineWidth.toFloat()
                val left = layout.contentLeft.toFloat()
                val top = layout.contentTop.toFloat()
                canvas.drawRect(
                    left - edge, top - edge, left + image.width + edge,
                    top + image.height + bandHeight + edge, Paint().apply { this.color = color },
                )
            }
        }
        canvas.translate(layout.contentLeft.toFloat(), layout.contentTop.toFloat())
        canvas.drawBitmap(image, 0f, 0f, null)
        if (frame is WatermarkFrame.BottomBand && bandHeight > 0) {
            val bandTop = image.height.toFloat()
            val bandBottom = (image.height + bandHeight).toFloat()
            canvas.drawRect(
                0f,
                bandTop,
                image.width.toFloat(),
                bandBottom,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = frame.color
                    style = Paint.Style.FILL
                },
            )
            val luminance = android.graphics.Color.luminance(frame.color)
            WatermarkPaperGrain.draw(
                canvas = canvas,
                left = 0f,
                top = bandTop,
                right = image.width.toFloat(),
                bottom = bandBottom,
                isDarkSurface = luminance < 0.35f,
            )
        }
        val photoRect = RectF(0f, 0f, image.width.toFloat(), image.height.toFloat())
        val bandRect = RectF(
            0f,
            image.height.toFloat(),
            image.width.toFloat(),
            (image.height + bandHeight).toFloat(),
        )
        resolution.elements.forEach { resolved ->
            if (!resolved.element.transform.visible) return@forEach
            val inBand = resolved.element.anchor == WatermarkAnchor.BAND && bandHeight > 0
            val rect = if (inBand) bandRect else photoRect
            // BAND 元素的字号 / 图片尺寸以带内容为基准，不随原图宽高比漂移。
            val sizeBasis = if (inBand) bandHeight else image.width
            val visual = try {
                visualFactory.create(
                    resolved = resolved,
                    canvasWidth = image.width,
                    canvasHeight = rect.height().toInt().coerceAtLeast(1),
                    sizeBasisWidth = sizeBasis,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                null
            } ?: return@forEach
            if (resolved.element.layout.isRepeated) {
                WatermarkDrawEngine.drawRepeated(canvas, visual, resolved.element, rect.takeIf { mount != null })
            } else {
                WatermarkDrawEngine.drawSingle(canvas, visual, resolved.element, rect)
            }
            visual.image.recycle()
        }
        // 隐形水印在库内部生成一张新位图。嵌入失败(文本过长、图片读取失败等)时
        // 仍要交付带可见水印的原图,不能让整张图的导出直接失败。
        val embedded = try {
            hiddenWatermarkEmbedder.embed(output, resolution, hiddenWatermark) ?: output
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            output
        }
        if (embedded !== output) output.recycle()
        embedded
    }
}
