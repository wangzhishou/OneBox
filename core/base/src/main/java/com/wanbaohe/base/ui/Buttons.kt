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

package com.wanbaohe.base.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.model.state.PlayState
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.core.ui.widget.enhanced.hapticsCombinedClickable
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.t8rin.imagetoolbox.core.resources.icons.VolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.VolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 自定义尺寸的浮动操作按钮
 */
@Composable
fun CustomFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = FloatingActionButtonDefaults.shape,
    containerColor: Color = FloatingActionButtonDefaults.containerColor,
    contentColor: Color = contentColorFor(containerColor),
    width: Dp = 56.dp,  // Material3 FAB 默认宽度
    height: Dp = 56.dp, // Material3 FAB 默认高度
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        interactionSource = interactionSource
    ) {
        Box(
            modifier = Modifier.padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}


@Composable
fun ActionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    size: Int = 24,
    touchSize: Dp? = null,
    onClick: () -> Unit
) {
    val shape = ThemeCorners(50)
    Box(
        modifier = modifier
            .then(
                if (touchSize != null) {
                    Modifier.size(touchSize)
                } else {
                    Modifier.minimumInteractiveComponentSize()
                }
            )
            .clip(shape)
            .hapticsCombinedClickable(onClick = onClick)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size.dp)
                .glassBackground(
                    color = containerColor,
                    shape = shape,
                    borderWidth = 0.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size((size * 2 / 3).dp),
                imageVector = icon,
                contentDescription = contentDescription.ifBlank { null },
                tint = contentColor,
            )
        }
    }
}

@Composable
fun PlayButton(
    modifier: Modifier = Modifier,
    state: PlayState,
    loadingClick: () -> Unit = {},
    playingClick: () -> Unit = {},
    pausedClick: () -> Unit = {},
    defaultClick: () -> Unit = {},
    resumeClick: () -> Unit = {},
    errorClick: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .wrapContentWidth()
            .heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (state) {
            PlayState.LOADING -> {
                GlassCircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            }

            PlayState.PLAYING,
            PlayState.RESUME -> {
                ActionButton(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePause,
                    contentDescription = stringResource(R.string.ai_duel_pause),
                ) {
                    if (state == PlayState.PLAYING) {
                        playingClick()
                    } else {
                        resumeClick()
                    }
                }
                Text(
                    modifier = Modifier.wrapContentWidth(),
                    text = stringResource(R.string.created_by_ai),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PlayState.DEFAULT -> {
                ActionButton(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.VolumeUp,
                    contentDescription = stringResource(R.string.video_tools_play),
                ) {
                    defaultClick()
                }
            }

            PlayState.PAUSED -> {
                ActionButton(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay,
                    contentDescription = stringResource(R.string.video_tools_play),
                ) {
                    pausedClick()
                }
                Text(
                    modifier = Modifier.wrapContentWidth(),
                    text = stringResource(R.string.created_by_ai),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PlayState.ERROR -> {
                ActionButton(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.VolumeOff,
                    contentDescription = stringResource(R.string.button_retry),
                ) {
                    errorClick()
                }
                Text(
                    modifier = Modifier.wrapContentWidth(),
                    text = stringResource(R.string.created_by_ai_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}