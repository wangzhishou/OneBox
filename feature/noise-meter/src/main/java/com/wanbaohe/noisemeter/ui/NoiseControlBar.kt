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

package com.wanbaohe.noisemeter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.noisemeter.component.NoiseMeterUiState
import com.shifenmiao.core.R as CoreR

/**
 * 底部轻量悬浮 Glass 操控条：
 * - 左：重置本次会话
 * - 中（主按钮）：暂停 / 继续检测
 * - 右：保存本次记录 + 生成检测报告卡分享
 */
@Composable
internal fun NoiseControlBar(
    state: NoiseMeterUiState,
    onReset: () -> Unit,
    onTogglePauseResume: () -> Unit,
    onSave: () -> Unit,
    onShareReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val canOperate = state.permissionGranted
    val canExport = state.hasSessionData

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = ThemeCorners(24.dp),
        style = GlassStyle.Medium,
        color = colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 重置
            GlassIconButton(
                onClick = onReset,
                enabled = canOperate && state.currentDb != null,
                modifier = Modifier.size(46.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineReplay,
                    contentDescription = stringResource(CoreR.string.noise_meter_action_reset),
                    modifier = Modifier.size(20.dp),
                )
            }

            // 中央主按钮：暂停 / 继续
            GlassButton(
                onClick = onTogglePauseResume,
                enabled = canOperate,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = ThemeCorners(18.dp),
                color = if (state.isMeasuring) {
                    colorScheme.secondaryContainer
                } else {
                    colorScheme.primaryContainer
                },
                contentColor = if (state.isMeasuring) {
                    colorScheme.onSecondaryContainer
                } else {
                    colorScheme.onPrimaryContainer
                },
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = if (state.isMeasuring) Icons.Outlined.LinePause else Icons.Outlined.LinePlay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (state.isMeasuring) {
                            CoreR.string.noise_meter_action_pause
                        } else {
                            CoreR.string.noise_meter_action_resume
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // 保存本次记录
            GlassIconButton(
                onClick = onSave,
                enabled = canExport,
                modifier = Modifier.size(46.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineBookmark,
                    contentDescription = stringResource(CoreR.string.noise_meter_action_save),
                    modifier = Modifier.size(20.dp),
                )
            }

            // 生成检测报告卡
            GlassIconButton(
                onClick = onShareReport,
                enabled = canExport,
                modifier = Modifier.size(46.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineShare,
                    contentDescription = stringResource(CoreR.string.noise_meter_action_report),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
