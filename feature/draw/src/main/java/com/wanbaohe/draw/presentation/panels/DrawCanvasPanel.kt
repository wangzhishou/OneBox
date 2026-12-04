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

package com.wanbaohe.draw.presentation.panels

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifenmiao.model.canvas.CreationCanvasSpec
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as ResR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.color_picker.ColorSelectionRow
import com.wanbaohe.core.ui.widget.controls.selection.HelperGridParamsSelector
import com.wanbaohe.core.ui.widget.controls.selection.MagnifierEnabledSelector
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.draw.domain.DrawCanvasSource
import com.wanbaohe.draw.presentation.screenLogic.DrawComponent

/**
 * 底部「画布」面板：
 * - 「画布」子页：底图导入（相册/拍照/粘贴）+ 画布比例预设（复用 CreationCanvasSpec）+ 自定义尺寸 + 底色/透明；
 * - 「辅助」子页：辅助网格 + 放大镜设置。
 */
@Composable
internal fun DrawCanvasPanel(
    component: DrawComponent,
    onPickFromGallery: () -> Unit,
    onCaptureFromCamera: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onOpenCustomSize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        EditorPanelTab(
            id = "canvas",
            label = stringResource(CoreR.string.draw_tab_canvas),
            icon = Icons.Outlined.LineAspectRatio,
        ),
        EditorPanelTab(
            id = "assist",
            label = stringResource(CoreR.string.draw_canvas_assist_tab),
            icon = Icons.Outlined.LineGridOn,
        ),
    )

    EditorPagedPanel(
        tabs = tabs,
        userScrollEnabled = false,
        modifier = modifier.fillMaxWidth(),
    ) { page ->
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                0 -> DrawCanvasMainContent(
                    component = component,
                    onPickFromGallery = onPickFromGallery,
                    onCaptureFromCamera = onCaptureFromCamera,
                    onPasteFromClipboard = onPasteFromClipboard,
                    onOpenCustomSize = onOpenCustomSize,
                )

                1 -> {
                    HelperGridParamsSelector(
                        value = component.helperGridParams,
                        onValueChange = component::updateHelperGridParams,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MagnifierEnabledSelector(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeDefaults.extraLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawCanvasMainContent(
    component: DrawComponent,
    onPickFromGallery: () -> Unit,
    onCaptureFromCamera: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onOpenCustomSize: () -> Unit,
) {
    val source = component.canvasSource
    val currentBgArgb = (source as? DrawCanvasSource.Blank)?.backgroundColorArgb

    // 1. 导入底图快捷入口（与图片创作对齐：相册 / 拍照 / 粘贴）
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        CanvasActionChip(
            icon = Icons.Outlined.LineImage,
            label = stringResource(CoreR.string.draw_import_gallery),
            onClick = onPickFromGallery,
            modifier = Modifier.weight(1f),
        )
        CanvasActionChip(
            icon = Icons.Outlined.LineCameraAlt,
            label = stringResource(CoreR.string.draw_import_camera),
            onClick = onCaptureFromCamera,
            modifier = Modifier.weight(1f),
        )
        CanvasActionChip(
            icon = Icons.Outlined.LineContentPaste,
            label = stringResource(CoreR.string.draw_import_paste),
            onClick = onPasteFromClipboard,
            modifier = Modifier.weight(1f),
        )
    }

    // 2. 比例预设（复用 CreationCanvasSpec + 自定义尺寸入口）
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        canvasPresets.forEach { preset ->
            val selected = source is DrawCanvasSource.Blank &&
                source.width == preset.width &&
                source.height == preset.height
            EnhancedChip(
                selected = selected,
                onClick = {
                    val targetBg = when (source) {
                        is DrawCanvasSource.Blank -> source.backgroundColorArgb
                        is DrawCanvasSource.Image -> Color.White.toArgb()
                    }
                    component.applyBlankCanvas(
                        width = preset.width,
                        height = preset.height,
                        backgroundColorArgb = targetBg,
                        keepStrokes = true,
                    )
                },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = preset.ratioLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
        EnhancedChip(
            selected = false,
            onClick = onOpenCustomSize,
            selectedColor = MaterialTheme.colorScheme.secondaryContainer,
            unselectedColor = MaterialTheme.colorScheme.secondaryContainer,
            unselectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineTune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(ResR.string.custom),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
    }

    // 3. 纯色 / 透明背景切换（切换底色保留全部笔迹）
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val isTransparent = source is DrawCanvasSource.Blank && currentBgArgb == null
        EnhancedChip(
            selected = isTransparent,
            onClick = { component.updateBackgroundColor(null) },
            selectedColor = MaterialTheme.colorScheme.primaryContainer,
            selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(ShapeDefaults.extraSmall)
                        .transparencyChecker()
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(CoreR.string.draw_bg_transparent),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }

        ColorSelectionRow(
            value = currentBgArgb?.let(::Color) ?: Color.Transparent,
            onValueChange = { color -> component.updateBackgroundColor(color.toArgb()) },
            allowAlpha = false,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CanvasActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EnhancedChip(
        selected = false,
        onClick = onClick,
        selectedColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
        unselectedContentColor = MaterialTheme.colorScheme.onSurface,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

/**
 * 自定义画布尺寸底部弹层：受 [DrawComponent.canRenderSize]（ImageMemoryBudget）实时校验，
 * 杜绝 0/1px 静默兜底与超大像素 OOM。
 */
@Composable
internal fun DrawCustomCanvasSizeSheet(
    visible: Boolean,
    component: DrawComponent,
    onDismiss: () -> Unit,
) {
    val source = component.canvasSource
    var widthText by rememberSaveable(visible) { mutableStateOf(source.width.toString()) }
    var heightText by rememberSaveable(visible) { mutableStateOf(source.height.toString()) }

    val parsedWidth = widthText.toIntOrNull() ?: 0
    val parsedHeight = heightText.toIntOrNull() ?: 0
    val validMin = parsedWidth >= DrawComponent.MIN_CANVAS_SIDE &&
        parsedHeight >= DrawComponent.MIN_CANVAS_SIDE
    val validSide = parsedWidth <= component.maxRenderSide &&
        parsedHeight <= component.maxRenderSide
    val validBudget = validMin && validSide && component.canRenderSize(parsedWidth, parsedHeight)

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(CoreR.string.draw_custom_canvas_title),
        sheetContent = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    GlassOutlinedTextField(
                        value = widthText,
                        onValueChange = { widthText = it.filter(Char::isDigit).take(5) },
                        label = { Text(stringResource(ResR.string.width, "").trim()) },
                        singleLine = true,
                        isError = widthText.isNotEmpty() && !validBudget,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    GlassOutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter(Char::isDigit).take(5) },
                        label = { Text(stringResource(ResR.string.height, "").trim()) },
                        singleLine = true,
                        isError = heightText.isNotEmpty() && !validBudget,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                when {
                    !validMin -> Text(
                        text = stringResource(
                            CoreR.string.draw_canvas_min_size_error,
                            DrawComponent.MIN_CANVAS_SIDE,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )

                    !validSide || !validBudget -> Text(
                        text = stringResource(
                            CoreR.string.draw_canvas_budget_error,
                            component.maxWorkingPixels / 1_000_000L,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }

                ConfirmButton(
                    text = stringResource(ResR.string.ok),
                    enabled = validBudget,
                    onClick = {
                        val targetBg = when (source) {
                            is DrawCanvasSource.Blank -> source.backgroundColorArgb
                            is DrawCanvasSource.Image -> Color.White.toArgb()
                        }
                        if (component.applyBlankCanvas(
                                width = parsedWidth,
                                height = parsedHeight,
                                backgroundColorArgb = targetBg,
                                keepStrokes = true,
                            )
                        ) {
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
            }
        },
    )
}

private val canvasPresets = listOf(
    CreationCanvasSpec.SQUARE,
    CreationCanvasSpec.PORTRAIT,
    CreationCanvasSpec.LANDSCAPE,
    CreationCanvasSpec.WIDE,
    CreationCanvasSpec.STORY,
)
