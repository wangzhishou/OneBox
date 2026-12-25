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

package com.wanbaohe.poem.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.poem.R
import com.wanbaohe.poem.model.PoemSealConfig
import com.wanbaohe.poem.model.PoemSealInk
import com.wanbaohe.poem.model.PoemSealShape

/**
 * 私人闲章工坊：
 * 自定义 1~4 字专属闲章（如「清欢」「墨韵」或个人雅号），支持方印/椭圆、朱砂/石青/墨玉、
 * 白文实印/朱文空印实时预览，并自动同步至主诗卷与导出海报落款。
 */
@Composable
internal fun PoemSealWorkshopSheet(
    visible: Boolean,
    config: PoemSealConfig,
    fallbackDynastyText: String,
    onSave: (PoemSealConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val textState = rememberTextFieldState(initialText = config.customText)
    var shape by remember(config, visible) { mutableStateOf(config.shape) }
    var ink by remember(config, visible) { mutableStateOf(config.ink) }
    var solidStyle by remember(config, visible) { mutableStateOf(config.preferSolidWhenFavorited) }

    LaunchedEffect(config.customText, visible) {
        if (textState.text.toString() != config.customText) {
            textState.setTextAndPlaceCursorAtEnd(config.customText)
        }
    }

    val previewConfig = PoemSealConfig(
        customText = textState.text.toString().trim(),
        shape = shape,
        ink = ink,
        preferSolidWhenFavorited = solidStyle,
    )

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.poem_seal_workshop_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // 实时印章预览台
            GlassSurface(
                style = GlassStyle.Thin,
                borderWidth = 0.dp,
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    PoemCinnabarSeal(
                        text = previewConfig.resolveDisplayText(fallbackDynastyText),
                        filled = solidStyle,
                        sealConfig = previewConfig,
                        size = 42.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (previewConfig.isCustomized) {
                                previewConfig.customText
                            } else {
                                stringResource(R.string.poem_seal_default_dynasty, fallbackDynastyText)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.poem_seal_preview_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 印文输入（1~4 字）
            GlassOutlinedTextField(
                state = textState,
                label = { Text(stringResource(R.string.poem_seal_input_label)) },
                placeholder = { Text(stringResource(R.string.poem_seal_input_placeholder)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation.maxLength(4),
                modifier = Modifier.fillMaxWidth(),
            )

            // 雅致闲章预设
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                PoemSealConfig.presets.forEach { preset ->
                    GlassFilterChip(
                        selected = textState.text.toString().trim() == preset,
                        onClick = { textState.setTextAndPlaceCursorAtEnd(preset) },
                        label = { Text(text = preset) },
                    )
                }
            }

            // 印形（方印 / 椭圆）
            GlassSegmentedButtonRow(
                options = PoemSealShape.entries,
                selectedOption = shape,
                onOptionSelected = { shape = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(it.labelRes)) },
            )

            // 印泥色泽（朱砂 / 石青 / 墨玉）
            GlassSegmentedButtonRow(
                options = PoemSealInk.entries,
                selectedOption = ink,
                onOptionSelected = { ink = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(it.labelRes)) },
            )

            // 白文实印 / 朱文空印
            GlassSegmentedButtonRow(
                options = listOf(true, false),
                selectedOption = solidStyle,
                onOptionSelected = { solidStyle = it },
                modifier = Modifier.fillMaxWidth(),
                label = { isSolid ->
                    Text(
                        text = stringResource(
                            if (isSolid) R.string.poem_seal_style_solid else R.string.poem_seal_style_outline
                        )
                    )
                },
            )

            // 底部右对齐按钮组
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(8.dp)
                },
            ) {
                GlassTextButton(
                    onClick = {
                        textState.setTextAndPlaceCursorAtEnd("")
                        shape = PoemSealShape.SQUARE
                        ink = PoemSealInk.CINNABAR
                        solidStyle = true
                    },
                ) {
                    Text(text = stringResource(R.string.poem_seal_reset))
                }
                GlassTonalButton(
                    onClick = {
                        onSave(previewConfig)
                        onDismiss()
                    },
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(text = stringResource(R.string.poem_confirm))
                }
            }
        }
    }
}
