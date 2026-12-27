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

package com.wanbaohe.markuplayers.presentation.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.shifenmiao.common.components.text.fullRangeColor
import com.shifenmiao.common.components.text.withoutFullRangeColor
import com.t8rin.imagetoolbox.core.domain.model.Outline
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.settings.domain.model.DomainFontFamily
import com.t8rin.imagetoolbox.core.settings.domain.model.FontType
import com.t8rin.imagetoolbox.core.settings.presentation.model.toUiFont
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.theme.ProvideTypography
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.controls.selection.PickFontFamilySheet
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.domain.model.LayerType
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 非模态文字样式面板（挂载于 GlassEditorBottomChrome，无暗色蒙层）：
 * 采用可复用的 [EditorPagedPanel]（子 Tab + HorizontalPager），将文字属性分为 4 页：
 * 预设 / 样式（字体+颜色）/ 排版（对齐 + 共用滑杆切换字号/行距/字距）/ 特效（背景/描边/投影）。
 * 面板固定低高度，实时调整样式时画布完全可见且可缩放拖拽。
 */
@Composable
internal fun TextStylePanel(
    component: MarkupLayersComponent,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layerId = component.editSessionLayerId
    val layer = layerId?.let { id -> component.layers.firstOrNull { it.id == id } }
    val text = layer?.type as? LayerType.Text
    if (layerId == null) {
        // 会话已正常提交或结束（例如 Crossfade 切到其他 Tab 的退场帧），直接返回，避免误触发 onCancel 清空新 Tab
        return
    }
    if (text == null) {
        // 防御:会话仍打开但目标图层被外部操作移除，兜底取消会话
        LaunchedEffect(layerId) { onCancel() }
        return
    }

    val updateText: ((LayerType.Text) -> LayerType.Text) -> Unit = { transform ->
        component.updateLayerInEditSession(layerId) { current ->
            (current.type as? LayerType.Text)
                ?.let { current.copy(type = transform(it)) }
                ?: current
        }
    }

    var showFontSheet by rememberSaveable { mutableStateOf(false) }

    val presetsLabel = stringResource(R.string.markup_text_presets)
    val styleLabel = stringResource(R.string.markup_text_tab_style)
    val layoutLabel = stringResource(R.string.markup_text_tab_layout)
    val effectsLabel = stringResource(R.string.markup_text_tab_effects)
    val tabs = remember(presetsLabel, styleLabel, layoutLabel, effectsLabel) {
        listOf(
            EditorPanelTab(id = "presets", label = presetsLabel),
            EditorPanelTab(id = "style", label = styleLabel),
            EditorPanelTab(id = "layout", label = layoutLabel),
            EditorPanelTab(id = "effects", label = effectsLabel),
        )
    }

    EditorPagedPanel(
        tabs = tabs,
        pageHeight = 144.dp,
        userScrollEnabled = false,
        modifier = modifier,
        trailingHeaderContent = if (component.editSessionInPlace) {
            {
                EnhancedIconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.markup_cancel),
                        modifier = Modifier.size(18.dp),
                    )
                }
                EnhancedIconButton(
                    onClick = onConfirm,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = stringResource(R.string.markup_confirm),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else null,
    ) { page ->
        when (page) {
            0 -> PresetsAndDecorationsPage(
                text = text,
                onTextChange = updateText,
            )

            1 -> FontAndColorPage(
                text = text,
                onTextChange = updateText,
                onPickFont = { showFontSheet = true },
            )

            2 -> LayoutPage(
                text = text,
                onTextChange = updateText,
            )

            else -> EffectsPage(
                text = text,
                onTextChange = updateText,
            )
        }
    }

    TextEditFontSheet(
        visible = showFontSheet,
        text = text,
        updateText = updateText,
        onDismiss = { showFontSheet = false },
    )
}

