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
import androidx.annotation.StringRes
import com.wanbaohe.watermark.template.R

/**
 * 经典底带与摄影印章可选的光学徽标。
 * 保留经典红标，同时提供 3 枚原创低版权风险的光学矢量标。
 */
enum class WatermarkOpticalEmblem(
    @DrawableRes val drawableRes: Int,
    @StringRes val labelRes: Int,
    /** 暗房黑底模式下是否需要将深色描边反色为银白。 */
    val adaptStrokeOnDarkBand: Boolean,
) {
    LEICA(
        drawableRes = R.drawable.leica_logo,
        labelRes = R.string.watermark_emblem_classic,
        adaptStrokeOnDarkBand = false,
    ),
    APERTURE(
        drawableRes = R.drawable.wm_emblem_aperture,
        labelRes = R.string.watermark_emblem_aperture,
        adaptStrokeOnDarkBand = true,
    ),
    FILM35(
        drawableRes = R.drawable.wm_emblem_film35,
        labelRes = R.string.watermark_emblem_film35,
        adaptStrokeOnDarkBand = true,
    ),
    STUDIO_SEAL(
        drawableRes = R.drawable.wm_emblem_studio_seal,
        labelRes = R.string.watermark_emblem_studio,
        adaptStrokeOnDarkBand = true,
    ),
}
