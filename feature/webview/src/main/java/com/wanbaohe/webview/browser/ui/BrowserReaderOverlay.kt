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
 */

package com.wanbaohe.webview.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.shifenmiao.webview.browser.ReaderTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.reader.ReaderArticle

/**
 * 原生 Compose 纯净阅读模式：
 * - 零额外 WebView、不破坏前进/后退历史；
 * - 杂志级 680dp 最大行宽 + `LineHeightStyle.Mode.PerLine`；
 * - 支持跟随主题 / 暖纸 / 曜黑三套基底与实时字号缩放。
 */
@Composable
fun BrowserReaderOverlay(
    article: ReaderArticle,
    readerTheme: ReaderTheme,
    fontScale: Float,
    onThemeChange: (ReaderTheme) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val (bgColor, inkColor, subtleColor, quoteTint) = remember(readerTheme, scheme) {
        when (readerTheme) {
            ReaderTheme.SYSTEM -> ReaderPalette(
                bg = scheme.surface,
                ink = scheme.onSurface,
                subtle = scheme.onSurfaceVariant,
                quote = scheme.primaryContainer,
            )
            ReaderTheme.PAPER -> ReaderPalette(
                bg = Color(0xFFF6F1E7),
                ink = Color(0xFF2B2620),
                subtle = Color(0xFF6B6155),
                quote = Color(0xFFEBE2D1),
            )
            ReaderTheme.NIGHT -> ReaderPalette(
                bg = Color(0xFF14161A),
                ink = Color(0xFFE2E5EC),
                subtle = Color(0xFF939AA8),
                quote = Color(0xFF1E222A),
            )
        }
    }

    var showTypographyPanel by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val pagePad = AppTheme.dimens.pageHorizontal

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 极简悬浮式阅读顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = pagePad, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineBook,
                        contentDescription = null,
                        tint = subtleColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = article.siteName.ifBlank { stringResource(R.string.browser_reader_mode) },
                        style = MaterialTheme.typography.labelLarge,
                        color = subtleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassIconButton(
                        onClick = { showTypographyPanel = !showTypographyPanel },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineText,
                            contentDescription = stringResource(R.string.browser_reader_typography),
                            tint = inkColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    GlassIconButton(
                        onClick = onClose,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineClose,
                            contentDescription = stringResource(R.string.browser_close),
                            tint = inkColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // 正文滚动区：navigationBarsPadding 挂在 verticalScroll 外层以遵循 Inset 规范
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(scrollState),
                contentAlignment = Alignment.TopCenter,
            ) {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(horizontal = pagePad + 4.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (article.title.isNotBlank()) {
                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = (24f * fontScale).sp,
                                    lineHeight = (33f * fontScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Proportional,
                                        trim = LineHeightStyle.Trim.None,
                                        mode = LineHeightStyle.Mode.PerLine,
                                    ),
                                ),
                                color = inkColor,
                            )
                        }

                        if (article.byline.isNotBlank() || article.siteName.isNotBlank()) {
                            val meta = listOf(article.siteName, article.byline)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = subtleColor,
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        val bodyStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = (17f * fontScale).sp,
                            lineHeight = (29f * fontScale).sp,
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Proportional,
                                trim = LineHeightStyle.Trim.None,
                                mode = LineHeightStyle.Mode.PerLine,
                            ),
                        )

                        article.blocks.forEach { block ->
                            when (block.type) {
                                "h2" -> Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = (20f * fontScale).sp,
                                        lineHeight = (28f * fontScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = inkColor,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                                "h3" -> Text(
                                    text = block.text,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = (18f * fontScale).sp,
                                        lineHeight = (26f * fontScale).sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = inkColor,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                "quote" -> Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ThemeCorners(14.dp))
                                        .background(quoteTint)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = block.text,
                                        style = bodyStyle,
                                        color = subtleColor,
                                    )
                                }
                                "code" -> Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ThemeCorners(12.dp))
                                        .background(quoteTint)
                                        .padding(14.dp),
                                ) {
                                    Text(
                                        text = block.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = (13.5f * fontScale).sp,
                                            lineHeight = (21f * fontScale).sp,
                                        ),
                                        color = inkColor,
                                    )
                                }
                                "li" -> Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "•",
                                        style = bodyStyle,
                                        color = subtleColor,
                                        modifier = Modifier.width(18.dp),
                                    )
                                    Text(
                                        text = block.text,
                                        style = bodyStyle,
                                        color = inkColor,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                "img" -> if (block.src.isNotBlank()) {
                                    AsyncImage(
                                        model = block.src,
                                        contentDescription = block.text.ifBlank { null },
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(ThemeCorners(14.dp)),
                                    )
                                }
                                else -> Text(
                                    text = block.text,
                                    style = bodyStyle,
                                    color = inkColor,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(64.dp))
                    }
                }
            }
        }

        // 悬浮排版调节面板
        AnimatedVisibility(
            visible = showTypographyPanel,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 60.dp, end = pagePad),
        ) {
            GlassSurface(
                modifier = Modifier
                    .widthIn(min = 260.dp, max = 320.dp)
                    .background(scheme.surfaceContainerLowest, ThemeCorners(20.dp)),
                shape = ThemeCorners(20.dp),
                // 悬浮于正文之上使用不透明实底，避免正文文字透过玻璃底干扰阅读
                style = GlassStyle.None,
                color = scheme.surfaceContainerLowest,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.browser_reader_theme),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant,
                    )
                    GlassSegmentedButtonRow(
                        options = ReaderTheme.entries,
                        selectedOption = readerTheme,
                        onOptionSelected = onThemeChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { theme ->
                            Text(
                                text = when (theme) {
                                    ReaderTheme.SYSTEM -> stringResource(R.string.browser_reader_theme_system)
                                    ReaderTheme.PAPER -> stringResource(R.string.browser_reader_theme_paper)
                                    ReaderTheme.NIGHT -> stringResource(R.string.browser_reader_theme_night)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.browser_text_size),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${(fontScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onPrimaryContainer,
                        )
                    }
                    GlassCustomSlider(
                        value = fontScale,
                        onValueChange = onFontScaleChange,
                        valueRange = 0.85f..1.50f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private data class ReaderPalette(
    val bg: Color,
    val ink: Color,
    val subtle: Color,
    val quote: Color,
)
