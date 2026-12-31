package com.wanbaohe.constellation.screen

import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.dynamic.theme.rememberColorScheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMoon
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineProfile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.constellation.R
import com.wanbaohe.constellation.component.ConstellationComponent
import com.wanbaohe.constellation.model.ConstellationUiState
import com.wanbaohe.constellation.ui.BirthSkyPickerSheet
import com.wanbaohe.constellation.ui.CelestialStageHeader
import com.wanbaohe.constellation.ui.ConstellationAiOraclePanel
import com.wanbaohe.constellation.ui.ConstellationSharePosterRenderer
import com.wanbaohe.constellation.ui.ConstellationSharePosterSpec
import com.wanbaohe.constellation.ui.ConstellationThemeHarmony
import com.wanbaohe.constellation.ui.GyroSkyReticleOverlay
import com.wanbaohe.constellation.ui.StarGlassPanel
import com.wanbaohe.constellation.ui.SynastryPartnerSheet
import com.wanbaohe.constellation.ui.ZodiacQuickPickerSheet
import com.wanbaohe.constellation.ui.elementLabelRes
import com.wanbaohe.constellation.ui.fourSymbolLabelRes
import com.wanbaohe.constellation.ui.harmonicLabelRes
import com.wanbaohe.constellation.ui.zodiacLineIcon
import com.wanbaohe.constellation.ui.zodiacNameRes
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.MansionProfile
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.engine.android.surface.GameSurface
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 全屏 C++ 3D 星座查询与星象舞台：
 * - 夜空和玻璃控件使用应用主题的深色配色
 * - 真实 3D 光年纵深视差 / 360° 全息黄道星环 / 双人引力合盘 / 二十八星宿 / 陀螺仪寻星 / AI 反向控屏
 */
@Composable
fun ConstellationScreen(
    component: ConstellationComponent,
) {
    val state by component.uiState.collectAsState()
    var showQuickZodiacPicker by remember { mutableStateOf(false) }

    // 只给夜空和叠在其上的玻璃控件应用当前配色的深色版本，弹窗沿用应用主题。
    val settings = LocalSettingsState.current
    val skyColors = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        MaterialTheme.colorScheme
    } else rememberColorScheme(
        isDarkTheme = true,
        amoledMode = settings.isAmoledMode,
        colorTuple = settings.appColorTuple,
        style = settings.themeStyle,
        contrastLevel = settings.themeContrastLevel,
        specVersion = settings.themeColorSpec,
        dynamicColor = settings.isDynamicColors,
        isInvertColors = false,
        colorBlindType = settings.colorBlindType,
    )
    MaterialTheme(colorScheme = skyColors) {
        ConstellationStage(component, state, onPickSign = { showQuickZodiacPicker = true })
    }

    BirthSkyPickerSheet(
        visible = state.birthSheetVisible,
        currentBirthSky = state.birthSky,
        onDismiss = { component.setBirthSheetVisible(false) },
        onApply = component::applyBirthDate,
    )

    SynastryPartnerSheet(
        visible = state.synastryPickerVisible,
        primarySign = state.activeSign,
        currentPartner = state.partnerSign,
        allZodiacs = component.allZodiacs,
        onDismiss = { component.setSynastryPickerVisible(false) },
        onSelectPartner = component::selectPartnerSign,
    )

    ZodiacQuickPickerSheet(
        visible = showQuickZodiacPicker,
        currentSign = state.activeSign,
        allZodiacs = component.allZodiacs,
        onDismiss = { showQuickZodiacPicker = false },
        onSelectSign = component::selectSign,
    )
}

