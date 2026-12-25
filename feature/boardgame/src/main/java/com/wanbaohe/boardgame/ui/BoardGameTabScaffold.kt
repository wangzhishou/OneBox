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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImmersiveBottomContent
import com.shifenmiao.common.ui.ImmersiveModeState
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.wanbaohe.boardgame.model.BoardGameTab
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassSelectedChrome
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 提供给对弈子屏幕(对局/分析)的沉浸式模式状态。
 */
val LocalBoardGameImmersiveModeState = compositionLocalOf<ImmersiveModeState?> { null }

/**
 * 当前棋类容器是否处于宽屏横屏模式（平板横屏 / 折叠屏展开横屏）。
 */
val LocalBoardGameWideLandscape = compositionLocalOf { false }

/**
 * 棋类模块页面骨架：
 * - 手机竖屏：BaseScreen + 底部 BottomNavigationBar；
 * - 平板/宽屏横屏（width >= 600dp 且 width > height）：左侧极简玻璃 NavigationRail，释放底部 72dp 垂直空间给棋盘。
 */
@Composable
fun BoardGameTabScaffold(
    title: String,
    tabs: List<BoardGameTab>,
    selectedTabId: String,
    onTabSelected: (BoardGameTab) -> Unit,
    onGoBack: () -> Unit,
    modifier: Modifier = Modifier,
    immersiveState: ImmersiveModeState = rememberImmersiveModeState(),
    backHandlerEnabled: Boolean = true,
    onBack: (() -> Unit)? = null,
    headerActions: (@Composable () -> Unit)? = null,
    showTabs: Boolean = true,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth >= 600.dp && maxWidth > maxHeight
        val useBottomBar = showTabs && !isWideLandscape
        val useLeftRail = showTabs && isWideLandscape

        CompositionLocalProvider(
            LocalBoardGameImmersiveModeState provides immersiveState,
            LocalBoardGameWideLandscape provides isWideLandscape,
        ) {
            BackHandler(enabled = backHandlerEnabled) {
                if (immersiveState.isImmersive) immersiveState.exitImmersive()
                else (onBack ?: onGoBack).invoke()
            }
            BaseScreen(
                modifier = Modifier.fillMaxSize(),
                title = title,
                onGoBack = {
                    if (immersiveState.isImmersive) immersiveState.exitImmersive()
                    else onGoBack()
                },
                isBackHandler = false,
                showNavigationBarsPadding = !useBottomBar,
                immersiveModeState = immersiveState,
                actions = {
                    if (!immersiveState.isImmersive) {
                        headerActions?.invoke()
                    }
                },
            ) {
                if (useLeftRail) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .then(
                                if (immersiveState.isImmersive) Modifier.statusBarsPadding() else Modifier,
                            ),
                    ) {
                        AnimatedVisibility(
                            visible = immersiveState.isUiVisible,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut(),
                        ) {
                            BoardGameSideRail(
                                tabs = tabs,
                                selectedTabId = selectedTabId,
                                onTabSelected = onTabSelected,
                                modifier = Modifier
                                    .displayCutoutPadding()
                                    .padding(start = 10.dp, top = 6.dp, bottom = 10.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clipToBounds(),
                        ) {
                            content()
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clipToBounds()
                            .then(
                                if (immersiveState.isImmersive) Modifier.statusBarsPadding() else Modifier,
                            ),
                    ) {
                        content()
                    }
                    if (useBottomBar) {
                        ImmersiveBottomContent(visible = immersiveState.isUiVisible) {
                            BottomNavigationBar(
                                items = tabs.map { BottomNavItem(id = it.id, label = it.label, icon = it.icon) },
                                selectedItemId = selectedTabId,
                                onItemClick = { item ->
                                    tabs.firstOrNull { it.id == item.id }?.let(onTabSelected)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardGameSideRail(
    tabs: List<BoardGameTab>,
    selectedTabId: String,
    onTabSelected: (BoardGameTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier
            .width(76.dp)
            .fillMaxHeight(),
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEach { tab ->
                val isSelected = tab.id == selectedTabId
                val interactionSource = remember { MutableInteractionSource() }
                val shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
                val targetContentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val contentColor by animateColorAsState(
                    targetValue = targetContentColor,
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "boardgame_rail_tint",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .then(
                            if (isSelected) {
                                Modifier.glassSelectedChrome(
                                    shape = shape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                )
                            } else {
                                Modifier.clip(shape)
                            },
                        )
                        .indication(interactionSource, ripple(bounded = true))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onTabSelected(tab) },
                        )
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f, fill = false))
        }
    }
}
