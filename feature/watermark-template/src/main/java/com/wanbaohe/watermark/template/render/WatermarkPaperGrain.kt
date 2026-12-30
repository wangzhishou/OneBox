/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.watermark.template.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader

/**
 * 0 KB 包体的程序化冷压艺术纸微颗粒引擎。
 *
 * 一次性在内存中生成 64x64 确定性低对比噪声瓦片并构建 REPEAT BitmapShader，
 * 供照片装裱（PhotoMount）与经典相纸底带在预览和导出时叠加极克制的银盐纸本肌理。
 */
object WatermarkPaperGrain {
    private const val TILE_SIZE = 64

    private val lightPaperTile: Bitmap by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createGrainTile(isDarkSurface = false)
    }

    private val darkPaperTile: Bitmap by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createGrainTile(isDarkSurface = true)
    }

    private val lightPaint: Paint by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(lightPaperTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }

    private val darkPaint: Paint by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(darkPaperTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }

    /**
     * 在目标区域绘制极轻纸纹，不分配任何临时 Paint 或 Shader。
     */
    fun draw(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        isDarkSurface: Boolean,
    ) {
        canvas.drawRect(
            left,
            top,
            right,
            bottom,
            if (isDarkSurface) darkPaint else lightPaint,
        )
    }

    private fun createGrainTile(isDarkSurface: Boolean): Bitmap {
        val pixels = IntArray(TILE_SIZE * TILE_SIZE)
        var seed = if (isDarkSurface) 0x51A7F3C1L else 0x1F93D2A7L
        val baseRgb = if (isDarkSurface) 0xFFFFFF else 0x1E1B18
        for (i in pixels.indices) {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val sample = ((seed ushr 56) and 0xFFL).toInt()
            // 仅保留 ~2.5%–4% 极细颗粒，放大见纸感、远看零脏点
            val alpha = when {
                sample > 224 -> if (isDarkSurface) 11 else 9
                sample > 176 -> if (isDarkSurface) 6 else 5
                sample < 32 -> if (isDarkSurface) 3 else 4
                else -> 0
            }
            pixels[i] = (alpha shl 24) or baseRgb
        }
        return Bitmap.createBitmap(pixels, TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888)
    }
}
