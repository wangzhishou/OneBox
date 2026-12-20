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

package com.wanbaohe.selfielight.domain

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.selfielight.R
import kotlin.math.abs

/**
 * 自拍补光灯倒计时档位。
 */
enum class SelfieLightTimer(val seconds: Int) {
    OFF(0),
    THREE_SECONDS(3),
    FIVE_SECONDS(5),
    TEN_SECONDS(10);

    fun next(): SelfieLightTimer = entries[(ordinal + 1) % entries.size]
}

/**
 * 常用氛围与冷暖白光预设色卡。
 *
 * [softness] 表示白光混入比例（0f = 高饱和纯色，1f = 纯白光），
 * 对应 HSV 色彩空间的 `saturation = 1f - softness`。
 */
@Immutable
data class SelfieLightPreset(
    val id: String,
    @param:StringRes val nameRes: Int,
    val hue: Float,
    val softness: Float,
) {
    val color: Color = computeSelfieLightColor(hue, softness)
}

/**
 * 默认 8 组高频补光预设：兼顾实用冷暖白光、柔肤粉光与创意氛围光。
 */
val SELFIE_LIGHT_PRESETS: List<SelfieLightPreset> = listOf(
    SelfieLightPreset(id = "peach_soft", nameRes = R.string.selfie_light_preset_peach, hue = 352f, softness = 0.72f),
    SelfieLightPreset(id = "pure_white", nameRes = R.string.selfie_light_preset_pure_white, hue = 210f, softness = 1.00f),
    SelfieLightPreset(id = "warm_cream", nameRes = R.string.selfie_light_preset_warm_cream, hue = 38f, softness = 0.82f),
    SelfieLightPreset(id = "cyber_violet", nameRes = R.string.selfie_light_preset_cyber_violet, hue = 258f, softness = 0.22f),
    SelfieLightPreset(id = "lemon_glow", nameRes = R.string.selfie_light_preset_lemon_glow, hue = 52f, softness = 0.28f),
    SelfieLightPreset(id = "rose_pink", nameRes = R.string.selfie_light_preset_rose_pink, hue = 345f, softness = 0.30f),
    SelfieLightPreset(id = "lilac_magenta", nameRes = R.string.selfie_light_preset_lilac_magenta, hue = 296f, softness = 0.34f),
    SelfieLightPreset(id = "mint_cyan", nameRes = R.string.selfie_light_preset_mint_cyan, hue = 174f, softness = 0.30f),
)

/**
 * 根据色相与柔和度计算最终全屏补光颜色。
 */
fun computeSelfieLightColor(hue: Float, softness: Float): Color {
    val normalizedHue = ((hue % 360f) + 360f) % 360f
    val saturation = (1f - softness.coerceIn(0f, 1f)).coerceIn(0f, 1f)
    return Color.hsv(hue = normalizedHue, saturation = saturation, value = 1f)
}

/**
 * 判断补光背景是否属于浅色系（用于自适应顶栏、状态栏与图标配色）。
 */
fun Color.isLightFillBackground(): Boolean = luminance() > 0.44f

/**
 * 自拍补光灯可持久化设置。
 */
@Immutable
data class SelfieLightSettings(
    val hue: Float = 258f,
    val softness: Float = 0.22f,
    val brightness: Float = 0.85f,
    val timer: SelfieLightTimer = SelfieLightTimer.OFF,
    val mirrorEnabled: Boolean = true,
    val pureLightMode: Boolean = false,
    val controlsExpanded: Boolean = true,
) {
    val lightColor: Color
        get() = computeSelfieLightColor(hue, softness)

    /** 匹配当前是否命中某个预设色卡（容差内视为选中） */
    fun matchesPreset(preset: SelfieLightPreset): Boolean {
        val softnessDiff = abs(softness - preset.softness)
        if (preset.softness >= 0.98f) {
            return softness >= 0.96f
        }
        val rawHueDiff = abs(hue - preset.hue)
        val hueDiff = minOf(rawHueDiff, 360f - rawHueDiff)
        return hueDiff <= 6f && softnessDiff <= 0.06f
    }
}

/**
 * 持久化快照（含最近拍摄成片 URI）。
 */
@Immutable
data class SelfieLightSavedState(
    val settings: SelfieLightSettings = SelfieLightSettings(),
    val lastCaptureUri: String = "",
)

/**
 * 自拍补光灯页面不可变 UI 状态。
 */
@Immutable
data class SelfieLightUiState(
    val settings: SelfieLightSettings = SelfieLightSettings(),
    val hasCameraPermission: Boolean = false,
    val isCameraReady: Boolean = false,
    val hasFrontCamera: Boolean = true,
    val isCapturing: Boolean = false,
    val countdownSeconds: Int = 0,
    val lastCaptureUri: Uri? = null,
    val showPhotoPreview: Boolean = false,
    val captureFlashTick: Int = 0,
    val messageRes: Int? = null,
    val messageId: Long = 0L,
) {
    val showCameraPreview: Boolean
        get() = !settings.pureLightMode && hasCameraPermission
}
