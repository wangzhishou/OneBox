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

package com.wanbaohe.textcard.domain.model

import androidx.annotation.StringRes
import com.wanbaohe.textcard.R

/**
 * 背景层内容规格。不透明度不放在此处,由组件单独持有(作用于整个背景层)。
 */
sealed interface BackgroundSpec {

    val contentInsets: ContentInsets
        get() = (this as? Stationery)?.insets ?: ContentInsets.Default

    /** 无背景:卡片保持纯白底 */
    data object None : BackgroundSpec

    /** 纸张纹理:代码绘制(横线/方格)或纯色+边框近似(牛皮纸/信纸/彩色纸) */
    data class Paper(val kind: PaperKind) : BackgroundSpec

    /**
     * Mesh 渐变:3×3 控制点网格(归一化坐标 + ARGB 颜色),
     * 预览走 Modifier.meshGradient,导出走同一 PointData 插值的离屏渲染,两端共用本模型。
     */
    data class Gradient(
        val points: List<List<MeshPoint>>,
    ) : BackgroundSpec

    /** 运营信纸：保持完整构图，不与可拖动的相册图共用渲染分支。 */
    data class Stationery(
        val paperId: String,
        val title: String,
        val localPath: String?,
        val imageUrl: String,
        val thumbnailUrl: String = "",
        val nativeWidth: Int,
        val nativeHeight: Int,
        val updatedAt: String = "",
        val insets: ContentInsets = ContentInsets.Default,
        val defaultTextColor: Long = 0xFF1F1F1F,
        val isDark: Boolean = false,
        val longImageMode: LongImageMode = LongImageMode.PaginateOnly,
        val nineSlice: NineSliceSpec? = null,
    ) : BackgroundSpec {
        val previewModel: String get() = localPath ?: thumbnailUrl.ifBlank { imageUrl }
        val usesNineSlice: Boolean
            get() = longImageMode == LongImageMode.NineSlice && nineSlice != null
    }

    /** 相册自定义图片,居中裁剪铺满;offset 为归一化拖动偏移(X 相对画布宽、Y 相对画布高) */
    data class Image(
        val uri: String,
        val offsetX: Float = 0f,
        val offsetY: Float = 0f,
    ) : BackgroundSpec
}

/** Mesh 控制点:可序列化基础类型,不引 Compose 类型 */
data class MeshPoint(
    val offsetX: Float,
    val offsetY: Float,
    val argb: Long,
)

enum class PaperKind(@param:StringRes val labelRes: Int) {
    Lined(R.string.textcard_paper_lined),
    Grid(R.string.textcard_paper_grid),
    Kraft(R.string.textcard_paper_kraft),
    Letter(R.string.textcard_paper_letter),
    Colorful(R.string.textcard_paper_obsidian),
}

/** 判定背景是否属于暗调纸面，用于自动联动浅色墨水与 Markdown 暗底适配 */
fun BackgroundSpec.isDarkSurface(): Boolean = when (this) {
    is BackgroundSpec.Stationery -> isDark
    is BackgroundSpec.Paper -> kind == PaperKind.Colorful
    is BackgroundSpec.Gradient -> {
        val avgLuma = points.flatten().map { point ->
            val r = ((point.argb shr 16) and 0xFF) / 255f
            val g = ((point.argb shr 8) and 0xFF) / 255f
            val b = (point.argb and 0xFF) / 255f
            0.299f * r + 0.587f * g + 0.114f * b
        }.average()
        avgLuma < 0.42
    }
    else -> false
}

/** 根据背景材质推导最佳默认墨色（未手动改色时自动联动） */
fun BackgroundSpec.recommendedTextColor(): Long = when (this) {
    is BackgroundSpec.Stationery -> defaultTextColor
    is BackgroundSpec.Paper -> when (kind) {
        PaperKind.Kraft -> 0xFF2E2117
        PaperKind.Lined -> 0xFF1E2B2A
        PaperKind.Grid -> 0xFF20242A
        PaperKind.Letter -> 0xFF24211E
        PaperKind.Colorful -> 0xFFECEAE4
    }
    is BackgroundSpec.Gradient -> if (isDarkSurface()) 0xFFECEAE4 else 0xFF24201D
    else -> 0xFF22201E
}

