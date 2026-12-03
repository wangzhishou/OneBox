/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.crop

import javax.inject.Inject
import kotlin.math.min

class CropMemoryBudget @Inject constructor() {
    private val maxWorkingPixels: Long
        get() = min(Runtime.getRuntime().maxMemory() / 32L, 24_000_000L)

    fun requireCanRender(width: Int, height: Int) {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        val pixels = width.toLong() * height
        require(pixels <= maxWorkingPixels && maxOf(width, height) <= MAX_RENDER_SIDE) {
            "The ${width}x$height image exceeds this device's crop processing budget"
        }
    }

    companion object {
        private const val MAX_RENDER_SIDE = 16_384
    }
}
