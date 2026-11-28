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

package com.wanbaohe.markuplayers.presentation.home

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.domain.model.LayerTransform
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.domain.model.MarkupLayer
import com.wanbaohe.markuplayers.domain.model.ShapeKind
import com.wanbaohe.markuplayers.domain.model.ShapeSpec
import com.wanbaohe.markuplayers.presentation.components.SheetHeader

/**
 * 精选内置场景模板：实例化为标准可编辑 [MarkupLayer] 列表，所有元素均可二次编辑、移动、换色与撤销。
 */
data class StudioTemplate(
    val id: String,
    @StringRes val titleRes: Int,
    val ratioLabel: String,
    val width: Int,
    val height: Int,
    val backgroundColor: Int,
    val accentColor: Int,
    val previewTitleColor: Int,
    val buildLayers: (resolveString: (Int) -> String) -> List<MarkupLayer>,
)

object StudioTemplates {

    val all: List<StudioTemplate> = listOf(
        StudioTemplate(
            id = "xhs_cover",
            titleRes = R.string.markup_template_xhs_cover,
            ratioLabel = "3:4",
            width = 1080,
            height = 1440,
            backgroundColor = 0xFFFFF8F0.toInt(),
            accentColor = 0xFFFF2442.toInt(),
            previewTitleColor = 0xFF1F1F1F.toInt(),
            buildLayers = { str ->
                listOf(
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_tag),
                        type = LayerType.Shape(
                            ShapeSpec(
                                kind = ShapeKind.Rectangle,
                                color = 0xFFFF2442.toInt(),
                                filled = true,
                                widthRatio = 0.34f,
                                heightRatio = 0.055f,
                                cornerRadiusRatio = 0.5f,
                                strokeWidthRatio = 0.004f,
                            )
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.16f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_tag_text),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_xhs_tag),
                            color = 0xFFFFFFFF.toInt(),
                            fontSizeRatio = 0.042f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Center,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.16f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_headline),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_xhs_headline),
                            color = 0xFF1F1F1F.toInt(),
                            fontSizeRatio = 0.095f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Center,
                            lineHeight = 1.25f,
                            widthRatio = 0.86f,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.44f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_subtitle),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_xhs_subtitle),
                            color = 0xFF666666.toInt(),
                            fontSizeRatio = 0.042f,
                            alignment = LayerType.Text.TextAlignment.Center,
                            widthRatio = 0.8f,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.64f)
                    ),
                )
            }
        ),
        StudioTemplate(
            id = "wechat_header",
            titleRes = R.string.markup_template_wechat_header,
            ratioLabel = "2.35:1",
            width = 1800,
            height = 766,
            backgroundColor = 0xFF121A2B.toInt(),
            accentColor = 0xFF38BDF8.toInt(),
            previewTitleColor = 0xFFFFFFFF.toInt(),
            buildLayers = { str ->
                listOf(
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_accent_bar),
                        type = LayerType.Shape(
                            ShapeSpec(
                                kind = ShapeKind.Rectangle,
                                color = 0xFF38BDF8.toInt(),
                                filled = true,
                                widthRatio = 0.014f,
                                heightRatio = 0.48f,
                                cornerRadiusRatio = 0.5f,
                                strokeWidthRatio = 0.004f,
                            )
                        ),
                        transform = LayerTransform(centerX = 0.11f, centerY = 0.5f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_title),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_wechat_title),
                            color = 0xFFFFFFFF.toInt(),
                            fontSizeRatio = 0.068f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Left,
                            shadow = LayerType.Text.TextShadow(),
                            widthRatio = 0.76f,
                        ),
                        transform = LayerTransform(centerX = 0.52f, centerY = 0.41f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_subtitle),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_wechat_subtitle),
                            color = 0xFF94A3B8.toInt(),
                            fontSizeRatio = 0.034f,
                            alignment = LayerType.Text.TextAlignment.Left,
                            widthRatio = 0.74f,
                        ),
                        transform = LayerTransform(centerX = 0.51f, centerY = 0.64f)
                    ),
                )
            }
        ),
        StudioTemplate(
            id = "daily_quote",
            titleRes = R.string.markup_template_daily_quote,
            ratioLabel = "1:1",
            width = 1080,
            height = 1080,
            backgroundColor = 0xFFF4F1EA.toInt(),
            accentColor = 0xFF8C7A6B.toInt(),
            previewTitleColor = 0xFF2B2623.toInt(),
            buildLayers = { str ->
                listOf(
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_frame),
                        type = LayerType.Shape(
                            ShapeSpec(
                                kind = ShapeKind.Rectangle,
                                color = 0xFFD6CEC2.toInt(),
                                filled = false,
                                widthRatio = 0.86f,
                                heightRatio = 0.86f,
                                cornerRadiusRatio = 0.04f,
                                strokeWidthRatio = 0.004f,
                            )
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.5f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_quote),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_quote_body),
                            color = 0xFF2B2623.toInt(),
                            fontSizeRatio = 0.068f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Center,
                            lineHeight = 1.45f,
                            widthRatio = 0.72f,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.46f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_signature),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_quote_signature),
                            color = 0xFF8C7A6B.toInt(),
                            fontSizeRatio = 0.034f,
                            alignment = LayerType.Text.TextAlignment.Center,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.76f)
                    ),
                )
            }
        ),
        StudioTemplate(
            id = "tech_banner",
            titleRes = R.string.markup_template_tech_banner,
            ratioLabel = "16:9",
            width = 1920,
            height = 1080,
            backgroundColor = 0xFF0B0F19.toInt(),
            accentColor = 0xFF6366F1.toInt(),
            previewTitleColor = 0xFFFFFFFF.toInt(),
            buildLayers = { str ->
                listOf(
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_badge),
                        type = LayerType.Shape(
                            ShapeSpec(
                                kind = ShapeKind.Rectangle,
                                color = 0xFF6366F1.toInt(),
                                filled = true,
                                widthRatio = 0.18f,
                                heightRatio = 0.07f,
                                cornerRadiusRatio = 0.5f,
                                strokeWidthRatio = 0.004f,
                            )
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.28f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_badge_text),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_tech_badge),
                            color = 0xFFFFFFFF.toInt(),
                            fontSizeRatio = 0.022f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            letterSpacingEm = 0.08f,
                            alignment = LayerType.Text.TextAlignment.Center,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.28f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_main_title),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_tech_title),
                            color = 0xFFFFFFFF.toInt(),
                            fontSizeRatio = 0.075f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Center,
                            shadow = LayerType.Text.TextShadow(color = 0xCC000000.toInt()),
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.50f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_tagline),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_tech_tagline),
                            color = 0xFF94A3B8.toInt(),
                            fontSizeRatio = 0.032f,
                            letterSpacingEm = 0.1f,
                            alignment = LayerType.Text.TextAlignment.Center,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.67f)
                    ),
                )
            }
        ),
        StudioTemplate(
            id = "story_poster",
            titleRes = R.string.markup_template_story_poster,
            ratioLabel = "9:16",
            width = 1080,
            height = 1920,
            backgroundColor = 0xFF1E293B.toInt(),
            accentColor = 0xFFF59E0B.toInt(),
            previewTitleColor = 0xFFFFFFFF.toInt(),
            buildLayers = { str ->
                listOf(
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_top_label),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_story_label),
                            color = 0xFFF59E0B.toInt(),
                            fontSizeRatio = 0.036f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            letterSpacingEm = 0.12f,
                            alignment = LayerType.Text.TextAlignment.Center,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.18f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_headline),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_story_headline),
                            color = 0xFFFFFFFF.toInt(),
                            fontSizeRatio = 0.105f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Center,
                            lineHeight = 1.25f,
                            shadow = LayerType.Text.TextShadow(),
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.48f)
                    ),
                )
            }
        ),
        StudioTemplate(
            id = "promo_card",
            titleRes = R.string.markup_template_promo_card,
            ratioLabel = "1:1",
            width = 1080,
            height = 1080,
            backgroundColor = 0xFFFFFFFF.toInt(),
            accentColor = 0xFFE11D48.toInt(),
            previewTitleColor = 0xFF111827.toInt(),
            buildLayers = { str ->
                listOf(
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_promo_ribbon),
                        type = LayerType.Shape(
                            ShapeSpec(
                                kind = ShapeKind.Rectangle,
                                color = 0xFFE11D48.toInt(),
                                filled = true,
                                widthRatio = 0.88f,
                                heightRatio = 0.16f,
                                cornerRadiusRatio = 0.18f,
                                strokeWidthRatio = 0.004f,
                            )
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.84f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_promo_text),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_promo_cta),
                            color = 0xFFFFFFFF.toInt(),
                            fontSizeRatio = 0.068f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Center,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.84f)
                    ),
                    MarkupLayer(
                        name = str(R.string.markup_tpl_layer_product_title),
                        type = LayerType.Text(
                            text = str(R.string.markup_tpl_promo_title),
                            color = 0xFF111827.toInt(),
                            fontSizeRatio = 0.075f,
                            decorations = setOf(LayerType.Text.Decoration.Bold),
                            alignment = LayerType.Text.TextAlignment.Center,
                        ),
                        transform = LayerTransform(centerX = 0.5f, centerY = 0.16f)
                    ),
                )
            }
        ),
    )
}

@Composable
fun TemplateGallerySheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSelectTemplate: (StudioTemplate) -> Unit,
    onOpenBlankCanvas: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        dragHandle = {},
        onDismiss = { onDismiss() },
        sheetContent = {
            SheetHeader(
                title = stringResource(R.string.markup_templates_title),
                onClose = onDismiss
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.markup_templates_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenBlankCanvas()
                        }
                    ) {
                        Text(stringResource(R.string.markup_entry_blank_canvas))
                    }
                }
                StudioTemplates.all.chunked(2).forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { template ->
                            TemplateCard(
                                template = template,
                                onClick = {
                                    onDismiss()
                                    onSelectTemplate(template)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    )
}

@Composable
internal fun TemplateCard(
    template: StudioTemplate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(ShapeDefaults.default)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .clip(ShapeDefaults.small)
                .background(Color(template.backgroundColor))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    shape = ShapeDefaults.small
                )
                .padding(10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 8.dp)
                        .clip(ShapeDefaults.circle)
                        .background(Color(template.accentColor))
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(template.titleRes),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(template.previewTitleColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(template.titleRes),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${template.ratioLabel} · ${template.width}×${template.height}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
