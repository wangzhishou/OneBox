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

package com.wanbaohe.blessingwall.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImmersiveFadeContent
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.VolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.VolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.artwork.BlessingArtworkCanvas
import com.wanbaohe.blessingwall.artwork.BlessingArtworkRegistry
import com.wanbaohe.blessingwall.component.BlessingWallComponent
import com.wanbaohe.blessingwall.component.BlessingWallUiState
import com.wanbaohe.blessingwall.model.BlessingTabCustomization
import com.wanbaohe.blessingwall.model.BlessingThemeRegistry
import com.wanbaohe.blessingwall.model.BlessingThemeSpec
import com.wanbaohe.blessingwall.model.BlessingType
import com.wanbaohe.blessingwall.model.resolveTabText
import com.wanbaohe.core.ui.utils.capturable.capturable
import com.wanbaohe.core.ui.utils.capturable.rememberCaptureController
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.longPress
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun BlessingWallScreen(component: BlessingWallComponent) {
    val uiState by component.uiState.collectAsState()
    val soundEnabled by component.soundEnabled.collectAsState()
    val orderedSpecs = remember { BlessingThemeRegistry.orderedSpecs() }

    DisposableEffect(Unit) {
        onDispose {
            component.stopAudio()
        }
    }

    AnimatedContent(
        targetState = uiState.selectedType,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "blessingWallStage",
    ) { selectedType ->
        if (selectedType == null) {
            BlessingWallWaterfallHome(
                orderedSpecs = orderedSpecs,
                uiState = uiState,
                onSelectType = component::selectType,
                onNavigateToRecord = component::navigateToRecord,
                onGoBack = component.onGoBack,
            )
        } else {
            val spec = remember(selectedType) { BlessingThemeRegistry.specFor(selectedType) }
            BlessingWallImmersiveDetail(
                spec = spec,
                uiState = uiState,
                soundEnabled = soundEnabled,
                targetDate = component.targetDate,
                readOnly = component.isHistoryMode,
                onGoBack = component::exitDetail,
                onToggleSound = component::toggleSoundEnabled,
                onNavigateToRecord = component::navigateToRecord,
                onBless = { spokenText -> component.onBless(selectedType, spokenText) },
                onSaveWish = { wish, title -> component.saveWish(selectedType, wish, title) },
                onSaveTabText = { title, subtitle ->
                    component.saveTabCustomization(selectedType, title, subtitle)
                },
                onSharePoster = { title, wish, bitmap ->
                    component.sharePosterBitmap(selectedType, title, wish, bitmap)
                },
            )
        }
    }
}

/**
 * 祈福墙瀑布流总览首页：
 * - 以双列/自适应多列瀑布流展示全部 12 个祈福形象封面（静态 WebP 零动画负担，滚动丝滑）；
 * - 顶部提供今日祈福汇总与「上次祈福」一键续敲入口。
 */
@Composable
private fun BlessingWallWaterfallHome(
    orderedSpecs: List<BlessingThemeSpec>,
    uiState: BlessingWallUiState,
    onSelectType: (BlessingType) -> Unit,
    onNavigateToRecord: () -> Unit,
    onGoBack: () -> Unit,
) {
    val todayTotal = remember(uiState.todayCounts) { uiState.todayCounts.values.sum() }
    val lastSpec = remember(uiState.lastSelectedType) {
        uiState.lastSelectedType?.let { BlessingThemeRegistry.specFor(it) }
    }

    BaseScreen(
        title = stringResource(R.string.blessing_wall_title),
        onGoBack = onGoBack,
        actions = {
            IconButton(
                onClick = onNavigateToRecord,
                colors = AppTheme.colors.iconButtonColors(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = stringResource(R.string.blessing_record_title),
                )
            }
        },
    ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                top = 8.dp,
                bottom = 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
        ) {
            if (lastSpec != null || todayTotal > 0) {
                item(
                    key = "blessing_home_summary",
                    span = StaggeredGridItemSpan.FullLine,
                    contentType = "summary_header",
                ) {
                    BlessingHomeSummaryCard(
                        todayTotal = todayTotal,
                        lastSpec = lastSpec,
                        lastTitle = lastSpec?.let { spec ->
                            resolveTabText(
                                uiState.tabCustomizations[spec.type]?.title,
                                uiState.remoteTabTexts[spec.type]?.title,
                                stringResource(spec.titleRes),
                            )
                        },
                        onQuickOpen = { lastSpec?.let { onSelectType(it.type) } },
                    )
                }
            }

            items(
                items = orderedSpecs,
                key = { it.type.key },
                contentType = { "blessing_waterfall_card" },
            ) { spec ->
                val customization = uiState.tabCustomizations[spec.type]
                val remoteText = uiState.remoteTabTexts[spec.type]
                val title = resolveTabText(
                    customization?.title,
                    remoteText?.title,
                    stringResource(spec.titleRes),
                )
                val subtitle = resolveTabText(
                    customization?.subtitle,
                    remoteText?.subtitle,
                    stringResource(spec.subtitleRes),
                )
                val count = uiState.todayCounts[spec.type] ?: 0
                val wish = uiState.wishes[spec.type].orEmpty()
                val palette = resolvePalette(spec.paletteSlot)

                BlessingWaterfallCard(
                    spec = spec,
                    title = title,
                    subtitle = subtitle,
                    count = count,
                    wish = wish,
                    palette = palette,
                    onClick = { onSelectType(spec.type) },
                )
            }
        }
    }
}

