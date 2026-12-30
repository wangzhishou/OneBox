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

import androidx.annotation.DrawableRes
import com.wanbaohe.watermark.template.R

/**
 * 精选低饱和摄影样片映射（存放于 drawable-nodpi，总计 < 45 KB）。
 * 替代水印入口与滤镜条中原有的高饱和草地底图，统一图片水印与水印相机的第一眼情绪氛围。
 */
enum class WatermarkSampleBackdrop(@DrawableRes val drawableRes: Int) {
    /** 暖灰洞石美术馆几何光影：适合经典底带、画廊留白、作品署名、自由编辑。 */
    ARCHITECTURE(R.drawable.wm_sample_architecture),

    /** 蓝调琥珀海岸落日：适合极简·落日、户外旅行、天气打卡、经纬度、滤镜条。 */
    GOLDEN_HOUR(R.drawable.wm_sample_golden_hour),

    /** 暖光静物陶杯与旁轴胶片机：适合拍立得、暗房黑框、版权平铺、相机权限引导卡。 */
    STUDIO_STILL(R.drawable.wm_sample_studio_still),
    ;

    companion object {
        fun forPresetId(presetId: String?): WatermarkSampleBackdrop = when (presetId) {
            BuiltinTemplateId.LEICA_CLASSIC.id,
            "work_signature",
            null,
            -> ARCHITECTURE

            BuiltinTemplateId.PHOTO_TIME.id,
            BuiltinTemplateId.OUTDOOR.id,
            BuiltinTemplateId.WEATHER_CHECKIN.id,
            BuiltinTemplateId.COORDINATES.id,
            -> GOLDEN_HOUR

            BuiltinTemplateId.COPYRIGHT_TILE.id,
            BuiltinTemplateId.BRAND_LOGO.id,
            BuiltinTemplateId.SIMPLE_STAMP.id,
            BuiltinTemplateId.HIDDEN_COPYRIGHT.id,
            "photo_mount",
            -> STUDIO_STILL

            else -> ARCHITECTURE
        }
    }
}
