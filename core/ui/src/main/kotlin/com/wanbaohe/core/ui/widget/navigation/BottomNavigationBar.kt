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

package com.wanbaohe.core.ui.widget.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.SelectedChromeStyle
import com.wanbaohe.core.ui.widget.glass.bottomBarBackground
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassSelectedChrome
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class BottomNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector?,
    val selectedIcon: ImageVector? = icon,
    val contentDescription: String = label,
    val selectedContainerColor: Color? = null,
    val selectedContentColor: Color? = null,
    val unselectedContentColor: Color? = null,
    val enabled: Boolean = true,
    /** 在图标右上角显示一个小红点（例如"我的"页里躺着一个新版本）。 */
    val hasBadge: Boolean = false,
)

@Immutable
data class BottomNavCenterAction(
    val label: String,
    val icon: ImageVector,
    val contentDescription: String = label,
    val expanded: Boolean = false,
    val selectedContainerColor: Color? = null,
    val selectedContentColor: Color? = null,
    val unselectedContentColor: Color? = null,
)

@Immutable
data class BottomNavigationBarStyle(
    val containerGlassStyle: GlassStyle = GlassStyle.Regular,
    val containerShape: Shape = ThemeCorners(topStart = 16.dp, topEnd = 16.dp),
    val outerHorizontalPadding: Dp = 0.dp,
    /** 悬浮胶囊岛底栏与底部系统安全区之间的留白；非悬浮模式为 0dp。 */
    val outerBottomPadding: Dp = 0.dp,
    /** 启用后以微收边悬浮岛呈现，系统手势栏内边距移到胶囊外侧，底部通透轻盈。 */
    val isFloatingDock: Boolean = false,
    /** 容器内容左右的内边距:胶囊贴合文字后,避免多 tab 时首尾胶囊顶到容器边缘 */
    val innerHorizontalPadding: Dp = 8.dp,
    val outerTopPadding: Dp = 0.dp,
    val innerTopPadding: Dp = 6.dp,
    val innerBottomPadding: Dp = 2.dp,
    val selectedItemGlassStyle: GlassStyle = SelectedChromeStyle,
    /** 选中胶囊(图标+文字)的圆角,与底栏容器顶角保持同一个 16dp */
    val tabItemShape: Shape = ThemeCorners(16.dp),
    /** 选中胶囊的最小宽度:极短标签(如 1~2 字)仍保持匀称胶囊视觉 */
    val tabMinWidth: Dp = 60.dp,
    /** 选中胶囊的最大宽度:短词贴合文字,长词按槽位宽度自适应展开,上限兜底平板不至于过宽 */
    val tabMaxWidth: Dp = 180.dp,
    val tabHorizontalPadding: Dp = 6.dp,
    val tabVerticalPadding: Dp = 4.dp,
    val tabIconSize: Dp = 24.dp,
    val centerButtonOffsetY: Dp = 0.dp,
    val centerButtonSize: Dp = 52.dp,
    val centerIconSize: Dp = 28.dp,
)

