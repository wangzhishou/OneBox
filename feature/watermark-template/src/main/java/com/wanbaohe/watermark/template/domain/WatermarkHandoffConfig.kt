/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.watermark.template.domain

import android.graphics.Bitmap
import org.json.JSONObject

/** Each navigation entry owns its capture settings, including after process recreation. */
data class WatermarkHandoffConfig(
    val presetId: String,
    val darkClassicBand: Boolean,
    val emblem: WatermarkOpticalEmblem,
    val showTimestamp: Boolean,
    val showLocation: Boolean,
    val showCameraParameters: Boolean,
    val signatureText: String,
) {
    fun encode(): String = JSONObject().apply {
        put("dark", darkClassicBand)
        put("emblem", emblem.name)
        put("time", showTimestamp)
        put("location", showLocation)
        put("parameters", showCameraParameters)
        put("signature", signatureText)
    }.toString()

    companion object {
        const val CLASSIC_BAND_RATIO = 120f / 1080f
        const val MOUNT = "photo_mount"
        const val DOCUMENT = "document_use"
        const val SIGNATURE = "work_signature"

        fun decode(id: String?, data: String?): WatermarkHandoffConfig? {
            if (id == null || data == null) return null
            return runCatching {
                val json = JSONObject(data)
                WatermarkHandoffConfig(
                    presetId = id,
                    darkClassicBand = json.getBoolean("dark"),
                    emblem = WatermarkOpticalEmblem.valueOf(json.getString("emblem")),
                    showTimestamp = json.getBoolean("time"),
                    showLocation = json.getBoolean("location"),
                    showCameraParameters = json.getBoolean("parameters"),
                    signatureText = json.getString("signature"),
                )
            }.getOrNull()
        }
    }
}

interface CapturePrintRenderer {
    suspend fun render(source: Bitmap, uri: String, config: WatermarkHandoffConfig): Bitmap
}
