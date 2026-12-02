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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.idphoto.domain

import androidx.compose.runtime.Immutable

/**
 * 证件照 AI 语义化美化参数集（独立于底层图像编辑 Provider）。
 *
 * - [levels]：离散档位参数（强度 1..3，双向 -1/1，开关 1；为 0 时不写入 map）
 * - [choices]：单选枚举参数（如正装、棚拍打光、眼镜处理；保持原状时不写入 map）
 */
@Immutable
data class IdPhotoBeautyParams(
    val levels: Map<String, Int> = emptyMap(),
    val choices: Map<String, String> = emptyMap(),
) {
    fun isEmpty(): Boolean = levels.isEmpty() && choices.isEmpty()

    fun level(key: String): Int = levels[key] ?: LEVEL_OFF

    fun isEnabled(key: String): Boolean = level(key) != LEVEL_OFF

    fun choice(key: String): String? = choices[key]

    fun withLevel(key: String, value: Int): IdPhotoBeautyParams {
        val next = levels.toMutableMap()
        if (value == LEVEL_OFF) {
            next.remove(key)
        } else {
            next[key] = value
        }
        return copy(levels = next)
    }

    fun withSwitch(key: String, enabled: Boolean): IdPhotoBeautyParams =
        withLevel(key, if (enabled) LEVEL_SUBTLE else LEVEL_OFF)

    fun withChoice(key: String, choiceId: String?): IdPhotoBeautyParams {
        val next = choices.toMutableMap()
        if (choiceId.isNullOrBlank()) {
            next.remove(key)
        } else {
            next[key] = choiceId
        }
        return copy(choices = next)
    }

    companion object {
        const val LEVEL_OFF = 0
        const val LEVEL_SUBTLE = 1
        const val LEVEL_MODERATE = 2
        const val LEVEL_STRONG = 3

        const val TONE_COOL = -1
        const val TONE_NEUTRAL = 0
        const val TONE_WARM = 1

        val EMPTY = IdPhotoBeautyParams()
    }
}
