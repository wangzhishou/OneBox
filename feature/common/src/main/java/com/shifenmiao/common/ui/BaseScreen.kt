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

package com.shifenmiao.common.ui

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBar
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.other.TopAppBarEmoji
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft

@Composable
fun BaseScreen(
    modifier: Modifier = Modifier,
    title: String = "",
    onGoBack: () -> Unit = {},
    colors: TopAppBarColors = topAppBarColors().copy(
        containerColor = MaterialTheme.colorScheme.surface,
        scrolledContainerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    background: @Composable (() -> Unit)? = null,
    navigationIcon: @Composable (() -> Unit)? = {
        GlassIconButton(
            onClick = {
                onGoBack()
            }
        ) {
            Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft, contentDescription = stringResource(R.string.back_button))
        }
    },
    actions: @Composable (RowScope.() -> Unit?)? = null,
    foreground: @Composable BoxScope.() -> Unit = {},
    supportGlassEffect: Boolean = true,
    isShowDefaultActions: Boolean = true,
    showNavigationBarsPadding: Boolean = true,
    isBackHandler: Boolean = true,
    immersiveModeState: ImmersiveModeState? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    // 传入后，点击标题栏会把内容滚动区一次性送回首条；不传则标题栏无任何点击行为
    onTitleClick: (() -> Unit)? = null,
    consumeImeInsets: Boolean = false,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable (ColumnScope.() -> Unit)? = null,
) {
    BaseScreen(
        modifier = modifier,
        title = {
            Text(
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    spacing = MarqueeSpacing(32.dp),
                    velocity = 30.dp,
                    repeatDelayMillis = 1000
                ),
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                textAlign = TextAlign.Center,
            )
        },
        colors = colors,
        backgroundImage = background,
        onGoBack = onGoBack,
        navigationIcon = navigationIcon,
        actions = actions,
        foreground = foreground,
        supportGlassEffect = supportGlassEffect,
        isShowDefaultActions = isShowDefaultActions,
        showNavigationBarsPadding = showNavigationBarsPadding,
        isBackHandler = isBackHandler,
        immersiveModeState = immersiveModeState,
        scrollBehavior = scrollBehavior,
        onTitleClick = onTitleClick,
        consumeImeInsets = consumeImeInsets,
        bottomBar = bottomBar,
        content = content
    )
}

/**
 * 共享页面外壳：顶栏 + 内容列（可选底栏 [bottomBar]）。
 *
 * 边距与 inset 归属（规范 §3「每段留白只能有一个负责方」）：
 * - 水平边距：本壳不加，由页面容器或根列表/网格用 `AppTheme.dimens.pageHorizontal` 负责；
 * - 导航栏：传入 [bottomBar] 时本壳自动关闭外层 `navigationBarsPadding`，让底栏背景自然延展到
 *   系统手势条下方并由底栏唯一消费导航栏 inset；无底栏时按 [showNavigationBarsPadding] 由本壳消费；
 * - 键盘（IME）：默认不消费（`consumeImeInsets = false`），由页面自己决定加在滚动容器还是底栏上。
 *   表单页需要「整页收在键盘上方」时打开它，并**不要再**在内容里加 `imePadding`，
 *   否则同一段 inset 会被消费两次。图片工具页由 `AdaptiveLayoutScreen` 在底部 contentPadding 里
 *   消费 nav+IME，不走这个开关。
 */
