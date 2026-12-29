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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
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
    actions: @Composable () -> List<CardAction>,
    visible: Boolean,
    onHide: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    buttonContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    buttonContentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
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
        // 菜单数据只在面板入场后构建，退场动画结束前仍然保留。
        val menuItems = actions()
        if (menuItems.isEmpty()) {
            LaunchedEffect(Unit) { onHide() }
            return@AnimatedVisibility
        }
        var clickedActionIndex by remember { mutableStateOf<Int?>(null) }
        val scope = rememberCoroutineScope()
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
                    menuItems.chunked(ACTION_GRID_COLUMNS).forEachIndexed { rowIndex, rowActions ->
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

private val DenseScriptCardLanguages = setOf("zh", "ja", "ko")

@Composable
private fun genericTonalCardSpec(
    maxTitleLines: Int,
    isDenseScript: Boolean,
): GenericTonalCardSpec {
    val profile = AppTheme.uiProfile
    val contentPadding = TonalCardPaletteDefaults.contentPadding

    return remember(profile, contentPadding, maxTitleLines, isDenseScript) {
        val compactHeight = profile.heightMode == AppHeightMode.Compact
        val minHeight = when (profile.widthMode) {
            AppWidthMode.Narrow -> if (maxTitleLines > 1) 160.dp else 140.dp
            AppWidthMode.Standard -> if (compactHeight) 144.dp else 148.dp
            AppWidthMode.Medium,
            AppWidthMode.Expanded -> 154.dp
        }
        GenericTonalCardSpec(
            contentPadding = contentPadding,
            height = minHeight,
            iconAreaHeight = 34.dp,
            iconTitleGap = if (isDenseScript) 10.dp else 10.dp,
            titleDescriptionGap = if (isDenseScript) 5.dp else 4.dp,
            descriptionBottomGap = 6.dp,
            descriptionLines = if (isDenseScript) 2 else 3,
            isHeightAdaptive = false,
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
    compactDenseTitle: Boolean = true,
    semanticContentSpacing: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    // 传 null 表示无动作菜单；非 null 时应返回非空列表，菜单内容延迟至面板展开时构建。
    actions: (@Composable () -> List<CardAction>)? = null,
    palette: TonalCardPalette? = null,
    stateBar: @Composable ((showActions: Boolean, onToggleActions: () -> Unit) -> Unit)? = null,
    supportingContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    // 搜索场景的高亮文本(由调用方预先计算); 为 null 时按普通字符串渲染, 行为与之前一致
    highlightedTitle: AnnotatedString? = null,
    highlightedDescription: AnnotatedString? = null,
    // 卡片右上角轻量化状态微标（如置顶、收藏、加锁），仅在有状态时呈现，替代噪点感装饰
    statusBadges: List<ImageVector> = emptyList(),
    // 卡片右上角可选轻元数据插槽（如首页去底栏分类后的轻量化评论计数）
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
) {
    var showActions by remember(id) { mutableStateOf(false) }
    val language = LocalConfiguration.current.locales[0]?.language
    val isDenseScript = language in DenseScriptCardLanguages
    val resolvedTitleLines = if (isDenseScript && compactDenseTitle) 1 else maxTitleLines
    val spec = genericTonalCardSpec(resolvedTitleLines, isDenseScript)
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "card_press_scale",
    )
    val interactiveShape = shapeByInteraction(
        shape = shape,
        pressedShape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
        interactionSource = interactionSource,
        enabled = onClick != null,
    )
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
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .glassBackground(
                style = TonalCardPaletteDefaults.containerStyle,
                shape = interactiveShape,
                borderWidth = 0.8.dp,
                color = resolvedPalette.containerColor
            )
            .clip(interactiveShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    showActions = false
                    onClick.invoke()
                },
                onLongClick = {
                    if (actions != null) {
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
                borderWidth = 0.8.dp,
                color = resolvedPalette.containerColor,
            )
            .clip(shape)
    }

    // 外框总高随字体缩放比（sp -> dp）等比锁定，保证同行两列严格齐平；
    // semanticContentSpacing=true 时标题/简介按内容自然换行，把富余高度统一收在简介下方，
    // 避免拉丁短标题下方残留一行空标题槽；false 时保留原固定槽位兼容其它调用页。
    val titleLineHeight = if (isDenseScript) 22.sp else 20.sp
    val descriptionLineHeight = if (isDenseScript) 18.sp else 16.sp
    val titleSlotHeight = with(density) { (titleLineHeight * resolvedTitleLines).toDp() } + 2.dp
    val descriptionSlotHeight = with(density) { (descriptionLineHeight * spec.descriptionLines).toDp() } +
        if (isDenseScript) 2.dp else 4.dp
    val stateBarSlotHeight = with(density) { 16.sp.toDp() } + 8.dp
    val bottomGap = if (stateBar != null) spec.descriptionBottomGap else 0.dp
    val exactCardHeight = spec.contentPadding * 2 +
        spec.iconAreaHeight +
        spec.iconTitleGap +
        titleSlotHeight +
        spec.titleDescriptionGap +
        descriptionSlotHeight +
        bottomGap +
        if (stateBar != null) stateBarSlotHeight else 0.dp

    Box(modifier = cardModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(exactCardHeight)
                .padding(spec.contentPadding),
        ) {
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

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                statusBadges.take(3).forEach { badgeIcon ->
                                    Icon(
                                        imageVector = badgeIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = resolvedPalette.supportingContentColor.copy(alpha = 0.78f),
                                    )
                                }
                                headerTrailing?.invoke(this)
                                if (actions != null) {
                                    // 低干扰「更多」入口：兼顾静止克制感与可读对比度/触控热区
                                    IconButton(
                                        onClick = { showActions = true },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            modifier = Modifier.size(16.dp),
                                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMore,
                                            contentDescription = stringResource(
                                                com.shifenmiao.core.R.string.card_more_actions
                                            ),
                                            tint = resolvedPalette.supportingContentColor.copy(alpha = 0.65f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(spec.iconTitleGap))

            val titleText = highlightedTitle ?: AnnotatedString(title)
            val titleStyle = MaterialTheme.typography.titleMediumEmphasized.copy(
                lineHeight = titleLineHeight,
                letterSpacing = if (isDenseScript) (-0.15).sp else 0.sp,
            )
            if (semanticContentSpacing) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = titleText,
                    maxLines = resolvedTitleLines,
                    autoSize = if (resolvedTitleLines == 1) {
                        TextAutoSize.StepBased(
                            minFontSize = 13.5.sp,
                            maxFontSize = titleStyle.fontSize,
                            stepSize = 0.5.sp,
                        )
                    } else {
                        null
                    },
                    style = titleStyle,
                    overflow = TextOverflow.Ellipsis,
                    color = resolvedPalette.titleColor,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(titleSlotHeight),
                    contentAlignment = if (resolvedTitleLines == 1) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    if (resolvedTitleLines == 1) {
                        Text(
                            modifier = Modifier.fillMaxWidth(),
                            text = titleText,
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 13.5.sp,
                                maxFontSize = titleStyle.fontSize,
                                stepSize = 0.5.sp,
                            ),
                            style = titleStyle,
                            overflow = TextOverflow.Ellipsis,
                            color = resolvedPalette.titleColor,
                        )
                    } else {
                        Text(
                            modifier = Modifier.fillMaxWidth(),
                            text = titleText,
                            maxLines = resolvedTitleLines,
                            style = MaterialTheme.typography.titleMediumEmphasized.copy(
                                lineHeight = titleLineHeight,
                            ),
                            overflow = TextOverflow.Ellipsis,
                            color = resolvedPalette.titleColor,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (semanticContentSpacing) 6.dp else spec.titleDescriptionGap))

            if (semanticContentSpacing) {
                CardDescription(
                    text = highlightedDescription ?: AnnotatedString(description),
                    color = resolvedPalette.descriptionColor,
                    maxLines = spec.descriptionLines,
                    lineHeight = descriptionLineHeight,
                )
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(descriptionSlotHeight),
                    contentAlignment = Alignment.TopStart,
                ) {
                    CardDescription(
                        text = highlightedDescription ?: AnnotatedString(description),
                        color = resolvedPalette.descriptionColor,
                        maxLines = spec.descriptionLines,
                        lineHeight = descriptionLineHeight,
                    )
                }
            }

            if (stateBar != null) {
                Spacer(modifier = Modifier.height(spec.descriptionBottomGap))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stateBarSlotHeight),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    stateBar(showActions) { showActions = !showActions }
                }
            }
        }

        if (actions != null) {
            ActionGridOverlay(
                actions = actions,
                visible = showActions,
                onHide = { showActions = false },
                shape = interactiveShape,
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
    lineHeight: TextUnit,
    modifier: Modifier = Modifier,
) {
    val descriptionStyle = MaterialTheme.typography.bodySmall.copy(lineHeight = lineHeight)
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        textAlign = TextAlign.Start,
        style = descriptionStyle,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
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
            .heightIn(160.dp)
            .glassThin(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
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
