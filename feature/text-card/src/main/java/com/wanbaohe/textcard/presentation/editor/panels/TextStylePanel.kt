@file:OptIn(ExperimentalFoundationApi::class)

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

package com.wanbaohe.textcard.presentation.editor.panels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.net.toUri
import com.shifenmiao.common.components.text.MAX_SELECTION_SIZE_SCALE
import com.shifenmiao.common.components.text.MIN_SELECTION_SIZE_SCALE
import com.shifenmiao.common.components.text.applySelectionStyle
import com.shifenmiao.common.components.text.clearSelectionStyles
import com.shifenmiao.common.components.text.fullRangeColor
import com.shifenmiao.common.components.text.withoutFullRangeColor
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.wanbaohe.core.settings.di.FontCatalogEntryPoint
import com.wanbaohe.core.settings.domain.model.displayName
import com.t8rin.imagetoolbox.core.settings.domain.model.DomainFontFamily
import com.t8rin.imagetoolbox.core.settings.domain.model.FontType
import com.t8rin.imagetoolbox.core.settings.presentation.model.asUi
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiFont
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.controls.selection.PickFontFamilySheet
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.CardTextAlignment
import com.wanbaohe.textcard.domain.model.EditorialInkPalettes
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.effectiveColorAt
import com.wanbaohe.textcard.domain.model.effectiveSizeScaleAt
import com.wanbaohe.textcard.domain.model.isRangeEffectivelyBold
import com.wanbaohe.textcard.domain.model.isRangeEffectivelyItalic
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.t8rin.imagetoolbox.core.resources.R as CoreR

/**
 * 非模态图文卡片文字样式面板（复用 [EditorPagedPanel]，对齐图片创作）：
 * 分为「样式（字体+颜色+B/I/U/S） / 排版（对齐+共用滑杆切换字号/行距/字距/不透明度） / 特效（文字背景/描边）」三页，
 * 固定低高度、无暗色蒙层，调参期间上方卡片实时可见。
 */
