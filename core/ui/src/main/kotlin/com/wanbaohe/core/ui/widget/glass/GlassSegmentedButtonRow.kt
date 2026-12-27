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

package com.wanbaohe.core.ui.widget.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.theme.DisabledAlpha

// ──────────────────────────────────────────────────────────────
//  毛玻璃分段选择按钮行 —— 替代 Material3 SingleChoiceSegmentedButtonRow
// ──────────────────────────────────────────────────────────────

/**
 * 毛玻璃分段选择按钮行 —— Material3 `SingleChoiceSegmentedButtonRow` 的对齐命名。
 *
 * 与 [GlassSegmentedButtonRow] 是同一个组件。提供此别名以便在导入和调用处
 * 直接沿用 Material3 官方命名（`SingleChoiceGlassSegmentedButtonRow` ↔
 * `SingleChoiceSegmentedButtonRow`），降低学习与迁移成本。
 *
 * 与标准 SegmentedButtonRow 的区别：
 * - **外层容器**使用毛玻璃背景（[GlassSurface]），带半透明底色 + 描边
 * - **每个按钮独立圆角** —— 中间按钮也拥有完整圆角，不再是传统的平边拼接
 * - **选中 / 未选中态**共用选择控件的玻璃覆盖率，选中态有色调叠加 + 描边
 * - 支持选中时显示动画图标（缩放 + 淡入淡出）
 *
 * 遵循全局设置自动切换：
 * - `isGlassmorphismEnabled == false`：降级为纯色背景
 * - `isLiquidGlassEnabled == true`（需毛玻璃开启）：自动增强 Liquid Glass 效果
 *
 * ```
 * ╭─────────────────────────────────────────╮  ← rowShape 外层容器
 * │  ╭──────────╮  ╭──────────╮  ╭────────╮ │
 * │  │ ✓ 选项A  │  │  选项B   │  │ 选项C  │ │  ← buttonShape 每个按钮独立圆角
 * │  ╰──────────╯  ╰──────────╯  ╰────────╯ │
 * ╰─────────────────────────────────────────╯
 * ```
 *
 * ### 快速使用
 *
 * ```kotlin
 * var selected by remember { mutableStateOf(options.first()) }
 * GlassSegmentedButtonRow(
 *     options = options,
 *     selectedOption = selected,
 *     onOptionSelected = { selected = it },
 *     modifier = Modifier.fillMaxWidth(),
 *     label = { Text(it.title) },
 *     selectedIcon = {
 *         Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check, null, Modifier.size(16.dp))
 *     },
 * )
 * ```
 *
 * @param T                        选项类型
 * @param options                  选项列表
 * @param selectedOption           当前选中项
 * @param onOptionSelected         选项点击回调
 * @param modifier                 外层容器修饰符
 * @param label                    按钮文字内容
 * @param selectedIcon             选中态动画图标（为 null 时不显示）
 * @param rowShape                 外层容器形状，默认 12 dp 圆角
 * @param buttonShape              单个按钮形状，默认 10 dp 圆角（嵌套在 row 内，略小于 row 圆角）
 * @param spacing                  按钮间距，默认 4 dp
 * @param contentPadding           内容内边距（外层容器到按钮的间距），默认 4 dp
 * @param buttonHeight             按钮高度，为 null 时由内容决定
 * @param hugContent               为 true 时整行包裹内容宽度：按钮不再均分可用宽度，
 *                                 而是各自按内容测量，指示器按各按钮实测宽度定位。
 *                                 适合选项文字长短不一、不想被省略号截断的场景
 * @param rowStyle                 外层容器玻璃浓度
 * @param rowColor                 外层容器色调
 * @param selectedStyle            选中态按钮玻璃浓度
 * @param selectedColor            选中态按钮色调
 * @param selectedColorForOption   根据当前选中项动态计算滑块色调；传入后优先级高于 selectedColor
 * @param selectedContentColor     选中态内容（文字/图标）颜色
 * @param unselectedContentColor   未选中态内容颜色
 * @param unselectedColor          未选中态按钮背景色
 * @param rowBorderWidth           外层容器描边宽度
 * @param buttonBorderWidth        选中态按钮描边宽度
 */
