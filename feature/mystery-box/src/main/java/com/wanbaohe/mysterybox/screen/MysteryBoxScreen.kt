package com.wanbaohe.mysterybox.screen

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMysteryBox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.icon.IconRegistry
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.common.game.rememberGameTonalPalette
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassBadge
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.mysterybox.component.MysteryBoxComponent
import com.wanbaohe.mysterybox.component.MysteryBoxDiscoveredItem
import com.wanbaohe.mysterybox.component.MysteryBoxPhase
import com.wanbaohe.mysterybox.component.MysteryBoxReveal
import com.wanbaohe.mysterybox.component.MysteryBoxUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MysteryBoxScreen(
    component: MysteryBoxComponent,
) {
    val state by component.uiState.collectAsState()
    val loginState = LocalLoginState.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val tonalPalette = rememberGameTonalPalette()
    val settingsState = LocalSettingsState.current
    val isGlassEnabled = settingsState.isGlassAlphaEnabled
    val isDarkTheme = colorScheme.surface.luminance() < 0.5f

    val topBarIconColors = IconButtonDefaults.iconButtonColors(
        containerColor = colorScheme.primaryContainer,
        contentColor = if (isGlassEnabled) {
            colorScheme.onPrimaryContainer
        } else {
            colorScheme.onSurface
        },
    )
    val mutedTopBarIconColors = IconButtonDefaults.iconButtonColors(
        containerColor = colorScheme.surfaceContainer,
        contentColor = colorScheme.onSurfaceVariant,
    )

    LaunchedEffect(loginState.isLogin) {
        component.onLoginStateChanged()
    }

    val stageController = remember(component) { component.acquireStageController() }
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    DisposableEffect(lifecycleOwner, component) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    component.resumeSession()
                    component.syncPlayback(staticMode = reduceMotion, paused = false)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    component.syncPlayback(staticMode = reduceMotion, paused = true)
                    component.pauseSession()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(colorScheme, tonalPalette, isDarkTheme) {
        component.syncTheme(
            primary = colorScheme.primary,
            secondary = tonalPalette.secondaryContainer,
            tertiary = colorScheme.tertiary,
            surface = colorScheme.surfaceContainerHigh,
            isDark = isDarkTheme,
        )
    }

    val targetCharge = when (state.phase) {
        MysteryBoxPhase.IDLE -> 0f
        MysteryBoxPhase.CHARGING -> 1f
        MysteryBoxPhase.REVEALED -> 0.15f
    }
    val targetLidOpen = when (state.phase) {
        MysteryBoxPhase.IDLE -> 0f
        MysteryBoxPhase.CHARGING -> 0.10f
        MysteryBoxPhase.REVEALED -> 1f
    }
    val targetRewardGlow = when {
        state.phase != MysteryBoxPhase.REVEALED -> 0f
        (state.currentReveal?.rewardPoints ?: 0) >= 15 -> 1f
        (state.currentReveal?.rewardPoints ?: 0) > 0 -> 0.72f
        else -> 0.25f
    }

    val chargeLevel by animateFloatAsState(
        targetValue = targetCharge,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f),
        label = "mystery_box_charge",
    )
    val lidOpen by animateFloatAsState(
        targetValue = targetLidOpen,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 190f),
        label = "mystery_box_lid",
    )
    val rewardGlow by animateFloatAsState(
        targetValue = targetRewardGlow,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f),
        label = "mystery_box_glow",
    )

    BackHandler {
        component.onGoBack()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitLayout = maxWidth >= 720.dp || (maxWidth > maxHeight * 1.10f && maxWidth >= 600.dp)
        // Full-screen 3D composition: hero sits prominently in open viewport, left-balanced on Pad
        val heroCenterX = if (isSplitLayout) 0.33f else 0.50f
        val heroCenterYFromBottom = if (isSplitLayout) 0.50f else 0.57f
        val heroRadius = if (isSplitLayout) 0.36f else 0.34f

        LaunchedEffect(heroCenterX, heroCenterYFromBottom, heroRadius, chargeLevel, lidOpen, rewardGlow) {
            component.syncStageState(
                heroCenterX = heroCenterX,
                heroCenterYFromBottom = heroCenterYFromBottom,
                heroRadius = heroRadius,
                chargeLevel = chargeLevel,
                lidOpenTarget = lidOpen,
                rewardGlow = rewardGlow,
            )
        }

        BaseScreen(
            title = stringResource(id = R.string.mystery_box_title),
            onGoBack = component.onGoBack,
            supportGlassEffect = true,
            showNavigationBarsPadding = false,
            isBackHandler = false,
            navigationIcon = {
                GlassIconButton(
                    onClick = component.onGoBack,
                    modifier = Modifier.size(48.dp),
                    colors = topBarIconColors,
                    showBackground = isGlassEnabled,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineChevronLeft,
                        contentDescription = stringResource(id = R.string.back_button),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                navigationIconContentColor = colorScheme.onSurfaceVariant,
                titleContentColor = colorScheme.onSurface,
                actionIconContentColor = colorScheme.onSurfaceVariant,
            ),
            actions = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isSplitLayout) {
                        GlassIconButton(
                            onClick = { component.setDiscoveredSheetVisible(true) },
                            modifier = Modifier.size(48.dp),
                            colors = topBarIconColors,
                            showBackground = isGlassEnabled,
                            glassBorderWidth = 0.dp,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineHistory,
                                contentDescription = stringResource(id = R.string.mystery_box_discovered_title),
                            )
                        }
                    }
                    GlassIconButton(
                        onClick = component::toggleSound,
                        modifier = Modifier.size(48.dp),
                        colors = if (state.soundEnabled) topBarIconColors else mutedTopBarIconColors,
                        showBackground = isGlassEnabled,
                        glassBorderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = if (state.soundEnabled) {
                                Icons.Outlined.LineVolumeUp
                            } else {
                                Icons.Outlined.LineVolumeOff
                            },
                            contentDescription = stringResource(
                                id = if (state.soundEnabled) R.string.mystery_box_sound_on else R.string.mystery_box_sound_off
                            ),
                        )
                    }
                }
            },
            // Edge-to-edge transparent 3D canvas sitting directly over the app's active theme background
            background = {
                GameSurface(
                    controller = stageController,
                    translucent = true,
                    handleTouchInView = false,
                    hapticsStrength = settingsState.hapticsStrength,
                    onSnapshot = {},
                    modifier = Modifier.fillMaxSize(),
                )
            },
        ) {
            if (isSplitLayout) {
                LandscapeSplitOverlay(
                    state = state,
                    palette = tonalPalette,
                    onStageTap = component::onStageTap,
                    onOrbit = component::orbitStage,
                    onOpenBox = component::openMysteryBox,
                    onExperience = component::experienceCurrentTool,
                    onOpenDiscovered = component::openDiscoveredTool,
                    onRequestLogin = {
                        ActionUtils.showLogin(source = "mystery_box") {
                            component.refreshStatus()
                        }
                    },
                )
            } else {
                PortraitStageOverlay(
                    state = state,
                    palette = tonalPalette,
                    onStageTap = component::onStageTap,
                    onOrbit = component::orbitStage,
                    onOpenBox = component::openMysteryBox,
                    onExperience = component::experienceCurrentTool,
                    onRequestLogin = {
                        ActionUtils.showLogin(source = "mystery_box") {
                            component.refreshStatus()
                        }
                    },
                )
            }
        }

        if (!isSplitLayout && state.showDiscoveredSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { component.setDiscoveredSheetVisible(false) },
                sheetState = sheetState,
                containerColor = colorScheme.surfaceContainerLow,
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
            ) {
                DiscoveredCatalogContent(
                    state = state,
                    palette = tonalPalette,
                    onOpenDiscovered = component::openDiscoveredTool,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .navigationBarsPadding()
                        .padding(horizontal = AppTheme.dimens.pageHorizontal),
                )
            }
        }
    }
}

