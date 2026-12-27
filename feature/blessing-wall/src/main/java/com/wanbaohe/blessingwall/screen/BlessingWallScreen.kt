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

package com.wanbaohe.blessingwall.screen

import android.graphics.Bitmap
import android.provider.Settings
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImmersiveFadeContent
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDraw
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.artwork.BlessingArtworkCanvas
import com.wanbaohe.blessingwall.artwork.rememberBlessingVectorTilt
import com.wanbaohe.blessingwall.artwork.LocalBlessingVectorTilt
import com.wanbaohe.blessingwall.artwork.BlessingArtworkRegistry
import com.wanbaohe.blessingwall.artwork.BlessingArtworkThumbnail
import com.wanbaohe.blessingwall.artwork.LocalBlessingUseGlBackdrop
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
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.longPress
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.blessingwall.ui.BlessingStageProtocol
import com.wanbaohe.engine.android.surface.GameSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private enum class SanctuaryFilter {
    ALL,
    EASTERN,
    CHARMS,
}

@Composable
fun BlessingWallScreen(component: BlessingWallComponent) {
    val uiState by component.uiState.collectAsState()
    val soundEnabled by component.soundEnabled.collectAsState()
    val ambientEnabled by component.ambientEnabled.collectAsState()
    val orderedSpecs = remember { BlessingThemeRegistry.orderedSpecs() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> component.pauseSession()
                Lifecycle.Event.ON_RESUME -> component.resumeSession()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            component.stopAudio()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideStage = maxWidth >= 720.dp || (maxWidth > maxHeight * 1.10f && maxWidth >= 600.dp)

        if (isWideStage) {
            val activeType = uiState.selectedType
                ?: uiState.lastSelectedType
                ?: orderedSpecs.first().type
            val activeSpec = remember(activeType) { BlessingThemeRegistry.specFor(activeType) }
            BlessingPadSplitStage(
                orderedSpecs = orderedSpecs,
                activeSpec = activeSpec,
                uiState = uiState,
                soundEnabled = soundEnabled,
                ambientEnabled = ambientEnabled,
                component = component,
            )
        } else {
            AnimatedContent(
                targetState = uiState.selectedType,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "blessingWallStage",
            ) { selectedType ->
                if (selectedType == null) {
                    BlessingSanctuaryHome(
                        orderedSpecs = orderedSpecs,
                        uiState = uiState,
                        onSelectType = { component.selectType(it, playSwitchTick = false) },
                        onNavigateToRecord = component::navigateToRecord,
                        onGoBack = component.onGoBack,
                    )
                } else {
                    val spec = remember(selectedType) { BlessingThemeRegistry.specFor(selectedType) }
                    BlessingPhoneRitualStage(
                        orderedSpecs = orderedSpecs,
                        spec = spec,
                        uiState = uiState,
                        soundEnabled = soundEnabled,
                        ambientEnabled = ambientEnabled,
                        component = component,
                    )
                }
            }
        }
    }
}

/**
 * 手机端「掌中静室」祈福长廊首页：
 * - 盘活 `lastSelectedType` 与今日累计，在顶部提供极简克制的「续上次祈福」微胶囊；
 * - 全部 / 东方雅韵 / 星愿护符 轻筛选；
 * - 每张供奉光龛卡采用零方形裁切的圆形柔焦光龛 + 今日点亮微光态，严格等高。
 */
