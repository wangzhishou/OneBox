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

package com.wanbaohe.online.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.shifenmiao.common.components.Avatar
import com.shifenmiao.common.components.CompactSetting
import com.shifenmiao.common.components.blog.BlogTagChips
import com.shifenmiao.core.R
import com.shifenmiao.model.StrapiImage
import com.shifenmiao.model.blog.BlogItem
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoStories
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChatBubble
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.wanbaohe.base.ui.card.TonalCardPalette
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.com.string.TimeFormatter
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.util.Date

@Composable
internal fun PlaygroundCard(
    blog: BlogItem,
    listStyle: ItemListStyle,
    index: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCommentClick: (() -> Unit)? = null,
) {
    val palette = TonalCardPaletteDefaults.forIndex(index)
    if (listStyle == ItemListStyle.Capsule) {
        val pin = if (blog.fixed) stringResource(R.string.pin) else null
        CompactSetting(
            title = blog.title,
            icon = if (blog.fixed) Icons.Outlined.LineStar else Icons.Outlined.LineAutoStories,
            themeIndex = index,
            modifier = if (pin != null) modifier.semantics { stateDescription = pin } else modifier,
            onClick = onClick,
            control = if (onCommentClick != null) {
                {
                    PlaygroundCommentPill(
                        commentCount = blog.commentCount ?: 0,
                        palette = palette,
                        onClick = onCommentClick,
                    )
                }
            } else {
                null
            },
        )
        return
    }

    val cover = blog.picture?.firstOrNull()?.takeIf { it.url.isNotBlank() }
    GlassCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        style = TonalCardPaletteDefaults.containerStyle,
        colors = tintedGlassCardColors(palette.containerColor),
    ) {
        if (listStyle == ItemListStyle.Grid) {
            if (cover != null) {
                PlaygroundCover(
                    image = cover,
                    palette = palette,
                    modifier = Modifier
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp)
                        .fillMaxWidth()
                        .aspectRatio(cover.previewRatio(0.82f, 1.45f)),
                )
            }
            PlaygroundText(
                blog = blog,
                palette = palette,
                waterfall = true,
                showSummary = cover == null,
                onClick = onClick,
                onCommentClick = onCommentClick,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PlaygroundText(
                    blog = blog,
                    palette = palette,
                    waterfall = false,
                    showSummary = true,
                    onClick = onClick,
                    onCommentClick = onCommentClick,
                    modifier = Modifier.weight(1f),
                )
                if (cover != null) {
                    PlaygroundCover(
                        image = cover,
                        palette = palette,
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth(0.28f)
                            .aspectRatio(cover.previewRatio(0.82f, 1.1f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaygroundText(
    blog: BlogItem,
    palette: TonalCardPalette,
    waterfall: Boolean,
    showSummary: Boolean,
    onClick: () -> Unit,
    onCommentClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val typography = MaterialTheme.typography
    val titleStyle = if (waterfall) typography.titleSmallEmphasized else typography.titleMediumEmphasized
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = blog.title,
            style = titleStyle.copy(lineBreak = LineBreak.Heading),
            color = palette.titleColor,
        )
        if (showSummary) {
            blog.summary?.takeIf { it.isNotBlank() }?.let { summary ->
                Text(
                    text = summary,
                    style = typography.bodySmall.copy(lineBreak = LineBreak.Heading),
                    color = palette.descriptionColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (blog.tags.isNotEmpty()) {
                BlogTagChips(tags = blog.tags, onTagClick = { onClick() })
            }
        }
        PlaygroundByline(blog, palette, waterfall, onCommentClick)
    }
}

@Composable
private fun PlaygroundByline(
    blog: BlogItem,
    palette: TonalCardPalette,
    waterfall: Boolean,
    onCommentClick: (() -> Unit)?,
) {
    val name = blog.author?.nickname.orEmpty().ifBlank { stringResource(R.string.default_user_nickname) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (blog.fixed) {
            Icon(
                imageVector = Icons.Outlined.LineStar,
                contentDescription = stringResource(R.string.pin),
                tint = palette.accentColor,
                modifier = Modifier.size(16.dp),
            )
        } else {
            Avatar(username = name, avatar = blog.author?.avatar, size = 18.dp)
        }
        Text(
            text = name,
            modifier = Modifier.weight(1f, fill = waterfall),
            style = MaterialTheme.typography.labelSmall,
            color = palette.supportingContentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        blog.publishedAt?.let { time ->
            Text(
                text = TimeFormatter.formatRelativeTime(
                    date = remember(time) { Date(time) },
                    compactDate = waterfall,
                ),
                modifier = if (waterfall) Modifier else Modifier.padding(start = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = palette.supportingContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onCommentClick != null) {
            PlaygroundCommentPill(
                commentCount = blog.commentCount ?: 0,
                palette = palette,
                onClick = onCommentClick,
            )
        }
    }
}

@Composable
private fun PlaygroundCommentPill(
    commentCount: Int,
    palette: TonalCardPalette,
    onClick: () -> Unit,
) {
    val count = commentCount.coerceAtLeast(0)
    val description = if (count > 0) {
        pluralStringResource(R.plurals.comments_count_format, count, count)
    } else {
        stringResource(R.string.comment)
    }
    Row(
        modifier = Modifier
            .clip(ThemeCorners(50))
            .clickable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.LineChatBubble,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = palette.accentColor,
        )
        if (count > 0) {
            Text(
                text = if (count > 99) "99+" else count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.supportingContentColor,
                maxLines = 1,
            )
        }
    }
}

// 根据原图元数据一次确定占位尺寸，兼顾竖版海报的标题和横版插图。
private fun StrapiImage.previewRatio(minRatio: Float, maxRatio: Float): Float {
    val w = width ?: return 1f
    val h = height ?: return 1f
    if (w <= 0 || h <= 0) return 1f
    return (w.toFloat() / h).coerceIn(minRatio, maxRatio)
}

@Composable
private fun PlaygroundCover(
    image: StrapiImage,
    palette: TonalCardPalette,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val request = remember(context, image.url, image.hash, image.updatedAt) {
        val key = coverCacheKey(image)
        ImageRequest.Builder(context)
            .data(image.url)
            .diskCacheKey(key)
            .memoryCacheKey(key)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    // 只在绘制时用主题色调和封面的白场，切换主题不需要重新解码。
    val scheme = MaterialTheme.colorScheme
    val filter = remember(palette, scheme) {
        val tint = if (scheme.surface.luminance() < 0.5f) {
            lerp(palette.iconContainerColor, scheme.onSurface, 0.68f)
        } else {
            lerp(palette.containerColor, scheme.surface, 0.55f)
        }
        ColorFilter.tint(tint, BlendMode.Modulate)
    }
    var failed by remember(request) { mutableStateOf(false) }
    if (failed) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.LineAutoStories,
                contentDescription = null,
                tint = palette.iconContentColor,
                modifier = Modifier.size(24.dp),
            )
        }
    } else {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = filter,
            modifier = modifier.clip(MaterialTheme.shapes.medium),
            onError = { failed = true },
        )
    }
}

// 签名参数不影响缓存，文件 hash 或更新时间改变时重新加载。
private fun coverCacheKey(image: StrapiImage): String {
    val stableUrl = image.url.substringBefore('#').substringBefore('?')
    val revision = buildString {
        image.hash?.takeIf { it.isNotBlank() }?.let { append(it) }
        val updatedAt = image.updatedAt
        if (updatedAt != null && updatedAt > 0L) {
            if (isNotEmpty()) append('|')
            append(updatedAt)
        }
    }
    return if (revision.isEmpty()) stableUrl else "$stableUrl|$revision"
}

@Composable
internal fun PlaygroundFooter(detailed: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlassTonalButton(
            onClick = onClick,
            shape = OneBoxDesignSystem.pillShape,
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineAddCircleOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.playground_footer_title),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (detailed) {
            Text(
                text = stringResource(R.string.playground_footer_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
