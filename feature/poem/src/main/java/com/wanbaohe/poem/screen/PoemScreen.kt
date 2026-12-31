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

package com.wanbaohe.poem.screen

import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.arkivanov.essenty.backhandler.BackCallback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoStories
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBadge
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBrush
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDone
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFont
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShortText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextRotation
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVideogame
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.settings.domain.model.DomainFontFamily
import com.t8rin.imagetoolbox.core.settings.domain.model.FontType
import com.t8rin.imagetoolbox.core.settings.presentation.model.UiFontFamily
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.controls.selection.PickFontFamilySheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.coloredGlass
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.poem.R
import com.wanbaohe.poem.component.PoemComponent
import com.wanbaohe.poem.component.PoemUiState
import com.wanbaohe.poem.model.CharProsody
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.model.PoemDisplayMode
import com.wanbaohe.poem.model.ProsodyTone
import com.wanbaohe.poem.model.dynastySealText
import com.wanbaohe.poem.service.PoemOfflineState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PoemScreen(component: PoemComponent) {
    val uiState by component.uiState.collectAsState()
    val colorScheme = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val settingsManager = LocalSettingsManager.current
    val scope = rememberCoroutineScope()
    val immersiveState = rememberImmersiveModeState()

    var stageTextureView by remember { mutableStateOf<TextureView?>(null) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var showStudySheet by remember { mutableStateOf(false) }
    var showOfflineSheet by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showPlaygroundSheet by remember { mutableStateOf(false) }
    var showSealSheet by remember { mutableStateOf(false) }
    var calligraphyCharIndex by remember { mutableStateOf<Int?>(null) }
    var offlineBannerDismissed by remember { mutableStateOf(false) }

    val readingFont = rememberPoemReadingFontFamily(uiState.customFontPath)
    val sealAccent = poemSealColor(uiState.sealConfig.ink)
    val appBrand = stringResource(CoreR.string.app_name)

    // 离开页面即停止朗诵与自动弹诗
    DisposableEffect(Unit) {
        onDispose {
            component.stopRecite()
            component.stopAutoStrum()
        }
    }

    // 生命周期与省电协同：退后台自动挂起 OpenGL 渲染线程
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> component.setStagePaused(true)
                Lifecycle.Event.ON_RESUME -> component.setStagePaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 实时同步主题色至 OpenGL ES 3.0 诗境画幕
    LaunchedEffect(colorScheme) {
        component.syncTheme(colorScheme)
    }

    // 导出自定义字体压缩包（PickFontFamilySheet 复用）
    val exportFontsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            uri ?: return@rememberLauncherForActivityResult
            scope.launch {
                runCatching {
                    val cache = settingsManager.createCustomFontsExport() ?: return@runCatching
                    context.contentResolver.openInputStream(cache.toUri())?.use { input ->
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            input.copyTo(output)
                        }
                    }
                }.onFailure { it.makeLog("PoemExportFonts") }
            }
        },
    )

    fun triggerSharePoster() {
        val poem = uiState.poem ?: return
        val frame = runCatching { stageTextureView?.bitmap }.getOrNull()
        val spec = PoemPosterSpec(
            poem = poem,
            appBrand = appBrand,
            customFontPath = uiState.customFontPath,
            surfaceColor = colorScheme.surface,
            primaryContainerColor = colorScheme.primaryContainer,
            onSurfaceColor = colorScheme.onSurface,
            onSurfaceVariantColor = colorScheme.onSurfaceVariant,
            sealColor = sealAccent,
            isDark = colorScheme.surface.luminance() < 0.5f,
            sealConfig = uiState.sealConfig,
        )
        scope.launch {
            val poster = withContext(Dispatchers.Default) {
                PoemPosterRenderer.render(frame, spec)
            }
            frame?.recycle()
            component.sharePoster(poster) {
                poster.recycle()
            }
        }
    }

    val hasOverlay = moreMenuExpanded ||
        calligraphyCharIndex != null ||
        showSealSheet ||
        showPlaygroundSheet ||
        showStudySheet ||
        showOfflineSheet ||
        showFontSheet ||
        uiState.zenFullscreen ||
        immersiveState.isImmersive

    val dismissTopOverlay: () -> Unit = {
        when {
            moreMenuExpanded -> moreMenuExpanded = false
            calligraphyCharIndex != null -> calligraphyCharIndex = null
            showSealSheet -> showSealSheet = false
            showPlaygroundSheet -> showPlaygroundSheet = false
            showStudySheet -> showStudySheet = false
            showOfflineSheet -> showOfflineSheet = false
            showFontSheet -> showFontSheet = false
            uiState.zenFullscreen -> {
                component.setZenFullscreen(false)
                immersiveState.exitImmersive()
            }
            immersiveState.isImmersive -> immersiveState.exitImmersive()
        }
    }
    val currentDismissTopOverlay by rememberUpdatedState(dismissTopOverlay)

    // 注册 Decompose BackCallback，优先于 RootComponent.childStack(handleBackButton = true) 拦截返回键
    val decomposeBackCallback = remember(component) {
        BackCallback(isEnabled = false) {
            currentDismissTopOverlay()
        }
    }
    SideEffect {
        decomposeBackCallback.isEnabled = hasOverlay
    }
    DisposableEffect(component, decomposeBackCallback) {
        component.backHandler.register(decomposeBackCallback)
        onDispose { component.backHandler.unregister(decomposeBackCallback) }
    }

    BackHandler(enabled = hasOverlay) {
        currentDismissTopOverlay()
    }

    // 全屏单实例 OpenGL ES 3.0 水墨画幕 + 透明顶栏 + 沉浸态
    BaseScreen(
        modifier = Modifier.onPreviewKeyEvent { event ->
            if (
                event.type != KeyEventType.KeyDown ||
                showStudySheet ||
                showOfflineSheet ||
                showFontSheet ||
                showPlaygroundSheet ||
                showSealSheet ||
                calligraphyCharIndex != null
            ) {
                return@onPreviewKeyEvent false
            }
            when (event.key) {
                Key.DirectionLeft -> {
                    component.stepHistory(-1)
                    true
                }
                Key.DirectionRight -> {
                    component.stepHistory(1)
                    true
                }
                Key.R -> {
                    component.refresh()
                    true
                }
                Key.Spacebar -> {
                    component.toggleRecite()
                    true
                }
                Key.F -> {
                    component.toggleFavorite()
                    true
                }
                Key.M -> {
                    component.toggleMemoryVeil()
                    true
                }
                Key.V -> {
                    component.cycleDisplayMode()
                    true
                }
                Key.Escape -> {
                    if (uiState.zenFullscreen || immersiveState.isImmersive) {
                        component.setZenFullscreen(false)
                        immersiveState.exitImmersive()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        },
        title = stringResource(R.string.poem_page_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        isBackHandler = false,
        immersiveModeState = immersiveState,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        background = {
            GameSurface(
                controller = component.engineController,
                modifier = Modifier.fillMaxSize(),
                onSnapshot = {},
                translucent = true,
                handleTouchInView = false,
                onViewReady = { view -> stageTextureView = view as? TextureView },
            )
        },
        actions = {
            GlassIconButton(onClick = { showPlaygroundSheet = true }) {
                Icon(
                    imageVector = Icons.Outlined.LineVideogame,
                    contentDescription = stringResource(R.string.poem_play_entry),
                    tint = colorScheme.onSurface,
                )
            }
            GlassIconButton(onClick = component::navigateToSearch) {
                Icon(
                    imageVector = Icons.Outlined.LineSearch,
                    contentDescription = stringResource(R.string.poem_search),
                    tint = colorScheme.onSurface,
                )
            }
            Box {
                GlassIconButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.poem_menu_more),
                        tint = colorScheme.onSurface,
                    )
                }
                PoemMoreDropdownMenu(
                    expanded = moreMenuExpanded,
                    uiState = uiState,
                    onDismiss = { moreMenuExpanded = false },
                    onOpenPlayground = {
                        moreMenuExpanded = false
                        showPlaygroundSheet = true
                    },
                    onToggleProsodyGuqin = {
                        moreMenuExpanded = false
                        component.toggleProsodyGuqin()
                    },
                    onOpenCalligraphy = {
                        moreMenuExpanded = false
                        calligraphyCharIndex = 0
                    },
                    onOpenSealWorkshop = {
                        moreMenuExpanded = false
                        showSealSheet = true
                    },
                    onCycleDisplayMode = {
                        moreMenuExpanded = false
                        component.cycleDisplayMode()
                    },
                    onToggleMemoryVeil = {
                        moreMenuExpanded = false
                        component.toggleMemoryVeil()
                    },
                    onOpenFontPicker = {
                        moreMenuExpanded = false
                        showFontSheet = true
                    },
                    onSharePoster = {
                        moreMenuExpanded = false
                        triggerSharePoster()
                    },
                    onCreateTextCard = {
                        moreMenuExpanded = false
                        component.createTextCard()
                    },
                    onOpenOffline = {
                        moreMenuExpanded = false
                        component.refreshOfflineState()
                        showOfflineSheet = true
                    },
                    onToggleAudio = {
                        moreMenuExpanded = false
                        component.toggleAudio()
                    },
                    onToggleStaticBackdrop = {
                        moreMenuExpanded = false
                        component.toggleStaticBackdrop()
                    },
                )
            }
        },
    ) {
        val poem = uiState.poem
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
        ) {
            val isWide = maxWidth >= 760.dp || (maxWidth > maxHeight * 1.10f && maxWidth >= 600.dp)
            val heroCenterX = if (isWide && !uiState.zenFullscreen) 0.29f else 0.50f
            val heroRadius = if (isWide) 0.24f else 0.30f

            // 根据横竖屏与禅意模式实时调整 OpenGL 诗境避让焦点
            LaunchedEffect(heroCenterX, heroRadius) {
                component.updateStageInteraction(
                    tiltX = 0f,
                    tiltY = 0f,
                    scrollProgress = 0f,
                    pagerOffset = 0f,
                    heroCenterX = heroCenterX,
                    heroCenterY = 0.52f,
                    heroRadius = heroRadius,
                )
            }

            when {
                poem == null && uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                poem == null && uiState.error != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.poem_load_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                        )
                        GlassTonalButton(
                            onClick = component::refresh,
                            modifier = Modifier.padding(top = 12.dp),
                        ) {
                            Text(text = stringResource(R.string.poem_retry))
                        }
                    }
                }

                poem != null -> {
                    if (isWide) {
                        PoemPadDualPaneLayout(
                            poem = poem,
                            uiState = uiState,
                            fontFamily = readingFont,
                            immersive = immersiveState.isImmersive || uiState.zenFullscreen,
                            offlineBannerDismissed = offlineBannerDismissed,
                            onDismissOfflineBanner = { offlineBannerDismissed = true },
                            onOpenOfflineSheet = {
                                component.refreshOfflineState()
                                showOfflineSheet = true
                            },
                            onStartOfflineDownload = component::startOfflineDownload,
                            onCancelOfflineDownload = component::cancelOfflineDownload,
                            onSelectPoem = component::selectPoem,
                            onRefresh = component::refresh,
                            onToggleRecite = component::toggleRecite,
                            onToggleFavorite = { component.toggleFavorite(heroCenterX, 0.45f) },
                            onSelectDisplayMode = component::setDisplayMode,
                            onToggleProsodyGuqin = component::toggleProsodyGuqin,
                            onPluckChar = { key, nx, ny, p ->
                                component.pluckPoemChar(key, nx, ny, p.pitchIndex, p.tone == ProsodyTone.PING, p.isRhyme)
                            },
                            onToggleAutoStrum = component::toggleAutoStrum,
                            onOpenSealWorkshop = { showSealSheet = true },
                            onOpenCalligraphyChar = { idx -> calligraphyCharIndex = idx },
                            onToggleMemoryVeil = component::toggleMemoryVeil,
                            onToggleZen = {
                                val next = !uiState.zenFullscreen
                                component.setZenFullscreen(next)
                                if (next) immersiveState.enterImmersive() else immersiveState.exitImmersive()
                            },
                            onRevealVeil = component::revealVeilToken,
                            onRevealAllVeils = component::revealAllVeils,
                            onToggleFocusLine = component::toggleFocusLine,
                            onStageTap = { nx, ny -> component.triggerInkRipple(nx, ny, 0.95f) },
                            onStageDoubleTap = {
                                val next = !uiState.zenFullscreen
                                component.setZenFullscreen(next)
                                if (next) immersiveState.enterImmersive() else immersiveState.exitImmersive()
                            },
                            onPagerOffsetChanged = { offset ->
                                component.updateStageInteraction(
                                    tiltX = 0f,
                                    tiltY = 0f,
                                    scrollProgress = 0f,
                                    pagerOffset = offset,
                                    heroCenterX = heroCenterX,
                                    heroCenterY = 0.52f,
                                    heroRadius = heroRadius,
                                )
                            },
                            onSelectStudyTab = component::selectStudyTab,
                            onGenerateInsight = component::generateInsight,
                            onGenerateTranslation = component::generateTranslation,
                            onGeneratePinyin = component::generatePinyin,
                            onClearHistory = component::clearHistory,
                            onToggleHistoryFavoritesOnly = component::toggleHistoryFavoritesOnly,
                            onDeskSearchQueryChange = component::onDeskSearchQueryChange,
                            onDeskSearch = component::searchInDesk,
                            onOpenDeskPoem = component::openDeskPoem,
                        )
                    } else {
                        PoemPhoneStageLayout(
                            poem = poem,
                            uiState = uiState,
                            fontFamily = readingFont,
                            immersive = immersiveState.isImmersive,
                            offlineBannerDismissed = offlineBannerDismissed,
                            onDismissOfflineBanner = { offlineBannerDismissed = true },
                            onOpenOfflineSheet = {
                                component.refreshOfflineState()
                                showOfflineSheet = true
                            },
                            onStartOfflineDownload = component::startOfflineDownload,
                            onSelectPoem = component::selectPoem,
                            onRefresh = component::refresh,
                            onToggleRecite = component::toggleRecite,
                            onToggleFavorite = { component.toggleFavorite(0.50f, 0.42f) },
                            onSelectDisplayMode = component::setDisplayMode,
                            onToggleProsodyGuqin = component::toggleProsodyGuqin,
                            onPluckChar = { key, nx, ny, p ->
                                component.pluckPoemChar(key, nx, ny, p.pitchIndex, p.tone == ProsodyTone.PING, p.isRhyme)
                            },
                            onToggleAutoStrum = component::toggleAutoStrum,
                            onOpenSealWorkshop = { showSealSheet = true },
                            onOpenCalligraphyChar = { idx -> calligraphyCharIndex = idx },
                            onOpenStudySheet = { showStudySheet = true },
                            onRevealVeil = component::revealVeilToken,
                            onRevealAllVeils = component::revealAllVeils,
                            onToggleFocusLine = component::toggleFocusLine,
                            onStageTap = { nx, ny -> component.triggerInkRipple(nx, ny, 0.95f) },
                            onStageDoubleTap = {
                                if (immersiveState.isImmersive) {
                                    immersiveState.exitImmersive()
                                } else {
                                    immersiveState.enterImmersive()
                                }
                            },
                            onPagerOffsetChanged = { offset ->
                                component.updateStageInteraction(
                                    tiltX = 0f,
                                    tiltY = 0f,
                                    scrollProgress = 0f,
                                    pagerOffset = offset,
                                    heroCenterX = 0.50f,
                                    heroCenterY = 0.52f,
                                    heroRadius = 0.30f,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    // 手机端统一品鉴底抽屉（Pad 端常驻右侧书案，不遮挡诗卷）
    if (uiState.poem != null) {
        EnhancedModalBottomSheet(
            visible = showStudySheet,
            onDismiss = { showStudySheet = it },
        ) {
            PoemStudyPanel(
                poem = uiState.poem!!,
                uiState = uiState,
                includeSearchTab = false,
                onSelectTab = component::selectStudyTab,
                onGenerateInsight = component::generateInsight,
                onGenerateTranslation = component::generateTranslation,
                onGeneratePinyin = component::generatePinyin,
                onSelectPoem = { id ->
                    component.selectPoem(id)
                    showStudySheet = false
                },
                onClearHistory = component::clearHistory,
                onToggleHistoryFavoritesOnly = component::toggleHistoryFavoritesOnly,
                onDeskSearchQueryChange = component::onDeskSearchQueryChange,
                onDeskSearch = component::searchInDesk,
                onOpenDeskPoem = component::openDeskPoem,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 560.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal)
                    .padding(bottom = 16.dp),
            )
        }
    }

    PoemOfflineSheet(
        visible = showOfflineSheet,
        offlineState = uiState.offlineState,
        offlinePoemCount = uiState.offlinePoemCount,
        onDownload = component::startOfflineDownload,
        onCancel = component::cancelOfflineDownload,
        onDelete = component::deleteOfflineLibrary,
        onDismiss = { showOfflineSheet = it },
    )

    PoemPlaygroundSheet(
        visible = showPlaygroundSheet,
        gameEngine = component.gameEngine,
        fontFamily = readingFont,
        bestFeihuaStreak = uiState.bestFeihuaStreak,
        bestMosaicStreak = uiState.bestMosaicStreak,
        onUpdateBestFeihua = component::updateBestFeihuaStreak,
        onUpdateBestMosaic = component::updateBestMosaicStreak,
        onPlayNote = component::playGameGuqinNote,
        onOpenPoemById = component::openPoemById,
        onDismiss = { showPlaygroundSheet = false },
    )

    uiState.poem?.let { activePoem ->
        PoemSealWorkshopSheet(
            visible = showSealSheet,
            config = uiState.sealConfig,
            fallbackDynastyText = activePoem.dynastySealText(),
            onSave = component::saveSealConfig,
            onDismiss = { showSealSheet = false },
        )

        val practiceChars = remember(activePoem.id, activePoem.content, activePoem.pinyin) {
            splitPoemSegments(activePoem).flatMap { seg ->
                seg.cells.mapIndexed { idx, cell ->
                    CalligraphyCharItem(cell.char, seg.pinyinTokens.getOrNull(idx))
                }
            }
        }
        PoemCalligraphyPracticeSheet(
            visible = calligraphyCharIndex != null,
            chars = practiceChars,
            initialIndex = calligraphyCharIndex ?: 0,
            fontFamily = readingFont,
            customFontPath = uiState.customFontPath,
            poemTitle = activePoem.title,
            onShareBitmap = { bmp ->
                component.sharePoster(bmp) { bmp.recycle() }
            },
            onDismiss = { calligraphyCharIndex = null },
        )
    }

    // 复用全局可下载/自定义书法字体选择器（0 KB APK 体积增量）
    PickFontFamilySheet(
        visible = showFontSheet,
        onDismiss = { showFontSheet = false },
        onFontSelected = { font ->
            val path = (font.type as? FontType.File)?.path
            component.setReadingFont(path = path, name = font.name)
            showFontSheet = false
        },
        onAddFont = { uri ->
            scope.launch {
                val imported = settingsManager.importCustomFont(uri.toString())
                if (imported != null) {
                    component.setReadingFont(path = imported.filePath, name = imported.name)
                    AppToastHost.showConfetti()
                } else {
                    AppToastHost.showToast(
                        message = context.getString(com.t8rin.imagetoolbox.core.resources.R.string.wrong_font),
                        icon = Icons.Outlined.LineText,
                    )
                }
            }
        },
        onRemoveFont = { font ->
            scope.launch {
                settingsManager.removeCustomFont(font.asDomain() as DomainFontFamily.Custom)
                if ((font.type as? FontType.File)?.path == uiState.customFontPath) {
                    component.setReadingFont(null, null)
                }
            }
        },
        onExportFonts = {
            runCatching {
                val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault()).format(Date())
                exportFontsLauncher.launch("FONTS_EXPORT_$stamp.zip")
            }.onFailure {
                AppToastHost.showActivateFilesToast()
            }
        },
    )
}

/** 手机竖屏三段式沉浸诗卷：全屏无框诗卷 + 顶部离线引导轻胶囊 + 底部快捷排版切换与四器玻璃坞 */
@Composable
private fun PoemPhoneStageLayout(
    poem: Poem,
    uiState: PoemUiState,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    immersive: Boolean,
    offlineBannerDismissed: Boolean,
    onDismissOfflineBanner: () -> Unit,
    onOpenOfflineSheet: () -> Unit,
    onStartOfflineDownload: () -> Unit,
    onSelectPoem: (Long) -> Unit,
    onRefresh: () -> Unit,
    onToggleRecite: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectDisplayMode: (PoemDisplayMode) -> Unit,
    onToggleProsodyGuqin: () -> Unit,
    onPluckChar: (String, Float, Float, CharProsody) -> Unit,
    onToggleAutoStrum: () -> Unit,
    onOpenSealWorkshop: () -> Unit,
    onOpenCalligraphyChar: (Int) -> Unit,
    onOpenStudySheet: () -> Unit,
    onRevealVeil: (String) -> Unit,
    onRevealAllVeils: (Set<String>) -> Unit,
    onToggleFocusLine: (Int) -> Unit,
    onStageTap: (Float, Float) -> Unit,
    onStageDoubleTap: () -> Unit,
    onPagerOffsetChanged: (Float) -> Unit,
) {
    val showOfflinePill = !immersive &&
        uiState.offlineState !is PoemOfflineState.Ready &&
        (!offlineBannerDismissed || uiState.offlineState is PoemOfflineState.Downloading || uiState.offlineState is PoemOfflineState.Extracting)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (immersive) Modifier.statusBarsPadding() else Modifier)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        onStageTap(offset.x / w, 1f - offset.y / h)
                    },
                    onDoubleTap = { onStageDoubleTap() },
                )
            },
    ) {
        PoemScrollPager(
            poem = poem,
            history = uiState.history,
            uiState = uiState,
            fontFamily = fontFamily,
            isWideStage = false,
            bottomClearance = if (immersive) 28.dp else 148.dp,
            onPageSelected = onSelectPoem,
            onPagerOffsetChanged = onPagerOffsetChanged,
            onPluckChar = onPluckChar,
            onToggleAutoStrum = onToggleAutoStrum,
            onOpenSealWorkshop = onOpenSealWorkshop,
            onOpenCalligraphyChar = onOpenCalligraphyChar,
            onRevealVeil = onRevealVeil,
            onRevealAllVeils = onRevealAllVeils,
            onToggleFocusLine = onToggleFocusLine,
            onToggleFavorite = onToggleFavorite,
            modifier = Modifier.fillMaxSize(),
        )

        // 顶部轻柔离线引导胶囊（未下载或下载中可见，就绪后自动消失）
        AnimatedVisibility(
            visible = showOfflinePill,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 4.dp),
        ) {
            PoemOfflineTopPill(
                offlineState = uiState.offlineState,
                onOpenSheet = onOpenOfflineSheet,
                onStartDownload = onStartOfflineDownload,
                onDismiss = onDismissOfflineBanner,
            )
        }

        // 底部：快捷三版式切换与弹诗胶囊 + 四器悬浮玻璃坞
        AnimatedVisibility(
            visible = !immersive,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PoemLayoutQuickSwitcher(
                    selectedMode = uiState.displayMode,
                    prosodyGuqinEnabled = uiState.prosodyGuqinEnabled,
                    onSelectMode = onSelectDisplayMode,
                    onToggleProsodyGuqin = onToggleProsodyGuqin,
                )
                PoemFloatingDock(
                    poem = poem,
                    uiState = uiState,
                    isWide = false,
                    onRefresh = onRefresh,
                    onToggleRecite = onToggleRecite,
                    onToggleFavorite = onToggleFavorite,
                    onOpenStudy = onOpenStudySheet,
                    onToggleMemoryVeil = null,
                    onToggleZen = null,
                )
            }
        }
    }
}

