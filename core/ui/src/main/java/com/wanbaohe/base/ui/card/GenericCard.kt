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

package com.wanbaohe.base.ui.card

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.theme.AppFontMode
import com.shifenmiao.theme.AppHeightMode
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.theme.AppWidthMode
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.wanbaohe.base.ui.icon.BuildCustomIcon
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassThin
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class CardAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    val autoHideAfterClick: Boolean = true // 点击后自动隐藏动作面板
)


// 动作面板每行列数
private const val ACTION_GRID_COLUMNS = 3

/** 卡片 chrome 图标(右上角「更多」、动作面板右上角关闭): 比正文再透一点。 */
private const val CARD_CHROME_ICON_ALPHA = 0.7f

/**
 * 铺满整张卡片的动作面板。底是 surfaceContainer 玻璃材质。
 * 操作块保留每张卡片自己的主题色, 质感走玻璃。
 * 右上角关闭, 点空白也可收起。
 */
@Composable
private fun ActionGridOverlay(
    actions: List<CardAction>,
    visible: Boolean,
    onHide: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    buttonContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    buttonContentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    var clickedActionIndex by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = effectsSpec) + scaleIn(
            initialScale = 0.92f,
            animationSpec = spatialSpec
        ),
        exit = fadeOut(animationSpec = effectsSpec) + scaleOut(
            targetScale = 0.92f,
            animationSpec = effectsSpec
        ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .glassBackground(
                    style = GlassStyle.Dense,
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    borderWidth = 0.dp,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onHide
                )
        ) {
            val handleActionClick: (Int, CardAction) -> Unit = { index, action ->
                clickedActionIndex = index
                action.onClick()
                scope.launch {
                    delay(200.milliseconds) // 给用户一点视觉反馈时间
                    if (action.autoHideAfterClick) {
                        onHide()
                        delay(100.milliseconds)
                    }
                    clickedActionIndex = null
                }
            }

            // 滚动放在外层 Box 上:内容不足一屏时居中,超出时从顶部完整滚动;
            // 不能在可滚动 Column 上用 Arrangement.Center, 会裁掉首尾内容
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = AppTheme.dimens.paddingNormal,
                            end = AppTheme.dimens.paddingNormal,
                            // 顶部给右上角关闭按钮留位
                            top = 40.dp,
                            bottom = AppTheme.dimens.paddingNormal
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    actions.chunked(ACTION_GRID_COLUMNS).forEachIndexed { rowIndex, rowActions ->
                        if (rowIndex > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowActions.forEachIndexed { columnIndex, action ->
                                val index = rowIndex * ACTION_GRID_COLUMNS + columnIndex
                                val isClicked = clickedActionIndex == index
                                val scale = animateFloatAsState(
                                    targetValue = if (isClicked) 0.85f else 1f,
                                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                    label = "actionScale"
                                )

                                val tileShape = ThemeCorners(16.dp)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            val s = scale.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .clip(tileShape)
                                        .glassBackground(
                                            style = GlassStyle.Regular,
                                            shape = tileShape,
                                            color = buttonContainerColor,
                                            borderWidth = 0.dp,
                                        )
                                        .clickable { handleActionClick(index, action) }
                                        .padding(horizontal = 4.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = action.icon,
                                        contentDescription = null,
                                        tint = buttonContentColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = action.contentDescription,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = buttonContentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            // 末行不足整行时用空白占位,保持网格对齐
                            repeat(ACTION_GRID_COLUMNS - rowActions.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onHide,
                modifier = Modifier
                    .align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                    contentDescription = stringResource(com.shifenmiao.core.R.string.close),
                    tint = buttonContentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private data class GenericTonalCardSpec(
    val contentPadding: Dp,
    val height: Dp,
    val iconAreaHeight: Dp,
    val iconTitleGap: Dp,
    val titleDescriptionGap: Dp,
    val descriptionBottomGap: Dp,
    val descriptionLines: Int,
    val isHeightAdaptive: Boolean,
)

@Composable
private fun genericTonalCardSpec(maxTitleLines: Int): GenericTonalCardSpec {
    val profile = AppTheme.uiProfile
    val contentPadding = TonalCardPaletteDefaults.contentPadding

    return remember(profile, contentPadding, maxTitleLines) {
        val compactHeight = profile.heightMode == AppHeightMode.Compact
        // 整卡总高度(含上下 contentPadding), 预留 2 行标题 + 3 行简介 + 底部状态栏,
        // 保证同行所有卡片图标/标题/简介/底部标签整体对齐且不裁切。
        val totalHeight = when (profile.widthMode) {
            AppWidthMode.Narrow -> if (maxTitleLines > 1) 200.dp else 180.dp
            AppWidthMode.Standard -> if (compactHeight) 204.dp else 210.dp
            AppWidthMode.Medium,
            AppWidthMode.Expanded -> 214.dp
        }
        GenericTonalCardSpec(
            contentPadding = contentPadding,
            height = totalHeight,
            iconAreaHeight = 40.dp,
            iconTitleGap = if (compactHeight || profile.widthMode == AppWidthMode.Narrow) 14.dp else 16.dp,
            titleDescriptionGap = if (compactHeight || profile.widthMode == AppWidthMode.Narrow) 4.dp else 6.dp,
            descriptionBottomGap = if (compactHeight || profile.widthMode == AppWidthMode.Narrow) 6.dp else 8.dp,
            descriptionLines = 3,
            isHeightAdaptive = profile.fontMode != AppFontMode.Regular,
        )
    }
}

@Composable
fun GenericTonalCard(
    id: Int,
    themeColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    iconContentColor: Color = MaterialTheme.colorScheme.onSurface,
    iconContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    actionContainerColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    actionContentColor: Color = MaterialTheme.colorScheme.onTertiaryContainer,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    shape: Shape = TonalCardPaletteDefaults.shape,
    iconName: String? = null,
    maxTitleLines: Int = 2,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    actions: List<CardAction> = emptyList(),
    palette: TonalCardPalette? = null,
    stateBar: @Composable ((showActions: Boolean, onToggleActions: () -> Unit) -> Unit)? = null,
    supportingContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    // 搜索场景的高亮文本(由调用方预先计算); 为 null 时按普通字符串渲染, 行为与之前一致
    highlightedTitle: AnnotatedString? = null,
    highlightedDescription: AnnotatedString? = null,
) {
    var showActions by remember { mutableStateOf(false) }
    val spec = genericTonalCardSpec(maxTitleLines)
    val colorScheme = MaterialTheme.colorScheme
    val resolvedPalette = remember(
        palette,
        themeColor,
        iconContentColor,
        iconContainerColor,
        actionContainerColor,
        actionContentColor,
        colorScheme,
        supportingContentColor
    ) {
        palette ?: TonalCardPalette(
            containerColor = themeColor,
            iconContentColor = iconContentColor,
            iconContainerColor = iconContainerColor,
            actionContainerColor = actionContainerColor,
            actionContentColor = actionContentColor,
            tagBackgroundColor = colorScheme.primaryContainer,
            tagTextColor = colorScheme.onPrimaryContainer,
            titleColor = colorScheme.onSurface,
            descriptionColor = colorScheme.onSurfaceVariant,
            supportingContentColor = supportingContentColor,
            accentColor = colorScheme.onPrimaryContainer,
        )
    }
    val cardModifier = if (onClick != null) {
        modifier
            .glassBackground(
                style = TonalCardPaletteDefaults.containerStyle,
                shape = shape,
                borderWidth = 0.5.dp,
                color = resolvedPalette.containerColor
            )
            .combinedClickable(
                onClick = {
                    showActions = false
                    onClick.invoke()
                },
                onLongClick = {
                    if (actions.isNotEmpty()) {
                        showActions = !showActions
                    }
                    onLongClick?.invoke()
                }
            )
    } else {
        modifier
            .glassBackground(
                style = TonalCardPaletteDefaults.containerStyle,
                shape = shape,
                borderWidth = 0.5.dp,
                color = resolvedPalette.containerColor,
            )
    }

    Box(modifier = cardModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (spec.isHeightAdaptive) {
                        Modifier.heightIn(min = spec.height)
                    } else {
                        Modifier.height(spec.height)
                    }
                )
                .padding(spec.contentPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (spec.isHeightAdaptive) {
                            Modifier
                        } else {
                            Modifier
                                .weight(1f)
                                .clipToBounds()
                        }
                    )
            ) {
                // 左上角功能图标, 右上角「更多」打开整卡操作面板。
                // 不用外链箭头: 这些入口都在应用内打开, ↗ 会被读成「离开本应用」。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spec.iconAreaHeight),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (iconName != null) {
                        val iconFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !showActions,
                            enter = fadeIn(animationSpec = iconFadeSpec),
                            exit = fadeOut(animationSpec = iconFadeSpec)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TonalCardIcon(resolvedPalette) { iconModifier, tint ->
                                    BuildCustomIcon(iconName = iconName, modifier = iconModifier, tint = tint)
                                }

                                // 「更多」按钮做小一号:三圈比原来的实心三点视觉重量大,
                                // 40dp/24dp 顶到标题,收到 32dp/16dp 当卡片右上角的轻量装饰。
                                IconButton(
                                    onClick = { showActions = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        modifier = Modifier.size(16.dp),
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                                        contentDescription = stringResource(
                                            com.shifenmiao.core.R.string.card_more_actions
                                        ),
                                        // 不能用 iconContentColor: 那是给图标底座(浅色玻璃片)上的
                                        // 图标用的, 深色主题下它和卡片底色几乎同色, 半透明后直接看不见。
                                        // 跟下面的评论气泡一样用 supportingContentColor(onSurfaceVariant),
                                        // 深浅色主题都能保证卡片底色上的对比度。
                                        tint = resolvedPalette.supportingContentColor
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spec.iconTitleGap))

                val titleText = highlightedTitle ?: AnnotatedString(title)
                if (maxTitleLines == 1) {
                    val titleStyle = MaterialTheme.typography.titleMediumEmphasized.copy(
                        lineHeight = 22.sp,
                    )
                    Text(
                        // fillMaxWidth 先把宽度钉在卡片内;超长标题自动降字号,仍放不下才省略号,
                        // 不再用 marquee —— 长语种(德语等)会永远滚动、静止帧只剩残词
                        modifier = Modifier.fillMaxWidth(),
                        text = titleText,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 14.sp,
                            maxFontSize = titleStyle.fontSize,
                            stepSize = 1.sp,
                        ),
                        style = titleStyle,
                        overflow = TextOverflow.Ellipsis,
                        color = resolvedPalette.titleColor,
                    )
                } else {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = titleText,
                        minLines = maxTitleLines,
                        maxLines = maxTitleLines,
                        style = MaterialTheme.typography.titleMediumEmphasized.copy(
                            lineHeight = 22.sp,
                        ),
                        overflow = TextOverflow.Ellipsis,
                        color = resolvedPalette.titleColor,
                    )
                }
                Spacer(modifier = Modifier.height(spec.titleDescriptionGap))
                CardDescription(
                    text = highlightedDescription ?: AnnotatedString(description),
                    color = resolvedPalette.descriptionColor,
                    maxLines = spec.descriptionLines,
                    fadeOverflow = !spec.isHeightAdaptive,
                )
            }

            Spacer(modifier = Modifier.height(spec.descriptionBottomGap))

            // Bottom section: stateBar
            if (stateBar != null) {
                stateBar(showActions) { showActions = !showActions }
            }
        }

        // 长按 / 点击箭头后动作面板铺满整张卡片, 右上角为关闭按钮
        if (actions.isNotEmpty()) {
            ActionGridOverlay(
                actions = actions,
                visible = showActions,
                onHide = { showActions = false },
                shape = shape,
                // 卡片位于 LazyVerticalStaggeredGrid 中, 高度约束为无限,
                // 必须用 matchParentSize 跟随卡片实际高度, 否则内部滚动容器会崩溃
                modifier = Modifier.matchParentSize(),
                buttonContainerColor = resolvedPalette.iconContainerColor,
                buttonContentColor = resolvedPalette.iconContentColor,
            )
        }
    }
}

@Composable
private fun CardDescription(
    text: AnnotatedString,
    color: Color,
    maxLines: Int,
    fadeOverflow: Boolean,
    modifier: Modifier = Modifier,
) {
    var overflows by remember(text) { mutableStateOf(false) }
    val descriptionStyle = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp)
    Text(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (fadeOverflow && overflows) {
                    Modifier.fadedBottomEdge()
                } else {
                    Modifier
                }
            ),
        textAlign = TextAlign.Start,
        style = descriptionStyle,
        color = color,
        minLines = maxLines,
        maxLines = maxLines,
        overflow = if (fadeOverflow) TextOverflow.Clip else TextOverflow.Ellipsis,
        onTextLayout = { overflows = it.hasVisualOverflow },
    )
}

/** 把文本自身的底部淡出, 玻璃底色会透出来, 不依赖卡片填色。 */
private fun Modifier.fadedBottomEdge(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val fadeBrush = Brush.verticalGradient(
                0f to Color.Black,
                0.68f to Color.Black,
                1f to Color.Transparent,
            )
            onDrawWithContent {
                drawContent()
                drawRect(
                    brush = fadeBrush,
                    blendMode = BlendMode.DstIn,
                )
            }
        }


@Composable
fun PlaceholderCard(
    onClick: (() -> Unit)? = null,
    title: String? = null,
    description: String? = null,
) {
    val shape = MaterialTheme.shapes.medium
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .heightIn(204.dp)
            .glassThin(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .clickable {
                onClick?.invoke()
            }
    ) {
        if (title == null) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                contentDescription = stringResource(com.shifenmiao.core.R.string.nav_add),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center)
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(AppTheme.dimens.cardContentPadding),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                    contentDescription = stringResource(com.shifenmiao.core.R.string.nav_add),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                if (description != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
