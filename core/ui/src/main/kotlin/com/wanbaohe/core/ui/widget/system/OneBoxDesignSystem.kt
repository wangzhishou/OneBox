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

package com.wanbaohe.core.ui.widget.system

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.theme.DisabledAlpha
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.bottomBarBackground
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassMedium
import com.wanbaohe.core.ui.widget.modifier.AutoCircleShape
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction

@Immutable
object OneBoxDesignSystem {
    val screenPadding: Dp
        @Composable
        get() = AppTheme.dimens.pageHorizontal
    val screenTopSpacing: Dp = 12.dp
    val sectionSpacing: Dp = 20.dp
    val blockSpacing: Dp = 16.dp
    val itemSpacing: Dp = 12.dp
    /** 设置类列表行间距：比 [itemSpacing] 松，因为每行都带副标题，挤在一起读不清 */
    val settingRowSpacing: Dp = 24.dp
    val compactSpacing: Dp = 8.dp
    val microSpacing: Dp = 4.dp
    /** 折叠/展开与详情进入类箭头统一尺寸（不含顶栏返回/前进、日历翻页与音视频播放控制箭头）。 */
    val chevronSize: Dp = 14.dp

    val cardPadding: Dp
        @Composable
        get() = AppTheme.dimens.cardContentPadding
    val listItemHorizontalPadding: Dp = 12.dp
    val listItemVerticalPadding: Dp = 16.dp

    /** 卡片、列表、输入框等标准圆角；实际渲染经 AutoCornersShape 随主题滑杆缩放到 0dp 矩形。 */
    val mediumRadius: Dp = 16.dp
    /** 次一级圆角，用于按压形变目标态与紧凑容器，同样随主题滑杆缩放到 0dp 矩形。 */
    val smallRadius: Dp = 12.dp
    /**
     * 比统一圆角再大一档。弹窗走 Material extraLarge，底部浮层走 ShapeDefaults.extremeLarge，
     * 不跟 [mediumRadius]。
     */
    val largeRadius: Dp = 20.dp
    val pillRadius: Dp = 50.dp

    val sectionCardShape: Shape
        @Composable get() = AutoCornersShape(mediumRadius)
    val listRowShape: Shape
        @Composable get() = AutoCornersShape(mediumRadius)
    val compactBadgeShape: Shape
        @Composable get() = AutoCornersShape(mediumRadius)
    val pillShape: Shape
        @Composable get() = AutoCircleShape()
    /**
     * 全项目 chip 统一圆角：和卡片/列表行的 16.dp 对齐。
     * chip 高度通常只有 28-32dp，16.dp 圆角在实际渲染时已接近胶囊，
     * 比 M3 默认的 shapes.small(8.dp) 更贴合项目其它圆角组件。
     */
    val chipShape: Shape
        @Composable get() = AutoCornersShape(mediumRadius)

    val toolbarGlassStyle: GlassStyle = GlassStyle.Medium
    val navigationGlassStyle: GlassStyle = GlassStyle.Regular
    val drawerGlassStyle: GlassStyle = GlassStyle.Medium
    val sectionGlassStyle: GlassStyle = GlassStyle.Regular
    val rowGlassStyle: GlassStyle = GlassStyle.Thin
}

/**
 * 全应用统一分组（Section）标题：遵循 Material 3 1.5 / Expressive 分组列表基线，
 * 统一采用 `titleSmallEmphasized`（14sp SemiBold）+ `onSurfaceVariant` 与自然大小写（Sentence case），
 * 视觉退后一步把重心留给卡片与列表内容。
 */
@Composable
fun OneBoxSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (trailing == null) {
        if (supporting.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = titleColor,
                modifier = modifier,
            )
        } else {
            Column(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = titleColor,
                )
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = titleColor,
                )
                if (!supporting.isNullOrBlank()) {
                    Text(
                        text = supporting,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing()
        }
    }
}

@Composable
fun OneBoxSectionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentPadding: PaddingValues = PaddingValues(OneBoxDesignSystem.cardPadding),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

@Composable
fun OneBoxLeadingIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp, minWidth = 40.dp)
            .glassMedium(
                color = containerColor,
                shape = OneBoxDesignSystem.compactBadgeShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.Center)
                .size(20.dp),
            tint = iconTint,
        )
    }
}

@Composable
fun OneBoxThemedIconBadge(
    icon: ImageVector,
    themeIndex: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (Math.floorMod(themeIndex, 4)) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        2 -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.surfaceContainer to colors.onSurfaceVariant
    }
    OneBoxLeadingIconBadge(
        icon = icon,
        modifier = modifier,
        containerColor = TonalCardPaletteDefaults.tonedContainer(container),
        iconTint = TonalCardPaletteDefaults.tonedContent(content),
    )
}

