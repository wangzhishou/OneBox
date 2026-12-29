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

package com.shifenmiao.webview.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.shifenmiao.interfaces.bookmark.SiteDirectoryEntry
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScan
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTravelExplore
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.audio.BrowserSoundCue
import com.wanbaohe.webview.browser.ui.BrowserSpeedDialEditDialog
import com.wanbaohe.webview.browser.ui.SiteMonogramBadge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun BrowserHomePage(
    state: BrowserState,
    isWideLayout: Boolean,
    isTabHost: Boolean = false,
    onSearchActivate: () -> Unit,
    onCycleSearchEngine: () -> Unit,
    onOpenQrScanner: () -> Unit = {},
    onSaveSpeedDials: (List<CustomSpeedDialItem>?) -> Unit = {},
    onSiteClick: (String) -> Unit,
    onCatalogSiteClick: (SiteDirectoryEntry) -> Unit = { if (it.url.isNotBlank()) onSiteClick(it.url) },
    onOpenBookmarks: (initialSegment: Int) -> Unit,
    onOpenHomeSites: () -> Unit = { onOpenBookmarks(0) },
    onStageTapRipple: (normX: Float, normYFromBottom: Float) -> Unit,
    onPlaySound: (BrowserSoundCue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val locale = ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    val defaultSpeedDials = remember(locale) {
        BrowserPresetSites.forLocale(locale).mapIndexed { idx, s ->
            CustomSpeedDialItem(id = "preset_$idx", title = s.title, url = s.url, faviconUrl = s.faviconUrl)
        }
    }
    val speedDials = state.customSpeedDials ?: defaultSpeedDials
    var editingDial by remember { mutableStateOf<CustomSpeedDialItem?>(null) }
    var showAddDial by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val pagePad = AppTheme.dimens.pageHorizontal
    val lifecycleOwner = LocalLifecycleOwner.current

    var clockTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                clockTick += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // 对齐到下一分钟边界自动走字，停留起始页时 HH:mm 与问候语始终保持实时
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            val delayMs = (60_000L - (now % 60_000L)) + 50L
            delay(delayMs)
            clockTick += 1
        }
    }

    val timeLabel = remember(locale, clockTick) {
        SimpleDateFormat("HH:mm", locale).format(Date())
    }
    val greetingRes = remember(clockTick) {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> R.string.browser_greeting_morning
            in 12..17 -> R.string.browser_greeting_afternoon
            in 18..22 -> R.string.browser_greeting_evening
            else -> R.string.browser_greeting_night
        }
    }

    var stageSize = remember { IntSize(1, 1) }

    SoundEffectOnInteraction(enabled = false) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onSizeChanged { stageSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / stageSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val nyBottom = (1f - offset.y / stageSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onStageTapRipple(nx, nyBottom)
                    }
                }
                // 顶栏已消费 statusBars；容器已避让底栏与导航栏，独立推入态补系统导航栏安全区
                .then(if (isWideLayout || isTabHost) Modifier else Modifier.navigationBarsPadding())
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = if (isWideLayout) 780.dp else 540.dp)
                    .fillMaxWidth()
                    .padding(horizontal = pagePad)
                    .padding(
                        top = when {
                            isWideLayout -> 36.dp
                            isTabHost -> 10.dp
                            else -> 44.dp
                        },
                        bottom = when {
                            isWideLayout -> 40.dp
                            isTabHost -> 24.dp
                            else -> 112.dp
                        },
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 克制的等宽时间刻度与氛围抬头（tnum 杜绝数字抖动）
                Text(
                    text = timeLabel,
                    modifier = Modifier.align(Alignment.Start),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.5).sp,
                    ),
                    color = scheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.Start),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(greetingRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    if (state.settings.enablePrivacyMode && !isTabHost) {
                        GlassSurface(
                            shape = ThemeCorners(50),
                            style = GlassStyle.Medium,
                            color = scheme.tertiaryContainer,
                            borderWidth = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineShield,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = scheme.onTertiaryContainer,
                                )
                                Text(
                                    text = stringResource(R.string.browser_privacy_mode),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isWideLayout) 24.dp else 20.dp))

                // 紧凑搜索胶囊（与首页搜索条比例协调，内嵌轻量扫码与搜索引擎切换）
                val heroSearchShape = ThemeCorners(50)
                val enginePillShape = ThemeCorners(50)
                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .height(44.dp)
                        .glassBackground(
                            style = GlassStyle.Thin,
                            shape = heroSearchShape,
                            color = scheme.surfaceContainer,
                        )
                        .clip(heroSearchShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlaySound(BrowserSoundCue.TAP)
                            onStageTapRipple(0.5f, 0.62f)
                            onSearchActivate()
                        }
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSearch,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.browser_search_or_url),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(ThemeCorners(50))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlaySound(BrowserSoundCue.TAP)
                                onOpenQrScanner()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineScan,
                            contentDescription = stringResource(R.string.browser_scan_qr),
                            modifier = Modifier.size(18.dp),
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .glassBackground(
                                style = GlassStyle.Medium,
                                shape = enginePillShape,
                                color = scheme.primaryContainer,
                                borderWidth = 0.dp,
                            )
                            .clip(enginePillShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlaySound(BrowserSoundCue.TAP)
                                onCycleSearchEngine()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.settings.searchEngineName,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.browser_popular_sites),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = scheme.onSurface,
                    )
                    Row(
                        modifier = Modifier
                            .clip(ThemeCorners(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlaySound(BrowserSoundCue.TAP)
                                showAddDial = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineAddCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = scheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.browser_speed_dial_add),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 常用网站无框浮岛矩阵（支持长按编辑/删除与自由添加自定义站点）
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cols = if (maxWidth >= 640.dp) 8 else 4
                    val gap = 12.dp
                    val displayItems = speedDials
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        displayItems.chunked(cols).forEachIndexed { rowIdx, rowSites ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                rowSites.forEachIndexed { colIdx, site ->
                                    QuickDialTile(
                                        site = site,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onPlaySound(BrowserSoundCue.TAP)
                                            val nx = (colIdx + 0.5f) / cols.toFloat()
                                            onStageTapRipple(nx, 0.42f - rowIdx * 0.08f)
                                            onSiteClick(site.url)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            editingDial = site
                                        },
                                    )
                                }
                                repeat(cols - rowSites.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // 最近收藏与常访轻量沉淀带
                val recentBookmarks = remember(state.bookmarks) { state.bookmarks.take(4) }
                val recentHistory = remember(state.history) {
                    val seen = HashSet<String>()
                    state.history.filter { seen.add(it.url.canonicalHistoryKey()) }.take(4)
                }

                if (recentBookmarks.isNotEmpty() || recentHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(30.dp))
                    RecentShortcutsStrip(
                        bookmarks = recentBookmarks,
                        history = recentHistory,
                        onOpenUrl = { url ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlaySound(BrowserSoundCue.TAP)
                            onSiteClick(url)
                        },
                        onOpenAll = { segment ->
                            onPlaySound(BrowserSoundCue.TAP)
                            onOpenBookmarks(segment)
                        },
                    )
                }

                // 复用首页「网址」Tab 的全量网址导航（云端精选 + 本地网址同源同步）
                if (state.catalogSites.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(28.dp))
                    SiteDirectoryPreviewSection(
                        sites = state.catalogSites,
                        isWideLayout = isWideLayout,
                        onSiteClick = { entry ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlaySound(BrowserSoundCue.TAP)
                            onCatalogSiteClick(entry)
                        },
                        onOpenAll = {
                            onPlaySound(BrowserSoundCue.TAP)
                            onOpenHomeSites()
                        },
                    )
                }
            }
        }

        if (showAddDial || editingDial != null) {
            BrowserSpeedDialEditDialog(
                initialItem = editingDial,
                onSave = { updated ->
                    val currentList = speedDials.toMutableList()
                    val existingIdx = currentList.indexOfFirst { it.id == updated.id }
                    if (existingIdx >= 0) currentList[existingIdx] = updated else currentList.add(updated)
                    onSaveSpeedDials(currentList)
                },
                onDelete = editingDial?.let { target ->
                    {
                        val next = speedDials.filterNot { it.id == target.id }
                        onSaveSpeedDials(next)
                    }
                },
                onDismiss = {
                    showAddDial = false
                    editingDial = null
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickDialTile(
    site: CustomSpeedDialItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(ThemeCorners(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        SiteMonogramBadge(
            url = site.url,
            faviconUrl = site.faviconUrl,
            title = site.title,
            containerSize = 52.dp,
            iconSize = 24.dp,
            cornerRadius = 16.dp,
            style = GlassStyle.Medium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = site.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RecentShortcutsStrip(
    bookmarks: List<BookmarkItem>,
    history: List<HistoryItem>,
    onOpenUrl: (String) -> Unit,
    onOpenAll: (initialSegment: Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val hasBoth = bookmarks.isNotEmpty() && history.isNotEmpty()
    var selectedTab by remember(bookmarks.isNotEmpty(), history.isNotEmpty()) {
        mutableIntStateOf(if (bookmarks.isNotEmpty()) 0 else 1)
    }
    val showingBookmarks = if (hasBoth) selectedTab == 0 else bookmarks.isNotEmpty()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasBoth) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StripSegmentPill(
                        label = stringResource(R.string.browser_bookmarks),
                        icon = Icons.Outlined.LineBookmark,
                        selected = showingBookmarks,
                        onClick = { selectedTab = 0 },
                    )
                    StripSegmentPill(
                        label = stringResource(R.string.browser_history),
                        icon = Icons.Outlined.LineHistory,
                        selected = !showingBookmarks,
                        onClick = { selectedTab = 1 },
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (showingBookmarks) Icons.Outlined.LineBookmark else Icons.Outlined.LineHistory,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            if (showingBookmarks) R.string.browser_bookmarks else R.string.browser_history_records
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(R.string.browser_view_all),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onPrimaryContainer,
                modifier = Modifier
                    .clip(ThemeCorners(10.dp))
                    .clickable { onOpenAll(if (showingBookmarks) 0 else 1) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showingBookmarks) {
                bookmarks.forEach { item ->
                    RecentPillCard(
                        url = item.url,
                        favicon = item.favicon,
                        title = item.title.ifBlank { item.url.extractDisplayHost() },
                        onClick = { onOpenUrl(item.url) },
                    )
                }
            } else {
                history.forEach { item ->
                    RecentPillCard(
                        url = item.url,
                        favicon = item.favicon,
                        title = item.title.ifBlank { item.url.extractDisplayHost() },
                        onClick = { onOpenUrl(item.url) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StripSegmentPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        onClick = onClick,
        shape = ThemeCorners(50),
        style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RecentPillCard(
    url: String,
    favicon: String,
    title: String,
    onClick: () -> Unit,
) {
    val hostKey = remember(url, title) { url.extractDisplayHost().ifBlank { title } }
    val palette = TonalCardPaletteDefaults.forIndex(hostKey.hashCode())
    GlassSurface(
        onClick = onClick,
        modifier = Modifier.widthIn(min = 136.dp, max = 196.dp),
        shape = TonalCardPaletteDefaults.shape,
        style = TonalCardPaletteDefaults.containerStyle,
        color = palette.containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SiteMonogramBadge(
                url = url,
                faviconUrl = favicon,
                title = title,
                containerSize = 30.dp,
                iconSize = 16.dp,
                cornerRadius = 9.dp,
                style = GlassStyle.Thin,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = url.extractDisplayHost(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.descriptionColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 复用首页「网址」Tab 数据的浏览器网址导航区：
 * 支持按分类快速切换，以克制的双列（宽屏三列）紧凑玻璃卡片呈现，点击直达对应网页或离线快照。
 */
@Composable
private fun SiteDirectoryPreviewSection(
    sites: List<SiteDirectoryEntry>,
    isWideLayout: Boolean,
    onSiteClick: (SiteDirectoryEntry) -> Unit,
    onOpenAll: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val categories = remember(sites) {
        sites.mapNotNull { it.categoryName.takeIf { name -> name.isNotBlank() } }.distinct()
    }
    var selectedCategory by remember(categories) { mutableStateOf<String?>(null) }
    val filteredSites = remember(sites, selectedCategory) {
        val base = if (selectedCategory == null) {
            sites
        } else {
            sites.filter { it.categoryName == selectedCategory }
        }
        base.take(if (isWideLayout) 6 else 6)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineTravelExplore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.browser_site_directory),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.browser_view_all),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onPrimaryContainer,
                modifier = Modifier
                    .clip(ThemeCorners(10.dp))
                    .clickable(onClick = onOpenAll)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        if (categories.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryFilterChip(
                    label = stringResource(R.string.browser_view_all),
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                )
                categories.forEach { cat ->
                    CategoryFilterChip(
                        label = cat,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                    )
                }
            }
        }

        val cols = if (isWideLayout) 3 else 2
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            filteredSites.chunked(cols).forEach { rowEntries ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowEntries.forEach { entry ->
                        SiteDirectoryCompactCard(
                            entry = entry,
                            onClick = { onSiteClick(entry) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(cols - rowEntries.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        onClick = onClick,
        shape = ThemeCorners(50),
        style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun SiteDirectoryCompactCard(
    entry: SiteDirectoryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hostKey = remember(entry.url, entry.title) { entry.url.extractDisplayHost().ifBlank { entry.title } }
    val palette = TonalCardPaletteDefaults.forIndex(hostKey.hashCode())
    val subtitle = entry.url.extractDisplayHost().ifBlank { entry.categoryName }
    GlassSurface(
        onClick = onClick,
        modifier = modifier,
        shape = TonalCardPaletteDefaults.shape,
        style = TonalCardPaletteDefaults.containerStyle,
        color = palette.containerColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SiteMonogramBadge(
                url = entry.url,
                faviconUrl = entry.url.toFaviconUrl(),
                title = entry.title,
                iconName = entry.iconName,
                containerSize = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp,
                style = GlassStyle.Thin,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = palette.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.descriptionColor,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 9.sp,
                            maxFontSize = 11.sp,
                            stepSize = 0.5.sp,
                        ),
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
