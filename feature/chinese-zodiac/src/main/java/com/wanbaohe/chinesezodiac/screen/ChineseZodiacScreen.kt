package com.wanbaohe.chinesezodiac.screen

import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCalendar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineProfile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.chinesezodiac.R
import com.wanbaohe.chinesezodiac.component.ChineseZodiacComponent
import com.wanbaohe.chinesezodiac.ui.BirthZodiacPickerSheet
import com.wanbaohe.chinesezodiac.ui.BranchDial
import com.wanbaohe.chinesezodiac.ui.BranchDialLines
import com.wanbaohe.chinesezodiac.ui.SynastryZodiacPickerSheet
import com.wanbaohe.chinesezodiac.ui.ZodiacAiPanel
import com.wanbaohe.chinesezodiac.ui.ZodiacBottomDock
import com.wanbaohe.chinesezodiac.ui.ZodiacDetailSheet
import com.wanbaohe.chinesezodiac.ui.ZodiacSharePosterRenderer
import com.wanbaohe.chinesezodiac.ui.ZodiacSharePosterSpec
import com.wanbaohe.chinesezodiac.ui.ZodiacStageHeader
import com.wanbaohe.chinesezodiac.ui.ZodiacThemeHarmony
import com.wanbaohe.chinesezodiac.ui.naYinNameRes
import com.wanbaohe.chinesezodiac.ui.relationTypeLabelRes
import com.wanbaohe.chinesezodiac.ui.zodiacNameRes
import com.wanbaohe.chinesezodiac.ui.zodiacTitleRes
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.engine.android.surface.GameSurface
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 3D 十二生肖页面：
 * - 透明 3D 画布只放生肖与接触阴影，透出 OneBox 主题壁纸
 * - 干支全部由 Compose 文字承载：年柱字牌、十二支方位盘、干支字尺
 * - 顶栏精简为「分享 + 更多展开菜单」，底栏对齐系统手势/键盘安全区，支持与万年历/星座/个人档案/AI 深度联动
 */
