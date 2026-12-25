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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.audio.BrowserSoundCue
import com.wanbaohe.webview.browser.ui.SiteMonogramBadge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun BrowserHomePage(
    state: BrowserState,
    isWideLayout: Boolean,
    onSearchActivate: () -> Unit,
    onCycleSearchEngine: () -> Unit,
    onSiteClick: (String) -> Unit,
    onOpenBookmarks: () -> Unit,
    onStageTapRipple: (normX: Float, normYFromBottom: Float) -> Unit,
    onPlaySound: (BrowserSoundCue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val locale = ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    val presetSites = remember(locale) { BrowserPresetSites.forLocale(locale) }
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val pagePad = AppTheme.dimens.pageHorizontal

    val timeLabel = remember(locale) {
        SimpleDateFormat("HH:mm", locale).format(Date())
    }
    val greetingRes = remember {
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
                .then(if (isWideLayout) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = if (isWideLayout) 780.dp else 540.dp)
                    .fillMaxWidth()
                    .padding(horizontal = pagePad)
                    .padding(
                        top = if (isWideLayout) 44.dp else 64.dp,
                        bottom = if (isWideLayout) 48.dp else 112.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 克制的时间与氛围抬头
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Light),
                    color = scheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(greetingRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    if (state.settings.enablePrivacyMode) {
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

                Spacer(modifier = Modifier.height(if (isWideLayout) 28.dp else 32.dp))

                // 光学英雄搜索胶囊（黄金视觉重心，点击直达搜索）
                GlassSurface(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .clip(ThemeCorners(28.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlaySound(BrowserSoundCue.TAP)
                            onStageTapRipple(0.5f, 0.62f)
                            onSearchActivate()
                        },
                    shape = ThemeCorners(28.dp),
                    style = GlassStyle.Thick,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineSearch,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = scheme.onPrimaryContainer,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.browser_search_or_url),
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        GlassSurface(
                            modifier = Modifier
                                .clip(ThemeCorners(50))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlaySound(BrowserSoundCue.TAP)
                                    onCycleSearchEngine()
                                },
                            shape = ThemeCorners(50),
                            style = GlassStyle.Medium,
                            color = scheme.primaryContainer,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = state.settings.searchEngineName,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // 常用网站无框浮岛矩阵（脱离笨重大卡片嵌套，直接呼吸在光学舞台之上）
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cols = when {
                        maxWidth >= 640.dp -> 8
                        maxWidth >= 460.dp -> 5
                        else -> 4
                    }
                    val itemWidth = (maxWidth - 12.dp * (cols - 1)) / cols
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            justifyContent(FlexJustifyContent.Start)
                            columnGap(12.dp)
                            rowGap(18.dp)
                        },
                    ) {
                        presetSites.forEachIndexed { idx, site ->
                            QuickDialTile(
                                site = site,
                                modifier = Modifier.width(itemWidth.coerceIn(68.dp, 96.dp)),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlaySound(BrowserSoundCue.TAP)
                                    val nx = ((idx % cols) + 0.5f) / cols.toFloat()
                                    onStageTapRipple(nx, 0.42f)
                                    onSiteClick(site.url)
                                },
                            )
                        }
                    }
                }

                // 最近收藏与常访轻量沉淀带
                val recentBookmarks = remember(state.bookmarks) { state.bookmarks.take(4) }
                val recentHistory = remember(state.history) { state.history.take(4) }

                if (recentBookmarks.isNotEmpty() || recentHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(34.dp))
                    RecentShortcutsStrip(
                        bookmarks = recentBookmarks,
                        history = recentHistory,
                        onOpenUrl = { url ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlaySound(BrowserSoundCue.TAP)
                            onSiteClick(url)
                        },
                        onOpenAll = {
                            onPlaySound(BrowserSoundCue.TAP)
                            onOpenBookmarks()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickDialTile(
    site: PresetSite,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(ThemeCorners(18.dp))
            .clickable(onClick = onClick)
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
    onOpenAll: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val useBookmarks = bookmarks.isNotEmpty()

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
                    imageVector = if (useBookmarks) Icons.Outlined.LineBookmark else Icons.Outlined.LineHistory,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = scheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        if (useBookmarks) R.string.browser_bookmarks else R.string.browser_history_records
                    ),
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (useBookmarks) {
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
private fun RecentPillCard(
    url: String,
    favicon: String,
    title: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier
            .widthIn(min = 136.dp, max = 196.dp)
            .clip(ThemeCorners(16.dp))
            .clickable(onClick = onClick),
        shape = ThemeCorners(16.dp),
        style = GlassStyle.Regular,
        color = scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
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
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = url.extractDisplayHost(),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