@Composable
fun OneBoxListItem(
    headlineContent: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    colors: ListItemColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
    subtitle: (@Composable ColumnScope.() -> Unit)? = null,
    supportingContent: (@Composable ColumnScope.() -> Unit)? = null,
    leadingContent: (@Composable BoxScope.() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    contained: Boolean = false,
    selected: Boolean = false,
    shape: Shape = OneBoxDesignSystem.listRowShape,
) {
    val contentModifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 64.dp)
        .padding(
            horizontal = OneBoxDesignSystem.listItemHorizontalPadding,
            vertical = OneBoxDesignSystem.listItemVerticalPadding,
        )

    val content: @Composable RowScope.() -> Unit = {
        if (leadingContent != null) {
            Box(content = leadingContent)
        }
        if (leadingContent != null) {
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier.size(OneBoxDesignSystem.compactSpacing)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
        ) {
            headlineContent()
            subtitle?.invoke(this)
            supportingContent?.invoke(this)
        }
        if (trailingContent != null) {
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier.size(OneBoxDesignSystem.compactSpacing)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing),
                verticalAlignment = Alignment.CenterVertically,
                content = trailingContent,
            )
        }
    }

    if (contained) {
        val surfaceColor = if (selected) {
            colors.selectedContainerColor
        } else {
            colors.containerColor
        }
        val surfaceStyle = if (selected) GlassStyle.Regular else OneBoxDesignSystem.rowGlassStyle
        if (onClick != null) {
            GlassSurface(
                modifier = modifier.fillMaxWidth(),
                onClick = onClick,
                style = surfaceStyle,
                shape = shape,
                color = surfaceColor,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = contentModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        } else {
            GlassSurface(
                modifier = modifier.fillMaxWidth(),
                style = surfaceStyle,
                shape = shape,
                color = surfaceColor,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = contentModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .clip(shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(
                    horizontal = OneBoxDesignSystem.listItemHorizontalPadding,
                    vertical = OneBoxDesignSystem.listItemVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * 分组卡片内的行分隔线。
 *
 * 「我的」页刻意不用它 —— 那页的卡片靠底色区分行, 画线反而显脏, 不要给 ProfileScreen 加回来。
 */
@Composable
fun OneBoxGroupDivider(
    modifier: Modifier = Modifier,
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.surfaceContainer,
    )
}

/** [TextFieldState] 版本的标准输入框，遵循 Compose 1.13 状态驱动输入规范。 */
@Composable
fun OneBoxOutlinedTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    textStyle: TextStyle = androidx.compose.material3.LocalTextStyle.current,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    GlassOutlinedTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        label = label,
        placeholder = placeholder,
        supportingText = supportingText,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        isError = isError,
        lineLimits = lineLimits,
        textStyle = textStyle,
        shape = OneBoxDesignSystem.listRowShape,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
    )
}

@Deprecated(
    message = "请优先迁移到基于 TextFieldState 的 OneBoxOutlinedTextField 重载",
)
@Composable
fun OneBoxOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    readOnly: Boolean = false,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    textStyle: androidx.compose.ui.text.TextStyle = androidx.compose.material3.LocalTextStyle.current,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions =
        androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions =
        androidx.compose.foundation.text.KeyboardActions.Default,
) {
    GlassOutlinedTextField(
        modifier = modifier,
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        supportingText = supportingText,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        isError = isError,
        readOnly = readOnly,
        singleLine = singleLine,
        textStyle = textStyle,
        maxLines = maxLines,
        minLines = minLines,
        shape = OneBoxDesignSystem.listRowShape,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
    )
}

/**
 * 全应用统一的胶囊按钮 [OneBoxPillButton]。
 *
 * 对话框、底部面板里的「确认 / 取消 / 危险操作」都必须走这一份实现，
 * 不要再各自拼 `Row + glass` 背景 —— 否则圆角、图标大小、间距会各写各的，
 * 出现同一个 App 里两套按钮样式的割裂感。
 *
 * @param leadingIcon 可选前置图标（16dp 由调用方自行约束，见 [OneBoxButtonIcon]）
 * @param glassStyle 玻璃层级（默认 [GlassStyle.Medium]，与历史样式一致）；
 *   品牌色按钮传 [GlassStyle.None] 保持实底，否则关掉玻璃时品牌色会被平涂降级洗淡（白字对比度不够）
 */
/**
 * 胶囊按钮默认玻璃浓度，允许编辑器底栏等局部容器统一提升主操作按钮（保存/导出）浓度。
 */
val LocalPillButtonGlassStyle = staticCompositionLocalOf { GlassStyle.Medium }

@Composable
fun OneBoxPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
    textAutoSize: TextAutoSize? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    glassStyle: GlassStyle = LocalPillButtonGlassStyle.current,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val baseShape = OneBoxDesignSystem.pillShape
    val pressedShape = AutoCornersShape(OneBoxDesignSystem.smallRadius)
    val animatedShape = shapeByInteraction(
        shape = baseShape,
        pressedShape = pressedShape,
        interactionSource = interactionSource,
        enabled = enabled,
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 40.dp)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .glassBackground(
                style = glassStyle,
                color = containerColor,
                shape = animatedShape,
                borderWidth = 0.dp,
                blurRadius = 28.dp,
            )
            .clip(animatedShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            leadingIcon?.let {
                it()
                Spacer(modifier = Modifier.size(OneBoxDesignSystem.compactSpacing))
            }
            Text(
                text = text,
                style = textStyle.copy(color = contentColor),
                maxLines = if (textAutoSize == null) Int.MAX_VALUE else 1,
                // 自动降字号仍放不下时（极窄屏 + 长语种）用省略号收尾, 不要硬裁半个字
                overflow = if (textAutoSize == null) TextOverflow.Clip else TextOverflow.Ellipsis,
                autoSize = textAutoSize,
            )
        }
    }
}

