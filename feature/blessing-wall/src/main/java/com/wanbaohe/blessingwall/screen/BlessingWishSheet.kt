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

package com.wanbaohe.blessingwall.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoneOutline
import com.wanbaohe.blessingwall.R
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 祈愿签纸底部面板（替代旧版生硬弹窗）：
 * - 基于 Compose 1.14 `TextFieldState` + `InputTransformation.maxLength`；
 * - 内置 4 枚克制雅致的愿词预设 Chip，一键落笺亦可自由书写。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BlessingWishSheet(
    visible: Boolean,
    initialWish: String,
    accentContainer: Color,
    accentContent: Color,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val textFieldState = rememberTextFieldState(initialText = initialWish)
    LaunchedEffect(visible, initialWish) {
        if (visible) {
            textFieldState.setTextAndPlaceCursorAtEnd(initialWish)
        }
    }

    val presets = listOf(
        stringResource(R.string.blessing_wish_preset_peace),
        stringResource(R.string.blessing_wish_preset_calm),
        stringResource(R.string.blessing_wish_preset_fortune),
        stringResource(R.string.blessing_wish_preset_health),
    )

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.blessing_wish_edit),
        confirmButton = {
            GlassButton(
                onClick = {
                    onSave(textFieldState.text.toString().trim())
                    onDismiss()
                },
                color = accentContainer,
                contentColor = accentContent,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDoneOutline,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp),
                )
                Text(stringResource(R.string.blessing_wish_save))
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val previewText = textFieldState.text.toString().trim()
            if (previewText.isNotEmpty()) {
                GlassSurface(
                    style = GlassStyle.Thin,
                    color = accentContainer,
                    shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = accentContent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }

            GlassOutlinedTextField(
                state = textFieldState,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.blessing_wish_input_label)) },
                placeholder = { Text(stringResource(R.string.blessing_wish_placeholder)) },
                inputTransformation = InputTransformation.maxLength(MAX_WISH_LENGTH),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                colors = AppTheme.colors.getOutlinedTextFieldColors(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.blessing_wish_presets_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    presets.forEach { preset ->
                        val selected = textFieldState.text.toString().trim() == preset
                        GlassFilterChip(
                            selected = selected,
                            onClick = { textFieldState.setTextAndPlaceCursorAtEnd(preset) },
                            label = {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

private const val MAX_WISH_LENGTH = 80
