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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.model.BoardMaterialTheme
import com.wanbaohe.boardgame.model.rememberBoardVisualConfig

/**
 * 四棋统一的响应式对弈/复盘舞台骨架：
 * - 手机竖屏：顶部席位条 -> 极简棋盘风格/视角快捷条 -> 主棋盘（玻璃态自动留出轻盈悬浮留白，让外侧柔影完整舒展）-> 底部轻玻璃操作坞；
 * - 平板/宽屏横屏（maxWidth >= 560dp 且 maxWidth > maxHeight）：
 *   左侧 62%-68% 全高主棋台 + 右侧 310-380dp 伴随侧栏（席位 + 风格快捷条 + 实时着法/分析面板 + 拇指区操作坞）。
 */
@Composable
fun BoardGameAdaptiveStage(
    header: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    boardKind: BoardGameKind? = null,
    captureModifier: Modifier = Modifier,
    hideQuickBar: Boolean = false,
    companionHeader: (@Composable () -> Unit)? = null,
    companionMiddle: (@Composable ColumnScope.() -> Unit)? = null,
    boardOverlay: (@Composable BoxScope.() -> Unit)? = null,
    board: @Composable BoxScope.() -> Unit,
) {
    val isGlassBoard = boardKind != null &&
        rememberBoardVisualConfig(boardKind).theme == BoardMaterialTheme.GLASS

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 4.dp, bottom = 6.dp),
    ) {
        val isWideLandscape = maxWidth >= 560.dp && maxWidth > maxHeight
        if (isWideLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(
                            vertical = if (isGlassBoard) 8.dp else 2.dp,
                            horizontal = if (isGlassBoard) 6.dp else 0.dp,
                        )
                        .then(captureModifier),
                    contentAlignment = Alignment.Center,
                ) {
                    board()
                }
                Column(
                    modifier = Modifier
                        .width((this@BoxWithConstraints.maxWidth * 0.38f).coerceIn(296.dp, 380.dp))
                        .fillMaxHeight()
                        .padding(vertical = 2.dp, horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (companionHeader ?: header).invoke()
                    if (boardKind != null && !hideQuickBar) {
                        BoardQuickStyleBar(kind = boardKind)
                    }
                    if (companionMiddle != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            content = companionMiddle,
                        )
                    } else {
                        Box(modifier = Modifier.weight(1f))
                    }
                    if (boardOverlay != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            boardOverlay()
                        }
                    }
                    controls()
                }
            }
        } else {
            val hPad = AppTheme.dimens.pageHorizontal.coerceAtLeast(12.dp)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 截图导出仅截取「席位栏 + 棋盘」区域，绝不混入快捷切换条、状态条或底部操作坞
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(captureModifier),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad),
                    ) {
                        header()
                    }
                    if (boardKind != null && !hideQuickBar) {
                        BoardQuickStyleBar(
                            kind = boardKind,
                            modifier = Modifier.padding(horizontal = hPad),
                        )
                    }
                    // 玻璃材质保留 10dp 轻盈悬浮留白，让外侧柔影完整舒展；实体材质贴边最大化面积
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(
                                horizontal = if (isGlassBoard) 10.dp else 0.dp,
                                vertical = if (isGlassBoard) 4.dp else 0.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        board()
                    }
                }
                if (boardOverlay != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad),
                    ) {
                        boardOverlay()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                ) {
                    controls()
                }
            }
        }
    }
}