@Composable
fun <T> GlassSegmentedButtonRow(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> Unit,
    selectedIcon: (@Composable () -> Unit)? = null,
    rowShape: Shape = MaterialTheme.shapes.large,
    buttonShape: Shape = MaterialTheme.shapes.large,
    spacing: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(2.dp),
    buttonHeight: Dp? = null,
    hugContent: Boolean = false,
    rowStyle: GlassStyle = GlassStyle.Regular,
    rowColor: Color = Color.Unspecified,
    selectedStyle: GlassStyle = GlassStyle.Regular,
    selectedColor: Color = TonalCardPaletteDefaults.tonedContainer(MaterialTheme.colorScheme.primaryContainer),
    selectedColorForOption: ((T) -> Color)? = null,
    selectedContentColor: Color = TonalCardPaletteDefaults.tonedContent(MaterialTheme.colorScheme.primaryContainer),
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedColor: Color = Color.Transparent,
    rowBorderWidth: Dp = 0.9.dp,
    buttonBorderWidth: Dp = 0.9.dp,
    enabled: Boolean = true,
) {
    GlassSegmentedButtonRowImpl(
        options = options,
        selectedIndices = setOf(options.indexOf(selectedOption).coerceAtLeast(0)),
        isMultiSelect = false,
        enabled = enabled,
        onOptionSelected = { index, _ -> onOptionSelected(options[index]) },
        modifier = modifier,
        label = label,
        selectedIcon = selectedIcon,
        rowShape = rowShape,
        buttonShape = buttonShape,
        spacing = spacing,
        contentPadding = contentPadding,
        buttonHeight = buttonHeight,
        hugContent = hugContent,
        rowStyle = rowStyle,
        rowColor = rowColor,
        selectedStyle = selectedStyle,
        selectedColor = selectedColor,
        selectedColorForOption = selectedColorForOption,
        selectedContentColor = selectedContentColor,
        unselectedContentColor = unselectedContentColor,
        unselectedColor = unselectedColor,
        rowBorderWidth = rowBorderWidth,
        buttonBorderWidth = buttonBorderWidth,
    )
}

/**
 * 毛玻璃分段选择按钮行（多选）—— 用于「四个角可任意多选」这类场景。
 *
 * 与单选版共用同一套玻璃视觉：每个选中项各自拥有滑块，
 * 而不是共用一个会滑动的指示器（多选时滑动指示器没有意义）。
 *
 * ```kotlin
 * GlassSegmentedButtonRow(
 *     options = cornerSides,
 *     selectedOptions = shape.sides.toSet(),
 *     onOptionSelected = { side, selected -> ... },
 *     label = { it.Content() },
 * )
 * ```
 */
