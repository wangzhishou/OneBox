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

import kotlinx.serialization.Serializable

/**
 * 上次空白画布参数持久化模型（沿用原类名 DrawOnBackgroundParams，兼容旧用户已保存的 JSON）。
 * color == 0（Color.TRANSPARENT）表示透明底。
 */
@Serializable
data class DrawOnBackgroundParams(
    val width: Int,
    val height: Int,
    val color: Int,
)
