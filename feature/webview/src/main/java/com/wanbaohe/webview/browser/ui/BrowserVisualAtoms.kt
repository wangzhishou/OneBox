/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.webview.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.shifenmiao.webview.R
import com.shifenmiao.webview.browser.FindInPageState
import com.shifenmiao.webview.browser.extractDisplayHost
import com.shifenmiao.webview.browser.monogramChar
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.wanbaohe.base.ui.icon.IconRegistry
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.ExternalAppRequest
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * 统一的站点图标底座：玻璃圆角方框 + 内嵌高清 Favicon，
 * 加载失败或无图标时优雅降级为基于域名 Hash 映射到主题安全容器色的首字母排版徽章，
 * 彻底消灭低清锯齿放大和成排重复地球兜底图。
 */
@Composable
fun SiteMonogramBadge(
    url: String,
    faviconUrl: String,
    title: String = "",
    modifier: Modifier = Modifier,
    iconName: String? = null,
    containerSize: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    cornerRadius: Dp = 14.dp,
    style: GlassStyle = GlassStyle.Regular,
) {
    val scheme = MaterialTheme.colorScheme
    val hostKey = remember(url, title) { url.extractDisplayHost().ifBlank { title } }
    val monogram = remember(hostKey) { hostKey.monogramChar() }
    val bucket = remember(hostKey) { abs(hostKey.hashCode()) % 3 }
    val (bgColor, fgColor) = when (bucket) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    val registeredIcon = remember(iconName) {
        iconName?.takeIf { it.isNotBlank() }?.let { IconRegistry.resolve(it) }
    }

    GlassSurface(
        modifier = modifier.size(containerSize),
        shape = ThemeCorners(cornerRadius),
        style = style,
        color = bgColor,
        borderWidth = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                registeredIcon != null -> {
                    Icon(
                        imageVector = registeredIcon,
                        contentDescription = title.ifBlank { hostKey },
                        modifier = Modifier.size(iconSize),
                        tint = fgColor,
                    )
                }
                faviconUrl.isNotBlank() -> {
                    SubcomposeAsyncImage(
                        model = faviconUrl,
                        contentDescription = title.ifBlank { hostKey },
                        modifier = Modifier
                            .size(iconSize)
                            .clip(ThemeCorners(6.dp)),
                        loading = {
                            MonogramLetter(letter = monogram, tint = fgColor, large = containerSize >= 40.dp)
                        },
                        error = {
                            MonogramLetter(letter = monogram, tint = fgColor, large = containerSize >= 40.dp)
                        },
                    )
                }
                else -> {
                    MonogramLetter(letter = monogram, tint = fgColor, large = containerSize >= 40.dp)
                }
            }
        }
    }
}

@Composable
private fun MonogramLetter(
    letter: String,
    tint: Color,
    large: Boolean,
) {
    val baseStyle = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge
    Text(
        text = letter,
        modifier = Modifier
            .fillMaxSize()
            .wrapContentSize(Alignment.Center),
        style = baseStyle.copy(
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
                mode = LineHeightStyle.Mode.PerLine,
            ),
        ),
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.SemiBold,
        color = tint,
        maxLines = 1,
    )
}

/**
 * 贴合胶囊底缘的光学流光加载条：加载完成自动柔和消散，零高度跳动。
 */
@Composable
fun OpticalProgressLine(
    progress: Float,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) progress.coerceIn(0.06f, 0.96f) else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "optical_progress",
    )
    val animatedAlpha by animateFloatAsState(
        targetValue = if (isLoading && progress < 1f) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "optical_progress_alpha",
    )
    val scheme = MaterialTheme.colorScheme
    val startCol = scheme.primary
    val endCol = scheme.tertiary

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp),
    ) {
        if (animatedAlpha <= 0.01f) return@Canvas
        val w = size.width * animatedProgress
        if (w <= 1f) return@Canvas
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    startCol.copy(alpha = 0.55f * animatedAlpha),
                    startCol.copy(alpha = 0.95f * animatedAlpha),
                    endCol.copy(alpha = 0.95f * animatedAlpha),
                ),
                startX = 0f,
                endX = w,
            ),
            topLeft = Offset.Zero,
            size = Size(w, size.height),
            cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f),
        )
    }
}

/**
 * 页内查找悬浮玻璃胶囊条（支持 IME 避让与匹配计数）。
 */
@Composable
fun FindInPageFloatingBar(
    state: FindInPageState,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state.isActive,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(160)),
        modifier = modifier.imePadding(),
    ) {
        val textState = rememberTextFieldState(initialText = state.query)
        LaunchedEffect(textState.text) {
            val current = textState.text.toString()
            if (current != state.query) {
                onQueryChange(current)
            }
        }
        val scheme = MaterialTheme.colorScheme

        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = ThemeCorners(24.dp),
            // 悬浮于原生 WebView 之上：Compose 液态模糊无法采样 AndroidView，使用稳重容器实底保证高对比清晰度
            style = GlassStyle.None,
            color = scheme.surfaceContainerHigh,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineSearch,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = scheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (textState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.browser_find_in_page_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        state = textState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        onKeyboardAction = { onNext() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.query.isNotBlank()) {
                    val countText = if (state.totalMatches > 0) {
                        "${state.activeMatchOrdinal + 1}/${state.totalMatches}"
                    } else {
                        "0/0"
                    }
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
                GlassIconButton(
                    onClick = onPrev,
                    enabled = state.totalMatches > 0,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineKeyboardArrowUp,
                        contentDescription = stringResource(R.string.browser_find_prev),
                        modifier = Modifier.size(20.dp),
                    )
                }
                GlassIconButton(
                    onClick = onNext,
                    enabled = state.totalMatches > 0,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineKeyboardArrowDown,
                        contentDescription = stringResource(R.string.browser_find_next),
                        modifier = Modifier.size(20.dp),
                    )
                }
                GlassIconButton(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.browser_close),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * 外部 App DeepLink 拦截底部轻提示层：
 * - 强拦截不让 WebView 跳转 `ERR_UNKNOWN_URL_SCHEME`，用低打扰胶囊把打开决定权交回给用户；
 * - 悬浮在可见 WebView 之上采用 `GlassStyle.None` + `surfaceContainerHigh` 实底，杜绝穿透叠字；
 * - 6 秒无操作自动收起，不打断正常阅读。
 */
@Composable
fun ExternalAppPromptBar(
    request: ExternalAppRequest?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(request?.id) {
        if (request != null) {
            delay(6500L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = request != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier,
    ) {
        val current = request ?: return@AnimatedVisibility
        val scheme = MaterialTheme.colorScheme
        val titleText = if (!current.appLabel.isNullOrBlank()) {
            stringResource(R.string.browser_external_app_prompt_named, current.appLabel)
        } else {
            stringResource(R.string.browser_external_app_prompt_generic)
        }

        GlassSurface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = ThemeCorners(22.dp),
            style = GlassStyle.None,
            color = scheme.surfaceContainerHigh,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassSurface(
                    modifier = Modifier.size(34.dp),
                    shape = ThemeCorners(11.dp),
                    style = GlassStyle.None,
                    color = scheme.primaryContainer,
                    borderWidth = 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.LineOpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = scheme.onPrimaryContainer,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${current.scheme}://",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                GlassTonalButton(
                    onClick = onConfirm,
                    style = GlassStyle.None,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.browser_external_app_open),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                GlassIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.browser_close),
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
