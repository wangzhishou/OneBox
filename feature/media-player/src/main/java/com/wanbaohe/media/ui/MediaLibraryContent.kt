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

package com.wanbaohe.media.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.media.formatMediaDuration
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.NoResults
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.media.R
import com.wanbaohe.media.component.MediaFilter
import com.wanbaohe.media.component.MediaPlayerComponent
import com.wanbaohe.media.component.MediaPlayerUiState
import com.wanbaohe.media.domain.MediaEntry
import com.wanbaohe.media.domain.MediaKind
import com.wanbaohe.media.domain.MediaMetadata
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/**
 * 媒体库页正文（原型"视频库 / 音乐库"）。
 *
 * 数据有两层："全部"是本机媒体库（MediaStore），"最近"是 App 打开过的记录。
 * 没有读媒体权限时只能看最近记录，页面顶部会给一条授权提示；空态按钮直接拉起
 * 系统文件选择器，对应原型里"去添加"。
 *
 * 视频/音频条目按拍摄时间（拿不到就退回修改/打开时间）倒序，并按天分组显示；
 * 筛选胶囊固定在列表上方，滚动几百条时也一直能切"全部/收藏/最近"。
 */
@Composable
fun MediaLibraryContent(
    component: MediaPlayerComponent,
    state: MediaPlayerUiState,
    onAddFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 播放进度每 500ms 改一次 UiState；列表只在真正影响列表的字段变化时重算 O(n)
    val visible = remember(
        state.library,
        state.recentEntries,
        state.favorites,
        state.filter,
    ) { state.visibleLibrary }
    val highlights = remember(
        state.recentEntries,
        state.favorites,
        state.filter,
    ) { state.recentHighlights }
    val recentTitle = stringResource(
        if (state.kind == MediaKind.VIDEO) R.string.media_recent_videos else R.string.media_recent_audio
    )
    val allTitle = stringResource(
        if (state.kind == MediaKind.VIDEO) R.string.media_all_videos else R.string.media_all_audio
    )
    val todayLabel = stringResource(R.string.media_today)
    val yesterdayLabel = stringResource(R.string.media_yesterday)
    val unknownDateLabel = stringResource(R.string.media_unknown_date)
    val locale: Locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateFormat.getDateInstance(DateFormat.MEDIUM, locale) }
    // 右侧日期锚点只到"月"：一天一个锚点在 1000 条列表里太密
    val monthFormat = remember(locale) {
        SimpleDateFormat(
            android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM"),
            locale,
        )
    }
    val groups = remember(visible, state.filter, todayLabel, yesterdayLabel, unknownDateLabel, dateFormat) {
        groupMediaByDay(
            entries = visible,
            filter = state.filter,
            todayLabel = todayLabel,
            yesterdayLabel = yesterdayLabel,
            unknownLabel = unknownDateLabel,
            dateFormat = dateFormat,
        )
    }
    // 日期组之前的 item 数：权限提示 + 最近观看卡片 + "全部视频"标题
    val preGroupItemCount = (if (!state.hasMediaPermission) 1 else 0) +
        (if (highlights.isNotEmpty()) 1 else 0) + 1
    val anchors = remember(groups, preGroupItemCount, monthFormat, unknownDateLabel) {
        buildMediaDateAnchors(
            groups = groups,
            baseItemIndex = preGroupItemCount,
            monthFormatter = monthFormat,
            unknownLabel = unknownDateLabel,
        )
    }
    val listState = rememberLazyListState()
    val activeAnchorIndex by remember(anchors) {
        derivedStateOf {
            anchors.indexOfLast { it.itemIndex <= listState.firstVisibleItemIndex }
                .coerceAtLeast(0)
        }
    }
    val scope = rememberCoroutineScope()
    // 切换筛选后回到顶部，否则会停在上一份列表的中段
    LaunchedEffect(state.filter) { listState.scrollToItem(0) }

    Column(modifier = modifier.fillMaxSize()) {
        if (state.hasLibrary) {
            FilterChips(
                selected = state.filter,
                onSelect = component::setFilter,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp),
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!state.hasMediaPermission) {
                    item {
                        PermissionBanner(onGrant = component::requestMediaPermission)
                    }
                }

                if (!state.hasLibrary) {
                    item {
                        if (state.isLoading) {
                            // 首次读库还没回来时别急着喊"还没有音乐"，否则会闪一下空态
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 120.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        } else {
                            EmptyMediaState(
                                kind = state.kind,
                                isLoading = false,
                                onAdd = onAddFile,
                            )
                        }
                    }
                } else {
                    if (highlights.isNotEmpty()) {
                        item {
                            RecentMediaCard(
                                title = recentTitle,
                                entries = highlights,
                                kind = state.kind,
                                loadArtwork = component::artwork,
                                loadMetadata = component::metadata,
                                onSelect = component::play,
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MediaSectionHeader(
                                title = allTitle,
                                trailing = visible.size.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            if (visible.isNotEmpty()) {
                                TextButton(onClick = component::playAll) {
                                    Text(text = stringResource(R.string.media_play_all))
                                }
                            }
                        }
                    }

                    if (visible.isEmpty()) {
                        item { NoResults() }
                    } else {
                        groups.forEach { group ->
                            item(key = "day-${group.dayStart}") {
                                MediaDateHeader(title = group.title, count = group.entries.size)
                            }
                            items(group.entries, key = { it.uri }) { entry ->
                                MediaListRow(
                                    entry = entry,
                                    kind = state.kind,
                                    isCurrent = entry.uri == state.current?.uri,
                                    isFavorite = entry.uri in state.favorites,
                                    loadArtwork = component::artwork,
                                    loadMetadata = component::metadata,
                                    onClick = { component.play(entry) },
                                    onFavorite = { component.toggleFavorite(entry) },
                                    onShare = { component.share(entry) },
                                    onOpenWith = { component.openWithOtherApp(entry) },
                                )
                            }
                        }
                    }
                }
            }

            if (visible.size > DATE_ANCHOR_MIN_ITEMS && anchors.size > 1) {
                MediaDateAnchorBar(
                    anchors = anchors,
                    activeIndex = activeAnchorIndex,
                    onJump = { anchor ->
                        scope.launch { listState.animateScrollToItem(anchor.itemIndex) }
                    },
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
}

/** 顶部筛选胶囊：全部 / 收藏 / 最近播放。固定显示在列表上方。 */
@Composable
private fun FilterChips(
    selected: MediaFilter,
    onSelect: (MediaFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filters = listOf(
        MediaFilter.ALL to stringResource(R.string.media_filter_all),
        MediaFilter.FAVORITES to stringResource(R.string.media_filter_favorites),
        MediaFilter.RECENT to stringResource(R.string.media_filter_recent),
    )
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(filters, key = { it.first.name }) { (filter, label) ->
            GlassFilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(text = label) },
            )
        }
    }
}

/** 日期分组标题：日期 + 条数。 */
@Composable
private fun MediaDateHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}

