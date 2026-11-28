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

package com.wanbaohe.markuplayers.presentation.render

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiFont
import com.wanbaohe.core.ui.theme.toColor
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.text.OutlineParams
import com.wanbaohe.core.ui.widget.text.OutlinedText
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.buildAnnotatedText
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import kotlin.reflect.KClass

/** 文字图层预览:字号 = fontSizeRatio × 画布宽,与导出侧(× 原图宽)同比例 */
object TextLayerPreviewRenderer : LayerPreviewRenderer {

    override val supportedType: KClass<out LayerType> = LayerType.Text::class

    @Composable
    override fun Content(
        layer: MarkupLayer,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        filteredBitmap: Bitmap?,
    ) {
        val type = layer.type as? LayerType.Text ?: return
        // 与导出侧(isBlank 跳过)一致:纯空白字符不渲染,避免预览/导出不一致
        if (type.text.isBlank()) return

        val density = LocalDensity.current
        val fontSizePx = type.fontSizeRatio * canvasWidthPx
        val fontSize = with(density) { fontSizePx.toDp().toSp() }

        val decorations = type.decorations
        val outlineParams = type.outline?.let {
            OutlineParams(
                color = it.color.toColor(),
                stroke = Stroke(
                    width = it.width * canvasWidthPx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
        val composeShadow = type.shadow?.let { shadow ->
            Shadow(
                color = shadow.color.toColor(),
                offset = Offset(
                    x = shadow.offsetXRatio * canvasWidthPx,
                    y = shadow.offsetYRatio * canvasWidthPx
                ),
                blurRadius = (shadow.blurRatio * canvasWidthPx).coerceAtLeast(0f)
            )
        }

        // 框宽:固定框宽态(拖过框尺寸手柄)= requiredWidth;自适应(默认)= widthIn 上限,
        // 框随文字收紧——选框始终贴合文字,放大后手柄不会飞出画布(对齐图文卡片)
        val widthModifier = if (type.widthManuallySet && type.widthRatio != null) {
            Modifier.requiredWidth(with(density) { (type.widthRatio * canvasWidthPx).toDp() })
        } else {
            Modifier.widthIn(max = with(density) { ((type.widthRatio ?: 1f) * canvasWidthPx).toDp() })
        }
        OutlinedText(
            text = type.buildAnnotatedText(),
            outlineParams = outlineParams,
            color = type.color.toColor(),
            fontSize = fontSize,
            lineHeight = fontSize * type.lineHeight,
            fontFamily = type.font.toUiFont().fontFamily,
            letterSpacing = type.letterSpacingEm.em,
            textDecoration = TextDecoration.combine(
                buildList {
                    if (LayerType.Text.Decoration.Underline in decorations) {
                        add(TextDecoration.Underline)
                    }
                    if (LayerType.Text.Decoration.LineThrough in decorations) {
                        add(TextDecoration.LineThrough)
                    }
                }
            ),
            fontWeight = if (LayerType.Text.Decoration.Bold in decorations) {
                FontWeight.Bold
            } else null,
            fontStyle = if (LayerType.Text.Decoration.Italic in decorations) {
                FontStyle.Italic
            } else null,
            textAlign = when (type.alignment) {
                LayerType.Text.TextAlignment.Left -> TextAlign.Left
                LayerType.Text.TextAlignment.Center -> TextAlign.Center
                LayerType.Text.TextAlignment.Right -> TextAlign.Right
                LayerType.Text.TextAlignment.Justify -> TextAlign.Justify
            },
            style = LocalTextStyle.current.copy(shadow = composeShadow),
            modifier = Modifier
                .then(widthModifier)
                .background(
                    color = type.backgroundColor.toColor(),
                    shape = ShapeDefaults.extraSmall
                )
                // 文字块留白:随字号缩放但收敛(过大留白会把选框/手柄顶出画布)
                .padding(
                    horizontal = with(density) { (fontSizePx / 6).toDp() },
                    vertical = with(density) { (fontSizePx / 10).toDp() }
                )
        )
    }
}