@Composable
fun <T> GlassSegmentedButtonRow(
    options: List<T>,
    selectedOptions: Set<T>,
    onOptionSelected: (option: T, selected: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> Unit,
    selectedIcon: (@Composable () -> Unit)? = null,
    rowShape: Shape = MaterialTheme.shapes.large,
    buttonShape: Shape = MaterialTheme.shapes.large,
    spacing: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(2.dp),
    buttonHeight: Dp? = null,
    hugContent: Boolean = false,
    rowStyle: GlassStyle = GlassStyle.Regular,
    rowColor: Color = Color.Unspecified,
    selectedStyle: GlassStyle = GlassStyle.Regular,
    selectedColor: Color = TonalCardPaletteDefaults.tonedContainer(MaterialTheme.colorScheme.primaryContainer),
    selectedContentColor: Color = TonalCardPaletteDefaults.tonedContent(MaterialTheme.colorScheme.primaryContainer),
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedColor: Color = Color.Transparent,
    rowBorderWidth: Dp = 0.9.dp,
    buttonBorderWidth: Dp = 0.9.dp,
    enabled: Boolean = true,
) {
    val selectedIndices = remember(options, selectedOptions) {
        options.mapIndexedNotNull { index, option ->
            index.takeIf { option in selectedOptions }
        }.toSet()
    }
    GlassSegmentedButtonRowImpl(
        options = options,
        selectedIndices = selectedIndices,
        isMultiSelect = true,
        enabled = enabled,
        onOptionSelected = { index, selected -> onOptionSelected(options[index], selected) },
        modifier = modifier,
        label = label,
        selectedIcon = selectedIcon,
        rowShape = rowShape,
        buttonShape = buttonShape,
        spacing = spacing,
        contentPadding = contentPadding,
        buttonHeight = buttonHeight,
        hugContent = hugContent,
        rowStyle = rowStyle,
        rowColor = rowColor,
        selectedStyle = selectedStyle,
        selectedColor = selectedColor,
        selectedColorForOption = null,
        selectedContentColor = selectedContentColor,
        unselectedContentColor = unselectedContentColor,
        unselectedColor = unselectedColor,
        rowBorderWidth = rowBorderWidth,
        buttonBorderWidth = buttonBorderWidth,
    )
}

/**
 * 单选 / 多选的共同实现。
 *
 * - 单选（[isMultiSelect] 为 false）：保留滑动并带缩放动画的指示器
 * - 多选（[isMultiSelect] 为 true）：每个选中项各自在按钮下方叠一层玻璃滑块，支持 0 项/多项选中
 */
@Composable
private fun <T> GlassSegmentedButtonRowImpl(
    options: List<T>,
    selectedIndices: Set<Int>,
    isMultiSelect: Boolean,
    enabled: Boolean,
    onOptionSelected: (index: Int, selected: Boolean) -> Unit,
    modifier: Modifier,
    label: @Composable (T) -> Unit,
    selectedIcon: (@Composable () -> Unit)?,
    rowShape: Shape,
    buttonShape: Shape,
    spacing: Dp,
    contentPadding: PaddingValues,
    buttonHeight: Dp?,
    hugContent: Boolean,
    rowStyle: GlassStyle,
    rowColor: Color,
    selectedStyle: GlassStyle,
    selectedColor: Color,
    selectedColorForOption: ((T) -> Color)?,
    selectedContentColor: Color,
    unselectedContentColor: Color,
    unselectedColor: Color,
    rowBorderWidth: Dp,
    buttonBorderWidth: Dp,
) {
    val bgColor = if (rowColor != Color.Unspecified) rowColor
    else MaterialTheme.colorScheme.surfaceContainer
    if (options.isEmpty()) return

    val rowWidthModifier = if (hugContent) Modifier.wrapContentWidth() else Modifier.fillMaxWidth()

    val selectedIndex = selectedIndices.minOrNull()
        ?.coerceIn(0, options.lastIndex) ?: 0
    val currentSelectedOption = options[selectedIndex]
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effectsColorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val animatedSelectedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spatialSpec,
        label = "glassSegmentedButtonRowIndicatorIndex",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (isMultiSelect) selectedColor
        else selectedColorForOption?.invoke(currentSelectedOption) ?: selectedColor,
        animationSpec = effectsColorSpec,
        label = "glassSegmentedButtonRowIndicatorColor",
    )
    val indicatorScale = remember { Animatable(1f) }

    LaunchedEffect(selectedIndices) {
        indicatorScale.snapTo(0.965f)
        indicatorScale.animateTo(
            targetValue = 1f,
            animationSpec = spatialSpec,
        )
    }

    Box(
        modifier = modifier
            .glassSelectionBackground(
                selected = false,
                color = bgColor,
                shape = rowShape,
                borderWidth = rowBorderWidth,
                style = rowStyle,
                enabled = enabled,
            )
            .then(rowWidthModifier),
    ) {
        // 单次自定义 Layout 测量所有按钮与滑动指示器，消除 IntrinsicSize.Min 二次测量与 onGloballyPositioned 状态回写。
        Layout(
            modifier = Modifier
                .padding(contentPadding)
                .then(rowWidthModifier),
            content = {
                if (!isMultiSelect) {
                    Box(
                        modifier = Modifier
                            .layoutId(SEGMENT_INDICATOR_ID)
                            .graphicsLayer {
                                scaleX = indicatorScale.value
                                scaleY = 0.985f + (indicatorScale.value - 0.965f) / 0.035f * 0.015f
                            }
                            .glassSelectionBackground(
                                selected = true,
                                style = selectedStyle,
                                shape = buttonShape,
                                color = indicatorColor,
                                borderWidth = buttonBorderWidth,
                                enabled = enabled,
                            )
                    )
                }

                options.forEachIndexed { index, option ->
                    val isSelected = if (isMultiSelect) {
                        index in selectedIndices
                    } else {
                        index == selectedIndex
                    }
                    GlassSegmentedButton(
                        selected = isSelected,
                        isMultiSelect = isMultiSelect,
                        enabled = enabled,
                        onClick = { onOptionSelected(index, !isSelected) },
                        modifier = if (buttonHeight != null) Modifier.height(buttonHeight) else Modifier,
                        shape = buttonShape,
                        contentHorizontalPadding = if (hugContent) 12.dp else 0.dp,
                        selectedContentColor = selectedContentColor,
                        unselectedContentColor = unselectedContentColor,
                        unselectedColor = unselectedColor,
                        selectedIcon = selectedIcon,
                        selectionLayer = if (isMultiSelect) {
                            {
                                MultiSelectIndicator(
                                    visible = isSelected,
                                    enabled = enabled,
                                    shape = buttonShape,
                                    style = selectedStyle,
                                    color = selectedColorForOption?.invoke(option)
                                        ?: selectedColor,
                                    borderWidth = buttonBorderWidth,
                                )
                            }
                        } else null,
                        label = { label(option) },
                    )
                }
            },
        ) { measurables, constraints ->
            val spacingPx = spacing.roundToPx()
            val indicatorMeasurable = measurables.firstOrNull { it.layoutId == SEGMENT_INDICATOR_ID }
            val buttonMeasurables = measurables.filter { it.layoutId != SEGMENT_INDICATOR_ID }
            val count = buttonMeasurables.size
            if (count == 0) return@Layout layout(0, 0) {}

            val totalSpacing = spacingPx * (count - 1).coerceAtLeast(0)
            val buttonPlaceables = if (hugContent || !constraints.hasBoundedWidth) {
                val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                buttonMeasurables.map { it.measure(looseConstraints) }
            } else {
                val available = (constraints.maxWidth - totalSpacing).coerceAtLeast(0)
                val baseWidth = available / count
                val remainder = available % count
                buttonMeasurables.mapIndexed { idx, measurable ->
                    val itemWidth = baseWidth + if (idx < remainder) 1 else 0
                    measurable.measure(
                        constraints.copy(
                            minWidth = itemWidth,
                            maxWidth = itemWidth,
                            minHeight = 0,
                        )
                    )
                }
            }

            val rowHeight = buttonPlaceables.maxOf { it.height }
            val totalButtonsWidth = buttonPlaceables.sumOf { it.width } + totalSpacing
            val layoutWidth = if (hugContent) {
                totalButtonsWidth.coerceIn(constraints.minWidth, constraints.maxWidth)
            } else {
                constraints.maxWidth.takeIf { constraints.hasBoundedWidth } ?: totalButtonsWidth
            }

            val buttonX = IntArray(count)
            var currentX = 0
            for (i in 0 until count) {
                buttonX[i] = currentX
                currentX += buttonPlaceables[i].width + spacingPx
            }

            val indicatorPlaceable = indicatorMeasurable?.let { measurable ->
                val clamped = animatedSelectedIndex.coerceIn(0f, (count - 1).toFloat())
                val fromIdx = clamped.toInt().coerceIn(0, count - 1)
                val toIdx = (fromIdx + 1).coerceIn(0, count - 1)
                val fraction = clamped - fromIdx
                val indWidth = (
                    buttonPlaceables[fromIdx].width +
                        (buttonPlaceables[toIdx].width - buttonPlaceables[fromIdx].width) * fraction
                    ).roundToInt().coerceAtLeast(0)
                measurable.measure(Constraints.fixed(indWidth, rowHeight))
            }

            layout(layoutWidth, rowHeight) {
                if (indicatorPlaceable != null) {
                    val clamped = animatedSelectedIndex.coerceIn(0f, (count - 1).toFloat())
                    val fromIdx = clamped.toInt().coerceIn(0, count - 1)
                    val toIdx = (fromIdx + 1).coerceIn(0, count - 1)
                    val fraction = clamped - fromIdx
                    val indX = (
                        buttonX[fromIdx] + (buttonX[toIdx] - buttonX[fromIdx]) * fraction
                        ).roundToInt()
                    indicatorPlaceable.placeRelative(indX, 0)
                }
                buttonPlaceables.forEachIndexed { idx, placeable ->
                    val y = (rowHeight - placeable.height) / 2
                    placeable.placeRelative(buttonX[idx], y)
                }
            }
        }
    }
}