@Composable
fun TextStylePanel(
    component: TextCardComponent,
    editingState: TextFieldState? = null,
    editingBlock: TextBlock? = null,
    onEditingSync: () -> Unit = {},
    onWholeBlockStyleApplied: () -> Unit = {},
) {
    val selectionCtx = editingState?.let { state ->
        editingBlock?.let { blk ->
            state.selection.takeUnless { it.collapsed }?.let { Triple(state, blk, it) }
        }
    }
    val block = component.selectedTextBlock() ?: component.document.body
    val blockId = block.id

    val styleLabel = stringResource(R.string.textcard_tab_style)
    val layoutLabel = stringResource(R.string.textcard_tab_typography)
    val effectsLabel = stringResource(R.string.textcard_tab_effects)
    val tabs = remember(styleLabel, layoutLabel, effectsLabel) {
        listOf(
            EditorPanelTab(id = "style", label = styleLabel),
            EditorPanelTab(id = "typography", label = layoutLabel),
            EditorPanelTab(id = "effects", label = effectsLabel),
        )
    }

    EditorPagedPanel(
        tabs = tabs,
        pageHeight = 156.dp,
        userScrollEnabled = false,
        trailingHeaderContent = if (selectionCtx != null) {
            {
                Text(
                    text = stringResource(R.string.textcard_clear_selection_style),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(ShapeDefaults.small)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .clickable { selectionCtx.first.clearSelectionStyles(onEditingSync) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        } else null,
    ) { page ->
        TextStyleTabBody(
            page = page,
            component = component,
            editingState = editingState,
            editingBlock = editingBlock,
            onEditingSync = onEditingSync,
            onWholeBlockStyleApplied = onWholeBlockStyleApplied,
        )
    }
}

/**
 * 扁平单层子页内容入口（供主编辑器与「内容」Tab 并列挂载，彻底消灭双层套娃 Tab）：
 * page = 0 样式（快选字体 + 策展墨水色盘 + B/I/U/S）
 * page = 1 排版（对齐 + 字号/行距/字距/不透明度）
 * page = 2 特效（文字背景/描边）
 */
@Composable
internal fun TextStyleTabBody(
    page: Int,
    component: TextCardComponent,
    editingState: TextFieldState? = null,
    editingBlock: TextBlock? = null,
    onEditingSync: () -> Unit = {},
    onWholeBlockStyleApplied: () -> Unit = {},
) {
    val selectionCtx = editingState?.let { state ->
        editingBlock?.let { blk ->
            state.selection.takeUnless { it.collapsed }?.let { Triple(state, blk, it) }
        }
    }
    val block = component.selectedTextBlock() ?: component.document.body
    val blockId = block.id
    when (page) {
        0 -> StyleTabPage(
            component = component,
            block = block,
            blockId = blockId,
            selectionCtx = selectionCtx,
            onEditingSync = onEditingSync,
            onWholeBlockStyleApplied = onWholeBlockStyleApplied,
        )
        1 -> LayoutTabPage(
            component = component,
            block = block,
            blockId = blockId,
            selectionCtx = selectionCtx,
            onEditingSync = onEditingSync,
        )
        else -> EffectsTabPage(
            component = component,
            block = block,
            blockId = blockId,
            enabled = selectionCtx == null,
        )
    }
}

@Composable
private fun StyleTabPage(
    component: TextCardComponent,
    block: TextBlock,
    blockId: String,
    selectionCtx: Triple<TextFieldState, TextBlock, androidx.compose.ui.text.TextRange>?,
    onEditingSync: () -> Unit,
    onWholeBlockStyleApplied: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        PanelDisabledWrapper(enabled = selectionCtx == null) {
            FontPickerRow(
                component = component,
                block = block,
                compact = true,
            )
        }
        val curatedInks = remember(component.background) {
            EditorialInkPalettes.forBackground(component.background).map(::Color)
        }
        ColorSelectionRow(
            value = selectionCtx?.let { (_, blk, sel) ->
                Color(blk.effectiveColorAt(sel.min, sel.max))
            } ?: Color(
                block.styleSpans.fullRangeColor(block.content.length)?.toInt()
                    ?: block.color.toInt()
            ),
            defaultColors = curatedInks,
            onValueChange = { color ->
                val ctx = selectionCtx
                if (ctx != null) {
                    ctx.first.applySelectionStyle(
                        style = SpanStyle(color = color),
                        onChanged = onEditingSync,
                    )
                } else {
                    component.updateTextBlock(blockId) {
                        it.copy(
                            color = color.toArgb().toLong() and 0xFFFF_FFFFL,
                            styleSpans = it.styleSpans.withoutFullRangeColor(it.content.length),
                        )
                    }
                    onWholeBlockStyleApplied()
                }
            },
            allowAlpha = false,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val selBold = selectionCtx?.let { (_, blk, sel) ->
                blk.isRangeEffectivelyBold(sel.min, sel.max)
            }
            val selItalic = selectionCtx?.let { (_, blk, sel) ->
                blk.isRangeEffectivelyItalic(sel.min, sel.max)
            }
            StyleChip(
                glyph = "B",
                labelRes = R.string.textcard_bold,
                selected = selBold ?: block.isBold,
                onClick = {
                    val ctx = selectionCtx
                    if (ctx != null) {
                        val (_, blk, sel) = ctx
                        ctx.first.applySelectionStyle(
                            style = SpanStyle(
                                fontWeight = if (blk.isRangeEffectivelyBold(sel.min, sel.max)) {
                                    FontWeight.Normal
                                } else FontWeight.Bold,
                            ),
                            onChanged = onEditingSync,
                        )
                    } else {
                        component.updateTextBlock(blockId) { it.copy(isBold = !it.isBold) }
                    }
                },
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).height(38.dp),
            )
            StyleChip(
                glyph = "I",
                labelRes = R.string.textcard_italic,
                selected = selItalic ?: block.isItalic,
                onClick = {
                    val ctx = selectionCtx
                    if (ctx != null) {
                        val (_, blk, sel) = ctx
                        ctx.first.applySelectionStyle(
                            style = SpanStyle(
                                fontStyle = if (blk.isRangeEffectivelyItalic(sel.min, sel.max)) {
                                    FontStyle.Normal
                                } else FontStyle.Italic,
                            ),
                            onChanged = onEditingSync,
                        )
                    } else {
                        component.updateTextBlock(blockId) { it.copy(isItalic = !it.isItalic) }
                    }
                },
                fontStyle = FontStyle.Italic,
                modifier = Modifier.weight(1f).height(38.dp),
            )
            PanelDisabledWrapper(
                enabled = selectionCtx == null,
                modifier = Modifier.weight(1f),
            ) {
                StyleChip(
                    glyph = "U",
                    labelRes = R.string.textcard_underline,
                    selected = block.isUnderline,
                    onClick = {
                        component.updateTextBlock(blockId) { it.copy(isUnderline = !it.isUnderline) }
                    },
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                )
            }
            PanelDisabledWrapper(
                enabled = selectionCtx == null,
                modifier = Modifier.weight(1f),
            ) {
                StyleChip(
                    glyph = "S",
                    labelRes = R.string.textcard_strikethrough,
                    selected = block.isStrikethrough,
                    onClick = {
                        component.updateTextBlock(blockId) {
                            it.copy(isStrikethrough = !it.isStrikethrough)
                        }
                    },
                    textDecoration = TextDecoration.LineThrough,
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                )
            }
        }
    }
}

@Composable
private fun LayoutTabPage(
    component: TextCardComponent,
    block: TextBlock,
    blockId: String,
    selectionCtx: Triple<TextFieldState, TextBlock, androidx.compose.ui.text.TextRange>?,
    onEditingSync: () -> Unit,
) {
    var metricIndex by rememberSaveable { mutableIntStateOf(0) }
    val activeMetric = if (selectionCtx != null && (metricIndex == 1 || metricIndex == 2)) {
        0
    } else {
        metricIndex
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        PanelDisabledWrapper(enabled = selectionCtx == null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(ShapeDefaults.default)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(3.dp),
            ) {
                CardTextAlignment.entries.forEach { alignment ->
                    val selected = alignment == block.alignment
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clip(ShapeDefaults.small)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else Color.Transparent
                            )
                            .clickable {
                                component.updateTextBlock(blockId) { it.copy(alignment = alignment) }
                            },
                    ) {
                        AlignmentGlyph(
                            alignment = alignment,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            TextCardOptionPill(
                label = stringResource(R.string.textcard_text_size),
                selected = activeMetric == 0,
                onClick = { metricIndex = 0 },
            )
            TextCardOptionPill(
                label = stringResource(R.string.textcard_line_spacing),
                selected = activeMetric == 1,
                enabled = selectionCtx == null,
                onClick = { metricIndex = 1 },
            )
            TextCardOptionPill(
                label = stringResource(R.string.textcard_letter_spacing),
                selected = activeMetric == 2,
                enabled = selectionCtx == null,
                onClick = { metricIndex = 2 },
            )
            TextCardOptionPill(
                label = stringResource(R.string.textcard_opacity),
                selected = activeMetric == 3,
                onClick = { metricIndex = 3 },
            )
        }

        when (activeMetric) {
            0 -> CompactMetricSlider(
                value = selectionCtx?.let { (_, blk, sel) ->
                    blk.effectiveSizeScaleAt(sel.min, sel.max)
                } ?: block.sizeScale,
                valueRange = if (selectionCtx != null) {
                    MIN_SELECTION_SIZE_SCALE..MAX_SELECTION_SIZE_SCALE
                } else 0.5f..4f,
                valueText = selectionCtx?.let { (_, blk, sel) ->
                    "${(blk.effectiveSizeScaleAt(sel.min, sel.max) * 100).roundToInt()}%"
                } ?: "${(block.baseSizeRatio * component.document.canvas.width * block.sizeScale).roundToInt()}px",
                onValueChange = { value ->
                    component.beginContinuousEdit()
                    val ctx = selectionCtx
                    if (ctx != null) {
                        ctx.first.applySelectionStyle(
                            style = SpanStyle(fontSize = value.em),
                            onChanged = onEditingSync,
                        )
                    } else {
                        component.updateTextBlock(blockId) { it.copy(sizeScale = value) }
                    }
                },
                onValueChangeFinished = component::endContinuousEdit,
            )

            1 -> CompactMetricSlider(
                value = block.lineSpacingMultiplier,
                valueRange = 1f..3f,
                valueText = formatDecimal((block.lineSpacingMultiplier * 10).roundToInt() / 10f),
                onValueChange = { value ->
                    component.beginContinuousEdit()
                    component.updateTextBlock(blockId) { it.copy(lineSpacingMultiplier = value) }
                },
                onValueChangeFinished = component::endContinuousEdit,
            )

            2 -> CompactMetricSlider(
                value = block.letterSpacingEm,
                valueRange = 0f..1f,
                valueText = formatDecimal((block.letterSpacingEm * 100).roundToInt() / 100f),
                onValueChange = { value ->
                    component.beginContinuousEdit()
                    component.updateTextBlock(blockId) { it.copy(letterSpacingEm = value) }
                },
                onValueChangeFinished = component::endContinuousEdit,
            )

            else -> CompactMetricSlider(
                value = block.alpha,
                valueRange = 0f..1f,
                valueText = "${(block.alpha * 100).roundToInt()}%",
                onValueChange = { value ->
                    component.beginContinuousEdit()
                    component.updateTextBlock(blockId) { it.copy(alpha = value) }
                },
                onValueChangeFinished = component::endContinuousEdit,
            )
        }
    }
}

@Composable
private fun EffectsTabPage(
    component: TextCardComponent,
    block: TextBlock,
    blockId: String,
    enabled: Boolean,
) {
    var effectIndex by rememberSaveable { mutableIntStateOf(0) }
    PanelDisabledWrapper(enabled = enabled) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextCardOptionPill(
                    label = stringResource(R.string.textcard_text_background),
                    selected = effectIndex == 0,
                    onClick = { effectIndex = 0 },
                )
                TextCardOptionPill(
                    label = stringResource(R.string.textcard_text_outline),
                    selected = effectIndex == 1,
                    onClick = { effectIndex = 1 },
                )
                Spacer(Modifier.weight(1f))
                if (effectIndex == 0) {
                    GlassSwitch(
                        checked = block.backgroundColor != 0L,
                        onCheckedChange = { checked ->
                            component.updateTextBlock(blockId) {
                                it.copy(backgroundColor = if (checked) 0x66000000 else 0)
                            }
                        },
                    )
                } else {
                    GlassSwitch(
                        checked = block.outlineWidthRatio > 0f,
                        onCheckedChange = { checked ->
                            component.updateTextBlock(blockId) {
                                it.copy(outlineWidthRatio = if (checked) 0.004f else 0f)
                            }
                        },
                    )
                }
            }

            if (effectIndex == 0 && block.backgroundColor != 0L) {
                ColorSelectionRow(
                    value = Color(block.backgroundColor),
                    onValueChange = { color ->
                        component.updateTextBlock(blockId) {
                            it.copy(backgroundColor = color.toArgb().toLong() and 0xFFFF_FFFFL)
                        }
                    },
                    allowAlpha = true,
                )
            } else if (effectIndex == 1 && block.outlineWidthRatio > 0f) {
                ColorSelectionRow(
                    value = Color(block.outlineColor),
                    onValueChange = { color ->
                        component.updateTextBlock(blockId) {
                            it.copy(outlineColor = color.toArgb().toLong() and 0xFFFF_FFFFL)
                        }
                    },
                    allowAlpha = false,
                )
                CompactMetricSlider(
                    value = block.outlineWidthRatio,
                    valueRange = 0.001f..0.02f,
                    valueText = "${formatDecimal((block.outlineWidthRatio * 1000).roundToInt() / 10f)}%",
                    onValueChange = { value ->
                        component.beginContinuousEdit()
                        component.updateTextBlock(blockId) { it.copy(outlineWidthRatio = value) }
                    },
                    onValueChangeFinished = component::endContinuousEdit,
                )
            }
        }
    }
}