/** 内置策展 Mesh 渐变色卡（4 款柔光浅调 + 4 款沉静暗调，渲染时均叠加微胶片颗粒防色带） */
object GradientPresets {

    private val lattice = listOf(0f, 0.5f, 1f)

    /** 3×3 网格,按行填入 9 个颜色 */
    private fun of(vararg colors: Long): BackgroundSpec.Gradient {
        require(colors.size == 9)
        return BackgroundSpec.Gradient(
            points = List(3) { row ->
                List(3) { col ->
                    MeshPoint(
                        offsetX = lattice[col],
                        offsetY = lattice[row],
                        argb = colors[row * 3 + col]
                    )
                }
            }
        )
    }

    val all: List<BackgroundSpec.Gradient> = listOf(
        // 0. 雾霭云紫（低饱和高级灰紫）
        of(
            0xFFECEEF6, 0xFFE9E9F4, 0xFFEEE8F2,
            0xFFE7ECF5, 0xFFEDEAF3, 0xFFF2EBF1,
            0xFFECEFF4, 0xFFF0ECF3, 0xFFF4EFEF
        ),
        // 1. 胶片暖雾（温润杏桃与羊皮纸）
        of(
            0xFFF8F1E7, 0xFFF6EBE0, 0xFFF4E4D8,
            0xFFF7EFE4, 0xFFF4E6D9, 0xFFF2DEC9,
            0xFFF5ECE2, 0xFFF2E2D4, 0xFFEFD9C6
        ),
        // 2. 青瓷晨雾（宋代青灰与雾白）
        of(
            0xFFE9F0EC, 0xFFE6EEEB, 0xFFE5ECEE,
            0xFFE4EDE9, 0xFFEAF0EE, 0xFFE4EBEE,
            0xFFEBF1EE, 0xFFE6ECEB, 0xFFE2E9EC
        ),
        // 3. 奶油暖沙（象牙白与燕麦拿铁）
        of(
            0xFFFAF6EE, 0xFFF6EFE4, 0xFFF1E8DA,
            0xFFF8F2E8, 0xFFF3EADC, 0xFFEDE2D2,
            0xFFF5EEE3, 0xFFEFE6D8, 0xFFE9DEC9
        ),
        // 4. 暗夜松林（深林青墨，深色模式绝配）
        of(
            0xFF14211E, 0xFF172724, 0xFF121D1C,
            0xFF162522, 0xFF1B2E29, 0xFF152220,
            0xFF101918, 0xFF14211F, 0xFF111B19
        ),
        // 5. 曜石暮蓝（深海午夜灰蓝）
        of(
            0xFF161B26, 0xFF1B2332, 0xFF171E2B,
            0xFF1A2230, 0xFF212B3D, 0xFF1A2130,
            0xFF131822, 0xFF18202D, 0xFF141924
        ),
        // 6. 暮色焦糖（深棕红胶片暗调）
        of(
            0xFF241B19, 0xFF2D211D, 0xFF251A17,
            0xFF291E1B, 0xFF342520, 0xFF2B1E1A,
            0xFF1E1614, 0xFF261C19, 0xFF211715
        ),
        // 7. 极夜黑胶（温润暖炭黑）
        of(
            0xFF18181A, 0xFF1E1E21, 0xFF171719,
            0xFF1C1C1F, 0xFF232327, 0xFF1B1B1E,
            0xFF151517, 0xFF1A1A1D, 0xFF141416
        ),
    )

    val labelResList: List<Int> = listOf(
        R.string.textcard_gradient_mist_lavender,
        R.string.textcard_gradient_warm_film,
        R.string.textcard_gradient_celadon_mist,
        R.string.textcard_gradient_oat_sand,
        R.string.textcard_gradient_nocturne_pine,
        R.string.textcard_gradient_midnight_slate,
        R.string.textcard_gradient_dusk_espresso,
        R.string.textcard_gradient_obsidian_vinyl,
    )

    val default: BackgroundSpec.Gradient = all[1]
}