/**
 * [GlassSegmentedButtonRow] 的 Material3 对齐命名别名。
 *
 * ```kotlin
 * SingleChoiceGlassSegmentedButtonRow(
 *     options = listOf("A", "B", "C"),
 *     selectedOption = selected,
 *     onOptionSelected = { selected = it },
 *     label = { Text(it) },
 * )
 * ```
 *
 * 参数与 [GlassSegmentedButtonRow] 完全一致 —— 仅命名上对齐
 * Material3 `SingleChoiceSegmentedButtonRow`，便于在 Material3 ↔ Glass
 * 之间切换时零成本迁移。
 */
@Composable
fun <T> SingleChoiceGlassSegmentedButtonRow(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> Unit,
    selectedIcon: (@Composable () -> Unit)? = null,
    rowShape: Shape = MaterialTheme.shapes.large,
    buttonShape: Shape = MaterialTheme.shapes.large,
    spacing: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(2.dp),
    buttonHeight: Dp? = null,
    hugContent: Boolean = false,
    rowStyle: GlassStyle = GlassStyle.Regular,
    rowColor: Color = Color.Unspecified,
    selectedStyle: GlassStyle = GlassStyle.Regular,
    selectedColor: Color = TonalCardPaletteDefaults.tonedContainer(MaterialTheme.colorScheme.primaryContainer),
    selectedColorForOption: ((T) -> Color)? = null,
    selectedContentColor: Color = TonalCardPaletteDefaults.tonedContent(MaterialTheme.colorScheme.primaryContainer),
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedColor: Color = Color.Transparent,
    rowBorderWidth: Dp = 0.9.dp,
    buttonBorderWidth: Dp = 0.9.dp,
    enabled: Boolean = true,
) = GlassSegmentedButtonRow(
    options = options,
    selectedOption = selectedOption,
    onOptionSelected = onOptionSelected,
    modifier = modifier,
    label = label,
    selectedIcon = selectedIcon,
    rowShape = rowShape,
    buttonShape = buttonShape,
    spacing = spacing,
    contentPadding = contentPadding,
    buttonHeight = buttonHeight,
    hugContent = hugContent,
    rowStyle = rowStyle,
    rowColor = rowColor,
    selectedStyle = selectedStyle,
    selectedColor = selectedColor,
    selectedColorForOption = selectedColorForOption,
    selectedContentColor = selectedContentColor,
    unselectedContentColor = unselectedContentColor,
    unselectedColor = unselectedColor,
    rowBorderWidth = rowBorderWidth,
    buttonBorderWidth = buttonBorderWidth,
    enabled = enabled,
)