@Composable
private fun PortraitStageOverlay(
    state: MysteryBoxUiState,
    palette: GameTonalPalette,
    onStageTap: (Float, Float) -> Unit,
    onOrbit: (Float, Float) -> Unit,
    onOpenBox: () -> Unit,
    onExperience: () -> Unit,
    onRequestLogin: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        StageGestureLayer(
            onStageTap = onStageTap,
            onOrbit = onOrbit,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StatusPillRow(
                state = state,
                palette = palette,
                onRequestLogin = onRequestLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 4.dp),
            )

            Spacer(modifier = Modifier.weight(1f))

            if (state.phase == MysteryBoxPhase.IDLE) {
                Text(
                    text = stringResource(id = R.string.mystery_box_stage_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            BottomDockCard(
                state = state,
                palette = palette,
                onOpenBox = onOpenBox,
                onExperience = onExperience,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(
                        start = AppTheme.dimens.pageHorizontal,
                        end = AppTheme.dimens.pageHorizontal,
                        bottom = AppTheme.dimens.paddingNormal,
                    ),
            )
        }
    }
}

@Composable
private fun LandscapeSplitOverlay(
    state: MysteryBoxUiState,
    palette: GameTonalPalette,
    onStageTap: (Float, Float) -> Unit,
    onOrbit: (Float, Float) -> Unit,
    onOpenBox: () -> Unit,
    onExperience: () -> Unit,
    onOpenDiscovered: (MysteryBoxDiscoveredItem) -> Unit,
    onRequestLogin: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        StageGestureLayer(
            onStageTap = onStageTap,
            onOrbit = onOrbit,
            modifier = Modifier.fillMaxSize(),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(
                    start = AppTheme.dimens.pageHorizontal,
                    end = AppTheme.dimens.pageHorizontal,
                    bottom = AppTheme.dimens.paddingNormal,
                ),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                StatusPillRow(
                    state = state,
                    palette = palette,
                    onRequestLogin = onRequestLogin,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 4.dp),
                )
                if (state.phase == MysteryBoxPhase.IDLE) {
                    Text(
                        text = stringResource(id = R.string.mystery_box_stage_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    )
                }
            }

            GlassSurface(
                style = GlassStyle.Regular,
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
                modifier = Modifier
                    .width(340.dp)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BottomDockCard(
                        state = state,
                        palette = palette,
                        onOpenBox = onOpenBox,
                        onExperience = onExperience,
                        embedded = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    DiscoveredCatalogContent(
                        state = state,
                        palette = palette,
                        onOpenDiscovered = onOpenDiscovered,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun StageGestureLayer(
    onStageTap: (Float, Float) -> Unit,
    onOrbit: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    SoundEffectOnInteraction(enabled = false) {
        Box(
            modifier = modifier
                .pointerInput(onOrbit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        onOrbit(
                            (dragAmount.x / w) * 3.1f,
                            (dragAmount.y / h) * 1.9f,
                        )
                    }
                }
                .pointerInput(onStageTap) {
                    detectTapGestures { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val normX = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                        val normYFromBottom = (1f - offset.y / size.height.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                        onStageTap(normX, normYFromBottom)
                    }
                },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusPillRow(
    state: MysteryBoxUiState,
    palette: GameTonalPalette,
    onRequestLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!state.isLoggedIn) {
            GlassBadge(
                containerColor = palette.tertiaryContainer,
                contentColor = palette.onTertiaryContainer,
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
                modifier = Modifier
                    .clip(ThemeCorners(OneBoxDesignSystem.pillRadius))
                    .clickable(onClick = onRequestLogin),
            ) {
                Text(
                    text = stringResource(id = R.string.mystery_box_guest_hint),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        } else {
            val isAvailable = state.remainingCount > 0 && state.cooldownRemainingSec <= 0
            val quotaContainer = if (isAvailable) palette.primaryContainer else palette.neutralContainer
            val quotaContent = if (isAvailable) palette.onPrimaryContainer else palette.onNeutralContainer
            val quotaText = when {
                state.cooldownRemainingSec > 0 ->
                    stringResource(id = R.string.mystery_box_cooldown_hint, state.cooldownRemainingSec)
                state.remainingCount > 0 ->
                    stringResource(id = R.string.mystery_box_quota_badge, state.remainingCount, state.dailyLimit)
                else ->
                    stringResource(id = R.string.mystery_box_quota_exhausted)
            }
            GlassBadge(
                containerColor = quotaContainer,
                contentColor = quotaContent,
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = quotaText,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        if (state.catalogSize > 0) {
            GlassBadge(
                containerColor = palette.neutralContainer,
                contentColor = palette.onNeutralContainer,
                style = GlassStyle.Thin,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = stringResource(
                        id = R.string.mystery_box_discovered_count,
                        state.discoveredItems.size,
                        state.catalogSize,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomDockCard(
    state: MysteryBoxUiState,
    palette: GameTonalPalette,
    onOpenBox: () -> Unit,
    onExperience: () -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
) {
    val cardModifier = if (embedded) {
        modifier
    } else {
        modifier
            .glassRegular(
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
            )
            .padding(20.dp)
    }

    Box(modifier = cardModifier) {
        AnimatedContent(
            targetState = state.phase to state.currentReveal,
            transitionSpec = {
                (fadeIn() + slideInVertically { it / 6 }) togetherWith
                    (fadeOut() + slideOutVertically { -it / 6 })
            },
            label = "mystery_box_dock",
        ) { (phase, reveal) ->
            when {
                phase == MysteryBoxPhase.REVEALED && reveal != null -> {
                    RevealedToolPanel(
                        reveal = reveal,
                        palette = palette,
                        isClaiming = state.isClaiming,
                        onExperience = onExperience,
                        onTryAgain = onOpenBox,
                    )
                }
                else -> {
                    ClosedPromptPanel(
                        isDrawing = state.isDrawing,
                        catalogReady = state.catalogSize > 0,
                        onOpenBox = onOpenBox,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ClosedPromptPanel(
    isDrawing: Boolean,
    catalogReady: Boolean,
    onOpenBox: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(id = R.string.mystery_box_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        GlassButton(
            onClick = onOpenBox,
            enabled = !isDrawing && catalogReady,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            if (isDrawing) {
                GlassCircularProgressIndicator(modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.mystery_box_action_opening),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.LineMysteryBox,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.mystery_box_action_open),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RevealedToolPanel(
    reveal: MysteryBoxReveal,
    palette: GameTonalPalette,
    isClaiming: Boolean,
    onExperience: () -> Unit,
    onTryAgain: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val tool = reveal.tool
    val toolIcon = remember(tool.iconKey) {
        IconRegistry.resolve(tool.iconKey) ?: Icons.Outlined.LineMysteryBox
    }
    val showRewardBadge = reveal.hasReward && !reveal.claimed && reveal.rewardPoints > 0

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OneBoxLeadingIconBadge(
                icon = toolIcon,
                containerColor = palette.primaryContainer,
                iconTint = palette.onPrimaryContainer,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (showRewardBadge) {
                        GlassBadge(
                            containerColor = palette.tertiaryContainer,
                            contentColor = palette.onTertiaryContainer,
                            style = GlassStyle.Regular,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = stringResource(id = R.string.mystery_box_reward_tag, reveal.rewardPoints),
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (tool.categoryName.isNotBlank()) {
                    Text(
                        text = tool.categoryName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (tool.description.isNotBlank()) {
            Text(
                text = tool.description,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassTonalButton(
                onClick = onTryAgain,
                enabled = !isClaiming,
                modifier = Modifier.height(48.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.mystery_box_action_try_again),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                )
            }
            GlassButton(
                onClick = onExperience,
                enabled = !isClaiming,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                if (isClaiming) {
                    GlassCircularProgressIndicator(modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.mystery_box_action_claiming),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                    )
                } else {
                    Text(
                        text = if (showRewardBadge) {
                            stringResource(id = R.string.mystery_box_action_try_and_claim, reveal.rewardPoints)
                        } else {
                            stringResource(id = R.string.mystery_box_action_try)
                        },
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscoveredCatalogContent(
    state: MysteryBoxUiState,
    palette: GameTonalPalette,
    onOpenDiscovered: (MysteryBoxDiscoveredItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(id = R.string.mystery_box_discovered_title),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = colorScheme.onSurface,
            )
            if (state.catalogSize > 0) {
                Text(
                    text = stringResource(
                        id = R.string.mystery_box_discovered_count,
                        state.discoveredItems.size,
                        state.catalogSize,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        if (state.discoveredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(id = R.string.mystery_box_discovered_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(
                    items = state.discoveredItems,
                    key = { it.toolKey },
                ) { item ->
                    val itemIcon = remember(item.iconKey) {
                        IconRegistry.resolve(item.iconKey) ?: Icons.Outlined.LineMysteryBox
                    }
                    val rowShape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassRegular(
                                shape = rowShape,
                                color = colorScheme.surfaceContainerHigh,
                            )
                            .clip(rowShape)
                            .clickable { onOpenDiscovered(item) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OneBoxLeadingIconBadge(
                            icon = itemIcon,
                            containerColor = palette.primaryContainer,
                            iconTint = palette.onPrimaryContainer,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.LineOpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