@Composable
private fun BlessingSanctuaryHome(
    orderedSpecs: List<BlessingThemeSpec>,
    uiState: BlessingWallUiState,
    onSelectType: (BlessingType) -> Unit,
    onNavigateToRecord: () -> Unit,
    onGoBack: () -> Unit,
) {
    var activeFilter by remember { mutableStateOf(SanctuaryFilter.ALL) }
    val filteredSpecs = remember(orderedSpecs, activeFilter) {
        when (activeFilter) {
            SanctuaryFilter.ALL -> orderedSpecs
            SanctuaryFilter.EASTERN -> orderedSpecs.filter { it.isEasternStyle }
            SanctuaryFilter.CHARMS -> orderedSpecs.filter { !it.isEasternStyle }
        }
    }
    val todayTotal = remember(uiState.todayCounts) { uiState.todayCounts.values.sum() }
    val lastSpec = remember(uiState.lastSelectedType) {
        uiState.lastSelectedType?.let { BlessingThemeRegistry.specFor(it) }
    }
    val gridState = rememberLazyGridState()
    val gridCacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.6f, behindFraction = 0.3f) }

    BaseScreen(
        title = stringResource(R.string.blessing_wall_title),
        onGoBack = onGoBack,
        actions = {
            GlassIconButton(onClick = onNavigateToRecord) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = stringResource(R.string.blessing_record_title),
                )
            }
        },
    ) {
        LazyVerticalGrid(
            state = gridState,
            cacheWindow = gridCacheWindow,
            columns = GridCells.Adaptive(minSize = 152.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                top = 8.dp,
                bottom = 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap * 0.75f),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap * 0.75f),
        ) {
            // 极简续敲入口（仅当存在上次祈福主题或今日已有次数时显现，克制零冗杂）
            if (lastSpec != null || todayTotal > 0) {
                item(
                    key = "sanctuary_resume_strip",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "resume_strip",
                ) {
                    val resumeTarget = lastSpec ?: orderedSpecs.first()
                    val resumeCustomization = uiState.tabCustomizations[resumeTarget.type]
                    val resumeRemote = uiState.remoteTabTexts[resumeTarget.type]
                    val resumeTitle = resolveTabText(
                        resumeCustomization?.title,
                        resumeRemote?.title,
                        stringResource(resumeTarget.titleRes),
                    )
                    val resumePalette = resolvePalette(resumeTarget.paletteSlot)

                    GlassCard(
                        onClick = { onSelectType(resumeTarget.type) },
                        style = GlassStyle.Medium,
                        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BlessingArtworkThumbnail(
                                type = resumeTarget.type,
                                scaleFactor = 1.25f,
                                modifier = Modifier.size(40.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.blessing_continue_label, resumeTitle),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (todayTotal > 0) {
                                    Text(
                                        text = stringResource(R.string.blessing_today_total, todayTotal),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                contentDescription = null,
                                tint = resumePalette.content,
                                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                            )
                        }
                    }
                }
            }

            // 文化脉络轻筛选栏
            item(
                key = "sanctuary_filter_row",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "filter_row",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SanctuaryFilter.entries.forEach { filter ->
                        val labelRes = when (filter) {
                            SanctuaryFilter.ALL -> R.string.blessing_filter_all
                            SanctuaryFilter.EASTERN -> R.string.blessing_filter_eastern
                            SanctuaryFilter.CHARMS -> R.string.blessing_filter_starlight
                        }
                        GlassFilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                    }
                }
            }

            items(
                items = filteredSpecs,
                key = { it.type.key },
                contentType = { "blessing_grid_card" },
            ) { spec ->
                val customization = uiState.tabCustomizations[spec.type]
                val remoteText = uiState.remoteTabTexts[spec.type]
                val title = resolveTabText(
                    customization?.title,
                    remoteText?.title,
                    stringResource(spec.titleRes),
                )
                val count = uiState.todayCounts[spec.type] ?: 0
                val wish = uiState.wishes[spec.type].orEmpty()
                val palette = resolvePalette(spec.paletteSlot)

                BlessingAlcoveCard(
                    spec = spec,
                    title = title,
                    count = count,
                    wish = wish,
                    palette = palette,
                    selected = false,
                    compact = false,
                    onClick = { onSelectType(spec.type) },
                )
            }
        }
    }
}

