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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.wanbaohe.boardgame.R
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.BoardMaterialTheme
import com.wanbaohe.boardgame.model.BoardViewMode
import com.wanbaohe.boardgame.model.BoardVisualPrefs
import com.wanbaohe.boardgame.model.rememberBoardPalette
import com.wanbaohe.boardgame.model.rememberBoardVisualConfig
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun boardThemeLabel(theme: BoardMaterialTheme): String = stringResource(
    when (theme) {
        BoardMaterialTheme.CRAFT -> R.string.boardgame_theme_craft
        BoardMaterialTheme.THEME -> R.string.boardgame_theme_theme
        BoardMaterialTheme.SLATE -> R.string.boardgame_theme_slate
        BoardMaterialTheme.PAPER -> R.string.boardgame_theme_paper
        BoardMaterialTheme.GLASS -> R.string.boardgame_theme_glass
    },
)

/**
 * 悬浮在棋盘上方边缘的极简快捷条（不遮挡任何边角棋子）：
 * - 一键展开/收起 5 套棋盘风格（含「跟随主题」与「匠造木韵」）色块胶囊，点选即时生效；
 * - 一键切换 2.5D（默认） / 3D 立体桌台视角。
 */
@Composable
fun BoardQuickStyleBar(
    kind: BoardGameKind,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val config = rememberBoardVisualConfig(kind)
    val activePalette = rememberBoardPalette(kind, config.theme)
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BoardMaterialTheme.entries.forEach { theme ->
                    val selected = config.theme == theme
                    val swatchPalette = rememberBoardPalette(kind, theme)
                    GlassSurface(
                        modifier = Modifier
                            .clip(ThemeCorners(999.dp))
                            .clickable(role = Role.Button) {
                                BoardVisualPrefs.setTheme(context, kind, theme)
                            },
                        style = if (selected) GlassStyle.Thick else GlassStyle.Regular,
                        shape = ThemeCorners(999.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        borderWidth = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            val glassSwatchBrush = if (theme == BoardMaterialTheme.GLASS) {
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.85f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                                    ),
                                )
                            } else null
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (glassSwatchBrush != null) Modifier.background(glassSwatchBrush)
                                        else Modifier.background(swatchPalette.surfacePrimary),
                                    ),
                            )
                            Text(
                                text = boardThemeLabel(theme),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 风格折叠/展开主胶囊
        GlassSurface(
            modifier = Modifier
                .clip(ThemeCorners(999.dp))
                .clickable(role = Role.Button) { expanded = !expanded },
            style = if (expanded) GlassStyle.Thick else GlassStyle.Regular,
            shape = ThemeCorners(999.dp),
            color = if (expanded) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val tint = if (expanded) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (!expanded) {
                    val activeGlassBrush = if (config.theme == BoardMaterialTheme.GLASS) {
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                            ),
                        )
                    } else null
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .then(
                                if (activeGlassBrush != null) Modifier.background(activeGlassBrush)
                                else Modifier.background(activePalette.surfacePrimary),
                            ),
                    )
                    Text(
                        text = boardThemeLabel(config.theme),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = tint,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.LineKeyboardArrowRight else Icons.Outlined.LineExpandMore,
                    contentDescription = stringResource(R.string.boardgame_quick_style),
                    tint = tint,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                )
            }
        }

        // 2D(默认平面) / 2.5D / 3D 一键循环切换胶囊
        run {
            val viewMode = config.viewMode
            val containerColor = when (viewMode) {
                BoardViewMode.TABLETOP_3D -> MaterialTheme.colorScheme.primaryContainer
                BoardViewMode.TOP_DOWN_2_5D -> MaterialTheme.colorScheme.secondaryContainer
                BoardViewMode.FLAT_2D -> MaterialTheme.colorScheme.surfaceContainer
            }
            val tint = when (viewMode) {
                BoardViewMode.TABLETOP_3D -> MaterialTheme.colorScheme.onPrimaryContainer
                BoardViewMode.TOP_DOWN_2_5D -> MaterialTheme.colorScheme.onSecondaryContainer
                BoardViewMode.FLAT_2D -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val label = when (viewMode) {
                BoardViewMode.FLAT_2D -> "2D"
                BoardViewMode.TOP_DOWN_2_5D -> "2.5D"
                BoardViewMode.TABLETOP_3D -> "3D"
            }
            GlassSurface(
                modifier = Modifier
                    .clip(ThemeCorners(999.dp))
                    .clickable(role = Role.Button) {
                        BoardVisualPrefs.cycleViewMode(context)
                    },
                style = if (viewMode == BoardViewMode.FLAT_2D) GlassStyle.Regular else GlassStyle.Thick,
                shape = ThemeCorners(999.dp),
                color = containerColor,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineMarkupLayers,
                        contentDescription = stringResource(R.string.boardgame_view_toggle),
                        tint = tint,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = tint,
                    )
                }
            }
        }
    }
}

/**
 * 四棋共用的「棋盘器物与视角」设置卡片，复用 DataSelector(wrapItems = true)。
 */
@Composable
fun BoardAppearanceSection(
    kind: BoardGameKind,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val config = rememberBoardVisualConfig(kind)

    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LinePaletteTools,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.boardgame_appearance_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.boardgame_appearance_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            DataSelector(
                value = config.theme,
                onValueChange = { BoardVisualPrefs.setTheme(context, kind, it) },
                entries = BoardMaterialTheme.entries,
                title = null,
                titleIcon = null,
                itemContentText = { theme -> boardThemeLabel(theme) },
                wrapItems = true,
                canExpand = false,
                behaveAsContainer = false,
                contentPadding = PaddingValues(0.dp),
                selectedItemColor = MaterialTheme.colorScheme.primaryContainer,
            )

            DataSelector(
                value = config.viewMode,
                onValueChange = { BoardVisualPrefs.setViewMode(context, it) },
                entries = listOf(
                    BoardViewMode.FLAT_2D,
                    BoardViewMode.TOP_DOWN_2_5D,
                    BoardViewMode.TABLETOP_3D,
                ),
                title = stringResource(R.string.boardgame_camera_mode_title),
                titleIcon = Icons.Outlined.LineMarkupLayers,
                itemContentText = { mode ->
                    stringResource(
                        when (mode) {
                            BoardViewMode.FLAT_2D -> R.string.boardgame_camera_2d
                            BoardViewMode.TOP_DOWN_2_5D -> R.string.boardgame_camera_2_5d
                            BoardViewMode.TABLETOP_3D -> R.string.boardgame_camera_3d
                        },
                    )
                },
                wrapItems = true,
                canExpand = false,
                behaveAsContainer = false,
                contentPadding = PaddingValues(0.dp),
                titlePadding = PaddingValues(top = 4.dp, bottom = 6.dp),
                selectedItemColor = MaterialTheme.colorScheme.secondaryContainer,
            )
        }
    }
}
