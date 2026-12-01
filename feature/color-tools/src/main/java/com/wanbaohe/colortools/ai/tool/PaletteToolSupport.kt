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

package com.wanbaohe.colortools.ai.tool

import android.graphics.Color as AndroidColor
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.domain.HarmonyType

/**
 * 调色板 AI 工具共用的纯计算辅助：十六进制解析/格式化、和谐色生成与 JSON 序列化。
 */
internal object PaletteToolSupport {

    const val MIN_GENERATE_COUNT = 2
    const val MAX_GENERATE_COUNT = 16
    const val DEFAULT_GENERATE_COUNT = 5

    val harmonyNames: List<String> = HarmonyType.allKeys

    fun parseHex(raw: String?): Int? = ColorSpaceConverter.parseHexToArgb(raw)

    fun hexOf(argb: Int): String = ColorSpaceConverter.formatHex(argb)

    fun hexWithAlphaOf(argb: Int): String = ColorSpaceConverter.formatHexWithAlpha(argb)

    /**
     * 从一个种子颜色生成 [count] 个协调配色（保留种子色 Alpha）。
     *
     * 有彩色先铺和谐色（主色在前），不足时按明度/饱和度阶梯补足；
     * 无彩色（纯黑/纯白/纯灰，`saturation < 0.01f`）直接按均匀明度阶梯生成灰度色板，
     * 避免旋转色相产生重复色导致数量不足。
     *
     * @return null 表示 [harmony] 名称非法
     */
    fun generate(
        seed: Int,
        harmony: String,
        count: Int
    ): List<Int>? {
        val harmonyType = HarmonyType.fromKey(harmony) ?: return null
        val target = count.coerceIn(MIN_GENERATE_COUNT, MAX_GENERATE_COUNT)
        val alpha = (seed ushr 24) and 0xFF

        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(seed, hsv)
        val hue = hsv[0]
        val saturation = hsv[1]
        val value = hsv[2]

        val result = LinkedHashSet<Int>()
        result += seed

        // 纯黑/纯白/中性灰：色相旋转无意义，按均匀明度阶梯生成层次分明的灰度色板
        if (saturation < 0.01f) {
            val steps = target - 1
            for (i in 1..steps) {
                val ratio = i.toFloat() / steps.coerceAtLeast(1)
                val targetValue = if (value > 0.5f) {
                    (value * (1f - ratio * 0.85f)).coerceIn(0.06f, 0.98f)
                } else {
                    (value + (1f - value) * (ratio * 0.88f)).coerceIn(0.08f, 0.96f)
                }
                result += colorOf(alpha, hue, 0f, targetValue)
            }
            return result.take(target)
        }

        val offsets = harmonyType.hueOffsets
        offsets.forEach { offset ->
            result += colorOf(alpha, hue + offset, saturation, value)
        }

        val ladders = listOf(
            -0.25f to 0.22f,
            0.18f to -0.24f,
            -0.45f to 0.08f,
            0.12f to 0.36f,
            -0.12f to -0.42f,
            -0.35f to 0.30f,
            0.25f to -0.35f
        )

        var round = 0
        while (result.size < target && round < MAX_GENERATE_COUNT) {
            val (sDelta, vDelta) = ladders[round % ladders.size]
            val scale = 1f + (round / ladders.size) * 0.15f
            for (offset in offsets) {
                if (result.size >= target) break
                result += colorOf(
                    alpha = alpha,
                    hue = hue + offset,
                    saturation = saturation + sDelta * scale,
                    value = value + vDelta * scale
                )
            }
            round++
        }
        return result.take(target)
    }

    fun normalizeCount(count: Int?): Int =
        (count ?: DEFAULT_GENERATE_COUNT).coerceIn(MIN_GENERATE_COUNT, MAX_GENERATE_COUNT)

    fun paletteJson(
        palette: ColorPalette,
        includeColors: Boolean
    ): Map<String, Any?> = linkedMapOf<String, Any?>(
        "id" to palette.id,
        "name" to palette.name,
        "color_count" to palette.colors.size,
        "updated_at" to palette.updatedAtMillis
    ).apply {
        if (includeColors) {
            put("colors", palette.colors.map(::hexWithAlphaOf))
        }
    }

    private fun colorOf(
        alpha: Int,
        hue: Float,
        saturation: Float,
        value: Float
    ): Int = AndroidColor.HSVToColor(
        alpha.coerceIn(0, 255),
        floatArrayOf(
            ((hue % 360f) + 360f) % 360f,
            saturation.coerceIn(0f, 1f),
            value.coerceIn(0f, 1f)
        )
    )
}