/** 没有读媒体权限时的提示：说明当前只能看最近记录，并给一个授权入口。 */
@Composable
private fun PermissionBanner(onGrant: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        style = GlassStyle.Thin,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MediaFolderIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.media_permission_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onGrant) {
                Text(text = stringResource(R.string.media_permission_action))
            }
        }
    }
}

/**
 * 空态：一块圆角玻璃底 + 图标 + 标题/说明 + 主按钮。
 *
 * 图标用文件夹轮廓（原型是"文件夹里有个播放箭头"），在音乐库下换成音符。
 */
@Composable
fun EmptyMediaState(
    kind: MediaKind,
    isLoading: Boolean,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassSurface(
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            style = GlassStyle.Thin,
        ) {
            Box(
                modifier = Modifier.size(160.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (kind == MediaKind.VIDEO) {
                        MediaFolderIcon
                    } else {
                        MediaMusicIcon
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.size(72.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(
                if (kind == MediaKind.VIDEO) {
                    R.string.media_empty_videos_title
                } else {
                    R.string.media_empty_audio_title
                }
            ),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(
                if (kind == MediaKind.VIDEO) {
                    R.string.media_empty_videos_subtitle
                } else {
                    R.string.media_empty_audio_subtitle
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(24.dp))

        GlassButton(
            onClick = onAdd,
            enabled = !isLoading,
        ) {
            Icon(
                imageVector = MediaAddIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.media_add))
        }
    }
}

/**
 * 列表行：缩略图 + 标题/副标题 + 溢出菜单。
 *
 * 整行可点（点开即播）；当前正在播的那一行标题前加一个小播放标记。
 */
@Composable
fun MediaListRow(
    entry: MediaEntry,
    kind: MediaKind,
    isCurrent: Boolean,
    isFavorite: Boolean,
    loadArtwork: suspend (MediaEntry, Int) -> android.graphics.Bitmap?,
    loadMetadata: suspend (MediaEntry) -> MediaMetadata,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onOpenWith: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 媒体库条目已经带 title/时长时就不必再跑 MediaMetadataRetriever
    val needsMetadata = entry.durationMs <= 0L || entry.mediaTitle == null
    val metadata = rememberMediaMetadata(entry, enabled = needsMetadata, load = loadMetadata)
    val typeLabel = stringResource(
        if (kind == MediaKind.VIDEO) R.string.media_video_type else R.string.media_audio_type
    )
    val duration = metadata.durationMs.takeIf { it > 0L } ?: entry.durationMs
    val subtitle = buildString {
        append(metadata.displayArtist(entry.subtitleHint ?: typeLabel))
        if (duration > 0L) {
            append(" · ")
            append(formatMediaDuration(duration))
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassRegular(ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            MediaArtwork(
                entry = entry,
                kind = kind,
                maxSize = 240,
                loadArtwork = loadArtwork,
                modifier = Modifier
                    .width(if (kind == MediaKind.VIDEO) 96.dp else 56.dp)
                    .aspectRatio(if (kind == MediaKind.VIDEO) 1.5f else 1f),
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                iconSize = 22.dp,
            )
            DurationBadge(duration)
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent) {
                    Icon(
                        imageVector = MediaPlayIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = metadata.title?.takeIf { it.isNotBlank() } ?: entry.bestTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        RowOverflowMenu(
            isFavorite = isFavorite,
            onFavorite = onFavorite,
            onShare = onShare,
            onOpenWith = onOpenWith,
        )
    }
}

@Composable
private fun RowOverflowMenu(
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onOpenWith: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = MediaMoreIcon,
                contentDescription = stringResource(R.string.media_more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(
                            if (isFavorite) R.string.media_unfavorite else R.string.media_favorite
                        )
                    )
                },
                leadingIcon = {
                    // 收藏/取消收藏只用一个心形：已收藏时实心高亮，未收藏时空心
                    Icon(
                        imageVector = if (isFavorite) {
                            MediaFavoriteIcon
                        } else {
                            MediaFavoriteBorderIcon
                        },
                        contentDescription = null,
                        tint = if (isFavorite) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            LocalContentColor.current
                        },
                    )
                },
                onClick = {
                    expanded = false
                    onFavorite()
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.media_share)) },
                leadingIcon = {
                    Icon(
                        imageVector = MediaShareIcon,
                        contentDescription = null,
                    )
                },
                onClick = {
                    expanded = false
                    onShare()
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.media_open_with)) },
                leadingIcon = {
                    Icon(
                        imageVector = MediaOpenInNewIcon,
                        contentDescription = null,
                    )
                },
                onClick = {
                    expanded = false
                    onOpenWith()
                },
            )
        }
    }
}

/** 列表超过这么多条才显示右侧日期锚点，短列表没必要占一块浮层 */
private const val DATE_ANCHOR_MIN_ITEMS = 60