@Composable
private fun BlessingHomeSummaryCard(
    todayTotal: Int,
    lastSpec: BlessingThemeSpec?,
    lastTitle: String?,
    onQuickOpen: () -> Unit,
) {
    GlassSurface(
        style = GlassStyle.Regular,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (lastSpec != null) Modifier.clickable(onClick = onQuickOpen) else Modifier
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (lastSpec != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .glassBackground(
                            style = GlassStyle.Thick,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(lastSpec.coverIconRes),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lastTitle ?: stringResource(R.string.blessing_wall_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (todayTotal > 0) {
                        stringResource(R.string.blessing_total_count, todayTotal)
                    } else {
                        stringResource(R.string.blessing_wall_sub)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (lastSpec != null) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BlessingWaterfallCard(
    spec: BlessingThemeSpec,
    title: String,
    subtitle: String,
    count: Int,
    wish: String,
    palette: BlessingPalette,
    onClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 视觉形象区：静态高清晰度 WebP + 柔和容器底色，按瀑布流比例错落排列
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(spec.waterfallCoverAspectRatio)
                    .background(palette.container)
                    .padding(14.dp),
            ) {
                Image(
                    painter = painterResource(spec.coverIconRes),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                        .align(Alignment.Center),
                )
                if (count > 0) {
                    Text(
                        text = stringResource(R.string.blessing_total_count, count),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.content,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .glassBackground(
                                style = GlassStyle.Thick,
                                color = palette.container,
                                shape = ThemeCorners(50),
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (wish.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = wish,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.content,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassBackground(
                                style = GlassStyle.Thin,
                                color = palette.container,
                                shape = ThemeCorners(OneBoxDesignSystem.smallRadius),
                            )
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

/**
 * 全屏沉浸祈福详情页：
 * - `BaseScreen.background`：铺满 Edge-to-Edge 的矢量自绘祈福形象与氛围光晕，任意空白处点击即祈福；
 * - `BaseScreen.content`：极简玻璃悬浮层（标题 + 底部紧凑操作胶囊），支持 `ImmersiveModeState` 一键淡出；
 * - `BaseScreen.foreground`：全屏祈愿流光幕 + 单 Canvas 点击粒子爆发（不拦截触摸，离页即销毁）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BlessingWallImmersiveDetail(
    spec: BlessingThemeSpec,
    uiState: BlessingWallUiState,
    soundEnabled: Boolean,
    targetDate: String,
    readOnly: Boolean,
    onGoBack: () -> Unit,
    onToggleSound: () -> Unit,
    onNavigateToRecord: () -> Unit,
    onBless: (spokenText: String) -> Unit,
    onSaveWish: (wish: String, title: String) -> Unit,
    onSaveTabText: (title: String, subtitle: String) -> Unit,
    onSharePoster: (title: String, wish: String, bitmap: android.graphics.Bitmap) -> Unit,
) {
    val type = spec.type
    val renderer = remember(type) { BlessingArtworkRegistry.rendererFor(type) }
    val palette = resolvePalette(spec.paletteSlot)
    val immersiveModeState = rememberImmersiveModeState(initialValue = false)

    val count = uiState.todayCounts[type] ?: 0
    val wish = uiState.wishes[type].orEmpty()
    val customization = uiState.tabCustomizations[type] ?: BlessingTabCustomization()
    val remoteText = uiState.remoteTabTexts[type]

    val pageTitle = resolveTabText(
        customization.title,
        remoteText?.title,
        stringResource(spec.titleRes),
    )
    val pageSubtitle = resolveTabText(
        customization.subtitle,
        remoteText?.subtitle,
        stringResource(spec.subtitleRes),
    )
    val pageButtonText = resolveTabText(
        null,
        remoteText?.buttonText,
        stringResource(spec.buttonTextRes),
    )
    val pageStatTitle = resolveTabText(
        null,
        remoteText?.statTitle,
        stringResource(spec.statTitleRes),
    )
    val meritCycleText = stringResource(R.string.blessing_merit_cycle)
    val defaultMeritPlusOne = stringResource(com.wanbaohe.core.ui.R.string.blessing_effect_merit_plus_one)

    val historyTitle = remember(readOnly, targetDate) {
        if (!readOnly) {
            ""
        } else {
            runCatching {
                LocalDate.parse(targetDate).format(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                        .withLocale(Locale.getDefault()),
                )
            }.getOrDefault(targetDate)
        }
    }

    var interactionTrigger by remember(type) { mutableIntStateOf(0) }
    var tapHighlightText by remember(type) { mutableStateOf("") }
    var isWishEditorVisible by remember { mutableStateOf(false) }
    var wishDraft by remember(wish) { mutableStateOf(wish) }
    var isTabTextEditorVisible by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }
    var subtitleDraft by remember { mutableStateOf("") }
    var isSharePreviewVisible by remember { mutableStateOf(false) }

    val haptics = LocalHapticFeedback.current
    val backgroundInteraction = remember { MutableInteractionSource() }
    val titleInteraction = remember { MutableInteractionSource() }

    fun triggerBlessing() {
        if (readOnly) return
        haptics.longPress()
        val nextCount = count + 1
        tapHighlightText = when {
            type == BlessingType.WOODEN_FISH && nextCount % WOODEN_FISH_CYCLE == 0 ->
                meritCycleText
            wish.isNotBlank() -> wish.take(24)
            type == BlessingType.WOODEN_FISH -> defaultMeritPlusOne
            else -> pageTitle
        }
        interactionTrigger += 1
        onBless(wish.ifBlank { pageTitle })
    }

    fun openTabTextEditor() {
        if (readOnly) return
        titleDraft = customization.title
        subtitleDraft = customization.subtitle
        isTabTextEditorVisible = true
    }

    fun openWishEditor() {
        if (readOnly) return
        wishDraft = wish
        isWishEditorVisible = true
    }

    if (isWishEditorVisible) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { isWishEditorVisible = false },
            enableGlass = true,
            containerColor = AppTheme.colors.getContainerSurfaceColor(),
            title = {
                Text(
                    text = stringResource(R.string.blessing_wish_edit),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                GlassOutlinedTextField(
                    value = wishDraft,
                    onValueChange = { if (it.length <= MAX_WISH_LENGTH) wishDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.blessing_wish_input_label)) },
                    minLines = 2,
                    maxLines = 4,
                    colors = AppTheme.colors.getOutlinedTextFieldColors(),
                )
            },
            confirmButton = {
                GlassButton(
                    onClick = {
                        onSaveWish(wishDraft, pageTitle)
                        isWishEditorVisible = false
                    },
                    color = palette.container,
                    contentColor = palette.content,
                ) {
                    Text(stringResource(R.string.blessing_wish_save))
                }
            },
            dismissButton = {
                GlassButton(
                    onClick = { isWishEditorVisible = false },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(stringResource(com.wanbaohe.core.ui.R.string.date_picker_cancel))
                }
            },
        )
    }

    if (isTabTextEditorVisible) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { isTabTextEditorVisible = false },
            enableGlass = true,
            containerColor = AppTheme.colors.getContainerSurfaceColor(),
            title = {
                Text(
                    text = stringResource(R.string.blessing_tab_text_edit),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    GlassOutlinedTextField(
                        value = titleDraft,
                        onValueChange = { if (it.length <= MAX_TITLE_LENGTH) titleDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.blessing_tab_title_label)) },
                        maxLines = 1,
                        colors = AppTheme.colors.getOutlinedTextFieldColors(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassOutlinedTextField(
                        value = subtitleDraft,
                        onValueChange = { if (it.length <= MAX_SUBTITLE_LENGTH) subtitleDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.blessing_tab_subtitle_label)) },
                        maxLines = 1,
                        colors = AppTheme.colors.getOutlinedTextFieldColors(),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.blessing_tab_text_reset_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                GlassButton(
                    onClick = {
                        onSaveTabText(titleDraft, subtitleDraft)
                        isTabTextEditorVisible = false
                    },
                    color = palette.container,
                    contentColor = palette.content,
                ) {
                    Text(stringResource(R.string.blessing_wish_save))
                }
            },
            dismissButton = {
                GlassButton(
                    onClick = { isTabTextEditorVisible = false },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(stringResource(com.wanbaohe.core.ui.R.string.date_picker_cancel))
                }
            },
        )
    }

    if (isSharePreviewVisible) {
        BlessingSharePosterDialog(
            type = type,
            title = pageTitle,
            subtitle = pageSubtitle,
            statTitle = pageStatTitle,
            count = count,
            wish = wish,
            dateText = targetDate,
            palette = palette,
            onDismiss = { isSharePreviewVisible = false },
            onConfirmShare = { bitmap ->
                isSharePreviewVisible = false
                onSharePoster(pageTitle, wish, bitmap)
            },
        )
    }

    BaseScreen(
        title = historyTitle,
        onGoBack = onGoBack,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        background = {
            // 底层 Edge-to-Edge 全屏祈福大画布
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = backgroundInteraction,
                        indication = null,
                        enabled = !readOnly,
                        onClick = ::triggerBlessing,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (renderer != null) {
                    BlessingArtworkCanvas(
                        renderer = renderer,
                        interactionTrigger = interactionTrigger,
                        interactive = !readOnly,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        },
        foreground = {
            // 前景全屏祈愿流光幕 + 点击粒子爆发（纯绘制，不拦截任何触摸）
            BlessingImmersiveForeground(
                type = type,
                isEasternStyle = spec.isEasternStyle,
                accentColor = palette.content,
                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                primaryPhrase = wish.ifBlank { pageTitle },
                secondaryPhrase = pageSubtitle,
                tapHighlightText = tapHighlightText,
                tapTrigger = interactionTrigger,
                interactive = !readOnly,
                modifier = Modifier.fillMaxSize(),
            )
            // 纯享沉浸态下在底角提供轻触恢复按钮（返回键也可退出沉浸态）
            if (immersiveModeState.isImmersive) {
                GlassSurface(
                    style = GlassStyle.Thin,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = ThemeCorners(50),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .clip(ThemeCorners(50))
                        .clickable { immersiveModeState.exitImmersive() },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineVisibility,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp).size(18.dp),
                    )
                }
            }
        },
        actions = {
            if (!readOnly) {
                IconButton(
                    onClick = onToggleSound,
                    colors = AppTheme.colors.iconButtonColors(),
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                        contentDescription = stringResource(
                            if (soundEnabled) R.string.blessing_sound_on
                            else R.string.blessing_sound_off
                        ),
                    )
                }
                IconButton(
                    onClick = ::openTabTextEditor,
                    colors = AppTheme.colors.iconButtonColors(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.blessing_tab_text_edit),
                    )
                }
                IconButton(
                    onClick = { immersiveModeState.toggle() },
                    colors = AppTheme.colors.iconButtonColors(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineVisibility,
                        contentDescription = null,
                    )
                }
                IconButton(
                    onClick = onNavigateToRecord,
                    colors = AppTheme.colors.iconButtonColors(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineHistory,
                        contentDescription = stringResource(R.string.blessing_record_title),
                    )
                }
            }
            IconButton(
                onClick = { isSharePreviewVisible = true },
                colors = AppTheme.colors.iconButtonColors(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineShare,
                    contentDescription = stringResource(R.string.blessing_share),
                )
            }
        },
    ) {
        ImmersiveFadeContent(visible = immersiveModeState.isUiVisible) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = pageTitle,
                    color = palette.content,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.then(
                        if (readOnly) {
                            Modifier
                        } else {
                            Modifier.combinedClickable(
                                interactionSource = titleInteraction,
                                indication = null,
                                onClick = {},
                                onLongClick = ::openTabTextEditor,
                                onLongClickLabel = stringResource(R.string.blessing_tab_text_edit),
                            )
                        }
                    ),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pageSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )

                // 中央完全留白，完整透出底层全屏祈福大画布与流光字幕
                Spacer(modifier = Modifier.weight(1f))

                // 底部收敛为紧凑的玻璃胶囊组，减少对全屏形象的遮挡
                Column(
                    modifier = Modifier.widthIn(max = 320.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassSurface(
                        style = GlassStyle.Regular,
                        color = palette.container,
                        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ThemeCorners(OneBoxDesignSystem.largeRadius))
                            .then(
                                if (readOnly) Modifier else Modifier.clickable(onClick = ::openWishEditor)
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = wish.ifBlank {
                                    if (readOnly) stringResource(R.string.blessing_empty_state)
                                    else stringResource(R.string.blessing_wish_placeholder)
                                },
                                modifier = Modifier.weight(1f),
                                color = if (wish.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    palette.content
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!readOnly) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.blessing_wish_edit),
                                    tint = palette.content,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (readOnly) {
                        GlassSurface(
                            style = GlassStyle.Regular,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.blessing_history_readonly_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$pageStatTitle ${stringResource(R.string.blessing_total_count, count)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.content,
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GlassButton(
                                onClick = ::triggerBlessing,
                                shape = ThemeCorners(50),
                                color = palette.container,
                                contentColor = palette.content,
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                            ) {
                                Icon(
                                    imageVector = spec.actionIcon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(18.dp),
                                )
                                Text(
                                    text = pageButtonText,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            GlassSurface(
                                style = GlassStyle.Regular,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = ThemeCorners(50),
                                modifier = Modifier.height(50.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = count.toString(),
                                        color = palette.content,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(R.string.blessing_count_unit),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlessingSharePosterDialog(
    type: BlessingType,
    title: String,
    subtitle: String,
    statTitle: String,
    count: Int,
    wish: String,
    dateText: String,
    palette: BlessingPalette,
    onDismiss: () -> Unit,
    onConfirmShare: (android.graphics.Bitmap) -> Unit,
) {
    val captureController = rememberCaptureController()
    val scope = rememberCoroutineScope()

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        enableGlass = true,
        containerColor = AppTheme.colors.getContainerSurfaceColor(),
        title = {
            Text(
                text = stringResource(R.string.blessing_share),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                BlessingSharePoster(
                    type = type,
                    title = title,
                    subtitle = subtitle,
                    statTitle = statTitle,
                    count = count,
                    wish = wish,
                    dateText = dateText,
                    containerColor = palette.container,
                    contentColor = palette.content,
                    modifier = Modifier
                        .clip(ThemeCorners(OneBoxDesignSystem.largeRadius))
                        .capturable(captureController),
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    scope.launch {
                        runCatching { captureController.bitmap() }
                            .onSuccess(onConfirmShare)
                    }
                },
                color = palette.container,
                contentColor = palette.content,
            ) {
                Text(stringResource(R.string.blessing_share))
            }
        },
        dismissButton = {
            GlassButton(
                onClick = onDismiss,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(stringResource(com.wanbaohe.core.ui.R.string.date_picker_cancel))
            }
        },
    )
}

@Immutable
private data class BlessingPalette(
    val container: Color,
    val content: Color,
)

@Composable
private fun resolvePalette(slot: Int): BlessingPalette {
    val scheme = MaterialTheme.colorScheme
    return when (slot % 4) {
        0 -> BlessingPalette(scheme.primaryContainer, scheme.onPrimaryContainer)
        1 -> BlessingPalette(scheme.secondaryContainer, scheme.onSecondaryContainer)
        2 -> BlessingPalette(scheme.tertiaryContainer, scheme.onTertiaryContainer)
        else -> BlessingPalette(scheme.surfaceContainerHigh, scheme.onSurface)
    }
}

private const val WOODEN_FISH_CYCLE = 108
private const val MAX_WISH_LENGTH = 80
private const val MAX_TITLE_LENGTH = 12
private const val MAX_SUBTITLE_LENGTH = 30
