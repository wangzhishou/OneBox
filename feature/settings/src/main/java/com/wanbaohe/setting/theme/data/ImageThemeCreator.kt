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

package com.wanbaohe.setting.theme.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import com.shifenmiao.core.R
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.model.activity.ActivityCategory
import com.t8rin.dynamic.theme.calculateSecondaryColor
import com.t8rin.dynamic.theme.calculateSurfaceColor
import com.t8rin.dynamic.theme.calculateTertiaryColor
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.t8rin.imagetoolbox.core.settings.domain.ThemeRepository
import com.t8rin.imagetoolbox.core.settings.domain.model.AppThemePreset
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val ANALYSIS_MAX_SIDE = 96
private const val HUE_BINS = 36

private data class ImageThemeAnalysis(
    val colorTupleString: String,
    val nightMode: NightMode,
    val glassBaseAlpha: Float,
    val glassBorderAlpha: Float,
    val recommendedOverlayAlpha: Float,
)

class ImageThemeCreator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: AppStorageRegistry,
    private val themes: ThemeRepository,
    private val settings: SettingsManager,
    private val activityLog: ActivityLogRecorder,
    private val dispatchers: DispatchersHolder,
) {
    suspend fun create(source: String): AppThemePreset = withContext(dispatchers.ioDispatcher) {
        // 同一次解码用于分析取色和落盘保存，避免网络缓存过期或临时 URI 授权失效。
        val request = ImageRequest.Builder(context)
            .data(source)
            .size(2560)
            .scale(Scale.FIT)
            .allowHardware(false)
            .build()
        val result = context.imageLoader.execute(request)
        check(result is SuccessResult)
        val bitmap = result.image.toBitmap()
        val currentSettings = settings.getSettingsState()
        val analysis = withContext(dispatchers.defaultDispatcher) {
            analyzeImage(bitmap, fallbackNightMode = currentSettings.nightMode)
        }
        val id = "user_${UUID.randomUUID()}"
        val file = File(storage.prepare(StorageDirectory.THEME_BACKGROUNDS), "$id.webp")
        val names = themes.getAllThemes().mapTo(mutableSetOf()) { it.name }
        val name = generateSequence(1) { it + 1 }
            .map { context.getString(R.string.image_theme_name, it) }
            .first { it !in names }
        val basePreset = if (analysis.nightMode == NightMode.Dark) {
            AppThemePreset.Pleiades
        } else {
            AppThemePreset.CloudLine
        }
        val preset = basePreset.copy(
            id = id,
            name = name,
            colorTupleString = analysis.colorTupleString,
            nightMode = analysis.nightMode,
            glassBaseAlpha = analysis.glassBaseAlpha,
            glassBorderAlpha = analysis.glassBorderAlpha,
            customBackgroundImageUri = Uri.fromFile(file).toString(),
            isBuiltin = false,
        )

        saveAndApply(
            preset = preset,
            bitmap = bitmap,
            file = file,
            recommendedOverlayAlpha = analysis.recommendedOverlayAlpha,
            currentOverlayAlpha = currentSettings.customBackgroundOverlayAlpha,
        )
        // 主题设置页从 StateFlow 快照初始化，等待激活 ID 与主题列表均就绪后再跳转，避免首帧跳动。
        withTimeoutOrNull(2_000) {
            settings.settingsState.first { it.activeThemeId == id }
            themes.observeAllThemes().first { list -> list.any { it.id == id } }
        }
        preset
    }

    private suspend fun saveAndApply(
        preset: AppThemePreset,
        bitmap: Bitmap,
        file: File,
        recommendedOverlayAlpha: Float,
        currentOverlayAlpha: Float,
    ) {
        try {
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            file.outputStream().buffered().use { check(bitmap.compress(format, 92, it)) }
            currentCoroutineContext().ensureActive()
            // 只保护最后的写入，避免返回键在 Room 保存和 DataStore 切换之间取消。
            withContext(NonCancellable) {
                themes.saveUserTheme(preset)
                try {
                    settings.applyThemePreset(preset)
                    settings.setNightMode(preset.nightMode)
                    // 仅在当前遮罩偏薄时抬升到可读下限，不削弱用户原本偏好的更浓遮罩。
                    if (currentOverlayAlpha < recommendedOverlayAlpha) {
                        settings.setCustomBackgroundOverlayAlpha(recommendedOverlayAlpha)
                    }
                } catch (error: Exception) {
                    themes.deleteUserTheme(preset.id)
                    throw error
                }
                recordCreation(preset)
            }
        } catch (error: Exception) {
            file.delete()
            throw error
        }
    }

    private suspend fun recordCreation(preset: AppThemePreset) {
        try {
            activityLog.record(
                category = ActivityCategory.OTHER,
                title = preset.name,
                appTitle = context.getString(R.string.theme_settings_title),
                description = context.getString(R.string.set_as_app_theme),
                screenRoute = Screen.ThemeSettings.id.toString(),
                dedupKey = "theme_${preset.id}",
            )
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        }
    }

    /**
     * 在 96px 缩略网格上一次遍历完成：
     * 1. 全图均亮、顶栏区(前 22%)均亮、暗部占比 → 自动判定浅/深色模式，避免暗图配黑字；
     * 2. 亮度标准差(画面复杂度) → 动态调节玻璃厚度与背景遮罩下限，保证复杂照片上文字清晰；
     * 3. 36 区间色相直方图(加权面积 × 饱和度 × 中等明度) → 选出画面主视觉色相，避免灰底与零星亮色混成脏褐。
     */
    private fun analyzeImage(bitmap: Bitmap, fallbackNightMode: NightMode): ImageThemeAnalysis {
        if (bitmap.width <= 0 || bitmap.height <= 0) {
            val isDark = fallbackNightMode == NightMode.Dark
            val fallback = if (isDark) AppThemePreset.Pleiades else AppThemePreset.CloudLine
            return ImageThemeAnalysis(
                colorTupleString = fallback.colorTupleString,
                nightMode = fallbackNightMode,
                glassBaseAlpha = fallback.glassBaseAlpha,
                glassBorderAlpha = fallback.glassBorderAlpha,
                recommendedOverlayAlpha = if (isDark) 0.40f else 0.44f,
            )
        }

        val maxSide = max(bitmap.width, bitmap.height)
        val scaled = if (maxSide > ANALYSIS_MAX_SIDE) {
            val scale = ANALYSIS_MAX_SIDE.toFloat() / maxSide
            val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        } else {
            bitmap
        }

        try {
            val w = scaled.width
            val h = scaled.height
            val pixels = IntArray(w * h)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)

            val topRowLimit = (h * 0.22f).toInt().coerceAtLeast(1)
            var opaqueCount = 0
            var topCount = 0
            var darkCount = 0
            var sumY = 0.0
            var sumY2 = 0.0
            var topSumY = 0.0
            var sumR = 0L
            var sumG = 0L
            var sumB = 0L

            val binWeight = FloatArray(HUE_BINS)
            val binCount = IntArray(HUE_BINS)
            val binR = FloatArray(HUE_BINS)
            val binG = FloatArray(HUE_BINS)
            val binB = FloatArray(HUE_BINS)
            val hsl = FloatArray(3)

            for (index in pixels.indices) {
                val pixel = pixels[index]
                val alpha = pixel ushr 24
                if (alpha < 128) continue

                val r = (pixel ushr 16) and 0xFF
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                val y = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0

                opaqueCount++
                sumY += y
                sumY2 += y * y
                if (y < 0.35) darkCount++
                if (index / w < topRowLimit) {
                    topCount++
                    topSumY += y
                }
                sumR += r
                sumG += g
                sumB += b

                ColorUtils.RGBToHSL(r, g, b, hsl)
                val sat = hsl[1]
                val light = hsl[2]
                if (sat >= 0.18f && light in 0.12f..0.88f) {
                    val bin = ((hsl[0] / (360f / HUE_BINS)).toInt() % HUE_BINS + HUE_BINS) % HUE_BINS
                    val lightFactor = (1f - abs(light - 0.52f) * 1.1f).coerceAtLeast(0.2f)
                    val weight = sat * sat * lightFactor
                    binWeight[bin] += weight
                    binCount[bin]++
                    binR[bin] += r * weight
                    binG[bin] += g * weight
                    binB[bin] += b * weight
                }
            }

            if (opaqueCount == 0) {
                val isDark = fallbackNightMode == NightMode.Dark
                val fallback = if (isDark) AppThemePreset.Pleiades else AppThemePreset.CloudLine
                return ImageThemeAnalysis(
                    colorTupleString = fallback.colorTupleString,
                    nightMode = fallbackNightMode,
                    glassBaseAlpha = fallback.glassBaseAlpha,
                    glassBorderAlpha = fallback.glassBorderAlpha,
                    recommendedOverlayAlpha = if (isDark) 0.40f else 0.44f,
                )
            }

            val meanLum = (sumY / opaqueCount).toFloat()
            val topLum = if (topCount > 0) (topSumY / topCount).toFloat() else meanLum
            val darkRatio = darkCount.toFloat() / opaqueCount
            val variance = (sumY2 / opaqueCount - meanLum * meanLum).coerceAtLeast(0.0)
            val lumStdDev = sqrt(variance).toFloat()

            // 整体偏暗、顶栏区域偏暗或暗部过半时自动切深色模式，护住状态栏与顶栏可读性。
            val isDark = meanLum < 0.48f ||
                (topLum < 0.34f && meanLum < 0.60f) ||
                (darkRatio > 0.52f && meanLum < 0.56f)
            val nightMode = if (isDark) NightMode.Dark else NightMode.Light

            // 画面对比越强烈(如雪山/夜景/建筑纹理)，玻璃和遮罩相应加厚，兼顾透景与可读性。
            val busyness = ((lumStdDev - 0.12f) / 0.16f).coerceIn(0f, 1f)
            val glassBaseAlpha = if (isDark) {
                0.70f + busyness * 0.20f
            } else {
                0.74f + busyness * 0.18f
            }
            val glassBorderAlpha = if (isDark) {
                0.46f - busyness * 0.08f
            } else {
                0.42f - busyness * 0.06f
            }
            val recommendedOverlayAlpha = if (isDark) {
                0.36f + busyness * 0.14f
            } else {
                0.40f + busyness * 0.14f
            }

            val primary = pickHeroColor(
                opaqueCount = opaqueCount,
                sumR = sumR,
                sumG = sumG,
                sumB = sumB,
                binWeight = binWeight,
                binCount = binCount,
                binR = binR,
                binG = binG,
                binB = binB,
                isDark = isDark,
            )

            val colors = intArrayOf(
                primary.toArgb(),
                primary.calculateSecondaryColor(),
                primary.calculateTertiaryColor(),
                primary.calculateSurfaceColor(),
            ).joinToString("*")

            return ImageThemeAnalysis(
                colorTupleString = colors,
                nightMode = nightMode,
                glassBaseAlpha = glassBaseAlpha,
                glassBorderAlpha = glassBorderAlpha,
                recommendedOverlayAlpha = recommendedOverlayAlpha,
            )
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private fun pickHeroColor(
        opaqueCount: Int,
        sumR: Long,
        sumG: Long,
        sumB: Long,
        binWeight: FloatArray,
        binCount: IntArray,
        binR: FloatArray,
        binG: FloatArray,
        binB: FloatArray,
        isDark: Boolean,
    ): Color {
        val minPixels = (opaqueCount * 0.015f).toInt().coerceAtLeast(4)
        var bestBin = -1
        var bestScore = 0f

        for (i in 0 until HUE_BINS) {
            if (binCount[i] < minPixels || binWeight[i] <= 0f) continue
            val prev = (i + HUE_BINS - 1) % HUE_BINS
            val next = (i + 1) % HUE_BINS
            val smoothed = binWeight[i] + 0.35f * (binWeight[prev] + binWeight[next])
            if (smoothed > bestScore) {
                bestScore = smoothed
                bestBin = i
            }
        }

        val rawRgb = if (bestBin >= 0) {
            val w = binWeight[bestBin]
            val r = (binR[bestBin] / w).roundToInt().coerceIn(0, 255)
            val g = (binG[bestBin] / w).roundToInt().coerceIn(0, 255)
            val b = (binB[bestBin] / w).roundToInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        } else {
            val r = (sumR / opaqueCount).toInt().coerceIn(0, 255)
            val g = (sumG / opaqueCount).toInt().coerceIn(0, 255)
            val b = (sumB / opaqueCount).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(rawRgb, hsl)
        // 有明显色相时把饱和度与明度收束到舒适的 Material 种子区间，黑白/素色图保持低饱和中性感。
        if (hsl[1] >= 0.12f) {
            hsl[1] = hsl[1].coerceIn(0.32f, if (isDark) 0.72f else 0.68f)
            hsl[2] = hsl[2].coerceIn(
                if (isDark) 0.48f else 0.38f,
                if (isDark) 0.68f else 0.56f,
            )
        } else {
            hsl[2] = hsl[2].coerceIn(0.38f, 0.62f)
        }
        return Color(ColorUtils.HSLToColor(hsl)).copy(alpha = 1f)
    }
}
