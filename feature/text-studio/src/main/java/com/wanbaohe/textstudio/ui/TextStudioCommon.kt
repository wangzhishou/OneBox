/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textstudio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTextFieldVisualPreset
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

@Composable
internal fun rememberStudioSyntaxPalette(): StudioSyntaxPalette {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme) {
        StudioSyntaxPalette(
            keyColor = scheme.onPrimaryContainer,
            stringColor = scheme.onSurface,
            numberColor = scheme.onTertiaryContainer,
            punctuationColor = scheme.onSurfaceVariant,
            jwtHeaderColor = scheme.onPrimaryContainer,
            jwtPayloadColor = scheme.onTertiaryContainer,
            jwtSignatureColor = scheme.onSurfaceVariant,
        )
    }
}

/** 统一柔和圆角内容卡片（无生硬边框，靠 GlassStyle 与背景层次区分）。 */
@Composable
internal fun StudioSectionCard(
    modifier: Modifier = Modifier,
    style: GlassStyle = GlassStyle.Regular,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    verticalSpacing: androidx.compose.ui.unit.Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        style = style,
        shape = ThemeCorners(20.dp),
        borderWidth = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            content = content,
        )
    }
}

/** 卡片标题栏：左侧加粗标题 + 右侧可选动作槽位。 */
@Composable
internal fun StudioCardHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing,
            )
        }
    }
}

/** 卡片右上角圆形柔和玻璃图标按钮（用于粘贴、清空、导入、复制）。 */
@Composable
internal fun StudioCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlassTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shape = ThemeCorners(50),
        style = GlassStyle.Thin,
        glassBorderWidth = 0.dp,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier.size(36.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 卡片内嵌等宽代码/文本编辑框，支持可选底部右侧计数提示与实时语法着色。 */
@Composable
internal fun StudioCodeEditorField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6, maxHeightInLines = 14),
    isError: Boolean = false,
    outputTransformation: OutputTransformation? = null,
    footerText: String? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlassOutlinedTextField(
            state = state,
            placeholder = placeholder?.let { text ->
                {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                lineHeight = 20.sp,
            ),
            lineLimits = lineLimits,
            isError = isError,
            outputTransformation = outputTransformation,
            shape = ThemeCorners(14.dp),
            style = GlassStyle.Thin,
            visualPreset = GlassTextFieldVisualPreset.Quiet,
            glassColor = MaterialTheme.colorScheme.surfaceContainerLow,
            glassBorderWidth = 0.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (!footerText.isNullOrEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 通栏/自适应胶囊主操作按钮（遵循项目 Glass primaryContainer 配色）。 */
@Composable
internal fun StudioPrimaryButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlassButton(
        onClick = onClick,
        enabled = enabled,
        shape = ThemeCorners(50),
        pressedShape = ThemeCorners(20.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 50.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 胶囊次操作按钮（无描边，使用 secondaryContainer 柔和玻璃底）。 */
@Composable
internal fun StudioSecondaryPillButton(
    icon: ImageVector?,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    style: GlassStyle = GlassStyle.Regular,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
) {
    GlassTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = ThemeCorners(50),
        pressedShape = ThemeCorners(18.dp),
        color = containerColor,
        contentColor = contentColor,
        style = style,
        borderWidth = 0.dp,
        contentPadding = contentPadding,
        modifier = modifier.heightIn(min = 44.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 轻量无边框胶囊筛选/选项芯片。 */
@Composable
internal fun StudioPillChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    GlassFilterChip(
        selected = selected,
        onClick = onClick,
        shape = ThemeCorners(50),
        glassBorderWidth = 0.dp,
        style = GlassStyle.Regular,
        leadingIcon = leadingIcon?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
    )
}

/** 标签 + GlassSwitch 紧凑行，整行可点击切换。 */
@Composable
internal fun StudioLabelSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(ThemeCorners(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(start = 6.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        GlassSwitch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

/** 卡片底部的轻量图标+文字平铺操作项（如格式化页「粘贴 / 导入文件 / 复制 / 分享」）。 */
@Composable
internal fun StudioQuickActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    Row(
        modifier = modifier
            .clip(ThemeCorners(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 小胶囊语义标签（如 JWT 的 Header/Payload 标签、正则匹配数徽标）。 */
@Composable
internal fun StudioBadgePill(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        style = GlassStyle.Regular,
        color = containerColor,
        shape = ThemeCorners(50),
        borderWidth = 0.dp,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
internal fun StudioButtonContent(
    icon: ImageVector,
    label: String,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
    )
    Spacer(Modifier.width(6.dp))
    Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun StudioErrorBanner(
    message: String?,
    modifier: Modifier = Modifier,
) {
    if (message.isNullOrBlank()) return
    GlassSurface(
        style = GlassStyle.Regular,
        color = MaterialTheme.colorScheme.errorContainer,
        shape = ThemeCorners(14.dp),
        borderWidth = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineError,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
internal fun StudioKeyValueRow(
    label: String,
    value: String,
    onCopy: (String) -> Unit,
    monospace: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = if (monospace) {
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        GlassIconButton(
            onClick = { onCopy(value) },
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineCopy,
                contentDescription = stringResource(R.string.copy),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun StudioResultCard(
    title: String,
    content: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StudioSectionCard(modifier = modifier) {
        StudioCardHeader(title = title) {
            StudioCircleIconButton(
                icon = Icons.Outlined.LineCopy,
                contentDescription = stringResource(R.string.copy),
                onClick = onCopy,
            )
        }
        GlassSurface(
            style = GlassStyle.Thin,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = ThemeCorners(14.dp),
            borderWidth = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 20.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

internal fun TextFieldState.replaceAll(newText: String) {
    setTextAndPlaceCursorAtEnd(newText)
}