@Composable
private fun ConstellationStage(
    component: ConstellationComponent,
    state: ConstellationUiState,
    onPickSign: () -> Unit,
) {
    val window = LocalActivity.current?.window
    val view = LocalView.current
    val bars = remember(window, view) { window?.let { WindowCompat.getInsetsController(it, view) } }
    DisposableEffect(bars) {
        val status = bars?.isAppearanceLightStatusBars
        val navigation = bars?.isAppearanceLightNavigationBars
        // 冷启动时系统可能在首帧之后才把状态栏控制权交给应用。
        val listener = WindowInsetsControllerCompat.OnControllableInsetsChangedListener { controller, _ ->
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        bars?.addOnControllableInsetsChangedListener(listener)
        onDispose {
            bars?.removeOnControllableInsetsChangedListener(listener)
            if (status != null) bars.isAppearanceLightStatusBars = status
            if (navigation != null) bars.isAppearanceLightNavigationBars = navigation
        }
    }

    SideEffect {
        if (bars?.isAppearanceLightStatusBars == true) bars.isAppearanceLightStatusBars = false
        if (bars?.isAppearanceLightNavigationBars == true) bars.isAppearanceLightNavigationBars = false
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val immersiveState = rememberImmersiveModeState()
    val colorScheme = MaterialTheme.colorScheme
    val harmony = remember(colorScheme) { ConstellationThemeHarmony.fromColorScheme(colorScheme) }
    val scope = rememberCoroutineScope()
    var stageTextureView by remember { mutableStateOf<TextureView?>(null) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    val activeSignName = stringResource(zodiacNameRes(state.activeSign.index))
    val partnerSignName = stringResource(zodiacNameRes(state.partnerSign.index))
    val activeElementName = stringResource(elementLabelRes(state.activeSign.element))
    val harmonicName = stringResource(harmonicLabelRes(state.synastry.harmonicType))
    val fourSymbolName = stringResource(fourSymbolLabelRes(state.activeMansion.symbol))
    val lyFormatAlpha = stringResource(R.string.constellation_ly_format, state.activeSign.alphaStar.distanceLy)
    val lyFormatMansion = stringResource(R.string.constellation_ly_format, state.activeMansion.distanceLy)
    val appBrand = stringResource(CoreR.string.app_name)
    val aiFollowUpTitle = stringResource(R.string.constellation_ai_followup_title_fmt, activeSignName)
    val aiFollowUpHint = stringResource(R.string.constellation_ai_input_hint)
    val ringSky = if (state.showingLiveTransit) (state.liveSky ?: state.birthSky) else state.birthSky
    val ringTriadText = stringResource(
        R.string.constellation_birth_triad_fmt,
        stringResource(zodiacNameRes(ringSky.sunSignIndex)),
        stringResource(zodiacNameRes(ringSky.moonSignIndex)),
        stringResource(zodiacNameRes(ringSky.risingSignIndex)),
    )

    fun triggerSharePoster() {
        val frame = runCatching { stageTextureView?.bitmap }.getOrNull()
        val isEastern = state.skySystem == SkySystem.EASTERN_MANSIONS && state.mode != ConstellationStageMode.SYNASTRY
        val isSynastry = state.mode == ConstellationStageMode.SYNASTRY
        val spec = ConstellationSharePosterSpec(
            title = when {
                isSynastry -> "$activeSignName × $partnerSignName"
                isEastern -> "${state.activeMansion.charZh}宿 · ${state.activeMansion.determinantStarZh}"
                else -> "${state.activeSign.symbol} $activeSignName"
            },
            subtitle = when {
                isSynastry -> "$harmonicName · ${state.synastry.overallScore}%"
                isEastern -> "$fourSymbolName · $lyFormatMansion"
                else -> "$activeElementName · ${state.activeSign.alphaStar.nameZh} ($lyFormatAlpha)"
            },
            badgeTop = when {
                isSynastry -> "${state.synastry.aspectDegrees}° · ${state.synastry.overallScore}%"
                state.mode == ConstellationStageMode.ZODIAC_RING -> "${ringSky.year}.${ringSky.month}.${ringSky.day}"
                else -> "${state.activeSign.startMonth}/${state.activeSign.startDay}–${state.activeSign.endMonth}/${state.activeSign.endDay}"
            },
            metaLine = if (state.mode == ConstellationStageMode.ZODIAC_RING) {
                ringTriadText
            } else {
                "${state.activeMansion.charZh}宿 · ${state.activeSign.alphaStar.nameEn} · $lyFormatAlpha"
            },
            quote = state.aiAnswer.trim().takeIf { it.isNotBlank() },
            footerBrand = appBrand,
            bgTopColor = colorScheme.background,
            bgBottomColor = colorScheme.surfaceContainer,
            cardColor = colorScheme.surface.copy(alpha = 0.84f),
            accentColor = colorScheme.primary,
            titleColor = colorScheme.onSurface,
            bodyColor = colorScheme.onSurfaceVariant,
        )
        scope.launch {
            val poster = withContext(Dispatchers.Default) {
                ConstellationSharePosterRenderer.render(frame, spec)
            }
            frame?.recycle()
            component.sharePoster(poster) {
                poster.recycle()
            }
        }
    }

    LaunchedEffect(harmony) {
        component.updateThemePayload(harmony.toNativePayload())
    }

    BackHandler {
        when {
            moreMenuExpanded -> moreMenuExpanded = false
            state.aiSheetVisible -> {
                if (state.aiStreaming) component.stopAiReading()
                component.setAiSheetVisible(false)
            }
            immersiveState.isImmersive -> immersiveState.exitImmersive()
            else -> component.onGoBack()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> component.setPaused(true)
                Lifecycle.Event.ON_RESUME -> component.setPaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bottomInsetPadding = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues()

    BaseScreen(
        title = stringResource(R.string.constellation_title),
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
        actions = {
            GlassIconButton(onClick = component::toggleSkySystem) {
                Icon(
                    imageVector = if (state.skySystem == SkySystem.EASTERN_MANSIONS) {
                        Icons.Outlined.LineMoon
                    } else {
                        Icons.Outlined.LineStar
                    },
                    contentDescription = stringResource(R.string.constellation_toggle_sky_system),
                    tint = if (state.skySystem == SkySystem.EASTERN_MANSIONS) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                )
            }
            Box {
                GlassIconButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.constellation_menu_more),
                        tint = colorScheme.onSurface,
                    )
                }
                EnhancedDropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    containerColor = colorScheme.surfaceContainer,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.constellation_share_poster)) },
                        leadingIcon = { Icon(Icons.Outlined.LineShare, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            triggerSharePoster()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.constellation_birth_sky_title)) },
                        leadingIcon = { Icon(Icons.Outlined.LineCalendar, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.setBirthSheetVisible(true)
                        },
                    )
                    if (state.hasSavedBirthProfile) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.constellation_menu_my_sky)) },
                            leadingIcon = { Icon(Icons.Outlined.LineProfile, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                component.jumpToMyBirthProfile()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (state.audioEnabled) R.string.constellation_menu_audio_on
                                    else R.string.constellation_menu_audio_off
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (state.audioEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            moreMenuExpanded = false
                            component.toggleAudio()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.constellation_menu_open_zodiac)) },
                        leadingIcon = { Icon(Icons.Outlined.LineCompass, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.openChineseZodiacStage()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.constellation_menu_open_bazi)) },
                        leadingIcon = { Icon(Icons.Outlined.LineMagic, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.openCalendarBaZi()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.constellation_menu_open_calendar)) },
                        leadingIcon = { Icon(Icons.Outlined.LineCalendar, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.openCalendarToday()
                        },
                    )
                }
            }
        },
        background = {
            Box(modifier = Modifier.fillMaxSize()) {
                GameSurface(
                    controller = component.engineController,
                    modifier = Modifier.fillMaxSize(),
                    onSnapshot = component::updateSnapshot,
                    translucent = true,
                    handleTouchInView = false,
                    onViewReady = { view -> stageTextureView = view as? TextureView },
                )

                ConstellationGestureLayer(
                    enabled = state.mode != ConstellationStageMode.GYRO_SKY,
                    onOrbit = component::orbit3D,
                    onSingleTap = {
                        when {
                            state.aiSheetVisible -> {
                                if (state.aiStreaming) component.stopAiReading()
                                component.setAiSheetVisible(false)
                            }
                            else -> immersiveState.toggle()
                        }
                    },
                    onDoubleTap = component::resetCamera,
                )
            }
        },
        foreground = {
            AnimatedVisibility(
                visible = !immersiveState.isImmersive,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = AppTheme.dimens.pageHorizontal, end = AppTheme.dimens.pageHorizontal),
            ) {
                CelestialStageHeader(
                    state = state,
                    harmony = harmony,
                    onHeaderClick = {
                        if (state.mode == ConstellationStageMode.SYNASTRY) {
                            component.setSynastryPickerVisible(true)
                        } else {
                            onPickSign()
                        }
                    },
                    onFocusStar = component::focusStarManually,
                    onTodayMansionClick = component::openCalendarToday,
                )
            }

            if (state.mode == ConstellationStageMode.GYRO_SKY) {
                val lockedZodiac = component.allZodiacs[state.lockedSignIndex.coerceIn(0, 11)]
                val lockedMansion = component.allMansions[state.lockedMansionIndex.coerceIn(0, 27)]
                GyroSkyReticleOverlay(
                    skySystem = state.skySystem,
                    harmony = harmony,
                    lockedZodiac = lockedZodiac,
                    lockedMansion = lockedMansion,
                    lockedAngleDeg = state.lockedAngleDeg,
                    onLockAndInspect = {
                        if (state.skySystem == SkySystem.WESTERN_ZODIAC) {
                            component.selectSign(lockedZodiac.index)
                        } else {
                            component.selectMansion(lockedMansion.index)
                        }
                        component.setMode(ConstellationStageMode.CONSTELLATION)
                    },
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            AnimatedVisibility(
                visible = !immersiveState.isImmersive,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomInsetPadding.calculateBottomPadding() + 4.dp)
                    .padding(horizontal = AppTheme.dimens.pageHorizontal),
            ) {
                if (state.aiSheetVisible) {
                    ConstellationAiOraclePanel(
                        state = state,
                        harmony = harmony,
                        onAsk = { q -> component.triggerAiReading(q, aiFollowUpTitle) },
                        onStop = component::stopAiReading,
                        onClose = { component.setAiSheetVisible(false) },
                        onOpenDeepChat = { component.openAiFollowUpChat(aiFollowUpTitle, aiFollowUpHint) },
                        onOpenHistory = component::openAiHistory,
                        onShareTextCard = {
                            val header = if (state.mode == ConstellationStageMode.SYNASTRY) {
                                "$activeSignName × $partnerSignName · $harmonicName (${state.synastry.overallScore}%)"
                            } else {
                                "${state.activeSign.symbol} $activeSignName · $activeElementName"
                            }
                            component.shareAiAsTextCard(header)
                        },
                    )
                } else {
                    ConstellationBottomDock(
                        state = state,
                        harmony = harmony,
                        allZodiacs = component.allZodiacs,
                        allMansions = component.allMansions,
                        onSelectMode = component::setMode,
                        onSelectSign = component::selectSign,
                        onSelectMansion = component::selectMansion,
                        onDepthChange = component::setDepthFactor,
                        onToggleLiveTransit = component::setShowingLiveTransit,
                        onOpenPartnerPicker = { component.setSynastryPickerVisible(true) },
                        onSwapSynastry = component::swapSynastrySigns,
                        onOpenAiOracle = component::openAiOracle,
                    )
                }
            }
        },
    )
}