@Composable
fun BottomNavigationBar(
    items: List<BottomNavItem>,
    selectedItemId: String?,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = AppTheme.dimens.navigationHeight,
    showBar: Boolean = true,
    navigationBarsPadding: Boolean = true,
    imePadding: Boolean = false,
    centerAction: BottomNavCenterAction? = null,
    onCenterActionClick: (() -> Unit)? = null,
    tabTextStyle: TextStyle? = null,
    style: BottomNavigationBarStyle = BottomNavigationBarStyle(),
) {
    val barSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    AnimatedVisibility(
        visible = showBar,
        enter = slideInVertically(animationSpec = barSpatialSpec, initialOffsetY = { it }),
        exit = slideOutVertically(animationSpec = barSpatialSpec, targetOffsetY = { it }),
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .let {
                    if (style.isFloatingDock) {
                        it.let { m -> if (navigationBarsPadding) m.navigationBarsPadding() else m }
                            .let { m -> if (imePadding) m.imePadding() else m }
                            .padding(
                                start = style.outerHorizontalPadding,
                                end = style.outerHorizontalPadding,
                                top = style.outerTopPadding,
                                bottom = style.outerBottomPadding,
                            )
                    } else {
                        it.padding(horizontal = style.outerHorizontalPadding)
                            .padding(top = style.outerTopPadding)
                    }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            val tabCoords = remember { HashMap<String, LayoutCoordinates>() }
            val tabBounds = remember { mutableStateMapOf<String, Rect>() }

            fun updateTabBounds(id: String, coords: LayoutCoordinates) {
                val container = containerCoords ?: return
                if (!container.isAttached || !coords.isAttached) return
                val topLeft = container.localPositionOf(coords, Offset.Zero)
                val size = coords.size
                if (size.width > 0 && size.height > 0) {
                    val newRect = Rect(
                        left = topLeft.x,
                        top = topLeft.y,
                        right = topLeft.x + size.width,
                        bottom = topLeft.y + size.height,
                    )
                    if (tabBounds[id] != newRect) {
                        tabBounds[id] = newRect
                    }
                }
            }

            val selectedItem = remember(items, selectedItemId) {
                items.firstOrNull { it.id == selectedItemId }
            }
            val targetBounds = selectedItemId?.let { tabBounds[it] }
            val targetIndicatorColor =
                selectedItem?.selectedContainerColor ?: MaterialTheme.colorScheme.primaryContainer

            val contentMinHeight =
                (height - style.innerTopPadding - style.innerBottomPadding).coerceAtLeast(0.dp)

            Box(
                modifier = Modifier
                    .let {
                        if (style.isFloatingDock) {
                            it.widthIn(max = 520.dp).fillMaxWidth()
                        } else {
                            it.fillMaxWidth()
                        }
                    }
                    .let {
                        if (style.isFloatingDock) {
                            // 悬浮胶囊自身承担玻璃分层，不依赖整页背景层，纯色/浅色背景上也清晰分界
                            it.glassBackground(
                                style = style.containerGlassStyle,
                                shape = style.containerShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                borderWidth = 0.dp,
                            )
                        } else {
                            it.bottomBarBackground(shape = style.containerShape)
                                .let { m -> if (navigationBarsPadding) m.navigationBarsPadding() else m }
                                .let { m -> if (imePadding) m.imePadding() else m }
                        }
                    }
                    .padding(
                        top = style.innerTopPadding,
                        bottom = style.innerBottomPadding,
                    )
                    .padding(horizontal = style.innerHorizontalPadding)
                    .onPlaced { coords ->
                        containerCoords = coords
                        tabCoords.forEach { (id, childCoords) ->
                            updateTabBounds(id, childCoords)
                        }
                    },
            ) {
                SlidingSelectedIndicator(
                    selectedItemId = selectedItemId,
                    targetBounds = targetBounds,
                    targetColor = targetIndicatorColor,
                    style = style,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = contentMinHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (centerAction == null) {
                        items.forEachIndexed { index, item ->
                            BottomNavigationTabContainer {
                                BottomNavigationTabItem(
                                    item = item,
                                    isSelected = selectedItemId == item.id,
                                    colorIndex = index,
                                    tabTextStyle = tabTextStyle,
                                    style = style,
                                    onPillPositioned = { coords ->
                                        tabCoords[item.id] = coords
                                        updateTabBounds(item.id, coords)
                                    },
                                    onPillDisposed = {
                                        tabCoords.remove(item.id)
                                        tabBounds.remove(item.id)
                                    },
                                    onClick = { onItemClick(item) },
                                )
                            }
                        }
                    } else {
                        val leftCount = items.size / 2
                        items.take(leftCount).forEachIndexed { index, item ->
                            BottomNavigationTabContainer {
                                BottomNavigationTabItem(
                                    item = item,
                                    isSelected = selectedItemId == item.id,
                                    colorIndex = index,
                                    tabTextStyle = tabTextStyle,
                                    style = style,
                                    onPillPositioned = { coords ->
                                        tabCoords[item.id] = coords
                                        updateTabBounds(item.id, coords)
                                    },
                                    onPillDisposed = {
                                        tabCoords.remove(item.id)
                                        tabBounds.remove(item.id)
                                    },
                                    onClick = { onItemClick(item) },
                                )
                            }
                        }

                        BottomNavigationTabContainer {
                            CenterActionButton(
                                action = centerAction,
                                style = style,
                                onClick = onCenterActionClick,
                            )
                        }

                        items.drop(leftCount).forEachIndexed { relativeIndex, item ->
                            val absoluteIndex = relativeIndex + leftCount
                            BottomNavigationTabContainer {
                                BottomNavigationTabItem(
                                    item = item,
                                    isSelected = selectedItemId == item.id,
                                    colorIndex = absoluteIndex,
                                    tabTextStyle = tabTextStyle,
                                    style = style,
                                    onPillPositioned = { coords ->
                                        tabCoords[item.id] = coords
                                        updateTabBounds(item.id, coords)
                                    },
                                    onPillDisposed = {
                                        tabCoords.remove(item.id)
                                        tabBounds.remove(item.id)
                                    },
                                    onClick = { onItemClick(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlidingSelectedIndicator(
    selectedItemId: String?,
    targetBounds: Rect?,
    targetColor: Color,
    style: BottomNavigationBarStyle,
) {
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val colorEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val animatedX = remember { Animatable(0f) }
    val animatedY = remember { Animatable(0f) }
    val animatedWidth = remember { Animatable(0f) }
    val animatedHeight = remember { Animatable(0f) }
    val switchPulseScale = remember { Animatable(1f) }

    var hasSnapped by remember { mutableStateOf(false) }
    var wasHidden by remember { mutableStateOf(false) }

    LaunchedEffect(selectedItemId, targetBounds) {
        if (selectedItemId == null) {
            wasHidden = true
            return@LaunchedEffect
        }
        val bounds = targetBounds ?: return@LaunchedEffect
        if (!hasSnapped || wasHidden) {
            animatedX.snapTo(bounds.left)
            animatedY.snapTo(bounds.top)
            animatedWidth.snapTo(bounds.width)
            animatedHeight.snapTo(bounds.height)
            hasSnapped = true
            wasHidden = false
        } else {
            coroutineScope {
                launch { animatedX.animateTo(bounds.left, spatialSpec) }
                launch { animatedY.animateTo(bounds.top, spatialSpec) }
                launch { animatedWidth.animateTo(bounds.width, spatialSpec) }
                launch { animatedHeight.animateTo(bounds.height, spatialSpec) }
            }
        }
    }

    LaunchedEffect(selectedItemId) {
        if (selectedItemId != null && hasSnapped) {
            switchPulseScale.snapTo(0.96f)
            switchPulseScale.animateTo(1f, spatialSpec)
        }
    }

    val isVisible = selectedItemId != null && targetBounds != null
    val indicatorAlpha = animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = effectsSpec,
        label = "bottom_nav_indicator_alpha",
    )
    val indicatorScale = animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.92f,
        animationSpec = spatialSpec,
        label = "bottom_nav_indicator_scale",
    )
    val indicatorColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = colorEffectsSpec,
        label = "bottom_nav_indicator_color",
    )

    if (hasSnapped) {
        Box(
            modifier = Modifier
                .absoluteOffset {
                    IntOffset(
                        x = animatedX.value.roundToInt(),
                        y = animatedY.value.roundToInt(),
                    )
                }
                .layout { measurable, _ ->
                    val w = animatedWidth.value.roundToInt().coerceAtLeast(0)
                    val h = animatedHeight.value.roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) {
                        placeable.place(0, 0)
                    }
                }
                .graphicsLayer {
                    val scale = indicatorScale.value * switchPulseScale.value
                    alpha = indicatorAlpha.value
                    scaleX = scale
                    scaleY = scale
                }
                .glassSelectedChrome(
                    style = style.selectedItemGlassStyle,
                    color = indicatorColor,
                    shape = style.tabItemShape,
                ),
        )
    }
}

@Composable
private fun RowScope.BottomNavigationTabContainer(
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun BottomNavigationTabItem(
    item: BottomNavItem,
    isSelected: Boolean,
    colorIndex: Int,
    tabTextStyle: TextStyle?,
    style: BottomNavigationBarStyle,
    onPillPositioned: (LayoutCoordinates) -> Unit,
    onPillDisposed: () -> Unit,
    onClick: () -> Unit,
) {
    val resolvedTextStyle = tabTextStyle ?: if (isSelected) {
        MaterialTheme.typography.labelMediumEmphasized
    } else {
        MaterialTheme.typography.labelMedium
    }
    val interactionSource = remember { MutableInteractionSource() }
    val selectedBgSeed = item.selectedContainerColor ?: MaterialTheme.colorScheme.primaryContainer
    val defaultSelectedContent = TonalCardPaletteDefaults.tonedContent(selectedBgSeed)
    val selectedContentColor = item.selectedContentColor ?: defaultSelectedContent
    val unselectedContentColor =
        item.unselectedContentColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "bottom_nav_tab_content_color",
    )

    DisposableEffect(item.id) {
        onDispose(onPillDisposed)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = item.enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Tab
                selected = isSelected
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = style.tabMinWidth, max = style.tabMaxWidth)
                .onPlaced(onPillPositioned)
                .clip(style.tabItemShape)
                .indication(interactionSource, ripple(bounded = true))
                .padding(
                    horizontal = style.tabHorizontalPadding,
                    vertical = style.tabVerticalPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val imageVector = if (isSelected) item.selectedIcon else item.icon
            if (imageVector != null) {
                BadgedBox(
                    badge = {
                        if (item.hasBadge) {
                            Badge(containerColor = MaterialTheme.colorScheme.error)
                        }
                    }
                ) {
                    Icon(
                        imageVector = imageVector,
                        contentDescription = if (item.label.isBlank()) item.contentDescription else null,
                        modifier = Modifier.size(style.tabIconSize),
                        tint = contentColor,
                    )
                }
            }
            Text(
                text = item.label,
                style = resolvedTextStyle.copy(letterSpacing = 0.sp),
                maxLines = 1,
                // 按可用宽度自动降字号:日语 アシスタント / プロフィール 等长标签整词显示,不再被硬裁成残词。
                // 注意不能同时用 basicMarquee —— marquee 会用无界宽度测量,autoSize 会失效。
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 9.sp,
                    maxFontSize = resolvedTextStyle.fontSize,
                    stepSize = 0.5.sp,
                ),
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun CenterActionButton(
    action: BottomNavCenterAction,
    style: BottomNavigationBarStyle,
    onClick: (() -> Unit)?,
) {
    val rotation = animateFloatAsState(
        targetValue = if (action.expanded) 45f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "center_action_icon_rotation",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val buttonShape = ThemeCorners(50)
    val defaultSelectedBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val selectedBgColor = action.selectedContainerColor ?: defaultSelectedBg
    val selectedContentColor = if (action.expanded) {
        action.selectedContentColor ?: MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        action.selectedContentColor ?: MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = Modifier
            .offset(y = style.centerButtonOffsetY),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(style.centerButtonSize)
                .glassBackground(
                    style = GlassStyle.Regular,
                    shape = buttonShape,
                    color = if (action.expanded) MaterialTheme.colorScheme.primaryContainer else selectedBgColor,
                    borderWidth = 0.dp,
                )
                .clip(buttonShape)
                .clickable(
                    enabled = onClick != null,
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true),
                    role = Role.Button,
                    onClick = { onClick?.invoke() },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.contentDescription,
                modifier = Modifier
                    .size(style.centerIconSize)
                    .graphicsLayer { rotationZ = rotation.value },
                tint = selectedContentColor,
            )
        }

        if (action.label.isNotEmpty()) {
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                color = if (action.expanded) {
                    selectedContentColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}