@Composable
private fun AlignmentGlyph(alignment: CardTextAlignment, color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        for (index in 0 until 4) {
            val fraction = when (alignment) {
                CardTextAlignment.Left, CardTextAlignment.Right -> when (index) {
                    0 -> 1f
                    1 -> 0.72f
                    2 -> 0.9f
                    else -> 0.56f
                }
                CardTextAlignment.Center -> when (index) {
                    0 -> 0.9f
                    1 -> 0.64f
                    2 -> 1f
                    else -> 0.72f
                }
                CardTextAlignment.Justify -> 1f
            }
            val lineWidth = size.width * fraction
            val x = when (alignment) {
                CardTextAlignment.Center -> (size.width - lineWidth) / 2f
                CardTextAlignment.Right -> size.width - lineWidth
                else -> 0f
            }
            val y = size.height * (index + 1) / 5f
            drawLine(
                color = color,
                start = androidx.compose.ui.geometry.Offset(x, y),
                end = androidx.compose.ui.geometry.Offset(x + lineWidth, y),
                strokeWidth = 1.5.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun TextCardOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    onCollapse: (() -> Unit)? = null,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(ShapeDefaults.small)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .clickable(enabled = enabled) {
                if (selected && onCollapse != null) onCollapse() else onClick()
            }
            .padding(horizontal = 14.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
        if (selected && onCollapse != null) {
            Icon(
                imageVector = Icons.Outlined.LineExpandMore,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            )
        }
    }
}

@Composable
private fun CompactMetricSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp),
    ) {
        EnhancedSlider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 44.dp),
        )
    }
}