@Composable
private fun BlessingAlcoveCard(
    spec: BlessingThemeSpec,
    title: String,
    count: Int,
    wish: String,
    palette: BlessingPalette,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val cardStyle = when {
        selected -> GlassStyle.Dense
        count > 0 -> GlassStyle.Medium
        else -> GlassStyle.Regular
    }
    val containerColor = if (selected) palette.container else MaterialTheme.colorScheme.surfaceContainer

    GlassCard(
        onClick = onClick,
        style = cardStyle,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = if (selected) palette.content else MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (compact) 1.15f else 1f)
                    .padding(if (compact) 8.dp else 10.dp),
            ) {
                BlessingArtworkThumbnail(
                    type = spec.type,
                    scaleFactor = if (compact) 1.16f else 1.20f,
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center),
                )
                if (count > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .glassBackground(
                                style = GlassStyle.Thick,
                                color = palette.container,
                                shape = ThemeCorners(50),
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(palette.content),
                        )
                        Text(
                            text = if (compact) count.toString() else stringResource(R.string.blessing_total_count, count),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = palette.content,
                        )
                    }
                }
                if (!compact && wish.isNotBlank()) {
                    Text(
                        text = wish,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .glassBackground(
                                style = GlassStyle.Thin,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = ThemeCorners(OneBoxDesignSystem.smallRadius),
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 8.dp,
                        vertical = if (compact) 8.dp else 10.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) palette.content else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 手机端全屏沉浸祈福殿堂：
 * - 底层：OpenGL ES 3.0 2.5D 静室光影舞台（`blessing_sanctuary_stage`，1.2M 像素钳位 + 透明叠加）
 * - 中层：精细矢量圣物 + 全画幅触点感应（短按轻敲 `+1` / 长按 1.1s 蓄力祈愿 `+3`，静音系统点击音）
 * - 顶层：极简顶栏（音效 + 沉浸 + 更多）+ 雅致心愿签 + 底部殿堂速切
 */
@Composable
private fun BlessingPhoneRitualStage(
    orderedSpecs: List<BlessingThemeSpec>,
    spec: BlessingThemeSpec,
    uiState: BlessingWallUiState,
    soundEnabled: Boolean,
    ambientEnabled: Boolean,
    component: BlessingWallComponent,
) {
    val type = spec.type
    val palette = resolvePalette(spec.paletteSlot)
    val immersiveModeState = rememberImmersiveModeState(initialValue = false)
    val readOnly = component.isHistoryMode
    val colorScheme = MaterialTheme.colorScheme

    val count = uiState.todayCounts[type] ?: 0
    val wish = uiState.wishes[type].orEmpty()
    val customization = uiState.tabCustomizations[type] ?: BlessingTabCustomization()
    val remoteText = uiState.remoteTabTexts[type]
    val pageTitle = resolveTabText(customization.title, remoteText?.title, stringResource(spec.titleRes))
    val fallbackWish = resolveTabText(customization.subtitle, remoteText?.subtitle, stringResource(spec.subtitleRes))

    val historyTitle = remember(readOnly, component.targetDate) {
        if (!readOnly) "" else formatHistoryDate(component.targetDate)
    }

    var isWishSheetVisible by remember { mutableStateOf(false) }
    var isSharePreviewVisible by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var stageTextureView by remember { mutableStateOf<TextureView?>(null) }

    val currentIndex = remember(orderedSpecs, type) { orderedSpecs.indexOfFirst { it.type == type }.coerceAtLeast(0) }
    fun switchByOffset(delta: Int) {
        val next = orderedSpecs[(currentIndex + delta + orderedSpecs.size) % orderedSpecs.size]
        component.selectType(next.type, playSwitchTick = true)
    }

    BlessingWishSheet(
        visible = isWishSheetVisible,
        initialWish = wish,
        accentContainer = palette.container,
        accentContent = palette.content,
        onDismiss = { isWishSheetVisible = false },
        onSave = { newWish -> component.saveWish(type, newWish, pageTitle) },
    )

    if (isSharePreviewVisible) {
        val backdropFrame = remember(isSharePreviewVisible) {
            runCatching { stageTextureView?.bitmap }.getOrNull()
        }
        DisposableEffect(backdropFrame) {
            onDispose { backdropFrame?.recycle() }
        }
        BlessingSharePosterDialog(
            type = type,
            title = pageTitle,
            count = count,
            wish = wish,
            fallbackWish = fallbackWish,
            palette = palette,
            backdropBitmap = backdropFrame,
            onDismiss = { isSharePreviewVisible = false },
            onConfirmShare = { bitmap ->
                isSharePreviewVisible = false
                component.sharePosterBitmap(type, pageTitle, wish, bitmap)
            },
        )
    }

    BaseScreen(
        title = when {
            readOnly -> historyTitle
            wish.isBlank() -> pageTitle
            else -> ""
        },
        onGoBack = component::exitDetail,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        background = {
            BlessingInteractiveCanvas(
                spec = spec,
                count = count,
                wish = wish,
                palette = palette,
                readOnly = readOnly,
                component = component,
                onTextureViewReady = { stageTextureView = it },
                modifier = Modifier.fillMaxSize(),
            )
        },
        foreground = {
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
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        },
        actions = {
            if (!readOnly) {
                GlassIconButton(onClick = component::toggleSoundEnabled) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                        contentDescription = stringResource(
                            if (soundEnabled) R.string.blessing_sound_on else R.string.blessing_sound_off,
                        ),
                    )
                }
                GlassIconButton(onClick = { immersiveModeState.toggle() }) {
                    Icon(
                        imageVector = Icons.Outlined.LineVisibility,
                        contentDescription = stringResource(R.string.blessing_menu_fullscreen),
                    )
                }
            }
            Box {
                GlassIconButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.blessing_menu_more),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    containerColor = colorScheme.surfaceContainer,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.blessing_share)) },
                        leadingIcon = { Icon(Icons.Outlined.LineShare, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            isSharePreviewVisible = true
                        },
                    )
                    if (!readOnly) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.blessing_wish_edit)) },
                            leadingIcon = { Icon(Icons.Outlined.LineDraw, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                isWishSheetVisible = true
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (ambientEnabled) R.string.blessing_menu_ambient_off
                                        else R.string.blessing_menu_ambient_on,
                                    ),
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.LineMusicNote, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                component.toggleAmbientEnabled()
                            },
                        )
                        if (wish.isNotBlank() || pageTitle.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.blessing_menu_speak_wish)) },
                                leadingIcon = { Icon(Icons.Outlined.LineVolumeUp, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    component.speakWish(type, wish.ifBlank { pageTitle })
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.blessing_record_title)) },
                            leadingIcon = { Icon(Icons.Outlined.LineHistory, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                component.navigateToRecord()
                            },
                        )
                    }
                }
            }
        },
    ) {
        ImmersiveFadeContent(visible = immersiveModeState.isUiVisible) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 顶部：未写心愿时名称已安放于顶栏居中（永不压头）；写下心愿后由心愿签文优雅呈现
                if (wish.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .clip(ThemeCorners(OneBoxDesignSystem.largeRadius))
                            .then(
                                if (readOnly) Modifier else Modifier.clickable { isWishSheetVisible = true },
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = wish,
                            color = palette.content,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (!readOnly) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.LineDraw,
                                contentDescription = stringResource(R.string.blessing_wish_edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // 底部极简交互坞：心愿入口 + 轻柔左右殿堂速切
                if (readOnly) {
                    GlassSurface(
                        style = GlassStyle.Thin,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = ThemeCorners(50),
                    ) {
                        Text(
                            text = stringResource(R.string.blessing_history_readonly_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (count == 0) {
                            Text(
                                text = stringResource(R.string.blessing_hold_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassIconButton(onClick = { switchByOffset(-1) }) {
                                Icon(
                                    imageVector = Icons.Outlined.LineChevronLeft,
                                    contentDescription = null,
                                )
                            }
                            GlassSurface(
                                style = GlassStyle.Regular,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = ThemeCorners(50),
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .clip(ThemeCorners(50))
                                    .clickable { isWishSheetVisible = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (wish.isBlank()) {
                                            stringResource(R.string.blessing_wish_placeholder)
                                        } else {
                                            pageTitle
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.LineDraw,
                                        contentDescription = stringResource(R.string.blessing_wish_edit),
                                        tint = palette.content,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            GlassIconButton(onClick = { switchByOffset(+1) }) {
                                Icon(
                                    imageVector = Icons.Outlined.LineChevronRight,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pad 横屏 Master-Detail「静室双窗格」：
 * - 左主舞台（占 ~60%~64%，一键全屏禅享可扩展至 100%）：OpenGL ES 3.0 氛围光影 + 圣物本体 + 触点连敲/蓄力祈愿 + 底部雅致心愿签；
 * - 右侧雅致侧栏（`320..400dp`）：今日总计 + 2 列紧凑殿堂切换廊（一点即切、GLES 平滑交叉溶变）+ 内联心愿笺 + 分享/手札入口。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlessingPadSplitStage(
    orderedSpecs: List<BlessingThemeSpec>,
    activeSpec: BlessingThemeSpec,
    uiState: BlessingWallUiState,
    soundEnabled: Boolean,
    ambientEnabled: Boolean,
    component: BlessingWallComponent,
) {
    val type = activeSpec.type
    val palette = resolvePalette(activeSpec.paletteSlot)
    val readOnly = component.isHistoryMode
    val colorScheme = MaterialTheme.colorScheme

    val count = uiState.todayCounts[type] ?: 0
    val todayTotal = remember(uiState.todayCounts) { uiState.todayCounts.values.sum() }
    val wish = uiState.wishes[type].orEmpty()
    val customization = uiState.tabCustomizations[type] ?: BlessingTabCustomization()
    val remoteText = uiState.remoteTabTexts[type]
    val pageTitle = resolveTabText(customization.title, remoteText?.title, stringResource(activeSpec.titleRes))
    val fallbackWish = resolveTabText(customization.subtitle, remoteText?.subtitle, stringResource(activeSpec.subtitleRes))

    var zenFullscreen by remember { mutableStateOf(false) }
    var isWishSheetVisible by remember { mutableStateOf(false) }
    var isSharePreviewVisible by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var stageTextureView by remember { mutableStateOf<TextureView?>(null) }

    val topTitle = if (readOnly) {
        "${formatHistoryDate(component.targetDate)} · $pageTitle"
    } else {
        "${stringResource(R.string.blessing_wall_title)} · $pageTitle"
    }

    BlessingWishSheet(
        visible = isWishSheetVisible,
        initialWish = wish,
        accentContainer = palette.container,
        accentContent = palette.content,
        onDismiss = { isWishSheetVisible = false },
        onSave = { newWish -> component.saveWish(type, newWish, pageTitle) },
    )

    if (isSharePreviewVisible) {
        val backdropFrame = remember(isSharePreviewVisible) {
            runCatching { stageTextureView?.bitmap }.getOrNull()
        }
        DisposableEffect(backdropFrame) {
            onDispose { backdropFrame?.recycle() }
        }
        BlessingSharePosterDialog(
            type = type,
            title = pageTitle,
            count = count,
            wish = wish,
            fallbackWish = fallbackWish,
            palette = palette,
            backdropBitmap = backdropFrame,
            onDismiss = { isSharePreviewVisible = false },
            onConfirmShare = { bitmap ->
                isSharePreviewVisible = false
                component.sharePosterBitmap(type, pageTitle, wish, bitmap)
            },
        )
    }

    BaseScreen(
        title = topTitle,
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            if (!readOnly) {
                GlassIconButton(onClick = component::toggleSoundEnabled) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                        contentDescription = stringResource(
                            if (soundEnabled) R.string.blessing_sound_on else R.string.blessing_sound_off,
                        ),
                    )
                }
            }
            GlassIconButton(onClick = { zenFullscreen = !zenFullscreen }) {
                Icon(
                    imageVector = if (zenFullscreen) Icons.Outlined.LineFullscreenExit else Icons.Outlined.LineFullscreen,
                    contentDescription = stringResource(
                        if (zenFullscreen) R.string.blessing_menu_exit_fullscreen else R.string.blessing_menu_fullscreen,
                    ),
                )
            }
            Box {
                GlassIconButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.blessing_menu_more),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    containerColor = colorScheme.surfaceContainer,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.blessing_share)) },
                        leadingIcon = { Icon(Icons.Outlined.LineShare, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            isSharePreviewVisible = true
                        },
                    )
                    if (!readOnly) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (ambientEnabled) R.string.blessing_menu_ambient_off
                                        else R.string.blessing_menu_ambient_on,
                                    ),
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.LineMusicNote, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                component.toggleAmbientEnabled()
                            },
                        )
                        if (wish.isNotBlank() || pageTitle.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.blessing_menu_speak_wish)) },
                                leadingIcon = { Icon(Icons.Outlined.LineVolumeUp, contentDescription = null) },
                                onClick = {
                                    moreMenuExpanded = false
                                    component.speakWish(type, wish.ifBlank { pageTitle })
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.blessing_record_title)) },
                            leadingIcon = { Icon(Icons.Outlined.LineHistory, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                component.navigateToRecord()
                            },
                        )
                    }
                }
            }
        },
    ) {
        val horizontalPad = AppTheme.dimens.pageHorizontal
        val gap = AppTheme.dimens.contentGap

        Row(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(start = horizontalPad, end = horizontalPad, bottom = 16.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            // 左/主：OpenGL ES 3.0 沉浸祈福舞台（标题已收进顶栏，彻底杜绝文字压住圣物头部）
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(ThemeCorners(OneBoxDesignSystem.largeRadius)),
            ) {
                BlessingInteractiveCanvas(
                    spec = activeSpec,
                    count = count,
                    wish = wish,
                    palette = palette,
                    readOnly = readOnly,
                    component = component,
                    onTextureViewReady = { stageTextureView = it },
                    modifier = Modifier.fillMaxSize(),
                )

                // 舞台底部轻浮心愿笺与引导（不与上方圣物重叠）
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (wish.isNotBlank()) {
                        GlassSurface(
                            style = GlassStyle.Regular,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                            modifier = Modifier
                                .widthIn(max = 440.dp)
                                .clip(ThemeCorners(OneBoxDesignSystem.largeRadius))
                                .then(if (readOnly) Modifier else Modifier.clickable { isWishSheetVisible = true }),
                        ) {
                            Text(
                                text = wish,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = palette.content,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            )
                        }
                    }
                    if (!readOnly && count == 0) {
                        Text(
                            text = stringResource(R.string.blessing_hold_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                        )
                    }
                }
            }

            // 右侧：祈福廊与心愿手札面板（全屏禅享时优雅收起）
            AnimatedVisibility(
                visible = !zenFullscreen,
                enter = fadeIn(tween(220)) + expandHorizontally(),
                exit = fadeOut(tween(180)) + shrinkHorizontally(),
            ) {
                GlassSurface(
                    style = GlassStyle.Regular,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 顶部摘要
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = pageTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = stringResource(R.string.blessing_today_total, todayTotal),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.content,
                                modifier = Modifier
                                    .glassBackground(
                                        style = GlassStyle.Medium,
                                        color = palette.container,
                                        shape = ThemeCorners(50),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }

                        // 中部：2 列紧凑圣物切换廊
                        val padGridState = rememberLazyGridState()
                        val padGridCacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
                        LazyVerticalGrid(
                            state = padGridState,
                            cacheWindow = padGridCacheWindow,
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = orderedSpecs,
                                key = { it.type.key },
                                contentType = { "pad_sanctuary_card" },
                            ) { spec ->
                                val c = uiState.tabCustomizations[spec.type]
                                val r = uiState.remoteTabTexts[spec.type]
                                val itemTitle = resolveTabText(c?.title, r?.title, stringResource(spec.titleRes))
                                val itemCount = uiState.todayCounts[spec.type] ?: 0
                                val itemPalette = resolvePalette(spec.paletteSlot)
                                BlessingAlcoveCard(
                                    spec = spec,
                                    title = itemTitle,
                                    count = itemCount,
                                    wish = "",
                                    palette = itemPalette,
                                    selected = spec.type == type,
                                    compact = true,
                                    onClick = { component.selectType(spec.type, playSwitchTick = true) },
                                )
                            }
                        }

                        // 底部：内联今日心愿笺 + 快捷动作组
                        GlassSurface(
                            style = GlassStyle.Medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                                .then(if (readOnly) Modifier else Modifier.clickable { isWishSheetVisible = true }),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = wish.ifBlank { stringResource(R.string.blessing_wish_placeholder) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (wish.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else palette.content,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!readOnly) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineDraw,
                                        contentDescription = stringResource(R.string.blessing_wish_edit),
                                        tint = palette.content,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        FlexBox(
                            modifier = Modifier.fillMaxWidth(),
                            config = {
                                wrap(FlexWrap.Wrap)
                                justifyContent(FlexJustifyContent.End)
                                columnGap(8.dp)
                                rowGap(8.dp)
                            },
                        ) {
                            if (!readOnly) {
                                GlassTonalButton(onClick = component::navigateToRecord) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineHistory,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.blessing_record_title))
                                }
                            }
                            GlassButton(
                                onClick = { isSharePreviewVisible = true },
                                color = palette.container,
                                contentColor = palette.content,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineShare,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.blessing_share))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 核心复用交互画布（手机详情页与 Pad 左主舞台共用）：
 * - Layer 1：OpenGL ES 3.0 2.5D 静室光影舞台（`GameSurface(translucent = true)`）
 * - Layer 2：底层半透明等宽计数水印 + 矢量圣物（带物理 Q 弹微压回弹）
 * - Layer 3：`BlessingImmersiveForeground`（祈愿进度弧、长按聚气环、指尖飘字池、心愿微流光）
 * - 触摸交互：静音系统点击音，支持短按轻敲 `+1` 与长按 1.05s 蓄力祈愿 `+3`。
 */
@Composable
private fun BlessingInteractiveCanvas(
    spec: BlessingThemeSpec,
    count: Int,
    wish: String,
    palette: BlessingPalette,
    readOnly: Boolean,
    component: BlessingWallComponent,
    onTextureViewReady: (TextureView?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = spec.type
    val is3DArtifact = remember(type) { BlessingStageProtocol.is3DArtifact(type) }
    val renderer = remember(type) { BlessingArtworkRegistry.rendererFor(type) }
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        }.getOrDefault(true)
    }

    val engineController = remember(component) { component.acquireStageController() }
    val meritCycleText = stringResource(R.string.blessing_merit_cycle)
    val channelReleaseText = stringResource(R.string.blessing_channel_release)

    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    var interactionTrigger by remember(type) { mutableIntStateOf(0) }
    var tapHighlightText by remember(type) { mutableStateOf("+1") }
    var lastTapNormX by remember(type) { mutableFloatStateOf(0.5f) }
    var lastTapNormY by remember(type) { mutableFloatStateOf(0.42f) }
    var chargeProgress by remember(type) { mutableFloatStateOf(0f) }

    val artworkPulse = remember(type) { Animatable(1f) }
    val vectorTilt = rememberBlessingVectorTilt(type)
    val counterPulse = remember(type) { Animatable(1f) }
    val ritualProgress = ((count % BlessingWallComponent.GRAND_CYCLE).toFloat() / BlessingWallComponent.GRAND_CYCLE.toFloat())
        .let { if (count > 0 && it == 0f) 1f else it }

    // 同步主题色、圣物氛围原型、减弱动画与舞台焦点至 OpenGL ES 3.0
    LaunchedEffect(colorScheme) {
        component.syncTheme(colorScheme)
    }
    LaunchedEffect(type) {
        component.syncArchetype(type)
    }
    LaunchedEffect(animationsEnabled) {
        component.syncPlayback(staticMode = !animationsEnabled, paused = false)
    }
    LaunchedEffect(chargeProgress, ritualProgress) {
        component.syncStageState(
            heroCenterX = 0.50f,
            heroCenterYFromBottom = 0.56f,
            heroRadius = 0.28f,
            chargeLevel = chargeProgress,
            ritualProgress = ritualProgress,
        )
    }

    LaunchedEffect(interactionTrigger) {
        if (interactionTrigger <= 0) return@LaunchedEffect
        launch {
            artworkPulse.snapTo(0.95f)
            artworkPulse.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        launch {
            counterPulse.snapTo(1.06f)
            counterPulse.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220),
            )
        }
    }

    val currentCount by rememberUpdatedState(count)
    val currentType by rememberUpdatedState(type)
    val currentReadOnly by rememberUpdatedState(readOnly)

    fun fireBlessing(normX: Float, normY: Float, isChannel: Boolean) {
        if (currentReadOnly) return
        haptics.longPress()
        val delta = if (isChannel) BlessingWallComponent.CHANNEL_BLESS_DELTA else 1
        val nextCount = currentCount + delta
        tapHighlightText = when {
            currentType == BlessingType.WOODEN_FISH &&
                (currentCount / BlessingWallComponent.GRAND_CYCLE) < (nextCount / BlessingWallComponent.GRAND_CYCLE) -> {
                meritCycleText
            }
            isChannel -> channelReleaseText
            else -> "+1"
        }
        lastTapNormX = normX
        lastTapNormY = normY
        interactionTrigger += 1
        component.onBless(
            type = currentType,
            touchNormX = normX,
            touchNormYFromBottom = (1f - normY).coerceIn(0.02f, 0.98f),
            isChannelRelease = isChannel,
        )
    }

    SoundEffectOnInteraction(enabled = false) {
        Box(
            modifier = modifier
                .onSizeChanged { stageSize = it }
                .pointerInput(readOnly, type, is3DArtifact) {
                    if (readOnly && !is3DArtifact) return@pointerInput
                    val slopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = stageSize.width.coerceAtLeast(1).toFloat()
                        val h = stageSize.height.coerceAtLeast(1).toFloat()
                        val minDim = minOf(w, h).coerceAtLeast(1f)
                        val normX = (down.position.x / w).coerceIn(0.04f, 0.96f)
                        val normY = (down.position.y / h).coerceIn(0.08f, 0.92f)

                        var channeled = false
                        var dragged = false
                        var totalDragX = 0f
                        var totalDragY = 0f

                        val chargeJob = if (!readOnly) {
                            scope.launch {
                                delay(240L)
                                val startMs = android.os.SystemClock.uptimeMillis()
                                val totalMs = 820L
                                while (true) {
                                    val elapsed = android.os.SystemClock.uptimeMillis() - startMs
                                    val p = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                                    chargeProgress = p
                                    if (p >= 1f) {
                                        channeled = true
                                        fireBlessing(normX, normY, isChannel = true)
                                        chargeProgress = 0f
                                        break
                                    }
                                    delay(16L)
                                }
                            }
                        } else {
                            null
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) {
                                break
                            }
                            val delta = change.positionChange()
                            if (delta.x != 0f || delta.y != 0f) {
                                totalDragX += delta.x
                                totalDragY += delta.y
                                if (!dragged && (totalDragX * totalDragX + totalDragY * totalDragY) > slopPx * slopPx) {
                                    dragged = true
                                    chargeJob?.cancel()
                                    chargeProgress = 0f
                                    if (!is3DArtifact) vectorTilt.onDragStart()
                                }
                                if (dragged) {
                                    change.consume()
                                    if (is3DArtifact) {
                                        component.orbitStage(
                                            deltaYawRad = (delta.x / minDim) * 4.4f,
                                            deltaPitchRad = (delta.y / minDim) * 2.4f,
                                        )
                                    } else {
                                        vectorTilt.onDragBy(
                                            deltaYawDeg = (delta.x / minDim) * 95f,
                                            deltaPitchDeg = (delta.y / minDim) * 78f,
                                        )
                                    }
                                }
                            }
                        }

                        chargeJob?.cancel()
                        chargeProgress = 0f
                        if (dragged && !is3DArtifact) {
                            vectorTilt.onDragEnd()
                        }
                        if (!dragged && !channeled && !readOnly) {
                            fireBlessing(normX, normY, isChannel = false)
                            if (!is3DArtifact) vectorTilt.onTapKick()
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            // Layer 1: OpenGL ES 3.0 2.5D 静室光影舞台（透明 Premultiplied Alpha 叠加）
            GameSurface(
                controller = engineController,
                translucent = true,
                handleTouchInView = false,
                hapticsStrength = 0,
                onSnapshot = {},
                onViewReady = { view -> onTextureViewReady(view as? TextureView) },
                modifier = Modifier.fillMaxSize(),
            )

            // Layer 2a: 底层半透明大号等宽计数水印
            // 横屏舞台的进度环下方只剩约 30% 高度，计数和留白随可用高度收缩。
            val stageHeight = if (stageSize.height > 0) {
                with(LocalDensity.current) { stageSize.height.toDp() }
            } else null
            AnimatedVisibility(
                visible = count > 0,
                enter = fadeIn(animationSpec = tween(260)),
                exit = fadeOut(animationSpec = tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = stageHeight?.let { minOf(84.dp, it * 0.10f) } ?: 84.dp,
                        start = 16.dp,
                        end = 16.dp,
                    ),
            ) {
                Text(
                    text = count.toString(),
                    color = palette.content.copy(alpha = 0.085f),
                    fontSize = detailWatermarkFontSize(count).let { preferred ->
                        if (stageHeight == null) preferred else with(LocalDensity.current) {
                            minOf(preferred.toDp(), stageHeight * 0.14f).toSp()
                        }
                    },
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.graphicsLayer {
                        val s = counterPulse.value
                        scaleX = s
                        scaleY = s
                    },
                )
            }

            // Layer 2b: 人物主题（观音/财神/天使/丘比特）叠加高保真矢量主体；8 枚器物主题由 GLES 3.0 3D SDF 直接立体渲染
            if (!is3DArtifact && renderer != null) {
                CompositionLocalProvider(
                    LocalBlessingUseGlBackdrop provides true,
                    LocalBlessingVectorTilt provides vectorTilt,
                ) {
                    BlessingArtworkCanvas(
                        renderer = renderer,
                        interactionTrigger = interactionTrigger,
                        interactive = !readOnly,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = artworkPulse.value * (1f + chargeProgress * 0.045f)
                                scaleX = s
                                scaleY = s
                                rotationX = vectorTilt.effectiveRotX(!readOnly)
                                rotationY = vectorTilt.effectiveRotY(!readOnly)
                                cameraDistance = 13f * density
                                transformOrigin = TransformOrigin(0.5f, 0.44f)
                            },
                    )
                }
            }

            // Layer 3: 祈愿进度弧、蓄力光环、指尖飘字池与心愿微流光
            BlessingImmersiveForeground(
                type = type,
                isEasternStyle = spec.isEasternStyle,
                accentColor = palette.content,
                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                wishPhrase = wish,
                tapHighlightText = tapHighlightText,
                tapTrigger = interactionTrigger,
                tapNormX = lastTapNormX,
                tapNormY = lastTapNormY,
                ritualProgress = ritualProgress,
                chargeProgress = chargeProgress,
                interactive = !readOnly,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun BlessingSharePosterDialog(
    type: BlessingType,
    title: String,
    count: Int,
    wish: String,
    fallbackWish: String,
    palette: BlessingPalette,
    backdropBitmap: Bitmap?,
    onDismiss: () -> Unit,
    onConfirmShare: (Bitmap) -> Unit,
) {
    val captureController = rememberCaptureController()
    val scope = rememberCoroutineScope()
    var posterStyle by remember { mutableStateOf(BlessingPosterStyle.GILDED_SLIP) }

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
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassFilterChip(
                        selected = posterStyle == BlessingPosterStyle.GILDED_SLIP,
                        onClick = { posterStyle = BlessingPosterStyle.GILDED_SLIP },
                        label = { Text(stringResource(R.string.blessing_poster_style_slip)) },
                    )
                    GlassFilterChip(
                        selected = posterStyle == BlessingPosterStyle.AMULET_CARD,
                        onClick = { posterStyle = BlessingPosterStyle.AMULET_CARD },
                        label = { Text(stringResource(R.string.blessing_poster_style_amulet)) },
                    )
                }

                BlessingSharePoster(
                    type = type,
                    title = title,
                    count = count,
                    wish = wish,
                    fallbackWish = fallbackWish,
                    containerColor = palette.container,
                    contentColor = palette.content,
                    style = posterStyle,
                    backdropBitmap = backdropBitmap,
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
                Icon(
                    imageVector = Icons.Outlined.LineShare,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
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
        else -> BlessingPalette(scheme.surfaceContainer, scheme.onSurface)
    }
}

private fun formatHistoryDate(targetDate: String): String = runCatching {
    LocalDate.parse(targetDate).format(
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault()),
    )
}.getOrDefault(targetDate)

private fun detailWatermarkFontSize(count: Int) = when {
    count >= 10_000 -> 88.sp
    count >= 1_000 -> 112.sp
    count >= 100 -> 142.sp
    else -> 176.sp
}
