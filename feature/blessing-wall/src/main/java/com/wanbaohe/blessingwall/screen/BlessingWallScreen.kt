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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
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
            BlessingWallGridHome(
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
                onSharePoster = { title, wish, bitmap ->
                    component.sharePosterBitmap(selectedType, title, wish, bitmap)
                },
            )
        }
    }
}

/**
 * 祈福墙等高阵列首页：
 * - 去掉顶部重复推荐横幅，一进门即呈现严丝合缝的 1:1 祈福阵列；
 * - 去掉易截断的副标题，心愿与次数收在封面内角标/底部轻胶囊中，保证每张卡片严格等高对齐。
 */
@Composable
private fun BlessingWallGridHome(
    orderedSpecs: List<BlessingThemeSpec>,
    uiState: BlessingWallUiState,
    onSelectType: (BlessingType) -> Unit,
    onNavigateToRecord: () -> Unit,
    onGoBack: () -> Unit,
) {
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
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                top = 8.dp,
                bottom = 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = orderedSpecs,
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

                BlessingGridCard(
                    spec = spec,
                    title = title,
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
private fun BlessingGridCard(
    spec: BlessingThemeSpec,
    title: String,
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
            // 统一 1:1 视觉形象区，心愿与次数内嵌为轻量浮层，彻底杜绝卡片高低不一
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(palette.container)
                    .padding(12.dp),
            ) {
                Image(
                    painter = painterResource(spec.coverIconRes),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .align(Alignment.Center),
                )
                if (count > 0) {
                    Text(
                        text = stringResource(R.string.blessing_total_count, count),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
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
                if (wish.isNotBlank()) {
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

            // 底部仅保留完整居中标题，无副标题、零截断
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 全屏沉浸祈福详情页（单一心智：写心愿 → 任意连点祈福 +1 → 极简分享）：
 * - `BaseScreen.background`：底层大号半透明祝福次数水印（0 次不显示）+ 全屏矢量祈福形象，全画幅支持高频连点；
 * - `BaseScreen.content`：未写心愿时顶部仅弱展示名称、底部提供写心愿入口；已写心愿时顶部直接展示心愿并可点击编辑；
 * - `BaseScreen.foreground`：高频连击并发 `+1` 飘字池 + 心愿流光幕 + 单 Canvas 粒子爆发。
 */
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
    val fallbackWish = resolveTabText(
        customization.subtitle,
        remoteText?.subtitle,
        stringResource(spec.subtitleRes),
    )
    val meritCycleText = stringResource(R.string.blessing_merit_cycle)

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
    var tapHighlightText by remember(type) { mutableStateOf("+1") }
    var isWishEditorVisible by remember { mutableStateOf(false) }
    var wishDraft by remember(wish) { mutableStateOf(wish) }
    var isSharePreviewVisible by remember { mutableStateOf(false) }

    // 高频连点时的轻快 Q 弹微缩放与底层数字呼吸脉冲
    val artworkPulse = remember(type) { Animatable(1f) }
    val counterPulse = remember(type) { Animatable(1f) }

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

    val haptics = LocalHapticFeedback.current
    val backgroundInteraction = remember { MutableInteractionSource() }

    fun triggerBlessing() {
        if (readOnly) return
        haptics.longPress()
        val nextCount = count + 1
        tapHighlightText = if (type == BlessingType.WOODEN_FISH && nextCount % WOODEN_FISH_CYCLE == 0) {
            meritCycleText
        } else {
            "+1"
        }
        interactionTrigger += 1
        onBless(wish.ifBlank { pageTitle })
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

    if (isSharePreviewVisible) {
        BlessingSharePosterDialog(
            type = type,
            count = count,
            wish = wish,
            fallbackWish = fallbackWish,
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
            // 底层 Edge-to-Edge 全屏祈福大画布：支持高频连点 + 底层大号半透明祝福计数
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
                // 0 次不显示，从第 1 次点击开始以底层半透明大数字优雅浮现
                AnimatedVisibility(
                    visible = count > 0,
                    enter = fadeIn(animationSpec = tween(260)),
                    exit = fadeOut(animationSpec = tween(180)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 52.dp, start = 16.dp, end = 16.dp),
                ) {
                    Text(
                        text = count.toString(),
                        color = palette.content.copy(alpha = 0.09f),
                        fontSize = detailWatermarkFontSize(count),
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

                if (renderer != null) {
                    BlessingArtworkCanvas(
                        renderer = renderer,
                        interactionTrigger = interactionTrigger,
                        interactive = !readOnly,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = artworkPulse.value
                                scaleX = s
                                scaleY = s
                            },
                    )
                }
            }
        },
        foreground = {
            // 前景全屏心愿流光幕 + 高频连击 +1 飘字池 + 点击粒子爆发（不拦截触摸）
            BlessingImmersiveForeground(
                type = type,
                isEasternStyle = spec.isEasternStyle,
                accentColor = palette.content,
                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                wishPhrase = wish,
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
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 仅在未写心愿时弱展示名称；一旦写下心愿，由用户心愿直接接管视觉重心
                if (wish.isBlank()) {
                    Text(
                        text = pageTitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .clip(ThemeCorners(OneBoxDesignSystem.largeRadius))
                            .then(
                                if (readOnly) Modifier else Modifier.clickable(onClick = ::openWishEditor)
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
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.blessing_wish_edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                // 中央完全留白，完整透出底层全屏祈福大画布、半透明计数与流光动效
                Spacer(modifier = Modifier.weight(1f))

                // 底部仅在未写心愿（或历史只读态）提供极简胶囊，取消原“点我一下 + 0次”按钮组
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
                } else if (wish.isBlank()) {
                    GlassSurface(
                        style = GlassStyle.Regular,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = ThemeCorners(50),
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .clip(ThemeCorners(50))
                            .clickable(onClick = ::openWishEditor),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.blessing_wish_placeholder),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.blessing_wish_edit),
                                tint = palette.content,
                                modifier = Modifier.size(16.dp),
                            )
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
    count: Int,
    wish: String,
    fallbackWish: String,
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
                    count = count,
                    wish = wish,
                    fallbackWish = fallbackWish,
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

private fun detailWatermarkFontSize(count: Int) = when {
    count >= 10_000 -> 92.sp
    count >= 1_000 -> 118.sp
    count >= 100 -> 148.sp
    else -> 184.sp
}

private const val WOODEN_FISH_CYCLE = 108
private const val MAX_WISH_LENGTH = 80