@Composable
fun BaseScreen(
    modifier: Modifier = Modifier,
    title: @Composable () -> Unit,
    onGoBack: () -> Unit,
    colors: TopAppBarColors = topAppBarColors().copy(
        containerColor = MaterialTheme.colorScheme.surface,
        scrolledContainerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    navigationIcon: @Composable (() -> Unit)? = {
        GlassIconButton(
            onClick = {
                onGoBack()
            }
        ) {
            Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft, contentDescription = stringResource(R.string.back_button))
        }
    },
    backgroundImage: @Composable (() -> Unit)? = null,
    actions: @Composable (RowScope.() -> Unit?)? = null,
    foreground: @Composable (BoxScope.() -> Unit) = {},
    supportGlassEffect: Boolean = true,
    isShowDefaultActions: Boolean = true,
    showNavigationBarsPadding: Boolean = false,
    isBackHandler: Boolean = true,
    immersiveModeState: ImmersiveModeState? = null,
    type: EnhancedTopAppBarType = EnhancedTopAppBarType.Center,
    containerColor: Color? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    collapsedTitle: (@Composable () -> Unit)? = null,
    // 传入后，点击标题栏会把内容滚动区一次性送回首条；不传则标题栏无任何点击行为
    onTitleClick: (() -> Unit)? = null,
    consumeImeInsets: Boolean = false,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable (ColumnScope.() -> Unit)? = null
) {
    // 判断玻璃效果是否真正激活：需要参数开启 + 全局设置启用
    val settingsState = LocalSettingsState.current
    val isGlassActive = supportGlassEffect && settingsState.isGlassAlphaEnabled

    // 标题栏点击只负责「一次性回到首条内容」：不接管子按钮的点击(它们会先消费事件)，
    // 也不触碰页面自身的自动跟随 / nestedScroll / 悬浮回顶按钮等既有滚动行为。
    // 用 onTap 而非 onDoubleTap：单击即时响应无双击判定延迟，双击只会重复一次幂等滚动。
    val currentOnTitleClick by rememberUpdatedState(onTitleClick)
    val titleBarTapModifier = if (onTitleClick != null) {
        Modifier.pointerInput(Unit) {
            detectTapGestures(onTap = { currentOnTitleClick?.invoke() })
        }
    } else Modifier

    // 背景延伸到状态栏，模糊和折射仍由玻璃开关独立控制。
    val transparentTopBar = isGlassActive || (supportGlassEffect && (
        settingsState.isMeshGradientBackgroundEnabled || settingsState.customBackgroundImageUri != null
    ))
    val resolvedTopBarColors = if (transparentTopBar) {
        colors.copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        )
    } else colors

    // 是否显示 UI（非沉浸式模式）
    val isUiVisible = immersiveModeState?.isUiVisible ?: true
    // 传入 bottomBar 时由底栏背景延伸至手势条并唯一消费 navigationBarsPadding，避免底部切出纯色断层。
    val applyOuterNavPadding = showNavigationBarsPadding && bottomBar == null

    Box(
        modifier = modifier
            .fillMaxSize()
            .let { if (applyOuterNavPadding) it.navigationBarsPadding() else it }
            .let { if (consumeImeInsets) it.imePadding() else it }
            .let { if(containerColor != null) it.then(Modifier.background(containerColor)) else it }
    ) {
        if (backgroundImage != null) {
            backgroundImage()
        }
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // TopAppBar 使用沉浸式动画
            ImmersiveTopContent(visible = isUiVisible) {
                EnhancedTopAppBar(
                    modifier = titleBarTapModifier,
                    type = type,
                    title = title,
                    collapsedTitle = collapsedTitle,
                    isGlassActive = isGlassActive,
                    navigationIcon = {
                        if (navigationIcon != null) {
                            navigationIcon()
                        }
                    },
                    actions = {
                        if (actions != null) {
                            this.actions()
                        } else if (isShowDefaultActions) {
                            TopAppBarEmoji()
                        }
                    },
                    colors = resolvedTopBarColors,
                    scrollBehavior = scrollBehavior,
                    // 玻璃模式下禁用底部分割线/阴影，避免与玻璃效果冲突
                    drawHorizontalStroke = !transparentTopBar,
                )
            }
            if (bottomBar != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (content != null) {
                        content()
                    }
                }
                bottomBar()
            } else if (content != null) {
                content()
            }
        }
        foreground()
    }
    if (isBackHandler) {
        BackHandler {
            // 如果处于沉浸式模式，先退出沉浸式模式
            if (immersiveModeState?.isImmersive == true) {
                immersiveModeState.exitImmersive()
            } else {
                onGoBack()
            }
        }
    }
}
