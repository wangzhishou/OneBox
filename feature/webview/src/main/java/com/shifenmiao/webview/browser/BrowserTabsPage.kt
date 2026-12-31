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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFilterFrames
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTab
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.audio.BrowserSoundCue
import com.wanbaohe.webview.browser.stage.BrowserStageCardSpec
import com.wanbaohe.webview.browser.stage.BrowserStageProtocol
import com.wanbaohe.webview.browser.ui.SiteMonogramBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 空间化标签页管理：
 * - 支持 OpenGL ES 3.0 「3D 光学玻璃画廊」（手机竖屏弧面栈 / Pad 横屏扇面展台）与高效多列缩略图网格一键切换；
 * - 卡片顶部标题与关闭按钮由 Compose 按 3D→2D 精确投影叠加，保证锐利字形、大字体弹性与无障碍可读；
 * - 全部关闭带确认弹窗，单条关闭支持底部 4 秒撤销条。
 */
@Composable
fun BrowserTabsPage(
    component: BrowserComponent,
    isWideLayout: Boolean,
    isTabHost: Boolean = false,
    onStartNewTabSearch: () -> Unit = { component.addTab() },
    modifier: Modifier = Modifier,
) {
    val state by component.state.collectAsState()
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val pagePad = AppTheme.dimens.pageHorizontal

    var showCloseAllConfirm by remember { mutableStateOf(false) }
    val use3dDeck = state.settings.tabViewMode == TabViewMode.DECK_3D
    val visibleTabs = state.openedTabs

    // 4 秒后自动收起撤销关闭条
    LaunchedEffect(state.lastClosedTab?.id) {
        if (state.lastClosedTab != null) {
            delay(4000L)
            component.dismissUndoBanner()
        }
    }

    SoundEffectOnInteraction(enabled = false) {
        Box(
            modifier = modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 顶栏：标题 + 右对齐 FlexBox 操作组
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = pagePad, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.browser_tabs),
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface,
                        )
                        if (visibleTabs.isNotEmpty()) {
                            GlassSurface(
                                shape = ThemeCorners(50),
                                style = GlassStyle.Medium,
                                color = scheme.primaryContainer,
                                borderWidth = 0.dp,
                            ) {
                                Text(
                                    text = visibleTabs.size.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            justifyContent(FlexJustifyContent.End)
                            columnGap(8.dp)
                            rowGap(6.dp)
                        },
                    ) {
                        if (visibleTabs.isNotEmpty()) {
                            GlassIconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    component.toggleTabViewMode()
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = if (use3dDeck) Icons.Outlined.LineGridOn else Icons.Outlined.LineFilterFrames,
                                    contentDescription = stringResource(
                                        if (use3dDeck) R.string.browser_tabs_view_grid else R.string.browser_tabs_view_3d
                                    ),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            GlassTonalButton(
                                onClick = { showCloseAllConfirm = true },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineDeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.browser_close_all),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                        GlassTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStartNewTabSearch()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineAddCircleOutline,
                                contentDescription = stringResource(R.string.browser_new_tab),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.browser_new_short),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                // 主舞台：仅展示已打开网页的有效标签；无打开网页时呈干净空态，不再显示空白占位卡
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (visibleTabs.isEmpty()) {
                        EmptyTabsView(onAddTab = onStartNewTabSearch)
                    } else if (use3dDeck) {
                        Spatial3DTabDeck(
                            tabs = visibleTabs,
                            activeTabId = state.activeTabId,
                            thumbnailRevision = state.thumbnailRevision,
                            isWideLayout = isWideLayout,
                            component = component,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        TabThumbnailGrid(
                            tabs = visibleTabs,
                            activeTabId = state.activeTabId,
                            thumbnailRevision = state.thumbnailRevision,
                            component = component,
                            isWideLayout = isWideLayout,
                            isTabHost = isTabHost,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            // 误关标签撤销条
            AnimatedVisibility(
                visible = state.lastClosedTab != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = pagePad,
                        end = pagePad,
                        bottom = 16.dp,
                    ),
            ) {
                val closed = state.lastClosedTab
                if (closed != null) {
                    GlassSurface(
                        shape = ThemeCorners(20.dp),
                        style = GlassStyle.Dense,
                        color = scheme.surfaceContainer,
                        borderWidth = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.browser_tab_closed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            GlassTonalButton(onClick = { component.undoCloseTab() }) {
                                Icon(
                                    imageVector = Icons.Outlined.LineUndo,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.browser_undo))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCloseAllConfirm) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showCloseAllConfirm = false },
            title = { Text(stringResource(R.string.browser_close_all)) },
            text = { Text(stringResource(R.string.browser_close_all_confirm)) },
            confirmButton = {
                GlassTonalButton(
                    onClick = {
                        showCloseAllConfirm = false
                        component.closeAllTabs()
                    },
                ) {
                    Text(stringResource(R.string.browser_confirm))
                }
            },
            dismissButton = {
                GlassTonalButton(onClick = { showCloseAllConfirm = false }) {
                    Text(stringResource(R.string.browser_cancel))
                }
            },
        )
    }
}

@Composable
private fun Spatial3DTabDeck(
    tabs: List<BrowserTab>,
    activeTabId: String?,
    thumbnailRevision: Long,
    isWideLayout: Boolean,
    component: BrowserComponent,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val activeIdx = remember(tabs, activeTabId) {
        tabs.indexOfFirst { it.id == activeTabId }.coerceAtLeast(0)
    }
    var scrollIndex by remember(tabs.size) { mutableFloatStateOf(activeIdx.toFloat().coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())) }
    var lastTickIndex by remember { mutableIntStateOf(activeIdx) }
    var dragDismissTabId by remember { mutableStateOf<String?>(null) }
    var dragDismissOffset by remember { mutableFloatStateOf(0f) }
    var slotMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    // 异步把缩略图烘焙为 4×3 RGBA 图集上传至 OpenGL ES 3.0
    LaunchedEffect(tabs.map { it.id }, thumbnailRevision) {
        val uploaded = withContext(Dispatchers.IO) {
            BrowserStageProtocol.uploadThumbnailAtlas(
                controller = component.stageController,
                tabIds = tabs.map { it.id },
                store = component.thumbnailStore,
            )
        }
        slotMap = uploaded
    }

    val windowSize = LocalWindowInfo.current.containerSize
    val fullW = windowSize.width.toFloat().coerceAtLeast(1f)
    val fullH = windowSize.height.toFloat().coerceAtLeast(1f)
    val glAspect = (fullW / fullH).coerceAtLeast(0.35f)
    var deckOriginX by remember { mutableFloatStateOf(0f) }
    var deckOriginY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                deckOriginX = pos.x
                deckOriginY = pos.y
            }
            .pointerInput(tabs, isWideLayout) {
                detectDragGestures(
                    onDragEnd = {
                        val targetId = dragDismissTabId
                        if (targetId != null && abs(dragDismissOffset) > 0.34f) {
                            val dir = if (dragDismissOffset >= 0f) 1f else -1f
                            BrowserStageProtocol.spawnDismissMotes(
                                controller = component.stageController,
                                ndcX = dir * 0.45f,
                                ndcY = 0f,
                                vx = dir * 1.4f,
                                vy = 0.25f,
                                color = scheme.onPrimaryContainer,
                            )
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            component.closeTab(targetId)
                        }
                        dragDismissTabId = null
                        dragDismissOffset = 0f
                        // 吸附到最近卡片
                        scrollIndex = scrollIndex.roundToInt()
                            .coerceIn(0, (tabs.size - 1).coerceAtLeast(0)).toFloat()
                    },
                    onDragCancel = {
                        dragDismissTabId = null
                        dragDismissOffset = 0f
                    },
                ) { change, dragAmount ->
                    change.consume()
                    val focusedIdx = scrollIndex.roundToInt().coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                    val focusedTab = tabs.getOrNull(focusedIdx)

                    if (isWideLayout) {
                        // Pad 横屏：左右滑动浏览 3D 扇面，上滑抛离关闭
                        if (abs(dragAmount.y) > abs(dragAmount.x) * 1.3f && dragAmount.y < 0f && focusedTab != null) {
                            dragDismissTabId = focusedTab.id
                            dragDismissOffset += (-dragAmount.y / size.height.coerceAtLeast(1)) * 1.6f
                        } else {
                            val delta = -dragAmount.x / (size.width.coerceAtLeast(1) * 0.42f)
                            scrollIndex = (scrollIndex + delta).coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
                        }
                    } else {
                        // 手机竖屏：上下滑动浏览 3D 弧面叠层，左右滑抛离关闭当前焦点卡
                        if (abs(dragAmount.x) > abs(dragAmount.y) * 1.25f && focusedTab != null) {
                            dragDismissTabId = focusedTab.id
                            dragDismissOffset += (dragAmount.x / size.width.coerceAtLeast(1)) * 1.35f
                        } else {
                            val delta = -dragAmount.y / (size.height.coerceAtLeast(1) * 0.36f)
                            scrollIndex = (scrollIndex + delta).coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
                        }
                    }
                    val snapped = scrollIndex.roundToInt()
                    if (snapped != lastTickIndex) {
                        lastTickIndex = snapped
                        val pan = ((snapped - scrollIndex) * 0.6f).coerceIn(-0.8f, 0.8f)
                        component.playSound(BrowserSoundCue.TAB_TICK, pan)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            },
    ) {
        val cardSpecs = remember(tabs, activeTabId, scrollIndex, dragDismissTabId, dragDismissOffset, slotMap, isWideLayout, scheme) {
            val buckets = listOf(scheme.primary, scheme.secondary, scheme.tertiary)
            tabs.mapIndexedNotNull { idx, tab ->
                val rel = idx - scrollIndex
                if (abs(rel) > 3.2f) return@mapIndexedNotNull null
                val isDismissing = tab.id == dragDismissTabId
                val dismissShift = if (isDismissing) dragDismissOffset else 0f
                val accent = buckets[abs(tab.id.hashCode()) % buckets.size]
                val isActive = tab.id == activeTabId

                if (isWideLayout) {
                    // Pad 横屏：宽幅 3D 弧形扇面展台（严格居于顶栏之下）
                    val cardW = 0.72f
                    val cardH = 0.96f
                    BrowserStageCardSpec(
                        tabId = tab.id,
                        x = rel * 0.68f,
                        y = -0.11f - abs(rel) * 0.04f + dismissShift * 1.25f,
                        z = -abs(rel) * 0.42f,
                        width = cardW,
                        height = cardH,
                        rotX = -dismissShift * 0.32f,
                        rotY = (-rel * 0.24f).coerceIn(-0.52f, 0.52f),
                        rotZ = 0f,
                        scale = (1f - abs(rel) * 0.08f).coerceAtLeast(0.74f),
                        alpha = (1f - abs(dismissShift) * 1.4f).coerceIn(0.15f, 1f) *
                            (1f - abs(rel) * 0.20f).coerceIn(0.28f, 1f),
                        activeGlow = if (isActive) 1f else 0f,
                        thumbSlot = slotMap[tab.id] ?: -1,
                        accentColor = accent,
                    )
                } else {
                    // 手机竖屏：3D 弧面层叠画廊（后卡向上阶梯露头，与前卡预览分离不穿帮）
                    val cardW = 0.64f
                    val cardH = 0.88f
                    BrowserStageCardSpec(
                        tabId = tab.id,
                        x = dismissShift * 1.35f,
                        y = -0.08f + rel * 0.44f,
                        z = -abs(rel) * 0.36f,
                        width = cardW,
                        height = cardH,
                        rotX = (0.10f - rel * 0.08f).coerceIn(-0.24f, 0.32f),
                        rotY = dismissShift * 0.36f,
                        rotZ = -dismissShift * 0.16f,
                        scale = (1f - abs(rel) * 0.06f).coerceAtLeast(0.76f),
                        alpha = (1f - abs(dismissShift) * 1.4f).coerceIn(0.15f, 1f) *
                            (1f - abs(rel) * 0.22f).coerceIn(0.28f, 1f),
                        activeGlow = if (isActive) 1f else 0f,
                        thumbSlot = slotMap[tab.id] ?: -1,
                        accentColor = accent,
                    )
                }
            }
        }

        // 推送 3D 卡片坐标到 OpenGL ES 3.0
        LaunchedEffect(cardSpecs) {
            BrowserStageProtocol.sendTabCards(component.stageController, cardSpecs)
        }

        // 按景深从远到近叠加锐利 Compose 标题栏与点击热区；若后卡标题带被前景卡深度遮挡，隐藏标题避免穿透叠字
        val orderedSpecs = remember(cardSpecs) { cardSpecs.sortedBy { it.z } }
        val projectedMap = remember(orderedSpecs, glAspect) {
            orderedSpecs.associate { it.tabId to BrowserStageProtocol.projectCardTopRectToNormalizedScreen(it, glAspect) }
        }
        orderedSpecs.forEachIndexed { orderIdx, spec ->
            val tab = tabs.find { it.id == spec.tabId } ?: return@forEachIndexed
            val bounds = projectedMap[spec.tabId] ?: return@forEachIndexed
            val titleProbeX = bounds.left + bounds.width * 0.5f
            val titleProbeY = bounds.top + (bounds.height * 0.08f).coerceAtMost(0.055f)
            val isTitleOccluded = orderedSpecs.drop(orderIdx + 1).any { fg ->
                val fgBounds = projectedMap[fg.tabId] ?: return@any false
                titleProbeX >= fgBounds.left &&
                    titleProbeX <= fgBounds.left + fgBounds.width &&
                    titleProbeY >= fgBounds.top &&
                    titleProbeY <= fgBounds.top + fgBounds.height
            }
            val leftPx = (bounds.left * fullW - deckOriginX).roundToInt()
            val topPx = (bounds.top * fullH - deckOriginY).roundToInt()
            val cardWdp = with(density) { (bounds.width * fullW).toDp() }.coerceAtLeast(120.dp)
            val cardHdp = with(density) { (bounds.height * fullH).toDp() }.coerceAtLeast(140.dp)
            val isActive = tab.id == activeTabId

            Box(
                modifier = Modifier
                    .offset { IntOffset(leftPx, topPx) }
                    .size(width = cardWdp, height = cardHdp)
                    .clip(ThemeCorners(20.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        component.switchTab(tab.id)
                        component.selectPage(BrowserState.BrowserPage.Home)
                    },
            ) {
                // 仅在顶部标题带未被前景卡遮挡时绘制，杜绝透明前卡透出后卡标题条
                if (!isTitleOccluded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SiteMonogramBadge(
                            url = tab.url,
                            faviconUrl = tab.favicon,
                            title = tab.title,
                            containerSize = 26.dp,
                            iconSize = 14.dp,
                            cornerRadius = 8.dp,
                            style = if (isActive) GlassStyle.Thick else GlassStyle.Thin,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tab.title.ifBlank { stringResource(R.string.browser_new_tab) },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val host = tab.url.extractDisplayHost()
                            if (host.isNotBlank()) {
                                Text(
                                    text = host,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        GlassIconButton(
                            onClick = {
                                BrowserStageProtocol.spawnDismissMotes(
                                    controller = component.stageController,
                                    ndcX = spec.x * 0.4f,
                                    ndcY = spec.y * 0.4f,
                                    vx = 0.8f,
                                    vy = 0.5f,
                                    color = spec.accentColor,
                                )
                                component.closeTab(tab.id)
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineClose,
                                contentDescription = stringResource(R.string.browser_close),
                                modifier = Modifier.size(16.dp),
                                tint = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabThumbnailGrid(
    tabs: List<BrowserTab>,
    activeTabId: String?,
    thumbnailRevision: Long,
    component: BrowserComponent,
    isWideLayout: Boolean,
    isTabHost: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val pagePad = AppTheme.dimens.pageHorizontal
    val gap = AppTheme.dimens.contentGap

    // 切换到网格视图时清空 GL 3D 卡片，保留背后纯流光舞台（未初始化过舞台则不触发创建）
    LaunchedEffect(Unit) {
        component.getInitializedStageController()?.let { BrowserStageProtocol.sendTabCards(it, emptyList()) }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(if (isWideLayout) 220.dp else 160.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = pagePad,
            end = pagePad,
            top = 4.dp,
            bottom = when {
                isWideLayout -> 24.dp
                isTabHost -> 24.dp
                else -> 96.dp
            },
        ),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        items(
            items = tabs,
            key = { it.id },
            contentType = { "tab_grid_card" },
        ) { tab ->
            val isActive = tab.id == activeTabId
            val bitmap = remember(tab.id, thumbnailRevision) { component.thumbnailStore.get(tab.id) }
            TabGridCardItem(
                tab = tab,
                bitmap = bitmap,
                isActive = isActive,
                onClick = {
                    component.switchTab(tab.id)
                    component.selectPage(BrowserState.BrowserPage.Home)
                },
                onClose = { component.closeTab(tab.id) },
            )
        }
    }
}

@Composable
private fun TabGridCardItem(
    tab: BrowserTab,
    bitmap: android.graphics.Bitmap?,
    isActive: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(20.dp))
            .clickable(onClick = onClick),
        shape = ThemeCorners(20.dp),
        style = if (isActive) GlassStyle.Thick else GlassStyle.Regular,
        color = if (isActive) scheme.primaryContainer else scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SiteMonogramBadge(
                    url = tab.url,
                    faviconUrl = tab.favicon,
                    title = tab.title,
                    containerSize = 24.dp,
                    iconSize = 14.dp,
                    cornerRadius = 7.dp,
                    style = GlassStyle.Thin,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tab.title.ifBlank { stringResource(R.string.browser_new_tab) },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isActive) scheme.onPrimaryContainer else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                GlassIconButton(
                    onClick = onClose,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.browser_close),
                        modifier = Modifier.size(16.dp),
                        tint = if (isActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                    .clip(ThemeCorners(14.dp))
                    .background(scheme.surface),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null && !bitmap.isRecycled) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = tab.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SiteMonogramBadge(
                            url = tab.url,
                            faviconUrl = tab.favicon,
                            title = tab.title,
                            containerSize = 44.dp,
                            iconSize = 22.dp,
                            cornerRadius = 14.dp,
                            style = GlassStyle.Regular,
                        )
                        val host = tab.url.extractDisplayHost()
                        if (host.isNotBlank()) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTabsView(onAddTab: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.LineTab,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.browser_no_open_tabs),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.browser_new_tab_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(20.dp))
            GlassTonalButton(onClick = onAddTab) {
                Icon(
                    imageVector = Icons.Outlined.LineAddCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.browser_new_tab))
            }
        }
    }
}
