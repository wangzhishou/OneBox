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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.components.Avatar
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.boardgame.model.PlayerBarData
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz


/**
 * 双方玩家信息保持在同一行，行棋方显示动态描边。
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

@Composable
private fun PlayerBarItem(
    data: PlayerBarData,
    mirrored: Boolean,
    turnLabel: String,
    modifier: Modifier = Modifier,
) {
    val clickableModifier = if (data.onClick != null) {
        Modifier.clickable(onClickLabel = data.actionLabel.takeIf { it.isNotBlank() }, role = Role.Button) {
            data.onClick.invoke()
        }
    } else {
        Modifier
    }
    val content: @Composable RowScope.() -> Unit = {
        if (!mirrored) {
            Avatar(username = data.name, avatar = data.avatarUrl, size = 32.dp, isLogin = data.avatarIsLoggedIn)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = if (mirrored) Alignment.End else Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val showDropdown = data.onClick != null && data.actionLabel.isNotBlank()
                if (mirrored && showDropdown) {
                    DropdownChevron()
                }
                Text(
                    text = data.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (mirrored) TextAlign.End else TextAlign.Start,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!mirrored && showDropdown) {
                    DropdownChevron()
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (mirrored && data.statusBadge.isNotBlank()) {
                    StatusBadgePill(data.statusBadge, data.statusBadgeEmphasized)
                }
                if (!mirrored) {
                    SideIndicatorDot(data.indicatorColor)
                }
                Text(
                    text = data.subtitle.ifBlank { if (data.isActiveTurn) turnLabel else "" },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (data.subtitleColor != androidx.compose.ui.graphics.Color.Unspecified) {
                        data.subtitleColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (mirrored) {
                    SideIndicatorDot(data.indicatorColor)
                }
                if (!mirrored && data.statusBadge.isNotBlank()) {
                    StatusBadgePill(data.statusBadge, data.statusBadgeEmphasized)
                }
            }
        }
        if (mirrored) {
            Spacer(modifier = Modifier.width(6.dp))
            Avatar(username = data.name, avatar = data.avatarUrl, size = 32.dp, isLogin = data.avatarIsLoggedIn)
        }
    }

    val shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
    GlassSurface(
        modifier = modifier,
        style = if (data.isActiveTurn) GlassStyle.Thick else GlassStyle.Medium,
        shape = shape,
        color = if (data.isActiveTurn) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Unspecified,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .then(if (data.isActiveTurn) Modifier.animatedTurnBorder() else Modifier)
                .then(clickableModifier)
                .padding(horizontal = 8.dp, vertical = 6.dp),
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
private fun DropdownChevron() {
    Box(
        modifier = Modifier
            .clip(ThemeCorners(999.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 3.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun SideIndicatorDot(color: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color)
            .border(0.75.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

@Composable
private fun StatusBadgePill(text: String, emphasized: Boolean) {
    Box(
        modifier = Modifier
            .clip(ThemeCorners(999.dp))
            .background(
                if (emphasized) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.secondaryContainer,
            )
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = if (emphasized) MaterialTheme.colorScheme.onPrimaryContainer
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
) {
    val pillShape = ThemeCorners(50)
    Box(
        modifier = modifier
            .clip(pillShape)
            .background(
                if (emphasized) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            )
            .then(
                if (onClick != null) Modifier.clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
                else Modifier,
            )
            .padding(horizontal = if (emphasized) 12.dp else 10.dp, vertical = if (emphasized) 6.dp else 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            // 可点按时给出可见的换手图标,仅靠强调底色无法传达 VS 胶囊能点。
            if (onClick != null) {
                Icon(
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