@Composable
fun ChineseZodiacScreen(
    component: ChineseZodiacComponent,
) {
    val state by component.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val immersiveState = rememberImmersiveModeState()
    val colorScheme = MaterialTheme.colorScheme
    val harmony = remember(colorScheme) { ZodiacThemeHarmony.fromColorScheme(colorScheme) }
    val scope = rememberCoroutineScope()
    var stageTextureView by remember { mutableStateOf<TextureView?>(null) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    val directorLabels = mapOf(
        "focus" to stringResource(R.string.cz_director_focus),
        "mode" to stringResource(R.string.cz_director_mode),
        "burst" to stringResource(R.string.cz_director_burst),
        "spin" to stringResource(R.string.cz_director_spin),
        "relations" to stringResource(R.string.cz_director_relations),
        "cheer" to stringResource(R.string.cz_director_cheer),
    )

    val activeName = stringResource(zodiacNameRes(state.activeZodiac.index))
    val activeTitle = stringResource(zodiacTitleRes(state.activeZodiac.index))
    val partnerName = stringResource(zodiacNameRes(state.partnerZodiac.index))
    val naYinLabel = stringResource(naYinNameRes(state.yearInfo.naYinKey))
    val synastryLabel = stringResource(relationTypeLabelRes(state.synastry.relationType))
    val appBrand = stringResource(CoreR.string.app_name)
    val aiFollowUpTitle = stringResource(R.string.cz_ai_followup_title_fmt, activeName)
    val aiFollowUpHint = stringResource(R.string.cz_ai_input_hint)

    fun triggerSharePoster() {
        val frame = runCatching { stageTextureView?.bitmap }.getOrNull()
        val isSynastry = state.mode == ZodiacStageMode.SYNASTRY
        val spec = ZodiacSharePosterSpec(
            title = if (isSynastry) "$activeName × $partnerName" else "$activeName · ${state.yearInfo.ganZhi}",
            subtitle = if (isSynastry) "$synastryLabel · ${state.synastry.overallScore}" else activeTitle,
            badgeTop = if (isSynastry) {
                "${state.activeZodiac.earthlyBranch} × ${state.partnerZodiac.earthlyBranch}"
            } else {
                "${state.yearInfo.effectiveYear} · ${state.yearInfo.ganZhi}"
            },
            metaLine = if (isSynastry) {
                "${state.synastry.elementHarmony} · ${state.activeZodiac.doubleHourRange}"
            } else {
                "$naYinLabel · ${state.activeZodiac.doubleHourRange}"
            },
            quote = state.aiText.trim().takeIf { it.isNotBlank() },
            footerBrand = appBrand,
            bgTopColor = colorScheme.surfaceContainer,
            bgBottomColor = colorScheme.primaryContainer,
            cardColor = colorScheme.surface.copy(alpha = 0.88f),
            accentColor = colorScheme.primary,
            titleColor = colorScheme.onSurface,
            bodyColor = colorScheme.onSurfaceVariant,
        )
        scope.launch {
            val poster = withContext(Dispatchers.Default) {
                ZodiacSharePosterRenderer.render(frame, spec)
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
            state.aiSheetVisible -> component.setAiSheetVisible(false)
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
        title = stringResource(CoreR.string.chinese_zodiac_title),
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
            GlassIconButton(onClick = ::triggerSharePoster) {
                Icon(
                    imageVector = Icons.Outlined.LineShare,
                    contentDescription = stringResource(R.string.cz_share_poster),
                    tint = colorScheme.onSurface,
                )
            }
            Box {
                GlassIconButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.cz_menu_more),
                        tint = colorScheme.onSurface,
                    )
                }
                EnhancedDropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    containerColor = colorScheme.surfaceContainer,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cz_birth_picker_title)) },
                        leadingIcon = { Icon(Icons.Outlined.LineCalendar, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.setBirthPickerVisible(true)
                        },
                    )
                    if (state.hasSavedBirthProfile) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cz_menu_my_profile)) },
                            leadingIcon = { Icon(Icons.Outlined.LineProfile, contentDescription = null) },
                            onClick = {
                                moreMenuExpanded = false
                                component.jumpToMyBirthProfile()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cz_detail_button)) },
                        leadingIcon = { Icon(Icons.Outlined.LineInfo, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.setDetailSheetVisible(true)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (state.audioEnabled) R.string.cz_menu_audio_on else R.string.cz_menu_audio_off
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
                        text = { Text(stringResource(R.string.cz_menu_open_constellation)) },
                        leadingIcon = { Icon(Icons.Outlined.LineStar, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.openConstellationStage()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cz_menu_open_bazi)) },
                        leadingIcon = { Icon(Icons.Outlined.LineMagic, contentDescription = null) },
                        onClick = {
                            moreMenuExpanded = false
                            component.openCalendarBaZi()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cz_menu_open_calendar)) },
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
                val showDial = state.mode == ZodiacStageMode.RELATIONS
                AnimatedVisibility(visible = showDial, enter = fadeIn(), exit = fadeOut()) {
                    BranchDialLines(state = state)
                }

                GameSurface(
                    controller = component.engineController,
                    modifier = Modifier.fillMaxSize(),
                    onSnapshot = component::updateSnapshot,
                    translucent = true,
                    handleTouchInView = false,
                    onViewReady = { view -> stageTextureView = view as? TextureView },
                )

                ZodiacGestureLayer(
                    onOrbit = component::orbit3D,
                    onTapMascot = {
                        if (state.aiSheetVisible) {
                            component.setAiSheetVisible(false)
                        } else {
                            component.triggerMascotInteract()
                        }
                    },
                    onDoubleTap = {
                        component.resetCamera()
                        immersiveState.toggle()
                    },
                )

                AnimatedVisibility(visible = showDial, enter = fadeIn(), exit = fadeOut()) {
                    BranchDial(
                        state = state,
                        zodiacs = component.allZodiacs,
                        onSelect = component::selectZodiac,
                    )
                }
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
                ZodiacStageHeader(
                    state = state,
                    onHeaderClick = {
                        if (state.mode == ZodiacStageMode.SYNASTRY) {
                            component.setSynastryPickerVisible(true)
                        } else {
                            component.setDetailSheetVisible(true)
                        }
                    },
                    onTodayBadgeClick = component::openCalendarToday,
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
                    ZodiacAiPanel(
                        state = state,
                        onAsk = { q -> component.askAiGuide(q, directorLabels) },
                        onClose = { component.setAiSheetVisible(false) },
                        onOpenDeepChat = { component.openAiFollowUpChat(aiFollowUpTitle, aiFollowUpHint) },
                        onShareTextCard = {
                            val header = if (state.mode == ZodiacStageMode.SYNASTRY) {
                                "$activeName × $partnerName · $synastryLabel (${state.synastry.overallScore})"
                            } else {
                                "$activeName · ${state.yearInfo.effectiveYear} ${state.yearInfo.ganZhi} · $naYinLabel"
                            }
                            component.shareAiAsTextCard(header)
                        },
                    )
                } else {
                    ZodiacBottomDock(
                        state = state,
                        allZodiacs = component.allZodiacs,
                        onSelectMode = component::setMode,
                        onSelectZodiac = component::selectZodiac,
                        onToggleRelationFlag = component::toggleRelationFlag,
                        onToggleCompareCurrentYear = component::toggleCompareCurrentYear,
                        onSelectYear = component::selectYear,
                        onOpenPartnerPicker = { component.setSynastryPickerVisible(true) },
                        onSwapSynastry = component::swapSynastryPair,
                        onOpenAiPanel = { component.setAiSheetVisible(true) },
                    )
                }
            }
        },
    )

    BirthZodiacPickerSheet(
        visible = state.birthPickerVisible,
        currentInfo = state.yearInfo,
        initialMonth = state.birthMonth,
        initialDay = state.birthDay,
        onDismiss = { component.setBirthPickerVisible(false) },
        onApply = component::applySolarBirthDate,
    )

    ZodiacDetailSheet(
        visible = state.detailSheetVisible,
        state = state,
        onDismiss = { component.setDetailSheetVisible(false) },
        onJumpToZodiac = component::selectZodiac,
        onJumpToYear = component::selectYear,
        onOpenBaZi = {
            component.setDetailSheetVisible(false)
            component.openCalendarBaZi()
        },
        onOpenConstellation = {
            component.setDetailSheetVisible(false)
            component.openConstellationStage()
        },
    )

    SynastryZodiacPickerSheet(
        visible = state.synastryPickerVisible,
        currentPartner = state.partnerZodiac,
        allZodiacs = component.allZodiacs,
        onDismiss = { component.setSynastryPickerVisible(false) },
        onSelectPartner = component::selectPartnerZodiac,
    )
}

@Composable
private fun ZodiacGestureLayer(
    onOrbit: (Float, Float, Float) -> Unit,
    onTapMascot: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val latestOrbit by rememberUpdatedState(onOrbit)
    val latestTap by rememberUpdatedState(onTapMascot)
    val latestDoubleTap by rememberUpdatedState(onDoubleTap)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTapMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalMove = 0f
                    var multiTouch = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) multiTouch = true
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        totalMove += abs(pan.x) + abs(pan.y)
                        if (abs(pan.x) > 0.3f || abs(pan.y) > 0.3f || abs(zoom - 1f) > 0.002f) {
                            latestOrbit(
                                pan.x * 0.0068f,
                                pan.y * 0.0046f,
                                if (multiTouch) zoom else 1f,
                            )
                            event.changes.forEach { it.consume() }
                        }
                        if (pressed == 0) break
                    }
                    if (!multiTouch && totalMove < 18f) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs < 290L) {
                            lastTapMs = 0L
                            latestDoubleTap()
                        } else {
                            lastTapMs = now
                            latestTap()
                        }
                    }
                    down.consume()
                }
            },
    )
}