// ──────────────────────────────────────────────────────────────
//  单个毛玻璃分段按钮
// ──────────────────────────────────────────────────────────────

/**
 * 多选时每个选中按钮各自的玻璃滑块（只做淡入淡出，不做位移动画）。
 */
@Composable
private fun MultiSelectIndicator(
    visible: Boolean,
    enabled: Boolean,
    shape: Shape,
    style: GlassStyle,
    color: Color,
    borderWidth: Dp,
) {
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(effectsSpec) + scaleIn(
            initialScale = 0.96f,
            animationSpec = spatialSpec,
        ),
        exit = fadeOut(effectsSpec) + scaleOut(
            targetScale = 0.96f,
            animationSpec = spatialSpec,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSelectionBackground(
                    selected = true,
                    style = style,
                    shape = shape,
                    color = color,
                    borderWidth = borderWidth,
                    enabled = enabled,
                )
        )
    }
}

// ──────────────────────────────────────────────────────────────
//  单个毛玻璃分段按钮
// ──────────────────────────────────────────────────────────────

/**
 * 单个毛玻璃分段按钮 —— 用于 [GlassSegmentedButtonRow] 内部。
 *
 * - 选中态：玻璃底色绘制在 `Surface` 内容内部，保证点击态/ripple 与形状完全一致
 * - 未选中态：透明，透出外层容器的玻璃效果
 * - 切换时内容颜色平滑过渡
 * - 选中图标带缩放 + 淡入淡出动画
 * - [selectionLayer] 仅多选模式使用：每个选中按钮各自的玻璃滑块
 */
