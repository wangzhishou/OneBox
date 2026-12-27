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

package com.wanbaohe.boardgame.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.components.Avatar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapVert
import com.wanbaohe.boardgame.model.PlayerBarData
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 双方玩家席位条（竖屏横排紧凑布局）：
 * - 取消容器色 alpha 混色，统一走 GlassStyle 阶梯与 Container 色系；
 * - 优化信息密度，防止长名称/提子数被状态胶囊挤压截断。
 */
@Composable
fun PlayersBar(
    top: PlayerBarData,
    bottom: PlayerBarData,
    vsLabel: String,
    turnLabel: String,
    modifier: Modifier = Modifier,
    emphasizeVs: Boolean = false,
    onVsClick: (() -> Unit)? = null,
    vsActionLabel: String = vsLabel,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerBarItem(
            data = top,
            mirrored = false,
            turnLabel = turnLabel,
            modifier = Modifier.weight(1f),
        )
        VsBadge(
            label = vsLabel,
            modifier = Modifier.padding(horizontal = 6.dp),
            emphasized = emphasizeVs,
            onClick = onVsClick,
            actionLabel = vsActionLabel,
        )
        PlayerBarItem(
            data = bottom,
            mirrored = true,
            turnLabel = turnLabel,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 宽屏 / Pad 伴随侧栏使用的双席位纵向卡片：
 * 双方各自占满侧栏宽度，彻底避免名称、AI 模型名、提子数截断。
 */
@Composable
fun VerticalPlayersPanel(
    top: PlayerBarData,
    bottom: PlayerBarData,
    vsLabel: String,
    turnLabel: String,
    modifier: Modifier = Modifier,
    emphasizeVs: Boolean = false,
    onVsClick: (() -> Unit)? = null,
    vsActionLabel: String = vsLabel,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerBarItem(
            data = top,
            mirrored = false,
            turnLabel = turnLabel,
            modifier = Modifier.fillMaxWidth(),
            compactAvatar = false,
        )
        VsBadge(
            label = vsLabel,
            emphasized = emphasizeVs,
            onClick = onVsClick,
            actionLabel = vsActionLabel,
            verticalIcon = true,
        )
        PlayerBarItem(
            data = bottom,
            mirrored = false,
            turnLabel = turnLabel,
            modifier = Modifier.fillMaxWidth(),
            compactAvatar = false,
        )
    }
}

@Composable
fun PlayerSeatCard(
    data: PlayerBarData,
    turnLabel: String,
    modifier: Modifier = Modifier,
    mirrored: Boolean = false,
) {
    PlayerBarItem(
        data = data,
        mirrored = mirrored,
        turnLabel = turnLabel,
        modifier = modifier,
    )
}

@Composable
private fun PlayerBarItem(
    data: PlayerBarData,
    mirrored: Boolean,
    turnLabel: String,
    modifier: Modifier = Modifier,
    compactAvatar: Boolean = true,
) {
    val clickableModifier = if (data.onClick != null) {
        Modifier.clickable(onClickLabel = data.actionLabel.takeIf { it.isNotBlank() }, role = Role.Button) {
            data.onClick.invoke()
        }
    } else {
        Modifier
    }
    val avatarSize = if (compactAvatar) 28.dp else 34.dp
    val showDropdown = data.onClick != null && data.actionLabel.isNotBlank()
    val subtitleText = data.subtitle.ifBlank { if (data.isActiveTurn) turnLabel else "" }
    val content: @Composable RowScope.() -> Unit = {
        if (!mirrored) {
            AvatarWithSideDot(data, avatarSize)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = if (mirrored) Alignment.End else Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (mirrored && data.statusBadge.isNotBlank()) {
                    StatusBadgePill(data.statusBadge, data.statusBadgeEmphasized)
                }
                if (mirrored && showDropdown) {
                    DropdownChevron()
                }
                Text(
                    text = data.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (data.isActiveTurn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (mirrored) TextAlign.End else TextAlign.Start,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!mirrored && showDropdown) {
                    DropdownChevron()
                }
                if (!mirrored && data.statusBadge.isNotBlank()) {
                    StatusBadgePill(data.statusBadge, data.statusBadgeEmphasized)
                }
            }
            if (subtitleText.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        data.subtitleColor != Color.Unspecified -> data.subtitleColor
                        data.isActiveTurn -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (mirrored) TextAlign.End else TextAlign.Start,
                )
            }
        }
        if (mirrored) {
            Spacer(modifier = Modifier.width(8.dp))
            AvatarWithSideDot(data, avatarSize)
        }
    }

    val shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    GlassSurface(
        modifier = modifier,
        style = if (data.isActiveTurn) GlassStyle.Thick else GlassStyle.Regular,
        shape = shape,
        color = if (data.isActiveTurn) MaterialTheme.colorScheme.primaryContainer else Color.Unspecified,
        borderWidth = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(if (data.isActiveTurn) Modifier.animatedTurnBorder() else Modifier)
                .then(clickableModifier)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = if (mirrored) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (mirrored) Arrangement.End else Arrangement.Start,
                content = { content() },
            )
        }
    }
}

@Composable
private fun AvatarWithSideDot(data: PlayerBarData, size: androidx.compose.ui.unit.Dp) {
    Box(contentAlignment = Alignment.BottomEnd) {
        Avatar(username = data.name, avatar = data.avatarUrl, size = size, isLogin = data.avatarIsLoggedIn)
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(data.indicatorColor)
                .border(1.2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape),
        )
    }
}

@Composable
private fun DropdownChevron() {
    Icon(
        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
    )
}

@Composable
private fun StatusBadgePill(text: String, emphasized: Boolean) {
    Box(
        modifier = Modifier
            .clip(ThemeCorners(999.dp))
            .background(
                if (emphasized) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
            )
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (emphasized) MaterialTheme.colorScheme.onTertiaryContainer
            else MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
        )
    }
}

@Composable
private fun VsBadge(
    label: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean,
    onClick: (() -> Unit)?,
    actionLabel: String,
    verticalIcon: Boolean = false,
) {
    val pillShape = ThemeCorners(50)
    GlassSurface(
        modifier = modifier,
        style = if (emphasized) GlassStyle.Medium else GlassStyle.Regular,
        shape = pillShape,
        color = if (emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .clip(pillShape)
                .then(
                    if (onClick != null) Modifier.clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
                    else Modifier,
                )
                .padding(horizontal = if (emphasized) 10.dp else 8.dp, vertical = if (emphasized) 6.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (onClick != null) {
                Icon(
                    imageVector = if (verticalIcon) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapVert
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapHoriz
                    },
                    contentDescription = null,
                    tint = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