/**
 * Pad 横屏「案头书斋」双栏布局：
 * - 左侧 58%：无框沉浸诗卷主舞台 + 顶部离线引导 + 底部三版式快切与悬浮书斋坞
 * - 右侧 42%：常驻半透明青玉玻璃书案（赏析 | 译文 | 书签历史 | 快捷搜诗），左读诗右看解实时联动
 */
@Composable
private fun PoemPadDualPaneLayout(
    poem: Poem,
    uiState: PoemUiState,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    immersive: Boolean,
    offlineBannerDismissed: Boolean,
    onDismissOfflineBanner: () -> Unit,
    onOpenOfflineSheet: () -> Unit,
    onStartOfflineDownload: () -> Unit,
    onCancelOfflineDownload: () -> Unit,
    onSelectPoem: (Long) -> Unit,
    onRefresh: () -> Unit,
    onToggleRecite: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectDisplayMode: (PoemDisplayMode) -> Unit,
    onToggleProsodyGuqin: () -> Unit,
    onPluckChar: (String, Float, Float, CharProsody) -> Unit,
    onToggleAutoStrum: () -> Unit,
    onOpenSealWorkshop: () -> Unit,
    onOpenCalligraphyChar: (Int) -> Unit,
    onToggleMemoryVeil: () -> Unit,
    onToggleZen: () -> Unit,
    onRevealVeil: (String) -> Unit,
    onRevealAllVeils: (Set<String>) -> Unit,
    onToggleFocusLine: (Int) -> Unit,
    onStageTap: (Float, Float) -> Unit,
    onStageDoubleTap: () -> Unit,
    onPagerOffsetChanged: (Float) -> Unit,
    onSelectStudyTab: (com.wanbaohe.poem.model.PoemStudyTab) -> Unit,
    onGenerateInsight: () -> Unit,
    onGenerateTranslation: () -> Unit,
    onGeneratePinyin: () -> Unit,
    onClearHistory: () -> Unit,
    onToggleHistoryFavoritesOnly: () -> Unit,
    onDeskSearchQueryChange: (String) -> Unit,
    onDeskSearch: (String?) -> Unit,
    onOpenDeskPoem: (Poem) -> Unit,
) {
    val showOfflinePill = !uiState.zenFullscreen &&
        uiState.offlineState !is PoemOfflineState.Ready &&
        (!offlineBannerDismissed || uiState.offlineState is PoemOfflineState.Downloading || uiState.offlineState is PoemOfflineState.Extracting)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .then(if (immersive) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = AppTheme.dimens.pageHorizontal)
            .navigationBarsPadding(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // 左侧诗卷主舞台（禅意全屏时自动占满 100%）
        Box(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            onStageTap(offset.x / w, 1f - offset.y / h)
                        },
                        onDoubleTap = { onStageDoubleTap() },
                    )
                },
        ) {
            PoemScrollPager(
                poem = poem,
                history = uiState.history,
                uiState = uiState,
                fontFamily = fontFamily,
                isWideStage = true,
                bottomClearance = if (uiState.zenFullscreen) 32.dp else 136.dp,
                onPageSelected = onSelectPoem,
                onPagerOffsetChanged = onPagerOffsetChanged,
                onPluckChar = onPluckChar,
                onToggleAutoStrum = onToggleAutoStrum,
                onOpenSealWorkshop = onOpenSealWorkshop,
                onOpenCalligraphyChar = onOpenCalligraphyChar,
                onRevealVeil = onRevealVeil,
                onRevealAllVeils = onRevealAllVeils,
                onToggleFocusLine = onToggleFocusLine,
                onToggleFavorite = onToggleFavorite,
                modifier = Modifier.fillMaxSize(),
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = showOfflinePill,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
            ) {
                PoemOfflineTopPill(
                    offlineState = uiState.offlineState,
                    onOpenSheet = onOpenOfflineSheet,
                    onStartDownload = onStartOfflineDownload,
                    onDismiss = onDismissOfflineBanner,
                )
            }

            // 左栏底部：三版式与弹诗快切 + 书斋悬浮操作坞
            androidx.compose.animation.AnimatedVisibility(
                visible = !uiState.zenFullscreen,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PoemLayoutQuickSwitcher(
                        selectedMode = uiState.displayMode,
                        prosodyGuqinEnabled = uiState.prosodyGuqinEnabled,
                        onSelectMode = onSelectDisplayMode,
                        onToggleProsodyGuqin = onToggleProsodyGuqin,
                    )
                    PoemFloatingDock(
                        poem = poem,
                        uiState = uiState,
                        isWide = true,
                        onRefresh = onRefresh,
                        onToggleRecite = onToggleRecite,
                        onToggleFavorite = onToggleFavorite,
                        onOpenStudy = null,
                        onToggleMemoryVeil = onToggleMemoryVeil,
                        onToggleZen = onToggleZen,
                    )
                }
            }

            // 禅意全屏时保留极克制退出角标
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.zenFullscreen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                GlassIconButton(onClick = onToggleZen) {
                    Icon(
                        imageVector = Icons.Outlined.LineFullscreenExit,
                        contentDescription = stringResource(R.string.poem_zen_exit),
                    )
                }
            }
        }

        // 右侧 42% 常驻青玉书案（禅意全屏时优雅滑出）
        AnimatedVisibility(
            visible = !uiState.zenFullscreen,
            enter = fadeIn() + slideInHorizontally { it / 3 },
            exit = fadeOut() + slideOutHorizontally { it / 3 },
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
                .padding(top = 6.dp, bottom = 16.dp),
        ) {
            GlassSurface(
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                modifier = Modifier.fillMaxSize(),
            ) {
                PoemStudyPanel(
                    poem = poem,
                    uiState = uiState,
                    includeSearchTab = true,
                    onSelectTab = onSelectStudyTab,
                    onGenerateInsight = onGenerateInsight,
                    onGenerateTranslation = onGenerateTranslation,
                    onGeneratePinyin = onGeneratePinyin,
                    onSelectPoem = onSelectPoem,
                    onClearHistory = onClearHistory,
                    onToggleHistoryFavoritesOnly = onToggleHistoryFavoritesOnly,
                    onDeskSearchQueryChange = onDeskSearchQueryChange,
                    onDeskSearch = onDeskSearch,
                    onOpenDeskPoem = onOpenDeskPoem,
                    onDownloadOffline = onStartOfflineDownload,
                    onCancelOffline = onCancelOfflineDownload,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                )
            }
        }
    }
}