private const val SEGMENT_INDICATOR_ID = "glass_segment_indicator"

/** 单行默认最小高度：内芯胶囊 32.dp（与 GlassSwitch / GlassCustomSlider 激活块齐平），配合外层 2.dp×2 槽边距后整行 36.dp；多行文字或大字号自动增高。 */
private val DefaultSegmentMinHeight = 32.dp
private val DefaultSegmentVerticalPadding = 3.dp

@Composable
private fun GlassSegmentedButton(
    selected: Boolean,
    isMultiSelect: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    contentHorizontalPadding: Dp = 0.dp,
    selectedContentColor: Color = TonalCardPaletteDefaults.tonedContent(MaterialTheme.colorScheme.primaryContainer),
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedColor: Color = Color.Transparent,
    selectedIcon: (@Composable () -> Unit)? = null,
    selectionLayer: (@Composable BoxScope.() -> Unit)? = null,
    label: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedScale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.97f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "glassSegmentedButtonPressedScale",
    )
    val baseContentColor = if (selected) selectedContentColor else unselectedContentColor
    val contentColor by animateColorAsState(
        targetValue = if (enabled) baseContentColor else baseContentColor.copy(alpha = DisabledAlpha),
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "glassSegmentedButtonContentColor",
    )
    val semanticRole = if (isMultiSelect) Role.Checkbox else Role.RadioButton
    val labelStyle = MaterialTheme.typography.labelLarge

    if (selectionLayer == null) {
        Row(
            modifier =
                modifier
                    .defaultMinSize(minHeight = DefaultSegmentMinHeight)
                    .graphicsLayer {
                        scaleX = pressedScale
                        scaleY = pressedScale
                    }
                    .glassSelectionBackground(
                        selected = false,
                        style = GlassStyle.Regular,
                        color = unselectedColor,
                        shape = shape,
                        borderWidth = 0.dp,
                        enabled = enabled,
                    )
                    .clip(shape)
                    .semantics {
                        this.selected = selected
                        this.role = semanticRole
                    }
                    .clickable(
                        enabled = enabled,
                        onClick = onClick,
                        interactionSource = interactionSource,
                        indication = androidx.compose.foundation.LocalIndication.current,
                    )
                    .padding(
                        horizontal = contentHorizontalPadding,
                        vertical = DefaultSegmentVerticalPadding,
                    ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalTextStyle provides labelStyle,
            ) {
                SegmentedButtonContent(
                    selected = selected,
                    selectedIcon = selectedIcon,
                    label = label,
                )
            }
        }
        return
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = DefaultSegmentMinHeight)
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
            }
            .glassSelectionBackground(
                selected = false,
                style = GlassStyle.Regular,
                color = unselectedColor,
                shape = shape,
                borderWidth = 0.dp,
                enabled = enabled,
            )
            .clip(shape)
            .semantics {
                this.selected = selected
                this.role = semanticRole
            }
            .clickable(
                enabled = enabled,
                onClick = onClick,
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
            ),
        contentAlignment = Alignment.Center,
    ) {
        selectionLayer(this)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = contentHorizontalPadding,
                    vertical = DefaultSegmentVerticalPadding,
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalTextStyle provides labelStyle,
            ) {
                SegmentedButtonContent(
                    selected = selected,
                    selectedIcon = selectedIcon,
                    label = label,
                )
            }
        }
    }
}

@Composable
private fun SegmentedButtonContent(
    selected: Boolean,
    selectedIcon: (@Composable () -> Unit)?,
    label: @Composable () -> Unit,
) {
    // 选中态动画图标
    if (selectedIcon != null) {
        val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(effectsSpec) + scaleIn(
                initialScale = 0.6f,
                animationSpec = spatialSpec,
            ),
            exit = fadeOut(effectsSpec) + scaleOut(
                targetScale = 0.6f,
                animationSpec = spatialSpec,
            ),
        ) {
            selectedIcon()
            Spacer(modifier = Modifier.width(4.dp))
        }
    }
    label()
}

