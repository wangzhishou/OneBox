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

import android.net.Uri
import androidx.compose.runtime.Immutable

/**
 * 画布底图来源：进入 Draw 工作台即存在有效画布，不再有空态选择页。
 */
@Immutable
sealed interface DrawCanvasSource {
    val width: Int
    val height: Int

    /** 纯色或透明空白画布（backgroundColorArgb == null 表示透明） */
    @Immutable
    data class Blank(
        override val width: Int,
        override val height: Int,
        val backgroundColorArgb: Int?,
    ) : DrawCanvasSource

    /** 以导入图片为底图 */
    @Immutable
    data class Image(
        val uri: Uri,
        override val width: Int,
        override val height: Int,
    ) : DrawCanvasSource
}