/**
 * 「字体」紧凑行:标签 + 当前块字体名(该字体渲染即预览)+ 下拉箭头;
 * 点击打开全局共享的 [PickFontFamilySheet](默认/可下载/已导入)。
 */
@Composable
internal fun FontPickerRow(
    component: TextCardComponent,
    block: TextBlock,
    onFontSelected: ((FontType?) -> Unit)? = null,
    compact: Boolean = false,
) {
    var showFontSheet by remember { mutableStateOf(false) }
    val settingsManager = LocalSettingsManager.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val fontCatalog = remember {
        runCatching {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                FontCatalogEntryPoint::class.java
            ).fontCatalog
        }.getOrNull()
    }
    val blockFontName = when (val font = block.font) {
        null -> stringResource(CoreR.string.system)
        is FontType.File -> fontCatalog?.fontForFile(font.path)
            ?.displayName()
            ?: font.asUi().name
            ?: stringResource(CoreR.string.system)
        is FontType.Resource -> font.asUi().name
            ?: stringResource(CoreR.string.system)
    }

    val applyFont = onFontSelected ?: component::applyFont
    val catalogSnapshot = fontCatalog?.snapshots?.collectAsState()?.value
    val quickFonts = remember(catalogSnapshot) {
        catalogSnapshot?.fonts?.sortedBy { it.order }?.take(4).orEmpty()
    }
    var downloadingFontId by remember { mutableStateOf<String?>(null) }

    if (compact) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            // 系统默认字体芯片
            val isSystemSelected = block.font == null
            QuickFontChip(
                label = stringResource(CoreR.string.system),
                selected = isSystemSelected,
                downloading = false,
                needsDownload = false,
                onClick = { applyFont(null) },
            )
            // 来自 FontCatalog 的策展按需字体快选芯片（0 KB 安装包增量）
            quickFonts.forEach { remoteFont ->
                val downloaded = fontCatalog?.downloadedFont(remoteFont)
                val isSelected = downloaded != null && block.font == downloaded
                val isDownloading = downloadingFontId == remoteFont.id
                QuickFontChip(
                    label = remoteFont.displayName(),
                    selected = isSelected,
                    downloading = isDownloading,
                    needsDownload = downloaded == null,
                    onClick = {
                        if (downloaded != null) {
                            applyFont(downloaded)
                        } else if (downloadingFontId == null && fontCatalog != null) {
                            downloadingFontId = remoteFont.id
                            scope.launch {
                                fontCatalog.download(remoteFont, onProgress = {})
                                    .onSuccess { fontFile -> applyFont(fontFile) }
                                    .onFailure(AppToastHost::showFailureToast)
                                downloadingFontId = null
                            }
                        }
                    },
                )
            }
            // 当前选中字体若不在前 4 枚里，仍清晰显示其名称；点此芯片拉起完整字体库
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .height(34.dp)
                    .clip(ShapeDefaults.small)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { showFontSheet = true }
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    text = if (block.font != null && quickFonts.none { fontCatalog?.downloadedFont(it) == block.font }) {
                        blockFontName
                    } else {
                        stringResource(R.string.textcard_more_fonts)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Outlined.LineExpandMore,
                    contentDescription = stringResource(CoreR.string.font),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                )
            }
        }
    } else {
        PanelSettingRow(label = stringResource(CoreR.string.font)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(ShapeDefaults.default)
                    .clickable { showFontSheet = true }
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = blockFontName,
                    fontFamily = block.font.toUiFont().fontFamily,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Outlined.LineExpandMore,
                    contentDescription = stringResource(CoreR.string.font),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                )
            }
        }
    }

    val exportFontsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            uri ?: return@rememberLauncherForActivityResult
            scope.launch {
                runCatching {
                    val cache = settingsManager.createCustomFontsExport() ?: return@runCatching
                    context.contentResolver.openInputStream(cache.toUri())?.use { input ->
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            input.copyTo(output)
                        }
                    }
                }.onFailure { it.makeLog("TextCardExportFonts") }
            }
        }
    )

    PickFontFamilySheet(
        visible = showFontSheet,
        onDismiss = { showFontSheet = false },
        onFontSelected = { font ->
            applyFont(font.type)
            showFontSheet = false
        },
        onAddFont = { uri ->
            scope.launch {
                val imported = settingsManager.importCustomFont(uri.toString())
                if (imported != null) {
                    applyFont(FontType.File(imported.filePath))
                    AppToastHost.showConfetti()
                } else {
                    AppToastHost.showToast(
                        message = context.getString(CoreR.string.wrong_font),
                        icon = Icons.Outlined.LineText
                    )
                }
            }
        },
        onRemoveFont = { font ->
            scope.launch {
                settingsManager.removeCustomFont(font.asDomain() as DomainFontFamily.Custom)
            }
        },
        onExportFonts = {
            runCatching {
                val timeStamp = SimpleDateFormat(
                    "yyyy-MM-dd_HH-mm-ss",
                    Locale.getDefault()
                ).format(Date())
                exportFontsLauncher.launch("FONTS_EXPORT_$timeStamp.zip")
            }.onFailure {
                AppToastHost.showActivateFilesToast()
            }
        }
    )
}

@Composable
private fun QuickFontChip(
    label: String,
    selected: Boolean,
    downloading: Boolean,
    needsDownload: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .height(34.dp)
            .clip(ShapeDefaults.small)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .clickable(enabled = !downloading, onClick = onClick)
            .padding(horizontal = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
        )
        if (downloading) {
            EnhancedLoadingIndicator(modifier = Modifier.size(12.dp))
        } else if (needsDownload) {
            Icon(
                imageVector = Icons.Outlined.LineCloudDownload,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.size(13.dp),
            )
        }
    }
}