/** 胶囊按钮里的标准图标尺寸，避免每个调用方各写一个 12/16/18.dp */
@Composable
fun OneBoxButtonIcon(
    imageVector: ImageVector,
    contentDescription: String? = null,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        modifier = Modifier.size(16.dp),
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
    )
}

@Composable
fun OnePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    /** 传了就不折行：按可用宽度自动降字号（底部操作栏等宽度受限的场景） */
    textAutoSize: TextAutoSize? = null,
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        textAutoSize = textAutoSize,
        leadingIcon = leadingIcon?.let { icon ->
            {
                OneBoxButtonIcon(
                    icon,
                    tint = if (iconTint == Color.Unspecified) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        iconTint
                    },
                )
            }
        },
    )
}

@Composable
fun OneSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    /** 传了就不折行：按可用宽度自动降字号（底部操作栏等宽度受限的场景） */
    textAutoSize: TextAutoSize? = null,
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        textAutoSize = textAutoSize,
        leadingIcon = leadingIcon?.let { icon ->
            {
                OneBoxButtonIcon(
                    icon,
                    tint = if (iconTint == Color.Unspecified) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        iconTint
                    },
                )
            }
        },
    )
}

@Composable
fun OneBoxDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    textAutoSize: TextAutoSize? = null,
) {
    OneBoxPillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        textAutoSize = textAutoSize,
        leadingIcon = leadingIcon?.let { icon ->
            { OneBoxButtonIcon(icon, tint = MaterialTheme.colorScheme.onErrorContainer) }
        },
    )
}

@Composable
fun OneBoxBottomActionBar(
    primaryText: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryText: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    primaryEnabled: Boolean = true,
    secondaryEnabled: Boolean = true,
    extraActions: (@Composable RowScope.() -> Unit)? = null,
    dangerText: String? = null,
    onDangerClick: (() -> Unit)? = null,
    dangerEnabled: Boolean = true,
    primaryIcon: ImageVector? = null,
    secondaryIcon: ImageVector? = null,
    dangerIcon: ImageVector? = null,
    /** 未指定时图标跟随按钮文字色。扫一扫等处可改成和关闭按钮一样的 onSurfaceVariant。 */
    primaryIconTint: Color = Color.Unspecified,
    secondaryIconTint: Color = Color.Unspecified,
    /** false 表示外层（BaseScreen）已经加过导航栏内边距，避免叠两次 */
    applyNavigationBarsPadding: Boolean = true,
) {
    // 底部栏永远单行：遵循 M3 按钮字阶 labelLarge（14sp），小语种长文案按可用宽度降字号
    val actionLabelStyle = MaterialTheme.typography.labelLarge
    val actionLabelAutoSize = remember(actionLabelStyle.fontSize) {
        val maxSize = actionLabelStyle.fontSize.takeIf { it.isSpecified } ?: 14.sp
        val minSize = 11.sp
        TextAutoSize.StepBased(
            minFontSize = if (maxSize > minSize) minSize else maxSize,
            maxFontSize = maxSize,
            stepSize = 0.5.sp,
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .bottomBarBackground(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (applyNavigationBarsPadding) {
                        // 键盘弹出时由外层 imePadding 托起，排除 ime 避免键盘上方多垫一条导航栏空隙。
                        Modifier.windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                    } else {
                        Modifier
                    }
                )
                .padding(
                    horizontal = OneBoxDesignSystem.screenPadding,
                    vertical = OneBoxDesignSystem.compactSpacing,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                extraActions?.invoke(this)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 危险操作放「取消」左侧, 与保存/取消同排, 比正文里全宽按钮更醒目
                if (!dangerText.isNullOrBlank() && onDangerClick != null) {
                    OneBoxDangerButton(
                        text = dangerText,
                        onClick = onDangerClick,
                        enabled = dangerEnabled,
                        leadingIcon = dangerIcon,
                        textAutoSize = actionLabelAutoSize,
                    )
                }
                if (!secondaryText.isNullOrBlank() && onSecondaryClick != null) {
                    OneSecondaryButton(
                        text = secondaryText,
                        onClick = onSecondaryClick,
                        enabled = secondaryEnabled,
                        leadingIcon = secondaryIcon,
                        iconTint = secondaryIconTint,
                        textAutoSize = actionLabelAutoSize,
                    )
                }
                OnePrimaryButton(
                    text = primaryText,
                    onClick = onPrimaryClick,
                    enabled = primaryEnabled,
                    leadingIcon = primaryIcon,
                    iconTint = primaryIconTint,
                    textAutoSize = actionLabelAutoSize,
                )
            }
        }
    }
}