@Composable
private fun PresetsAndDecorationsPage(
    text: LayerType.Text,
    onTextChange: ((LayerType.Text) -> LayerType.Text) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        TextStylePresetsStrip(
            onApplyPreset = { apply -> onTextChange(apply) }
        )
        DecorationRow(
            decorations = text.decorations,
            onToggle = { decoration ->
                onTextChange {
                    it.copy(
                        decorations = if (decoration in it.decorations) {
                            it.decorations - decoration
                        } else it.decorations + decoration
                    )
                }
            },
        )
    }
}

@Composable
private fun FontAndColorPage(
    text: LayerType.Text,
    onTextChange: ((LayerType.Text) -> LayerType.Text) -> Unit,
    onPickFont: () -> Unit,
) {
    val selected = text.font.toUiFont()
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(ShapeDefaults.small)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(onClick = onPickFont)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.markup_text_font),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
            ProvideTypography(selected) {
                Text(
                    text = selected.name ?: stringResource(CoreR.string.system),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Icon(
                imageVector = Icons.Outlined.LineExpandMore,
                contentDescription = stringResource(R.string.markup_text_more_fonts),
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            )
        }
        ColorSelectionRow(
            value = Color(
                text.styleSpans.fullRangeColor(text.text.length)?.toInt()
                    ?: text.color
            ),
            onValueChange = { color ->
                onTextChange {
                    it.copy(
                        color = color.toArgb(),
                        styleSpans = it.styleSpans.withoutFullRangeColor(it.text.length)
                    )
                }
            },
            allowAlpha = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 排版页：顶部对齐分段条 + 下方「字号 / 行距 / 字距」切换胶囊共用单根滑杆，保持极低高度 */
@Composable
private fun LayoutPage(
    text: LayerType.Text,
    onTextChange: ((LayerType.Text) -> LayerType.Text) -> Unit,
) {
    var metricIndex by rememberSaveable { mutableIntStateOf(0) }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        AlignmentBar(
            alignment = text.alignment,
            onAlignmentChange = { alignment ->
                onTextChange { it.copy(alignment = alignment) }
            },
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            CompactOptionPill(
                label = stringResource(R.string.markup_text_font_size),
                selected = metricIndex == 0,
                onClick = { metricIndex = 0 },
            )
            CompactOptionPill(
                label = stringResource(R.string.markup_text_line_height),
                selected = metricIndex == 1,
                onClick = { metricIndex = 1 },
            )
            CompactOptionPill(
                label = stringResource(R.string.markup_text_letter_spacing),
                selected = metricIndex == 2,
                onClick = { metricIndex = 2 },
            )
        }
        when (metricIndex) {
            0 -> CompactSliderRow(
                value = text.fontSizeRatio,
                valueRange = 0.01f..0.3f,
                valueText = "${(text.fontSizeRatio * 100).roundToInt()}%",
                onValueChange = { value -> onTextChange { it.copy(fontSizeRatio = value) } },
            )

            1 -> CompactSliderRow(
                value = text.lineHeight,
                valueRange = 1f..2f,
                valueText = formatDecimal((text.lineHeight * 10).roundToInt() / 10f),
                onValueChange = { value -> onTextChange { it.copy(lineHeight = value) } },
            )

            else -> CompactSliderRow(
                value = text.letterSpacingEm,
                valueRange = -0.05f..0.3f,
                valueText = formatDecimal((text.letterSpacingEm * 100).roundToInt() / 100f),
                onValueChange = { value -> onTextChange { it.copy(letterSpacingEm = value) } },
            )
        }
    }
}

/** 特效页：子胶囊切换 背景 / 描边 / 投影，右侧联动开关，下方展示对应颜色与参数 */
@Composable
private fun EffectsPage(
    text: LayerType.Text,
    onTextChange: ((LayerType.Text) -> LayerType.Text) -> Unit,
) {
    var effectIndex by rememberSaveable { mutableIntStateOf(0) }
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
            CompactOptionPill(
                label = stringResource(R.string.markup_text_background),
                selected = effectIndex == 0,
                onClick = { effectIndex = 0 },
            )
            CompactOptionPill(
                label = stringResource(R.string.markup_text_outline),
                selected = effectIndex == 1,
                onClick = { effectIndex = 1 },
            )
            CompactOptionPill(
                label = stringResource(R.string.markup_text_shadow),
                selected = effectIndex == 2,
                onClick = { effectIndex = 2 },
            )
            Spacer(Modifier.weight(1f))
            when (effectIndex) {
                0 -> GlassSwitch(
                    checked = text.backgroundColor != 0,
                    onCheckedChange = { checked ->
                        onTextChange {
                            it.copy(backgroundColor = if (checked) 0x66000000.toInt() else 0)
                        }
                    },
                )

                1 -> GlassSwitch(
                    checked = text.outline != null,
                    onCheckedChange = { checked ->
                        onTextChange {
                            it.copy(
                                outline = if (checked) {
                                    Outline(color = 0xFFFFFFFF.toInt(), width = 0.004f)
                                } else null
                            )
                        }
                    },
                )

                else -> GlassSwitch(
                    checked = text.shadow != null,
                    onCheckedChange = { checked ->
                        onTextChange {
                            it.copy(shadow = if (checked) LayerType.Text.TextShadow() else null)
                        }
                    },
                )
            }
        }
        when (effectIndex) {
            0 -> if (text.backgroundColor != 0) {
                ColorSelectionRow(
                    value = Color(text.backgroundColor),
                    onValueChange = { color ->
                        onTextChange { it.copy(backgroundColor = color.toArgb()) }
                    },
                    allowAlpha = true,
                )
            }

            1 -> text.outline?.let { outline ->
                ColorSelectionRow(
                    value = Color(outline.color),
                    onValueChange = { color ->
                        onTextChange { it.copy(outline = outline.copy(color = color.toArgb())) }
                    },
                    allowAlpha = false,
                )
                CompactSliderRow(
                    value = outline.width,
                    valueRange = 0.001f..0.02f,
                    valueText = "${formatDecimal((outline.width * 1000).roundToInt() / 10f)}%",
                    onValueChange = { w ->
                        onTextChange { it.copy(outline = outline.copy(width = w)) }
                    },
                )
            }

            else -> text.shadow?.let { shadow ->
                ColorSelectionRow(
                    value = Color(shadow.color),
                    onValueChange = { color ->
                        onTextChange { it.copy(shadow = shadow.copy(color = color.toArgb())) }
                    },
                    allowAlpha = true,
                )
                CompactSliderRow(
                    value = shadow.blurRatio,
                    valueRange = 0f..0.025f,
                    valueText = "${formatDecimal((shadow.blurRatio * 1000).roundToInt() / 10f)}%",
                    onValueChange = { blur ->
                        onTextChange { it.copy(shadow = shadow.copy(blurRatio = blur)) }
                    },
                )
            }
        }
    }
}

