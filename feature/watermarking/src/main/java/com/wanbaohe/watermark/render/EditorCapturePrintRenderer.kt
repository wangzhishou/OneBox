/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.watermark.render

import android.graphics.Bitmap
import com.shifenmiao.app.watermarking.domain.preset.BuiltinWatermarkPresets
import com.shifenmiao.app.watermarking.domain.render.WatermarkContentResolver
import com.shifenmiao.app.watermarking.domain.render.WatermarkRenderer
import com.wanbaohe.watermark.template.domain.CapturePrintRenderer
import com.wanbaohe.watermark.template.domain.WatermarkHandoffConfig
import javax.inject.Inject

/** Render the camera proof from exactly the document and EXIF used by the editor. */
class EditorCapturePrintRenderer @Inject constructor(
    private val resolver: WatermarkContentResolver,
    private val renderer: WatermarkRenderer<Bitmap>,
) : CapturePrintRenderer {
    override suspend fun render(source: Bitmap, uri: String, config: WatermarkHandoffConfig): Bitmap {
        val preset = BuiltinWatermarkPresets.presetForHandoff(config)
            ?: requireNotNull(BuiltinWatermarkPresets.findById(config.presetId))
        val resolution = resolver.resolve(uri, preset.document, null)
        return checkNotNull(renderer.render(source, resolution, preset.document.hiddenWatermark))
    }
}