@Composable
private fun ConstellationBottomDock(
    state: ConstellationUiState,
    harmony: ConstellationThemeHarmony,
    allZodiacs: List<ZodiacProfile>,
    allMansions: List<MansionProfile>,
    onSelectMode: (ConstellationStageMode) -> Unit,
    onSelectSign: (Int) -> Unit,
    onSelectMansion: (Int) -> Unit,
    onDepthChange: (Float) -> Unit,
    onToggleLiveTransit: (Boolean) -> Unit,
    onOpenPartnerPicker: () -> Unit,
    onSwapSynastry: () -> Unit,
    onOpenAiOracle: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val availableModes = if (state.gyroAvailable) {
        ConstellationStageMode.entries
    } else {
        ConstellationStageMode.entries.filter { it != ConstellationStageMode.GYRO_SKY }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (state.mode) {
            ConstellationStageMode.CONSTELLATION -> {
                StarGlassPanel(
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.constellation_depth_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                        GlassCustomSlider(
                            value = state.depthFactor,
                            onValueChange = onDepthChange,
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(state.depthFactor * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            ConstellationStageMode.SYNASTRY -> {
                SynastryDockCard(
                    state = state,
                    harmony = harmony,
                    onPickPartner = onOpenPartnerPicker,
                    onSwap = onSwapSynastry,
                )
            }

            ConstellationStageMode.ZODIAC_RING -> {
                val sky = if (state.showingLiveTransit) (state.liveSky ?: state.birthSky) else state.birthSky
                StarGlassPanel(
                    style = GlassStyle.Thin,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.constellation_birth_triad_fmt,
                                    stringResource(zodiacNameRes(sky.sunSignIndex)),
                                    stringResource(zodiacNameRes(sky.moonSignIndex)),
                                    stringResource(zodiacNameRes(sky.risingSignIndex)),
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${sky.year}.${sky.month}.${sky.day}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onPrimaryContainer,
                            )
                        }
                        GlassSegmentedButtonRow(
                            options = listOf(false, true),
                            selectedOption = state.showingLiveTransit,
                            onOptionSelected = onToggleLiveTransit,
                            modifier = Modifier.fillMaxWidth(),
                            buttonHeight = 32.dp,
                            rowStyle = GlassStyle.Thin,
                            selectedStyle = GlassStyle.Thick,
                            rowBorderWidth = 0.dp,
                            buttonBorderWidth = 0.dp,
                            label = { isLive ->
                                Text(
                                    text = stringResource(
                                        if (isLive) R.string.constellation_ring_transit_tab
                                        else R.string.constellation_ring_birth_tab
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }
            }

            ConstellationStageMode.GYRO_SKY -> Unit
        }

        if (state.mode != ConstellationStageMode.GYRO_SKY) {
            val eastern = state.skySystem == SkySystem.EASTERN_MANSIONS &&
                state.mode == ConstellationStageMode.CONSTELLATION
            val selectedIndex = if (eastern) state.activeMansion.index else state.activeSign.index
            val rowState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedIndex - 2).coerceAtLeast(0))
            LaunchedEffect(eastern, selectedIndex) {
                val layout = rowState.layoutInfo
                val item = layout.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
                if (item == null || item.offset < 0 || item.offset + item.size > layout.viewportEndOffset) {
                    rowState.animateScrollToItem((selectedIndex - 2).coerceAtLeast(0))
                }
            }
            if (eastern) {
                LazyRow(
                    state = rowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(allMansions, key = { it.index }, contentType = { "mansion" }) { m ->
                        val selected = m.index == state.activeMansion.index
                        StarGlassPanel(
                            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectMansion(m.index) },
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = m.charZh,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(fourSymbolLabelRes(m.symbol)).take(2),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                LazyRow(
                    state = rowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(allZodiacs, key = { it.index }, contentType = { "zodiac" }) { z ->
                        val selected = z.index == state.activeSign.index
                        StarGlassPanel(
                            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectSign(z.index) },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = zodiacLineIcon(z.index),
                                    contentDescription = null,
                                    tint = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(zodiacNameRes(z.index)),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassSegmentedButtonRow(
                options = availableModes,
                selectedOption = state.mode,
                onOptionSelected = onSelectMode,
                modifier = Modifier.weight(1f),
                rowStyle = GlassStyle.Thin,
                selectedStyle = GlassStyle.Thick,
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
                label = { mode ->
                    val labelRes = when (mode) {
                        ConstellationStageMode.CONSTELLATION -> R.string.constellation_mode_stars
                        ConstellationStageMode.ZODIAC_RING -> R.string.constellation_mode_ring
                        ConstellationStageMode.SYNASTRY -> R.string.constellation_mode_synastry
                        ConstellationStageMode.GYRO_SKY -> R.string.constellation_mode_gyro
                    }
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            StarGlassPanel(
                style = GlassStyle.Thick,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAiOracle),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineAutoFix,
                        contentDescription = null,
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.constellation_ai_short),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onTertiaryContainer,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SynastryDockCard(
    state: ConstellationUiState,
    harmony: ConstellationThemeHarmony,
    onPickPartner: () -> Unit,
    onSwap: () -> Unit,
) {
    val report = state.synastry
    val colorScheme = MaterialTheme.colorScheme
    StarGlassPanel(
        style = GlassStyle.Medium,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${stringResource(harmonicLabelRes(report.harmonicType))} · ${report.aspectDegrees}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onTertiaryContainer,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StarGlassPanel(
                        style = GlassStyle.Thin,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onPickPartner),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineFavorite,
                                contentDescription = null,
                                tint = colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.constellation_change_partner),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurface,
                            )
                        }
                    }
                    GlassIconButton(onClick = onSwap) {
                        Icon(
                            imageVector = Icons.Outlined.LineSwapHoriz,
                            contentDescription = stringResource(R.string.constellation_swap_signs),
                            tint = colorScheme.onSurface,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SynastryMetric(stringResource(R.string.constellation_metric_chemistry), report.chemistryScore)
                SynastryMetric(stringResource(R.string.constellation_metric_communication), report.communicationScore)
                SynastryMetric(stringResource(R.string.constellation_metric_emotional), report.emotionalScore)
            }
        }
    }
}

@Composable
private fun SynastryMetric(label: String, score: Int) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$score",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
        )
    }
}

@Composable
private fun ConstellationGestureLayer(
    enabled: Boolean,
    onOrbit: (deltaYaw: Float, deltaPitch: Float, zoomFactor: Float) -> Unit,
    onSingleTap: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOrbit by rememberUpdatedState(onOrbit)
    val currentSingleTap by rememberUpdatedState(onSingleTap)
    val currentDoubleTap by rememberUpdatedState(onDoubleTap)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTapTime = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var moved = false
                    var totalTravel = 0f
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.any { it.pressed }
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        totalTravel += abs(pan.x) + abs(pan.y)
                        if (totalTravel > 8f || abs(zoom - 1f) > 0.01f) {
                            moved = true
                            if (currentEnabled) {
                                currentOrbit(-pan.x * 0.0055f, pan.y * 0.0045f, zoom)
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (pressed)

                    if (!moved && down.uptimeMillis > 0L) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 280L) {
                            lastTapTime = 0L
                            currentDoubleTap()
                        } else {
                            lastTapTime = now
                            currentSingleTap()
                        }
                    }
                }
            },
    )
}