@Composable
private fun CompactOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(36.dp)
            .clip(ShapeDefaults.small)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactSliderRow(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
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
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 42.dp),
        )
    }
}

/** 字体选择:共享 PickFontFamilySheet(core/ui),选中/导入/移除/导出经 SettingsManager 落地 */
@Composable
private fun TextEditFontSheet(
    visible: Boolean,
    text: LayerType.Text,
    updateText: ((LayerType.Text) -> LayerType.Text) -> Unit,
    onDismiss: () -> Unit,
) {
    val settingsManager = LocalSettingsManager.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val wrongFontMessage = stringResource(CoreR.string.wrong_font)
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
                }.onFailure { it.makeLog("MarkupExportFonts") }
            }
        }
    )
    PickFontFamilySheet(
        visible = visible,
        onDismiss = onDismiss,
        onFontSelected = { font ->
            updateText { it.copy(font = font.type) }
            onDismiss()
        },
        onAddFont = { uri ->
            scope.launch {
                val imported = settingsManager.importCustomFont(uri.toString())
                if (imported != null) {
                    updateText { it.copy(font = FontType.File(imported.filePath)) }
                    AppToastHost.showConfetti()
                } else {
                    AppToastHost.showToast(
                        message = wrongFontMessage,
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

/** 对齐条:左/居中/右/两端 4 分段按钮 */
@Composable
private fun AlignmentBar(
    alignment: LayerType.Text.TextAlignment,
    onAlignmentChange: (LayerType.Text.TextAlignment) -> Unit,
) {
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
        LayerType.Text.TextAlignment.entries.forEach { item ->
            val isSelected = item == alignment
            val contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else MaterialTheme.colorScheme.onSurfaceVariant
            val description = stringResource(
                when (item) {
                    LayerType.Text.TextAlignment.Left -> R.string.markup_text_align_left
                    LayerType.Text.TextAlignment.Center -> R.string.markup_text_align_center
                    LayerType.Text.TextAlignment.Right -> R.string.markup_text_align_right
                    LayerType.Text.TextAlignment.Justify -> R.string.markup_text_align_justify
                }
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(ShapeDefaults.small)
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else Color.Transparent
                    )
                    .clickable { onAlignmentChange(item) }
                    .semantics { contentDescription = description },
            ) {
                AlignmentGlyph(
                    alignment = item,
                    tint = contentColor,
                )
            }
        }
    }
}

/** 对齐示意图标:三条横线按对齐方式排布(两端对齐为三条等长) */
@Composable
private fun AlignmentGlyph(
    alignment: LayerType.Text.TextAlignment,
    tint: Color,
) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val strokeWidth = 2.dp.toPx()
        val widthFractions = when (alignment) {
            LayerType.Text.TextAlignment.Justify -> listOf(1f, 1f, 1f)
            else -> listOf(1f, 0.7f, 0.85f)
        }
        val yFractions = listOf(0.2f, 0.5f, 0.8f)
        widthFractions.forEachIndexed { index, widthFraction ->
            val lineWidth = size.width * widthFraction
            val startX = when (alignment) {
                LayerType.Text.TextAlignment.Left,
                LayerType.Text.TextAlignment.Justify -> 0f
                LayerType.Text.TextAlignment.Center -> (size.width - lineWidth) / 2f
                LayerType.Text.TextAlignment.Right -> size.width - lineWidth
            }
            val y = size.height * yFractions[index]
            drawLine(
                color = tint,
                start = Offset(startX, y),
                end = Offset(startX + lineWidth, y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 样式按钮行:B 加粗 / I 斜体 / U 下划线 / S 删除线(扁平无描边) */
@Composable
private fun DecorationRow(
    decorations: Set<LayerType.Text.Decoration>,
    onToggle: (LayerType.Text.Decoration) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        DecorationChip(
            glyph = "B",
            labelRes = R.string.markup_text_bold,
            selected = LayerType.Text.Decoration.Bold in decorations,
            onClick = { onToggle(LayerType.Text.Decoration.Bold) },
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        DecorationChip(
            glyph = "I",
            labelRes = R.string.markup_text_italic,
            selected = LayerType.Text.Decoration.Italic in decorations,
            onClick = { onToggle(LayerType.Text.Decoration.Italic) },
            fontStyle = FontStyle.Italic,
            modifier = Modifier.weight(1f),
        )
        DecorationChip(
            glyph = "U",
            labelRes = R.string.markup_text_underline,
            selected = LayerType.Text.Decoration.Underline in decorations,
            onClick = { onToggle(LayerType.Text.Decoration.Underline) },
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.weight(1f),
        )
        DecorationChip(
            glyph = "S",
            labelRes = R.string.markup_text_strikethrough,
            selected = LayerType.Text.Decoration.LineThrough in decorations,
            onClick = { onToggle(LayerType.Text.Decoration.LineThrough) },
            textDecoration = TextDecoration.LineThrough,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DecorationChip(
    glyph: String,
    @StringRes labelRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    textDecoration: TextDecoration? = null,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(38.dp)
            .clip(ShapeDefaults.default)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else MaterialTheme.colorScheme.surfaceContainer
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
    ) {
        Text(
            text = glyph,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                textDecoration = textDecoration,
            ),
            color = contentColor,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 一键花字预设横滚条 */
@Composable
private fun TextStylePresetsStrip(
    onApplyPreset: ((LayerType.Text) -> LayerType.Text) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        TextPresetChip(
            label = stringResource(R.string.markup_text_preset_clean),
            bgColor = Color(0xFFF3F4F6),
            textColor = Color(0xFF111827),
            onClick = {
                onApplyPreset {
                    it.copy(
                        color = 0xFF111827.toInt(),
                        backgroundColor = 0,
                        outline = null,
                        shadow = null,
                        decorations = setOf(LayerType.Text.Decoration.Bold)
                    )
                }
            },
        )
        TextPresetChip(
            label = stringResource(R.string.markup_text_preset_outline),
            bgColor = Color(0xFF1F2937),
            textColor = Color.White,
            onClick = {
                onApplyPreset {
                    it.copy(
                        color = 0xFFFFFFFF.toInt(),
                        backgroundColor = 0,
                        outline = Outline(color = 0xFF000000.toInt(), width = 0.006f),
                        shadow = LayerType.Text.TextShadow(),
                        decorations = setOf(LayerType.Text.Decoration.Bold)
                    )
                }
            },
        )
        TextPresetChip(
            label = stringResource(R.string.markup_text_preset_badge),
            bgColor = Color(0xFFFF2442),
            textColor = Color.White,
            onClick = {
                onApplyPreset {
                    it.copy(
                        color = 0xFFFFFFFF.toInt(),
                        backgroundColor = 0xFFFF2442.toInt(),
                        outline = null,
                        shadow = null,
                        decorations = setOf(LayerType.Text.Decoration.Bold)
                    )
                }
            },
        )
        TextPresetChip(
            label = stringResource(R.string.markup_text_preset_gold),
            bgColor = Color(0xFF111827),
            textColor = Color(0xFFFBBF24),
            onClick = {
                onApplyPreset {
                    it.copy(
                        color = 0xFFFBBF24.toInt(),
                        backgroundColor = 0xE6111827.toInt(),
                        outline = null,
                        shadow = LayerType.Text.TextShadow(color = 0x99000000.toInt()),
                        decorations = setOf(LayerType.Text.Decoration.Bold)
                    )
                }
            },
        )
        TextPresetChip(
            label = stringResource(R.string.markup_text_preset_highlight),
            bgColor = Color(0xFFFEF08A),
            textColor = Color(0xFF111827),
            onClick = {
                onApplyPreset {
                    it.copy(
                        color = 0xFF111827.toInt(),
                        backgroundColor = 0xFFFEF08A.toInt(),
                        outline = null,
                        shadow = null,
                        decorations = setOf(LayerType.Text.Decoration.Bold)
                    )
                }
            },
        )
        TextPresetChip(
            label = stringResource(R.string.markup_text_preset_shadow),
            bgColor = Color(0xFF334155),
            textColor = Color.White,
            onClick = {
                onApplyPreset {
                    it.copy(
                        color = 0xFFFFFFFF.toInt(),
                        backgroundColor = 0,
                        outline = null,
                        shadow = LayerType.Text.TextShadow(
                            color = 0xCC000000.toInt(),
                            offsetXRatio = 0.005f,
                            offsetYRatio = 0.008f,
                            blurRatio = 0.012f,
                        ),
                        decorations = setOf(LayerType.Text.Decoration.Bold)
                    )
                }
            },
        )
    }
}

@Composable
private fun TextPresetChip(
    label: String,
    bgColor: Color,
    textColor: Color,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(36.dp)
            .clip(ShapeDefaults.small)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
        )
    }
}

/** 小数展示:去掉尾随的 ".0"(0.0 → "0",1.2 → "1.2") */
private fun formatDecimal(value: Float): String = value.toString().removeSuffix(".0")