/** 左右翻卷 HorizontalPager，双向同步 history 并连续推送视差位移给 OpenGL 水墨画幕 */
@Composable
private fun PoemScrollPager(
    poem: Poem,
    history: List<Poem>,
    uiState: PoemUiState,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    isWideStage: Boolean,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onPageSelected: (Long) -> Unit,
    onPagerOffsetChanged: (Float) -> Unit,
    onPluckChar: (String, Float, Float, CharProsody) -> Unit,
    onToggleAutoStrum: () -> Unit,
    onOpenSealWorkshop: () -> Unit,
    onOpenCalligraphyChar: (Int) -> Unit,
    onRevealVeil: (String) -> Unit,
    onRevealAllVeils: (Set<String>) -> Unit,
    onToggleFocusLine: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentIndex = history.indexOfFirst { it.id == poem.id }
    if (currentIndex < 0) {
        SinglePoemStageContainer(
            poem = poem,
            uiState = uiState,
            fontFamily = fontFamily,
            isWideStage = isWideStage,
            bottomClearance = bottomClearance,
            pageBadge = null,
            onPluckChar = onPluckChar,
            onToggleAutoStrum = onToggleAutoStrum,
            onOpenSealWorkshop = onOpenSealWorkshop,
            onOpenCalligraphyChar = onOpenCalligraphyChar,
            onRevealVeil = onRevealVeil,
            onRevealAllVeils = onRevealAllVeils,
            onToggleFocusLine = onToggleFocusLine,
            onToggleFavorite = onToggleFavorite,
            modifier = modifier,
        )
        return
    }

    val pagerState: PagerState = rememberPagerState(
        initialPage = currentIndex,
        pageCount = { history.size },
    )
    val latestHistory by rememberUpdatedState(history)
    val latestPoemId by rememberUpdatedState(poem.id)

    LaunchedEffect(poem.id) {
        val index = latestHistory.indexOfFirst { it.id == poem.id }
        if (index >= 0 && index != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(index)
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val pagePoem = latestHistory.getOrNull(page) ?: return@collect
            if (pagePoem.id != latestPoemId) {
                onPageSelected(pagePoem.id)
            }
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            .distinctUntilChanged()
            .collect { offset ->
                onPagerOffsetChanged(offset)
            }
    }

    HorizontalPager(
        state = pagerState,
        key = { index -> latestHistory.getOrNull(index)?.id ?: -(index + 1L) },
        modifier = modifier,
    ) { page ->
        latestHistory.getOrNull(page)?.let { pagePoem ->
            val badge = if (latestHistory.size > 1) "${page + 1} / ${latestHistory.size}" else null
            SinglePoemStageContainer(
                poem = pagePoem,
                uiState = uiState,
                fontFamily = fontFamily,
                isWideStage = isWideStage,
                bottomClearance = bottomClearance,
                pageBadge = badge,
                onPluckChar = onPluckChar,
                onToggleAutoStrum = onToggleAutoStrum,
                onOpenSealWorkshop = onOpenSealWorkshop,
                onOpenCalligraphyChar = onOpenCalligraphyChar,
                onRevealVeil = onRevealVeil,
                onRevealAllVeils = onRevealAllVeils,
                onToggleFocusLine = onToggleFocusLine,
                onToggleFavorite = onToggleFavorite,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SinglePoemStageContainer(
    poem: Poem,
    uiState: PoemUiState,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    isWideStage: Boolean,
    bottomClearance: androidx.compose.ui.unit.Dp,
    pageBadge: String?,
    onPluckChar: (String, Float, Float, CharProsody) -> Unit,
    onToggleAutoStrum: () -> Unit,
    onOpenSealWorkshop: () -> Unit,
    onOpenCalligraphyChar: (Int) -> Unit,
    onRevealVeil: (String) -> Unit,
    onRevealAllVeils: (Set<String>) -> Unit,
    onToggleFocusLine: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    start = AppTheme.dimens.pageHorizontal,
                    end = AppTheme.dimens.pageHorizontal,
                    top = 12.dp,
                    bottom = bottomClearance,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = (this@BoxWithConstraints.maxHeight - bottomClearance - 24.dp).coerceAtLeast(220.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PoemEditorialCanvas(
                        poem = poem,
                        displayMode = uiState.displayMode,
                        fontFamily = fontFamily,
                        memoryVeilEnabled = uiState.memoryVeilEnabled,
                        revealedVeilKeys = uiState.revealedVeilKeys,
                        focusedLineIndex = uiState.focusedLineIndex,
                        isWideStage = isWideStage,
                        sealConfig = uiState.sealConfig,
                        prosodyGuqinEnabled = uiState.prosodyGuqinEnabled,
                        activeGuqinCharKey = uiState.activeGuqinCharKey,
                        isAutoStrumming = uiState.isAutoStrumming,
                        onPluckChar = onPluckChar,
                        onToggleAutoStrum = onToggleAutoStrum,
                        onOpenSealWorkshop = onOpenSealWorkshop,
                        onOpenCalligraphyChar = onOpenCalligraphyChar,
                        onRevealVeil = onRevealVeil,
                        onRevealAllVeils = onRevealAllVeils,
                        onToggleFocusLine = onToggleFocusLine,
                        onToggleFavorite = onToggleFavorite,
                    )
                    if (pageBadge != null) {
                        Spacer(modifier = Modifier.height(22.dp))
                        Text(
                            text = "${stringResource(uiState.mood.labelRes)} · $pageBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.56f),
                            letterSpacing = 1.5.sp,
                        )
                    }
                }
            }
        }
    }
}

/** 顶部克制离线词库引导胶囊（未下载时一键触发下载，下载中实时展示进度，就绪后自动消失） */
@Composable
private fun PoemOfflineTopPill(
    offlineState: PoemOfflineState,
    onOpenSheet: () -> Unit,
    onStartDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isBusy = offlineState is PoemOfflineState.Downloading || offlineState is PoemOfflineState.Extracting

    GlassSurface(
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onOpenSheet),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 1.8.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.LineCloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(15.dp),
                )
            }

            val label = when (offlineState) {
                is PoemOfflineState.Downloading -> {
                    val pct = offlineState.progress?.let { (it * 100).toInt() }
                    if (pct != null) {
                        stringResource(R.string.poem_offline_downloading_pct, pct)
                    } else {
                        stringResource(R.string.poem_offline_downloading)
                    }
                }
                is PoemOfflineState.Extracting -> stringResource(R.string.poem_offline_extracting_short)
                else -> stringResource(R.string.poem_offline_banner_hint)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
            )

            if (!isBusy) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .coloredGlass(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(50),
                            borderWidth = 0.dp,
                        )
                        .clickable(onClick = onStartDownload)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (offlineState is PoemOfflineState.Failed) {
                                R.string.poem_retry
                            } else {
                                R.string.poem_offline_quick_download
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.poem_cancel),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

/** 快捷三版式切换胶囊（清赏 | 长卷 | 习字），拇指区一触直达任意版式 */
@Composable
private fun PoemLayoutQuickSwitcher(
    selectedMode: PoemDisplayMode,
    prosodyGuqinEnabled: Boolean,
    onSelectMode: (PoemDisplayMode) -> Unit,
    onToggleProsodyGuqin: () -> Unit,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            PoemDisplayMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val icon = when (mode) {
                    PoemDisplayMode.EDITORIAL -> Icons.Outlined.LineShortText
                    PoemDisplayMode.VERTICAL_SCROLL -> Icons.Outlined.LineTextRotation
                    PoemDisplayMode.CALLIGRAPHY_GRID -> Icons.Outlined.LineGridOn
                }
                val contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .then(
                            if (selected) {
                                Modifier.coloredGlass(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50),
                                    borderWidth = 0.dp,
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(mode.shortLabelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
            // 平仄 · 抚琴弹诗一键快切
            val guqinColor = if (prosodyGuqinEnabled) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .then(
                        if (prosodyGuqinEnabled) {
                            Modifier.coloredGlass(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50),
                                borderWidth = 0.dp,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(onClick = onToggleProsodyGuqin)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineMusicNote,
                    contentDescription = null,
                    tint = guqinColor,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.poem_prosody_guqin_short),
                    style = MaterialTheme.typography.labelSmall,
                    color = guqinColor,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 底部悬浮轻玻璃操作坞（手机端 4 器，Pad 端增加默背/禅意全屏） */
@Composable
private fun PoemFloatingDock(
    poem: Poem,
    uiState: PoemUiState,
    isWide: Boolean,
    onRefresh: () -> Unit,
    onToggleRecite: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenStudy: (() -> Unit)?,
    onToggleMemoryVeil: (() -> Unit)?,
    onToggleZen: (() -> Unit)?,
) {
    val sealRed = poemSealColor()
    val hasStudyContent = !poem.aiInsight.isNullOrBlank() || !poem.translation.isNullOrBlank()

    GlassSurface(
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DockActionItem(
                icon = Icons.Outlined.LineRestartAlt,
                label = stringResource(R.string.poem_dock_next),
                loading = uiState.isLoading,
                onClick = onRefresh,
            )
            DockActionItem(
                icon = if (uiState.isReciting) Icons.Outlined.LineStop else Icons.Outlined.LineVolumeUp,
                label = stringResource(if (uiState.isReciting) R.string.poem_recite_stop else R.string.poem_recite),
                loading = uiState.isSynthesizingSpeech,
                highlighted = uiState.isReciting,
                onClick = onToggleRecite,
            )
            DockActionItem(
                icon = if (poem.isFavorite) Icons.Outlined.LineFavoriteFilled else Icons.Outlined.LineFavorite,
                label = stringResource(if (poem.isFavorite) R.string.poem_favorited else R.string.poem_favorite),
                tintOverride = if (poem.isFavorite) sealRed else null,
                highlighted = poem.isFavorite,
                onClick = onToggleFavorite,
            )
            if (!isWide && onOpenStudy != null) {
                DockActionItem(
                    icon = Icons.Outlined.LineBook,
                    label = stringResource(R.string.poem_dock_study),
                    showBadgeDot = hasStudyContent,
                    onClick = onOpenStudy,
                )
            }
            if (isWide) {
                if (onToggleMemoryVeil != null) {
                    DockActionItem(
                        icon = Icons.Outlined.LineMagic,
                        label = stringResource(R.string.poem_menu_memory_veil),
                        highlighted = uiState.memoryVeilEnabled,
                        onClick = onToggleMemoryVeil,
                    )
                }
                if (onToggleZen != null) {
                    DockActionItem(
                        icon = Icons.Outlined.LineFullscreen,
                        label = stringResource(R.string.poem_zen_enter),
                        onClick = onToggleZen,
                    )
                }
            }
        }
    }
}

@Composable
private fun DockActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    loading: Boolean = false,
    highlighted: Boolean = false,
    showBadgeDot: Boolean = false,
    tintOverride: Color? = null,
) {
    val scale by animateFloatAsState(
        targetValue = if (highlighted) 1.05f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dockScale",
    )
    val contentColor = tintOverride ?: if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .then(
                if (highlighted && tintOverride == null) {
                    Modifier.coloredGlass(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                        borderWidth = 0.dp,
                    )
                } else {
                    Modifier
                }
            )
            .clickable(enabled = !loading, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(17.dp),
                        strokeWidth = 2.dp,
                        color = contentColor,
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (showBadgeDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(6.dp)
                            .background(MaterialTheme.colorScheme.onPrimaryContainer, CircleShape),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PoemMoreDropdownMenu(
    expanded: Boolean,
    uiState: PoemUiState,
    onDismiss: () -> Unit,
    onOpenPlayground: () -> Unit,
    onToggleProsodyGuqin: () -> Unit,
    onOpenCalligraphy: () -> Unit,
    onOpenSealWorkshop: () -> Unit,
    onCycleDisplayMode: () -> Unit,
    onToggleMemoryVeil: () -> Unit,
    onOpenFontPicker: () -> Unit,
    onSharePoster: () -> Unit,
    onCreateTextCard: () -> Unit,
    onOpenOffline: () -> Unit,
    onToggleAudio: () -> Unit,
    onToggleStaticBackdrop: () -> Unit,
) {
    val isOfflineReady = uiState.offlineState is PoemOfflineState.Ready

    EnhancedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.poem_play_entry)) },
            leadingIcon = { Icon(Icons.Outlined.LineVideogame, contentDescription = null) },
            onClick = onOpenPlayground,
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (uiState.prosodyGuqinEnabled) R.string.poem_menu_prosody_guqin_on
                        else R.string.poem_menu_prosody_guqin
                    )
                )
            },
            leadingIcon = { Icon(Icons.Outlined.LineMusicNote, contentDescription = null) },
            onClick = onToggleProsodyGuqin,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.poem_calligraphy_title)) },
            leadingIcon = { Icon(Icons.Outlined.LineBrush, contentDescription = null) },
            enabled = uiState.poem != null,
            onClick = onOpenCalligraphy,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.poem_seal_workshop_title)) },
            leadingIcon = { Icon(Icons.Outlined.LineBadge, contentDescription = null) },
            enabled = uiState.poem != null,
            onClick = onOpenSealWorkshop,
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        R.string.poem_menu_layout_fmt,
                        stringResource(uiState.displayMode.labelRes),
                    )
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = when (uiState.displayMode) {
                        PoemDisplayMode.EDITORIAL -> Icons.Outlined.LineShortText
                        PoemDisplayMode.VERTICAL_SCROLL -> Icons.Outlined.LineTextRotation
                        PoemDisplayMode.CALLIGRAPHY_GRID -> Icons.Outlined.LineGridOn
                    },
                    contentDescription = null,
                )
            },
            onClick = onCycleDisplayMode,
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (uiState.memoryVeilEnabled) R.string.poem_menu_memory_veil_on
                        else R.string.poem_menu_memory_veil
                    )
                )
            },
            leadingIcon = { Icon(Icons.Outlined.LineMagic, contentDescription = null) },
            onClick = onToggleMemoryVeil,
        )
        DropdownMenuItem(
            text = {
                val fontName = uiState.customFontName ?: stringResource(R.string.poem_font_serif_default)
                Text(stringResource(R.string.poem_menu_font_fmt, fontName))
            },
            leadingIcon = { Icon(Icons.Outlined.LineFont, contentDescription = null) },
            onClick = onOpenFontPicker,
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        DropdownMenuItem(
            text = { Text(stringResource(R.string.poem_share_poster)) },
            leadingIcon = { Icon(Icons.Outlined.LineShare, contentDescription = null) },
            enabled = uiState.poem != null,
            onClick = onSharePoster,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.poem_make_card)) },
            leadingIcon = { Icon(Icons.Outlined.LineTextCard, contentDescription = null) },
            enabled = uiState.poem != null,
            onClick = onCreateTextCard,
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.poem_offline_title)) },
            leadingIcon = {
                Icon(
                    imageVector = if (isOfflineReady) Icons.Outlined.LineCloudDone else Icons.Outlined.LineCloudDownload,
                    contentDescription = null,
                )
            },
            onClick = onOpenOffline,
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (uiState.audioEnabled) R.string.poem_menu_audio_on else R.string.poem_menu_audio_off
                    )
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (uiState.audioEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                    contentDescription = null,
                )
            },
            onClick = onToggleAudio,
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (uiState.staticBackdrop) R.string.poem_menu_stage_static else R.string.poem_menu_stage_live
                    )
                )
            },
            leadingIcon = { Icon(Icons.Outlined.LineAutoStories, contentDescription = null) },
            onClick = onToggleStaticBackdrop,
        )
    }
}
