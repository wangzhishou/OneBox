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

package com.wanbaohe.profile.settingItem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioChecked
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRadioUnchecked
import com.t8rin.imagetoolbox.core.settings.presentation.model.PicturePickerMode
import com.wanbaohe.core.ui.widget.dialogs.conciseDescriptionRes
import com.wanbaohe.core.ui.widget.enhanced.EnhancedBottomSheetDefaults
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.enhancedVerticalScroll
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OneBoxListItem

/**
 * 默认图片来源选择底部弹窗。
 * 默认推荐使用系统照片选择器（零相册权限）；同时保留内置相册、系统相册、
 * 文件管理器（支持覆盖原文件）与直接拍照作为可选模式。
 */
@Composable
fun ImageSourceSheet(
    visible: Boolean,
    selectedMode: PicturePickerMode,
    onSelect: (PicturePickerMode) -> Unit,
    onDismiss: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = {
            if (!it) onDismiss()
        },
        title = stringResource(CoreR.string.profile_item_image_source),
        sheetContent = {
            val entries = remember { PicturePickerMode.entries }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .enhancedVerticalScroll(rememberScrollState())
                    .padding(
                        start = AppTheme.dimens.pageHorizontal,
                        end = AppTheme.dimens.pageHorizontal,
                        top = 12.dp,
                        bottom = 16.dp,
                    )
            ) {
                entries.forEachIndexed { index, mode ->
                    val isSelected = selectedMode.ordinal == mode.ordinal
                    val animatedContainerColor = animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            EnhancedBottomSheetDefaults.contentContainerColor
                        },
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "image_source_item_bg",
                    ).value

                    OneBoxListItem(
                        modifier = Modifier.fillMaxWidth(),
                        contained = true,
                        selected = isSelected,
                        colors = ListItemDefaults.colors(
                            containerColor = animatedContainerColor,
                            selectedContainerColor = animatedContainerColor,
                        ),
                        shape = ShapeDefaults.byIndex(
                            index = index,
                            size = entries.size,
                        ),
                        onClick = { onSelect(mode) },
                        leadingContent = {
                            Icon(
                                imageVector = mode.icon,
                                contentDescription = null,
                            )
                        },
                        headlineContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(mode.title),
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                                if (mode == PicturePickerMode.PhotoPicker) {
                                    GlassSurface(
                                        style = GlassStyle.Medium,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        borderWidth = 0.dp,
                                        shape = ShapeDefaults.small,
                                    ) {
                                        Text(
                                            text = stringResource(CoreR.string.image_source_recommended_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                        },
                        supportingContent = {
                            Text(
                                text = stringResource(mode.conciseDescriptionRes()),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = if (isSelected) {
                                    Icons.Outlined.LineRadioChecked
                                } else {
                                    Icons.Outlined.LineRadioUnchecked
                                },
                                contentDescription = null,
                            )
                        }
                    )
                }
            }
        }
    )
}
