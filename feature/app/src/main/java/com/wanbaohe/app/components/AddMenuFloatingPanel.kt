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

package com.wanbaohe.app.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.base.ui.shapes.BubbleShape
import com.wanbaohe.common.robot.QuickLaunchAction
import com.wanbaohe.core.ui.widget.enhanced.OverlayScrimAlpha
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.glassBackground

private val AddMenuActionRows: List<List<QuickLaunchAction>> = QuickLaunchAction.allEntries.chunked(4)

/**
 * 底部导航栏 ADD 按钮的可展开浮动面板。
 *
 * 点击 ADD 按钮后，在底部导航栏上方弹出一个毛玻璃面板，
 * 直接渲染全局统一配置表 [QuickLaunchAction.allEntries]（每行 4 个，共 20 项 5×4 满格，含 AI 物语），
 * 中间有菱形指示器连接面板与 ADD 按钮。
 *
 * 背景遮罩跟随全局玻璃设置：
 * - **Liquid Glass 模式**：高斯模糊背景（backdrop-blur）
 * - **普通模式**：半透明深色遮罩
 */
@Composable
fun AddMenuFloatingPanel(
    expanded: Boolean,
    onDismiss: () -> Unit,
    bottomBarHeight: Dp,
    onSelectAction: (QuickLaunchAction) -> Unit,
) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded
    val panelShape = remember {
        BubbleShape(
            arrowSize = 12.dp,
            arrowDirection = BubbleShape.ArrowDirection.Bottom,
            arrowAlignment = BubbleShape.ArrowAlignment.Center,
            cornerRadius = 24.dp
        )
    }

    val glass = isOverlayGlassAvailable()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatialSizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()

    // 遮罩透明度动画
    val scrimAlpha by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = effectsSpec,
        label = "scrim_alpha"
    )

    // 全屏遮罩层 — 点击空白区域关闭面板
    if (expanded || visibleState.currentState || visibleState.isIdle.not()) {
        val scrimColor = MaterialTheme.colorScheme.scrim.copy(
            alpha = (if (glass) OverlayScrimAlpha else 0.5f) * scrimAlpha
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = stringResource(CoreR.string.close),
                    onClick = onDismiss
                ),
        )
    }

    // 面板内容 — 定位在底部导航栏上方
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomBarHeight),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = expandVertically(
                expandFrom = Alignment.Bottom,
                animationSpec = spatialSizeSpec
            ) + fadeIn(animationSpec = effectsSpec),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Bottom,
                animationSpec = spatialSizeSpec
            ) + fadeOut(animationSpec = effectsSpec),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .padding(horizontal = AppTheme.dimens.pageHorizontal)
                    .fillMaxWidth()
                    .then(
                        if (glass) Modifier.floatingPanelTint(panelShape, MaterialTheme.colorScheme.surfaceContainer)
                        else Modifier.background(MaterialTheme.colorScheme.surfaceContainer, panelShape)
                    )
                    // 底部气泡箭头会占掉 panelShape 的 arrowSize(12.dp) 高度，
                    // 多补一个箭头高度，让最后一行文字到卡片下边缘的留白
                    // 与顶部标题上方在视觉上一样宽松。
                    .padding(top = 20.dp, start = 16.dp, end = 16.dp, bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 标题
                Text(
                    text = stringResource(CoreR.string.nav_create_new_task),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(20.dp))

                // 每行 4 个，格子等分撑满整行(随屏幕宽度自适应)
                AddMenuActionRows.forEachIndexed { index, rowItems ->
                    if (index > 0) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEachIndexed { itemIndex, action ->
                            val themeIndex = index * 4 + itemIndex
                            AddMenuGridItem(
                                action = action,
                                themeIndex = themeIndex,
                                onClick = { onSelectAction(action) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // 补齐空位，保持末行网格对齐
                        repeat(4 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 浮动面板网格项 — 圆形毛玻璃图标 + 文字标签
 */
@Composable
private fun AddMenuGridItem(
    action: QuickLaunchAction,
    themeIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 和发现页「最近」大卡同一套四色轮换: 只留色相, 浓淡交给 GlassStyle
    val palette = TonalCardPaletteDefaults.forIndex(themeIndex)
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 圆形玻璃图标背景
        Box(
            modifier = Modifier
                .size(56.dp)
                .glassBackground(
                    style = TonalCardPaletteDefaults.containerStyle,
                    shape = TonalCardPaletteDefaults.shape,
                    color = palette.containerColor,
                    borderWidth = 0.dp,
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = palette.iconContentColor
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(action.labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = palette.titleColor,
            // 葡语等长标签按可用宽度自动降字号,仍放不下时折成两行,最后才 Ellipsis(与底栏同一做法)
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
                stepSize = 0.5.sp,
            ),
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
